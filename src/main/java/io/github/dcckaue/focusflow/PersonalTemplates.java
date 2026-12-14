package io.github.dcckaue.focusflow;
import java.nio.file.*;
import java.io.*;
import java.util.*;
final class PersonalTemplates {
    private final Path file;
    PersonalTemplates(Path file){this.file=file;}
    List<PlanningTemplates.Template> load() throws IOException {
        List<PlanningTemplates.Template> out=new ArrayList<>(); Properties p=PropertyFiles.load(file);if(p==null)return out;
        try { int count=Integer.parseInt(p.getProperty("count","0")); if(count<0||count>10000)throw new IllegalArgumentException();
            for(int i=0;i<count;i++){String k=i+".";String name=Objects.requireNonNull(p.getProperty(k+"name"));String category=Objects.requireNonNull(p.getProperty(k+"category"));int target=Integer.parseInt(p.getProperty(k+"target"));String period=p.getProperty(k+"period","");if(name.isBlank()||!PlanningTemplates.CATEGORIES.contains(category)||target<0||target>200||(target==0)!=period.isEmpty())throw new IllegalArgumentException();out.add(new PlanningTemplates.Template(name,category,p.getProperty(k+"description",""),target,period.isEmpty()?null:GoalStore.Period.valueOf(period)));}
        }catch(RuntimeException e){throw new IOException("Modelos pessoais inválidos",e);}return out;
    }
    void add(PlanningTemplates.Template t)throws IOException{var all=load();if(all.contains(t))return;all.add(t);save(all);}
    void save(List<PlanningTemplates.Template> all)throws IOException{Properties p=new Properties();p.setProperty("count",Integer.toString(all.size()));for(int i=0;i<all.size();i++){var t=all.get(i);String k=i+".";p.setProperty(k+"name",t.name());p.setProperty(k+"category",t.category());p.setProperty(k+"description",t.description());p.setProperty(k+"target",Integer.toString(t.target()));p.setProperty(k+"period",t.period()==null?"":t.period().name());}PropertyFiles.save(file,p,"FocusFlow personal templates");}
}
