package io.github.dcckaue.focusflow;
import java.nio.file.*;
import java.net.URI;
import java.util.*;
import java.util.zip.*;
public final class IncrementalUpdateSelfTest {
    public static void main(String[] args)throws Exception {
        Path root=Files.createTempDirectory("ff-test"),app=Files.createDirectories(root.resolve("app"));
        Files.createDirectories(root.resolve("runtime"));
        Files.writeString(root.resolve("runtime/release"),"JAVA_VERSION=\"21.0.9\"\nMODULES=\"java.base\"\n");
        Path dep=Files.writeString(app.resolve("dep.jar"),"dependency");
        Files.writeString(app.resolve("focusflow-1.0.2.jar"),"old");Files.writeString(app.resolve("FocusFlow.cfg"),"cfg");
        Path jar=app.resolve("focusflow-1.0.2.jar");
        assert IncrementalUpdate.installation(jar,"Windows 11","1.0.2")==null;
        Files.writeString(root.resolve("FocusFlow.exe"),"launcher");
        assert root.toRealPath().equals(IncrementalUpdate.installation(jar,"Windows 11","1.0.2"));
        assert IncrementalUpdate.installation(jar,"Windows 11","1.0.3")==null;
        assert IncrementalUpdate.installation(jar,"Linux","1.0.2")==null;
        Path classes=Files.createDirectories(root.resolve("target/classes"));
        assert IncrementalUpdate.installation(classes,"Windows 11","1.0.2")==null;
        Path mavenJar=Files.writeString(root.resolve("target/focusflow-1.0.2.jar"),"dev jar");
        assert IncrementalUpdate.installation(mavenJar,"Windows 11","1.0.2")==null;
        Properties m=new Properties();m.setProperty("format","1");m.setProperty("runtime.JAVA_VERSION","\"21.0.9\"");m.setProperty("runtime.MODULES","\"java.base\"");m.setProperty("file.dep.jar",IncrementalUpdate.sha(dep));
        assert IncrementalUpdate.compatible(root,m,"1.0.2");
        Files.writeString(app.resolve("focusflow-1.2.0.jar"),"stale");
        assert IncrementalUpdate.compatible(root,m,"1.0.2");
        Files.delete(app.resolve("focusflow-1.2.0.jar"));
        Files.writeString(dep,"changed");assert !IncrementalUpdate.compatible(root,m,"1.0.2");
        Files.writeString(dep,"dependency");Files.writeString(app.resolve("extra.jar"),"x");assert !IncrementalUpdate.compatible(root,m,"1.0.2");Files.delete(app.resolve("extra.jar"));
        m.setProperty("runtime.JAVA_VERSION","21.0.10");assert !IncrementalUpdate.compatible(root,m,"1.0.2");
        m.setProperty("runtime.JAVA_VERSION","\"21.0.9\"");
        Files.writeString(root.resolve("runtime/release"),"JAVA_VERSION=\"21.0.9\"\nMODULES=\"java.base java.logging\"\n");
        m.setProperty("runtime.MODULES","\"java.logging java.base\"");
        assert IncrementalUpdate.compatible(root,m,"1.0.2");
        Files.writeString(app.resolve(".jpackage.xml"),"version=old");
        m.setProperty("file..jpackage.xml","different");
        assert IncrementalUpdate.compatible(root,m,"1.0.2");
        m.setProperty("runtime.MODULES","\"java.base java.sql\"");
        assert IncrementalUpdate.incompatibility(root,m,"1.0.2").contains("java.sql");
        m.setProperty("runtime.MODULES","\"java.logging java.base\"");
        Files.writeString(dep,"changed");
        assert IncrementalUpdate.incompatibility(root,m,"1.0.2").contains("dep.jar");
        Files.writeString(dep,"dependency");
        m.setProperty("runtime.OS_ARCH","aarch64");
        assert IncrementalUpdate.incompatibility(root,m,"1.0.2").contains("OS_ARCH");
        m.remove("runtime.OS_ARCH");
        assert IncrementalUpdate.launcherCompatible("app.mainjar=focusflow-1.0.2.jar\r\n","app.mainjar=focusflow-1.0.3.jar\n","1.0.2","1.0.3");
        assert !IncrementalUpdate.launcherCompatible("app.mainjar=focusflow-1.0.2.jar\n","app.mainjar=focusflow-1.0.3.jar\nextra=bad\n","1.0.2","1.0.3");
        Path zip=root.resolve("update.zip"),out=Files.createDirectory(root.resolve("out"));
        try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(zip))){for(String n:List.of("focusflow-1.0.3.jar","FocusFlow.cfg","update.properties")){z.putNextEntry(new ZipEntry(n));z.write(1);z.closeEntry();}}
        IncrementalUpdate.extract(zip,out,"1.0.3");assert Files.exists(out.resolve("FocusFlow.cfg"));
        Path bad=root.resolve("bad.zip");try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(bad))){z.putNextEntry(new ZipEntry("../bad"));z.write(1);z.closeEntry();}
        boolean rejected=false;try{IncrementalUpdate.extract(bad,out,"1.0.3");}catch(java.io.IOException e){rejected=true;}assert rejected;assert !Files.exists(root.resolve("bad"));
        assert IncrementalUpdate.trustedRedirect(URI.create("https://release-assets.githubusercontent.com/a?token=x"));assert !IncrementalUpdate.trustedRedirect(URI.create("https://github.com.evil.example/a"));assert !IncrementalUpdate.trustedRedirect(URI.create("http://github.com/a"));
        String base="https://github.com/rickson173/FocusFlow/releases/download/v1.0.3/";
        var r=ReleaseSupport.evaluate("1.0.2","v1.0.3",false,false,"",Map.of("FocusFlow-1.0.3-Windows.zip",base+"FocusFlow-1.0.3-Windows.zip","FocusFlow-1.0.3-Update.zip",base+"FocusFlow-1.0.3-Update.zip","SHA256SUMS.txt",base+"SHA256SUMS.txt"),"rickson173/FocusFlow",false);
        assert r.incremental!=null && r.checksums!=null;
        Path full=root.resolve("full.zip"),fullOut=Files.createDirectory(root.resolve("full-out"));
        try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(full))){for(String n:List.of("FocusFlow/app/FocusFlow.cfg","FocusFlow/runtime/bin/server/jvm.dll","FocusFlow/FocusFlow.exe")){z.putNextEntry(new ZipEntry(n));z.write(1);z.closeEntry();}}
        IncrementalUpdate.extractFull(full,fullOut);assert Files.exists(fullOut.resolve("runtime/bin/server/jvm.dll"));
        for(String name:List.of("FocusFlow/app/../../bad","FocusFlow/app/CON.txt","FocusFlow/user-data.json","FocusFlow/app/x:bad")){
            Path malicious=Files.createTempFile(root,"bad-full",".zip");
            try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(malicious))){z.putNextEntry(new ZipEntry(name));z.write(1);z.closeEntry();}
            boolean denied=false;try{IncrementalUpdate.extractFull(malicious,Files.createTempDirectory(root,"rejected"));}catch(java.io.IOException ex){denied=true;}assert denied:name;
        }
        System.out.println("IncrementalUpdate: assertions OK");
    }
}
