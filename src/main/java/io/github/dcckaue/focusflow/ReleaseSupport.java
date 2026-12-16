package io.github.dcckaue.focusflow;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shared rules for GitHub release discovery. No credentials or user data are transmitted. */
final class ReleaseSupport {
    private static final Pattern VERSION = Pattern.compile("[vV]?(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})(?:\\.(0|[1-9][0-9]{0,8}))?");
    private static final int MAX_RESPONSE = 2 * 1024 * 1024;
    enum Status { AVAILABLE, CURRENT, NO_RELEASE, NO_ASSET, UNSUPPORTED }
    static final class Result {
        final Status status;
        final String version, notes, download, incremental, checksums;
        Result(Status status, String version, String notes, String download) {
            this(status,version,notes,download,null,null);
        }
        Result(Status status,String version,String notes,String download,String incremental,String checksums){
            this.status=status; this.version=version; this.notes=notes; this.download=download; this.incremental=incremental; this.checksums=checksums;
        }
    }
    static int[] parts(String value) {
        Matcher m=VERSION.matcher(value==null?"":value.trim());
        if (!m.matches()) throw new IllegalArgumentException("Unsupported release version");
        return new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), m.group(3)==null?0:Integer.parseInt(m.group(3))};
    }
    static String normalized(String value) {
        int[] p=parts(value); return p[0]+"."+p[1]+"."+p[2];
    }
    static int compare(String a,String b) {
        int[] x=parts(a),y=parts(b);
        for(int i=0;i<3;i++){int n=Integer.compare(x[i],y[i]);if(n!=0)return n;}
        return 0;
    }
    static String expectedAsset(String version, boolean mobile) {
        return mobile?"FocusFlow-Mobile-"+normalized(version)+".apk":"FocusFlow-"+normalized(version)+"-Windows.zip";
    }
    static boolean trustedAsset(String url,String repo,String tag,String name) {
        try {
            URI u=URI.create(url);
            return "https".equals(u.getScheme()) && "github.com".equalsIgnoreCase(u.getHost()) && u.getPort()==-1
                && u.getRawUserInfo()==null && u.getRawQuery()==null && u.getRawFragment()==null
                && ("/"+repo+"/releases/download/"+tag+"/"+name).equals(u.getRawPath());
        } catch (RuntimeException ex) { return false; }
    }
    static Result evaluate(String installed,String tag,boolean draft,boolean prerelease,String notes,Map<String,String> assets,String repo,boolean mobile) {
        if(draft||prerelease) return new Result(Status.NO_RELEASE,"","",null);
        final String version;
        try { version=normalized(tag); }
        catch(IllegalArgumentException ex){return new Result(Status.UNSUPPORTED,"","",null);}
        if(compare(version,installed)<=0)return new Result(Status.CURRENT,version,"",null);
        String name=expectedAsset(version,mobile),url=assets.get(name);
        if(url==null || !trustedAsset(url,repo,tag,name))return new Result(Status.NO_ASSET,version,"",null);
        String body=notes==null?"":notes.trim();
        if(body.length()>24000)body=body.substring(0,24000)+"…";
        String patch=null,sums=null;
        if(!mobile){
            String patchName="FocusFlow-"+version+"-Update.zip";
            String a=assets.get(patchName),b=assets.get("SHA256SUMS.txt");
            if(trustedAsset(b,repo,tag,"SHA256SUMS.txt")){sums=b;if(trustedAsset(a,repo,tag,patchName))patch=a;}
        }
        return new Result(Status.AVAILABLE,version,body,url,patch,sums);
    }
    /** Returns null for no accessible public release; throws for network/rate-limit errors. */
    static String fetch(String repo,String userAgent) throws IOException {
        HttpURLConnection c=(HttpURLConnection)URI.create("https://api.github.com/repos/"+repo+"/releases/latest").toURL().openConnection();
        try {
            c.setRequestMethod("GET");c.setConnectTimeout(8000);c.setReadTimeout(10000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("User-Agent",userAgent);
            int code=c.getResponseCode();
            if(code==404)return null;
            if(code!=200)throw new IOException("GitHub HTTP "+code);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){if(out.size()+n>MAX_RESPONSE)throw new IOException("Release response too large");out.write(buf,0,n);}
                return new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
        } finally {c.disconnect();}
    }
}
