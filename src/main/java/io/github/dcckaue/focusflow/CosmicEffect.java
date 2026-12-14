package io.github.dcckaue.focusflow;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.util.Random;

/** Lightweight, non-interactive starfield decoration in the navigation spacer and workspace gutters. */
final class CosmicEffect {
    private static final int COUNT = 48;
    private final Canvas canvas = new Canvas();
    private final Random random = new Random();
    private final double[] x = new double[COUNT], y = new double[COUNT], speed = new double[COUNT], size = new double[COUNT], phase = new double[COUNT];
    private final Timeline frames = new Timeline(new KeyFrame(Duration.millis(40), e -> draw(true)));
    private Node spacer, workspace;
    private Stage stage;
    private boolean enabled, light, animated;
    private double time;

    CosmicEffect() {
        canvas.setManaged(false); canvas.setMouseTransparent(true); canvas.setVisible(false);
        frames.setCycleCount(Timeline.INDEFINITE);
        for(int i=0;i<COUNT;i++){
            x[i]=random.nextDouble(); y[i]=random.nextDouble(); speed[i]=.055+random.nextDouble()*.085;
            size[i]=1.1+random.nextDouble()*1.8; phase[i]=random.nextDouble()*Math.PI*2;
        }
    }
    Canvas canvas(){return canvas;}
    void attach(StackPane layers, Node spacer, Node workspace, Stage stage){
        this.spacer=spacer; this.workspace=workspace; this.stage=stage;
        canvas.widthProperty().bind(layers.widthProperty()); canvas.heightProperty().bind(layers.heightProperty());
        canvas.widthProperty().addListener((o,a,b)->{if(enabled)draw(false);});
        canvas.heightProperty().addListener((o,a,b)->{if(enabled)draw(false);});
        spacer.layoutBoundsProperty().addListener((o,a,b)->{if(enabled&&!animated)draw(false);});
        workspace.layoutBoundsProperty().addListener((o,a,b)->{if(enabled&&!animated)draw(false);});
        stage.showingProperty().addListener((o,a,b)->refresh());
        stage.iconifiedProperty().addListener((o,a,b)->refresh());
        stage.focusedProperty().addListener((o,a,b)->refresh());
    }
    void configure(boolean enabled, boolean light, boolean animated){
        this.enabled=enabled; this.light=light; this.animated=animated; refresh();
    }
    private void refresh(){
        frames.stop(); canvas.setVisible(enabled);
        if(!enabled){clear();return;}
        draw(false);
        if(animated&&stage!=null&&stage.isShowing()&&!stage.isIconified()&&stage.isFocused())frames.play();
    }
    private void clear(){canvas.getGraphicsContext2D().clearRect(0,0,canvas.getWidth(),canvas.getHeight());}
    private Bounds bounds(Node node){return node==null||node.getScene()==null||canvas.getScene()==null?null:canvas.sceneToLocal(node.localToScene(node.getLayoutBounds()));}
    private void draw(boolean advance){
        clear(); if(!enabled||canvas.getScene()==null)return;
        if(advance)time+=.04;
        Bounds side=bounds(spacer), work=bounds(workspace);
        GraphicsContext g=canvas.getGraphicsContext2D();
        for(int i=0;i<COUNT;i++){
            double left,top,w,h;
            if(i<30){if(side==null)continue;left=side.getMinX()+7;top=side.getMinY()+7;w=side.getWidth()-14;h=side.getHeight()-14;}
            else {if(work==null)continue;left=i<39?work.getMinX()+3:work.getMaxX()-25;top=work.getMinY()+6;w=8;h=work.getHeight()-12;}
            if(w<6||h<12)continue;
            double px=left+Math.min(4,w/2)+(Math.max(0,w-8))*x[i], py=top+4+(h-8)*y[i];
            double opacity=.30+.35*(.5+.5*Math.sin(time*(.8+speed[i]*8)+phase[i]));
            Color ink=light?Color.rgb(100,71,170,opacity):Color.rgb(216,205,255,opacity);
            double r=Math.min(size[i],2.8);
            g.save();g.beginPath();g.rect(left,top,w,h);g.clip();
            g.setFill(ink);g.fillOval(px-r/2,py-r/2,r,r);
            if(i%8==0&&w>20){g.setStroke(ink);g.setLineWidth(.9);g.strokeLine(px-3,py,px+3,py);g.strokeLine(px,py-3,px,py+3);}
            // A small shooting star crosses only the empty sidebar spacer.
            if(i==0&&animated&&w>40&&h>45){double f=(time%12)/1.4;if(f<1){double sx=left+5+(w-10)*f,sy=top+6+(h-12)*(.15+.55*f);g.setStroke(light?Color.rgb(124,92,191,.38):Color.rgb(205,187,255,.65));g.strokeLine(sx-9,sy-6,sx,sy);g.fillOval(sx-1,sy-1,3,3);}}
            g.restore();
        }
    }
    void close(){frames.stop();clear();}
}
