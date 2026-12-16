package io.github.dcckaue.focusflow;

import java.util.Map;

/** Pure Java fixtures; run with java -ea. No network or UI required. */
public final class ReleaseSupportSelfTest {
    public static void main(String[] args) {
        String repo="rickson173/FocusFlow",tag="v1.0.2",name="FocusFlow-1.0.2-Windows.zip";
        String valid="https://github.com/"+repo+"/releases/download/"+tag+"/"+name;
        assert ReleaseSupport.compare("v1.10.0","1.9.9")>0;
        assert ReleaseSupport.compare("1.0","v1.0.0")==0;
        assert ReleaseSupport.compare("1.0.1","1.0.2")<0;
        assert ReleaseSupport.normalized("V2.4").equals("2.4.0");
        assert ReleaseSupport.evaluate("1.0.1",tag,false,false,"Notes",Map.of(name,valid),repo,false).status==ReleaseSupport.Status.AVAILABLE;
        assert ReleaseSupport.evaluate("1.0.2",tag,false,false,"",Map.of(),repo,false).status==ReleaseSupport.Status.CURRENT;
        assert ReleaseSupport.evaluate("1.0.3",tag,false,false,"",Map.of(),repo,false).status==ReleaseSupport.Status.CURRENT;
        assert ReleaseSupport.evaluate("1.0.1",tag,true,false,"",Map.of(name,valid),repo,false).status==ReleaseSupport.Status.NO_RELEASE;
        assert ReleaseSupport.evaluate("1.0.1",tag,false,true,"",Map.of(name,valid),repo,false).status==ReleaseSupport.Status.NO_RELEASE;
        assert ReleaseSupport.evaluate("1.0.1","v1.0.2-beta",false,false,"",Map.of(),repo,false).status==ReleaseSupport.Status.UNSUPPORTED;
        assert ReleaseSupport.evaluate("1.0.1",tag,false,false,"",Map.of(),repo,false).status==ReleaseSupport.Status.NO_ASSET;
        assert ReleaseSupport.evaluate("1.0.1",tag,false,false,"",Map.of(name,valid.replace("github.com","example.com")),repo,false).status==ReleaseSupport.Status.NO_ASSET;
        assert !ReleaseSupport.trustedAsset(valid.replace("https:","http:"),repo,tag,name);
        assert !ReleaseSupport.trustedAsset(valid.replace("github.com","github.com.evil.example"),repo,tag,name);
        assert !ReleaseSupport.trustedAsset(valid.replace("github.com","github.com@evil.example"),repo,tag,name);
        assert !ReleaseSupport.trustedAsset(valid+"?redirect=bad",repo,tag,name);
        assert !ReleaseSupport.trustedAsset(valid.replace("FocusFlow/","AnotherRepo/"),repo,tag,name);
        assert !ReleaseSupport.trustedAsset(valid.replace("v1.0.2/","v1.0.3/"),repo,tag,name);
        assert ReleaseSupport.expectedAsset(tag,true).equals("FocusFlow-Mobile-1.0.2.apk");
        String mobileRepo="rickson173/FocusFlow-Mobile",apk="FocusFlow-Mobile-1.0.2.apk";
        String apkUrl="https://github.com/"+mobileRepo+"/releases/download/"+tag+"/"+apk;
        assert ReleaseSupport.evaluate("1.0.1",tag,false,false,"",Map.of(apk,apkUrl),mobileRepo,true).status==ReleaseSupport.Status.AVAILABLE;
        assert ReleaseSupport.evaluate("1.0.1",tag,false,false,"",Map.of(name,valid),mobileRepo,true).status==ReleaseSupport.Status.NO_ASSET;
        assert ReleaseSupport.evaluate("1.0.1",tag,false,false,"x".repeat(25000),Map.of(name,valid),repo,false).notes.length()==24001;
        var fullOnly=ReleaseSupport.evaluate("1.0.1",tag,false,false,"",Map.of(name,valid,"SHA256SUMS.txt",valid.replace(name,"SHA256SUMS.txt")),repo,false);
        assert fullOnly.incremental==null && fullOnly.checksums!=null;
        System.out.println("ReleaseSupport: assertions OK");
    }
}
