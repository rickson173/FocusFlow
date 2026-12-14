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

/** Lightweight, non-interactive winter decoration in the navigation spacer and workspace gutters. */
final class SnowEffect {
    private static final int COUNT = 48;
    private final Canvas canvas = new Canvas();
    private final Random random = new Random();
    private final double[] x = new double[COUNT], y = new double[COUNT], speed = new double[COUNT], size = new double[COUNT], phase = new double[COUNT];
    private final Timeline frames = new Timeline(new KeyFrame(Duration.millis(40), e -> draw(true)));
    private Node spacer, workspace;
    private Stage stage;
    private boolean enabled, light, animated;
    private double time;

    SnowEffect() {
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
            if(advance){y[i]+=speed[i]*.04;if(y[i]>1)y[i]-=1;}
            double left,top,w,h;
            if(i<24){if(side==null)continue;left=side.getMinX()+7;top=side.getMinY()+7;w=side.getWidth()-14;h=side.getHeight()-14;}
            else {if(work==null)continue;left= i<36?work.getMinX()+3:work.getMaxX()-25;top=work.getMinY()+6;w=8;h=work.getHeight()-12;}
            if(w<4||h<12)continue;
            double px=left+w*(.15+.70*x[i])+Math.sin(time*.8+phase[i])*Math.min(3,w*.12), py=top+h*y[i];
            double r=size[i];
            g.setFill(light?Color.rgb(51,138,183,.32):Color.rgb(207,239,255,.50));
            g.fillOval(px-r/2,py-r/2,r,r);
            if(i%9==0&&w>20){g.setStroke(light?Color.rgb(51,138,183,.28):Color.rgb(207,239,255,.42));g.setLineWidth(.8);g.strokeLine(px-3,py,px+3,py);g.strokeLine(px,py-3,px,py+3);g.strokeLine(px-2,py-2,px+2,py+2);}
        }
    }
    void close(){frames.stop();clear();}
}
