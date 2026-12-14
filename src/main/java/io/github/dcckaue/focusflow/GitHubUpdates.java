package io.github.dcckaue.focusflow;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Desktop release lookup. Always run outside the JavaFX application thread. */
final class GitHubUpdates {
    static final String REPO="rickson173/FocusFlow";
    static final String VERSION=readVersion();
    static final String BUILD=readBuild();
    static boolean development(){return IncrementalUpdate.installation()==null;}
    static String displayVersion(){return VERSION+(development()?" DEV":"");}
    private static String readBuild(){
        try(InputStream in=GitHubUpdates.class.getResourceAsStream("/focusflow-version.properties")){
            if(in==null)return "?";
            Properties p=new Properties();p.load(in);String build=p.getProperty("build", "?");return build.matches("[0-9]{1,8}")?build:"?";
        }catch(Exception e){return "?";}
    }
    // Read-only lookup: does not evaluate or offer an install in DEV.
    static String latestPublicVersion() throws Exception {
        String json=ReleaseSupport.fetch(REPO,"FocusFlow-Desktop/"+VERSION);
        if(json==null)return null;
        JsonObject root=JsonParser.parseString(json).getAsJsonObject();
        if(root.get("draft").getAsBoolean()||root.get("prerelease").getAsBoolean())return null;
        return ReleaseSupport.normalized(string(root,"tag_name"));
    }
    private static String readVersion(){
        try(InputStream in=GitHubUpdates.class.getResourceAsStream("/focusflow-version.properties")){
            if(in==null)throw new IllegalStateException("Missing application version");
            Properties p=new Properties();p.load(in);return ReleaseSupport.normalized(p.getProperty("version"));
        }catch(Exception e){return "unknown";}
    }
    static ReleaseSupport.Result check() throws Exception {
        if(development())throw new IllegalStateException("Public updates disabled in development");
        if("unknown".equals(VERSION))throw new IllegalStateException("Application version unavailable");
        String json=ReleaseSupport.fetch(REPO,"FocusFlow-Desktop/"+VERSION);
        if(json==null)return new ReleaseSupport.Result(ReleaseSupport.Status.NO_RELEASE,"","",null);
        JsonObject root=JsonParser.parseString(json).getAsJsonObject();
        Map<String,String> assets=new HashMap<>();
        for(JsonElement item:root.getAsJsonArray("assets")){
            JsonObject a=item.getAsJsonObject();
            if("uploaded".equals(string(a,"state")))assets.put(string(a,"name"),string(a,"browser_download_url"));
        }
        return ReleaseSupport.evaluate(VERSION,string(root,"tag_name"),root.get("draft").getAsBoolean(),root.get("prerelease").getAsBoolean(),string(root,"body"),assets,REPO,false);
    }
    private static String string(JsonObject obj,String key){JsonElement e=obj.get(key);return e==null||e.isJsonNull()?"":e.getAsString();}
}
