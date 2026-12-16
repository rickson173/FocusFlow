package io.github.dcckaue.focusflow;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.DoubleConsumer;
import java.util.zip.*;

/** Only updates packaged Windows installations. Development trees are never modified. */
final class IncrementalUpdate {
    static final long LIMIT=32L*1024*1024;
    static final long FULL_LIMIT=768L*1024*1024;
    static boolean applicationJar(String name){return name.matches("focusflow-(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.jar");}
    record Prepared(Path root,Path work,String oldVersion,String newVersion) {
        void launch() throws IOException {
            Path system=Path.of(System.getenv("SystemRoot"),"System32","WindowsPowerShell","v1.0","powershell.exe");
            new ProcessBuilder(system.toString(),"-NoProfile","-NonInteractive","-WindowStyle","Hidden","-ExecutionPolicy","Bypass","-File",
                work.resolve("apply.ps1").toString(),"-Root",root.toString(),"-Work",work.toString(),"-OldVersion",oldVersion,
                "-NewVersion",newVersion,"-ParentPid",Long.toString(ProcessHandle.current().pid()))
                .directory(work.toFile()).redirectErrorStream(true).redirectOutput(work.resolve("launcher.log").toFile()).start();
        }
    }
    static Path installation() {
        try {
            return installation(Path.of(IncrementalUpdate.class.getProtectionDomain().getCodeSource().getLocation().toURI()),System.getProperty("os.name",""),GitHubUpdates.VERSION);
        }catch(Exception ex){return null;}
    }
    static Path installation(Path codeSource,String osName,String version){
        try{
            if(!osName.startsWith("Windows"))return null;
            Path jar=codeSource.toRealPath();
            if(!Files.isRegularFile(jar)||!jar.getFileName().toString().equals("focusflow-"+version+".jar"))return null;
            Path app=jar.getParent(),root=app.getParent();
            if(!app.getFileName().toString().equals("app")||!Files.isRegularFile(root.resolve("FocusFlow.exe"))||!Files.isRegularFile(app.resolve("FocusFlow.cfg"))||!Files.isRegularFile(root.resolve("runtime/release")))return null;
            return root;
        }catch(Exception ex){return null;}
    }
    static String sha(Path p) throws Exception {
        MessageDigest d=MessageDigest.getInstance("SHA-256");
        try(InputStream in=Files.newInputStream(p)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}
        return HexFormat.of().formatHex(d.digest());
    }
    static Properties properties(Path p)throws IOException {Properties props=new Properties();try(InputStream in=Files.newInputStream(p)){props.load(in);}return props;}
    // jpackage writes release-specific metadata; it is not a launcher dependency
    // in the portable app-image. Keep the installed metadata, never execute it.
    static boolean packagingMetadata(String name){return name.equals(".jpackage.xml");}
    static Set<String> modules(String value){
        if(value==null)return Set.of();
        String text=value.trim();
        if(text.startsWith("\"") && text.endsWith("\""))text=text.substring(1,text.length()-1).trim();
        return text.isEmpty()?Set.of():new HashSet<>(Arrays.asList(text.split("\\s+")));
    }
    static String incompatibility(Path root,Properties manifest,String installed)throws Exception {
        Path app=root.resolve("app");
        if(!"1".equals(manifest.getProperty("format")))return "Unsupported incremental manifest format";
        Properties runtime=properties(root.resolve("runtime/release"));
        String actual=runtime.getProperty("JAVA_VERSION"),expected=manifest.getProperty("runtime.JAVA_VERSION");
        if(actual==null||!actual.equals(expected))return "Java runtime version: installed="+actual+", required="+expected;
        Set<String> have=modules(runtime.getProperty("MODULES")),need=modules(manifest.getProperty("runtime.MODULES"));
        if(have.isEmpty()||!have.equals(need)){
            Set<String> missing=new TreeSet<>(need);missing.removeAll(have);
            Set<String> extra=new TreeSet<>(have);extra.removeAll(need);
            return "Java modules differ: missing="+missing+", extra="+extra;
        }
        // New manifests also compare build/vendor/architecture when present.
        for(String key:List.of("JAVA_RUNTIME_VERSION","IMPLEMENTOR","OS_ARCH")){
            String wanted=manifest.getProperty("runtime."+key);
            if(wanted!=null&&!wanted.equals(runtime.getProperty(key)))return "Runtime "+key+": installed="+runtime.getProperty(key)+", required="+wanted;
        }
        Set<String> seen=new HashSet<>();
        try(var files=Files.list(app)){
            for(Path p:files.sorted().toList()){
                String n=p.getFileName().toString();
                if(Files.isSymbolicLink(p)||!Files.isRegularFile(p))return "Unexpected installed entry: "+n;
                if(n.equals("FocusFlow.cfg")||applicationJar(n)||packagingMetadata(n))continue;
                String hash=manifest.getProperty("file."+n);
                if(hash==null)return "Unexpected installed dependency: "+n;
                if(!hash.equals(sha(p)))return "Dependency SHA256 differs: "+n;
                seen.add("file."+n);
            }
        }
        for(String key:new TreeSet<>(manifest.stringPropertyNames())){
            if(key.startsWith("file.")&&!packagingMetadata(key.substring(5))&&!seen.contains(key))return "Missing installed dependency: "+key.substring(5);
        }
        return null;
    }
    static boolean compatible(Path root,Properties manifest,String installed)throws Exception {return incompatibility(root,manifest,installed)==null;}
    static boolean launcherCompatible(String oldCfg,String newCfg,String old,String next){
        return oldCfg.replace("\r\n","\n").replace("focusflow-"+old+".jar","focusflow-"+next+".jar").replace("-Djpackage.app-version="+old+"\n","-Djpackage.app-version="+next+"\n").equals(newCfg.replace("\r\n","\n"));
    }
    static Prepared prepare(ReleaseSupport.Result result,DoubleConsumer progress)throws Exception {
        Path root=installation();if(root==null)throw new IOException("Not a packaged Windows installation");
        String old=GitHubUpdates.VERSION,next=ReleaseSupport.normalized(result.version);
        if(ReleaseSupport.compare(next,old)<=0)throw new IOException("Not a newer release");
        String tag="v"+next,name="FocusFlow-"+next+"-Update.zip";
        if(!ReleaseSupport.trustedAsset(result.incremental,GitHubUpdates.REPO,tag,name)||!ReleaseSupport.trustedAsset(result.checksums,GitHubUpdates.REPO,tag,"SHA256SUMS.txt"))throw new IOException("Incremental package unavailable");
        Path work=Files.createTempDirectory("focusflow-update-");
        Path sums=work.resolve("SHA256SUMS.txt"),zip=work.resolve(name);
        fetch(result.checksums,sums,65536,p->{});
        verifiedDownload(result.incremental,sums,zip,LIMIT,progress);
        extract(zip,work,next);
        Properties manifest=properties(work.resolve("update.properties"));
        if(!next.equals(manifest.getProperty("version")))throw new IOException("Incremental manifest version mismatch");
        String reason=incompatibility(root,manifest,old);
        if(reason!=null)throw new IOException(reason+"; full package required");
        // The launcher configuration must only change the versioned application JAR.
        String oldCfg=Files.readString(root.resolve("app/FocusFlow.cfg")).replace("\r\n","\n");
        String newCfg=Files.readString(work.resolve("FocusFlow.cfg")).replace("\r\n","\n");
        if(!launcherCompatible(oldCfg,newCfg,old,next))throw new IOException("Launcher configuration changed; full package required");
        verifyJar(work.resolve("focusflow-"+next+".jar"),next);
        try(InputStream in=IncrementalUpdate.class.getResourceAsStream("/update/apply.ps1")){if(in==null)throw new IOException("Missing updater");Files.copy(in,work.resolve("apply.ps1"));}
        // The helper rechecks payload hashes immediately before the replacement.
        Files.writeString(work.resolve("payload.sha256"),sha(work.resolve("focusflow-"+next+".jar"))+"\n"+sha(work.resolve("FocusFlow.cfg"))+"\n"+sha(root.resolve("app/focusflow-"+old+".jar"))+"\n"+sha(root.resolve("app/FocusFlow.cfg"))+"\n");
        return new Prepared(root,work,old,next);
    }
    private static void verifiedDownload(String url,Path sums,Path zip,long limit,DoubleConsumer progress)throws Exception {
        String name=zip.getFileName().toString(),expected=null;
        for(String line:Files.readAllLines(sums))if(line.matches("[a-fA-F0-9]{64}  "+java.util.regex.Pattern.quote(name))){if(expected!=null)throw new IOException("Duplicate checksum");expected=line.substring(0,64).toLowerCase(Locale.ROOT);}
        if(expected==null)throw new IOException("Missing checksum");
        fetch(url,zip,limit,progress);
        if(!expected.equals(sha(zip)))throw new IOException("Download checksum mismatch");
    }
    private static void verifyJar(Path path,String version)throws Exception {
        try(java.util.jar.JarFile jar=new java.util.jar.JarFile(path.toFile())){
            var entry=jar.getJarEntry("focusflow-version.properties");if(entry==null)throw new IOException("Missing version in JAR");
            Properties p=new Properties();try(InputStream in=jar.getInputStream(entry)){p.load(in);}if(!version.equals(p.getProperty("version")))throw new IOException("JAR version mismatch");
        }
    }
    static Prepared prepareFull(ReleaseSupport.Result result,DoubleConsumer progress)throws Exception {
        Path root=installation();if(root==null)throw new IOException("Not a packaged Windows installation");
        String old=GitHubUpdates.VERSION,next=ReleaseSupport.normalized(result.version);
        if(ReleaseSupport.compare(next,old)<=0)throw new IOException("Not a newer release");
        String tag="v"+next,name="FocusFlow-"+next+"-Windows.zip";
        if(!ReleaseSupport.trustedAsset(result.download,GitHubUpdates.REPO,tag,name)||!ReleaseSupport.trustedAsset(result.checksums,GitHubUpdates.REPO,tag,"SHA256SUMS.txt"))throw new IOException("Verified full package unavailable");
        Path work=Files.createTempDirectory("focusflow-full-update-");
        Path sums=work.resolve("SHA256SUMS.txt"),zip=work.resolve(name);
        fetch(result.checksums,sums,65536,p->{});verifiedDownload(result.download,sums,zip,FULL_LIMIT,progress);
        Path stage=Files.createDirectory(work.resolve("full"));extractFull(zip,stage);
        verifyFull(stage,next);
        try(InputStream in=IncrementalUpdate.class.getResourceAsStream("/update/apply-full.ps1")){if(in==null)throw new IOException("Missing full updater");Files.copy(in,work.resolve("apply.ps1"));}
        List<String> hashes=new ArrayList<>();
        try(var files=Files.walk(stage)){for(Path f:files.filter(Files::isRegularFile).sorted().toList())hashes.add(sha(f)+"  "+stage.relativize(f).toString().replace('\\','/'));}
        Files.write(work.resolve("full.sha256"),hashes);
        Files.writeString(work.resolve("installed.sha256"),sha(root.resolve("app/focusflow-"+old+".jar"))+"\n"+sha(root.resolve("app/FocusFlow.cfg"))+"\n");
        return new Prepared(root,work,old,next);
    }
    static void verifyFull(Path stage,String next)throws Exception {
        for(String name:List.of("FocusFlow.exe","app/FocusFlow.cfg","runtime/release","runtime/bin/server/jvm.dll","app/focusflow-"+next+".jar"))if(!Files.isRegularFile(stage.resolve(name)))throw new IOException("Missing package file: "+name);
        verifyJar(stage.resolve("app/focusflow-"+next+".jar"),next);
        String cfg=Files.readString(stage.resolve("app/FocusFlow.cfg"));if(!cfg.contains("focusflow-"+next+".jar"))throw new IOException("Launcher version mismatch");
        try(var files=Files.list(stage.resolve("app"))){if(files.anyMatch(f->applicationJar(f.getFileName().toString())&&!f.getFileName().toString().equals("focusflow-"+next+".jar")))throw new IOException("Unexpected extra application JAR in full package");}
    }
    static void extractFull(Path zip,Path stage)throws IOException {
        Set<String> names=new HashSet<>();long total=0;int count=0;
        try(ZipInputStream in=new ZipInputStream(Files.newInputStream(zip))){ZipEntry e;byte[] buf=new byte[32768];while((e=in.getNextEntry())!=null){
            String raw=e.getName().replace('\\','/');if(raw.equals("FocusFlow/")&&e.isDirectory())continue;
            if(!raw.startsWith("FocusFlow/"))throw new IOException("Unexpected package root");
            String n=raw.substring(10);if(e.isDirectory()&&n.endsWith("/"))n=n.substring(0,n.length()-1);
            String[] parts=n.split("/",-1);
            if(++count>20000||!names.add(n.toLowerCase(Locale.ROOT))||!Set.of("app","runtime","FocusFlow.exe","LICENSE","USUARIO.txt").contains(parts[0]))throw new IOException("Unexpected full ZIP entry: "+n);
            if(!Set.of("app","runtime").contains(parts[0])&&(parts.length!=1||e.isDirectory()))throw new IOException("Unexpected package file: "+n);
            for(String part:parts)if(part.isEmpty()||part.equals(".")||part.equals("..")||part.endsWith(".")||part.endsWith(" ")||!part.matches("[A-Za-z0-9_. +()@-]+")||part.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(\\..*)?"))throw new IOException("Unsafe package path: "+n);
            Path out=stage.resolve(n).normalize();if(!out.startsWith(stage))throw new IOException("Unsafe package path");
            if(e.isDirectory()){Files.createDirectories(out);continue;}Files.createDirectories(out.getParent());
            try(OutputStream dest=Files.newOutputStream(out,StandardOpenOption.CREATE_NEW)){int k;while((k=in.read(buf))!=-1){total+=k;if(total>FULL_LIMIT*2)throw new IOException("Unpacked full update too large");dest.write(buf,0,k);}}
        }}
    }
    static void extract(Path zip,Path work,String version)throws IOException {
        Set<String> names=Set.of("focusflow-"+version+".jar","FocusFlow.cfg","update.properties");Set<String> seen=new HashSet<>();long total=0;
        try(ZipInputStream in=new ZipInputStream(Files.newInputStream(zip))){ZipEntry e;byte[] b=new byte[8192];while((e=in.getNextEntry())!=null){
            String n=e.getName();if(e.isDirectory()||!names.contains(n)||!seen.add(n))throw new IOException("Unexpected ZIP entry");
            try(OutputStream out=Files.newOutputStream(work.resolve(n),StandardOpenOption.CREATE_NEW)){int k;while((k=in.read(b))!=-1){total+=k;if(total>LIMIT)throw new IOException("Unpacked update too large");out.write(b,0,k);}}
        }}if(!seen.equals(names))throw new IOException("Incomplete incremental package");
    }
    static boolean trustedRedirect(URI u){String h=u.getHost();return "https".equals(u.getScheme())&&u.getUserInfo()==null&&u.getPort()==-1&&("github.com".equalsIgnoreCase(h)||"release-assets.githubusercontent.com".equalsIgnoreCase(h)||"objects.githubusercontent.com".equalsIgnoreCase(h));}
    private static void fetch(String url,Path dest,long limit,DoubleConsumer progress)throws Exception {
        URI uri=URI.create(url);
        for(int i=0;i<5;i++){
            if(!trustedRedirect(uri))throw new IOException("Untrusted download host");
            HttpURLConnection c=(HttpURLConnection)uri.toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent","FocusFlow-Desktop/"+GitHubUpdates.VERSION);
            try{int status=c.getResponseCode();if(status>=300&&status<400){String loc=c.getHeaderField("Location");if(loc==null)throw new IOException("Missing redirect");uri=uri.resolve(loc);continue;}if(status!=200)throw new IOException("Download HTTP "+status);
                long size=c.getContentLengthLong();if(size>limit)throw new IOException("Update too large");long count=0;long last=0;
                try(InputStream in=c.getInputStream();OutputStream out=Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){count+=n;if(count>limit)throw new IOException("Update too large");out.write(b,0,n);if(size>0&&System.nanoTime()-last>100_000_000L){progress.accept(Math.min(1d,(double)count/size));last=System.nanoTime();}}}
                if(size>=0&&count!=size)throw new IOException("Incomplete download");progress.accept(1);return;
            }finally{c.disconnect();}
        }throw new IOException("Too many redirects");
    }
}
