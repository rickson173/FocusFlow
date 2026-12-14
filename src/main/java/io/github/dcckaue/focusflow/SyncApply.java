package io.github.dcckaue.focusflow;

import io.github.dcckaue.focusflow.core.*;
import java.io.IOException;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/** Transactional materialization of supported entities and two-parent resolution events. */
final class SyncApply {
    private SyncApply(){}
    static int ready(Connection c)throws SQLException,IOException{return ready(c,true);}
    static int ready(Connection c,boolean temporal)throws SQLException,IOException{
        return ready(c,temporal,false);
    }
    static int ready(Connection c,boolean temporal,boolean planningOnly)throws SQLException,IOException{
        int count=0;while(count<(planningOnly?100:500)){boolean progress=false;
            // A remote merge can consume a fork; process it before ordinary pending events.
            for(var e:SyncInbox.read(c,"sync_inbox"))if(SyncPlanner.resolution(e)&&SyncMaterializer.supported(e)&&(temporal||!temporalEntity(e))&&(!planningOnly||planning(e)||temporal&&temporalEntity(e))&&applyMerge(c,e)){count++;progress=true;break;}
            if(progress)continue;
            for(var p:SyncInbox.pending(c)){var a=p.assessment();var e=a.incoming();if(a.state()!=SyncPlanner.State.READY||!SyncMaterializer.supported(e)||SyncPlanner.resolution(e)||(!temporal&&temporalEntity(e))||(planningOnly&&!planning(e)&&!(temporal&&temporalEntity(e))))continue;
                if(count>=(planningOnly?100:500))break;
                var h=EventJournal.head(c,e.entityType(),e.entityId());if(!Objects.equals(h.eventId(),e.parentEventId())||h.version()!=e.baseVersion()||!Objects.equals(h.payload(),e.beforeJson()))throw new SQLException("Head alterado");
                if(SyncTemporal.history(e)&&!SyncTemporal.baseline(e))continue; // only a paired FINISH can apply ordinary history
                validate(e);
                if(SyncTemporal.needsHistory(e)){
                    if(count>=(planningOnly?99:499))continue; // do not split a completion at the page limit
                    var session=pairedHistory(c,e);if(session==null)continue;
                    validate(session);materialize(c,session,null,session.afterJson());archive(c,session);EventJournal.setHead(c,session);count++;
                }
                materialize(c,e,h.payload(),e.afterJson());archive(c,e);EventJournal.setHead(c,e);count++;progress=true;
            }
            if(!progress)break;
        }return count;
    }
    static boolean planning(SyncEvent e){return Set.of("TASK","GOAL").contains(e.entityType());}
    static boolean temporalEntity(SyncEvent e){return SyncTemporal.focus(e)||SyncTemporal.history(e);}
    private static SyncEvent pairedHistory(Connection c,SyncEvent finish)throws SQLException,IOException{
        for(var p:SyncInbox.pending(c)){
            var a=p.assessment();var e=a.incoming();if(a.state()==SyncPlanner.State.READY&&SyncTemporal.linked(finish,e)){
                var h=EventJournal.head(c,e.entityType(),e.entityId());if(h.eventId()!=null||e.parentEventId()!=null||e.baseVersion()!=0||h.payload()!=null)throw new IOException("Histórico já possui versão");return e;
            }
        }return null;
    }
    private static void validate(SyncEvent e)throws IOException{
        if(!SyncMaterializer.supported(e)||SyncPlanner.maintenance(e))throw new IOException("Entidade ou manutenção bloqueada");
        SyncMaterializer.validatePayload(e,e.beforeJson());SyncMaterializer.validatePayload(e,e.afterJson());
        if(SyncTemporal.focus(e)){if(!SyncPlanner.resolution(e))SyncTemporal.validate(e.action(),e.beforeJson(),e.afterJson(),e.occurredAt());return;}
        if(!SyncPlanner.resolution(e)&&!Set.of("CREATE","UPDATE","DELETE","COMPLETE","REOPEN","ARCHIVE","UNARCHIVE").contains(e.action()))throw new IOException("Ação remota inválida");
    }
    private static void materialize(Connection c,SyncEvent e,String expected,String next)throws SQLException,IOException{
        if(SyncTemporal.focus(e)){SyncTemporal.decode(next);return;}
        String name=SyncMaterializer.name(e);byte[] old=LocalData.document(c,name);byte[] updated=SyncMaterializer.materialize(e,old,expected,next);if(!Objects.equals(expected,next))LocalData.upsert(c,name,updated);
    }
    private static void archive(Connection c,SyncEvent e)throws SQLException{
        EventJournal.archive(c,e);try(var p=c.prepareStatement("DELETE FROM sync_decisions WHERE event_id=?")){p.setString(1,e.eventId().toString());p.executeUpdate();}try(var p=c.prepareStatement("DELETE FROM sync_inbox WHERE event_id=?")){p.setString(1,e.eventId().toString());if(p.executeUpdate()!=1)throw new SQLException("Evento ausente da caixa de entrada");}
    }
    private static SyncEvent find(Connection c,UUID id)throws SQLException{if(id==null)return null;var e=SyncInbox.find(c,"sync_events",id);if(e!=null)return e;var pending=SyncInbox.find(c,"sync_inbox",id);return pending!=null&&SyncReset.allowed(c,pending)?pending:null;}
    private static boolean edge(SyncEvent e,SyncEvent parent){return parent!=null&&SyncPlanner.Key.of(e).equals(SyncPlanner.Key.of(parent))&&e.baseVersion()==parent.version()&&Objects.equals(e.beforeJson(),parent.afterJson());}
    // Collect an uncommitted branch back to a known event or a valid root. Merge dependencies themselves must be committed first.
    private static List<SyncEvent> path(Connection c,SyncEvent tip)throws SQLException,IOException{
        var out=new ArrayList<SyncEvent>();var e=tip;while(e!=null){if(SyncInbox.find(c,"sync_events",e.eventId())!=null)break;
            if(SyncPlanner.maintenance(e)||SyncPlanner.resolution(e))return null;validate(e);out.add(e);
            if(e.parentEventId()==null){if(e.beforeJson()!=null)throw new IOException("Raiz inválida");break;}
            var parent=find(c,e.parentEventId());if(parent==null)return null;if(!edge(e,parent))throw new IOException("Ramo inválido");e=parent;
        }Collections.reverse(out);return out;
    }
    private static void archivePath(Connection c,List<SyncEvent> events)throws SQLException{for(var e:events)archive(c,e);}
    static void resolve(Connection c,UUID device,UUID incoming,UUID expectedHead,SyncInbox.Choice choice)throws SQLException,IOException{
        Objects.requireNonNull(choice);var p=SyncInbox.conflicts(c).stream().filter(x->x.assessment().incoming().eventId().equals(incoming)).findFirst().orElseThrow(()->new SQLException("Conflito não encontrado"));
        var a=p.assessment();var remote=a.incoming();var local=a.localHead();if(local==null||!local.eventId().equals(expectedHead))throw new SQLException("Conflito mudou ou exige seleção entre ramos remotos");
        if(!SyncMaterializer.supported(remote))throw new IOException("Tipo de conflito ainda não materializável");var branch=path(c,remote);if(branch==null||branch.isEmpty())throw new IOException("Dependências do ramo indisponíveis");
        if(SyncTemporal.history(remote)||!SyncTemporal.safeFork(c,local,remote))throw new IOException("Conflito envolve histórico concluído; aguarda conciliação de sessões");
        String selected=choice==SyncInbox.Choice.KEEP_LOCAL?local.afterJson():remote.afterJson();
        // Primary parent has the higher version; both branches are preserved and the new version exceeds both.
        var primary=local.version()>=remote.version()?local:remote;var secondary=primary==local?remote:local;
        var merge=new SyncEvent(UUID.randomUUID(),device,EventJournal.nextSequence(c,device),Instant.now(),local.entityType(),local.entityId(),"RESOLVE",primary.version(),primary.version()+1,primary.eventId(),primary.afterJson(),selected,"RESOLUTION",secondary.eventId());
        materialize(c,merge,local.afterJson(),selected);archivePath(c,branch);EventJournal.archive(c,merge);EventJournal.setHead(c,merge);
    }
    private static boolean applyMerge(Connection c,SyncEvent merge)throws SQLException,IOException{
        var primary=find(c,merge.parentEventId());var secondary=find(c,merge.batchId());if(primary==null||secondary==null)return false;
        if(!edge(merge,primary)||!SyncPlanner.Key.of(merge).equals(SyncPlanner.Key.of(secondary))||secondary.version()>primary.version()||!Objects.equals(merge.afterJson(),primary.afterJson())&&!Objects.equals(merge.afterJson(),secondary.afterJson()))throw new IOException("Resolução remota inválida");
        var h=EventJournal.head(c,merge.entityType(),merge.entityId());if(!Objects.equals(h.eventId(),primary.eventId())&&!Objects.equals(h.eventId(),secondary.eventId()))return false;
        if(SyncTemporal.history(merge)||!SyncTemporal.safeFork(c,primary,secondary))return false;
        var other=Objects.equals(h.eventId(),primary.eventId())?secondary:primary;var branch=path(c,other);if(branch==null)return false;validate(merge);
        materialize(c,merge,h.payload(),merge.afterJson());archivePath(c,branch);archive(c,merge);EventJournal.setHead(c,merge);return true;
    }
}
