package io.github.dcckaue.focusflow;

import javafx.animation.AnimationTimer;
import javafx.geometry.Bounds;
import javafx.geometry.BoundingBox;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.stage.Stage;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;

/** One shared, throttled visibility queue. Effects run once per rendered node. */
final class ViewportMotion {
    private ViewportMotion() {}
    private static final ArrayList<Pending> queue = new ArrayList<>();
    private static final class Pending {
        final Node node; final BooleanSupplier enabled; final Runnable start, reset;
        final long created = System.nanoTime(); boolean attached;
        Pending(Node n, BooleanSupplier e, Runnable s, Runnable r) {
            node=n; enabled=e; start=s; reset=r; attached=n.getScene()!=null;
        }
    }
    private static final AnimationTimer watcher = new AnimationTimer() {
        private long last;
        @Override public void handle(long now) {
            if (now-last < 50_000_000L) return;
            last=now;
            for (Pending p : new ArrayList<>(queue)) {
                boolean attached=p.node.getScene()!=null;
                if (attached) p.attached=true;
                if (!p.enabled.getAsBoolean() || (!attached && (p.attached || System.nanoTime()-p.created>5_000_000_000L))) {
                    queue.remove(p); p.reset.run();
                } else if (visible(p.node)) {
                    queue.remove(p); p.start.run();
                }
            }
            if(queue.isEmpty()) stop();
        }
    };
    static void once(Node node, BooleanSupplier enabled, Runnable start, Runnable reset) {
        cancel(node);
        if(!enabled.getAsBoolean()){reset.run();return;}
        queue.add(new Pending(node,enabled,start,reset)); watcher.start();
    }
    static void cancel(Node node) {
        for(Pending p : new ArrayList<>(queue)) if(p.node==node){queue.remove(p);p.reset.run();}
        if(queue.isEmpty())watcher.stop();
    }
    static boolean visible(Node node) {
        var scene=node.getScene();
        if(scene==null || scene.getWindow()==null || !scene.getWindow().isShowing() ||
            (scene.getWindow() instanceof Stage stage && stage.isIconified()))return false;
        Bounds original=node.localToScene(node.getLayoutBounds());
        if(original==null || original.getWidth()<=0 || original.getHeight()<=0)return false;
        Bounds area=intersection(original,new BoundingBox(0,0,scene.getWidth(),scene.getHeight()));
        for(Node ancestor=node; ancestor!=null && area!=null; ancestor=ancestor.getParent()) {
            if(!ancestor.isVisible())return false;
            if(ancestor instanceof ScrollPane scroll){
                Node viewport=scroll.lookup(".viewport");
                if(viewport==null)return false;
                area=intersection(area,viewport.localToScene(viewport.getLayoutBounds()));
            }
            Node clip=ancestor.getClip();
            if(clip!=null)area=intersection(area,ancestor.localToScene(clip.getBoundsInParent()));
        }
        return area!=null && area.getHeight()>=Math.min(24,original.getHeight()*0.35)
            && area.getWidth()>=Math.min(16,original.getWidth()*0.35);
    }
    private static Bounds intersection(Bounds a,Bounds b){
        if(a==null||b==null)return null;
        double x=Math.max(a.getMinX(),b.getMinX()), y=Math.max(a.getMinY(),b.getMinY());
        double w=Math.min(a.getMaxX(),b.getMaxX())-x,h=Math.min(a.getMaxY(),b.getMaxY())-y;
        return w>0&&h>0?new BoundingBox(x,y,w,h):null;
    }
}
