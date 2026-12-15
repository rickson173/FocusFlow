package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.layout.StackPane;
import javafx.scene.transform.Scale;

/** Individual vector artwork, no external font or runtime downloads. */
final class CategoryIcons {
    record Icon(String id, String portuguese, String path) {
        String name(boolean english) {
            String n=id.replace('_',' '); return english?Character.toUpperCase(n.charAt(0))+n.substring(1):portuguese;
        }
    }
    private static final Map<String,Icon> ICONS=load();
    private static Map<String,Icon> load() {
        var out=new LinkedHashMap<String,Icon>();
        try(var in=CategoryIcons.class.getResourceAsStream("/icons/category-art.tsv")) {
            if(in==null) throw new IOException("Missing category-art.tsv");
            try(var reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))) {
                for(String line;(line=reader.readLine())!=null;) {String[] a=line.split("\t",3);if(a.length==3)out.put(a[0],new Icon(a[0],a[1],a[2]));}
            }
        }catch(IOException ex){System.err.println("Category icons: "+ex.getMessage());}
        if(out.isEmpty())out.put("star",new Icon("star","Estrela","M0 10 L7 30 L28 30 L12 43 L18 62 L0 50 L-18 62 L-12 43 L-28 30 L-7 30 Z"));
        return Collections.unmodifiableMap(out);
    }
    static Collection<Icon> all(){return ICONS.values();}
    static Icon get(String id){return ICONS.getOrDefault(id,ICONS.getOrDefault("star",ICONS.values().iterator().next()));}
    static Node graphic(String id,String color,double size){
        SVGPath svg=new SVGPath();svg.setContent(get(id).path());svg.setFill(Color.web(color));
        var bounds=svg.getBoundsInLocal();double scale=size/Math.max(1,Math.max(bounds.getWidth(),bounds.getHeight()));
        svg.getTransforms().add(new Scale(scale,-scale,0,0));
        Group group=new Group(svg);group.setManaged(true);
        StackPane frame=new StackPane(group);frame.setMinSize(size,size);frame.setPrefSize(size,size);frame.setMaxSize(size,size);return frame;
    }
}
