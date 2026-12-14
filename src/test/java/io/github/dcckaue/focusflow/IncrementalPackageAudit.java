package io.github.dcckaue.focusflow;
import java.nio.file.*;
public final class IncrementalPackageAudit {
    public static void main(String[] args)throws Exception {
        if(args.length!=4)throw new IllegalArgumentException("root patch-dir installed target");
        Path root=Path.of(args[0]),patch=Path.of(args[1]);
        var manifest=IncrementalUpdate.properties(patch.resolve("update.properties"));
        if(!args[3].equals(manifest.getProperty("version")))throw new IllegalStateException("Manifest version mismatch");
        String reason=IncrementalUpdate.incompatibility(root,manifest,args[2]);
        if(reason==null&&!IncrementalUpdate.launcherCompatible(Files.readString(root.resolve("app/FocusFlow.cfg")),Files.readString(patch.resolve("FocusFlow.cfg")),args[2],args[3]))reason="Launcher configuration differs";
        if(reason!=null){System.out.println("FULL PACKAGE REQUIRED: "+reason);System.exit(2);}
        System.out.println("INCREMENTAL COMPATIBLE: "+args[2]+" -> "+args[3]);
    }
}
