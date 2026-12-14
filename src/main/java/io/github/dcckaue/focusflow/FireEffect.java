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

/** Lightweight ember effect for the elemental fire theme. Draws only in free gutters. */
final class FireEffect {
    private static final int COUNT = 52;
    private final Canvas canvas = new Canvas();
    private final Random random = new Random();
    private final double[] x = new double[COUNT], y = new double[COUNT], speed = new double[COUNT], size = new double[COUNT], drift = new double[COUNT], phase = new double[COUNT];
    private final Timeline frames = new Timeline(new KeyFrame(Duration.millis(40), e -> draw(true)));
    private Node spacer, workspace;
    private Stage stage;
    private boolean enabled, light, animated;
    private double time;

    FireEffect() {
        canvas.setManaged(false); canvas.setMouseTransparent(true); canvas.setVisible(false);
        frames.setCycleCount(Timeline.INDEFINITE);
        for (int i = 0; i < COUNT; i++) reseed(i, true);
    }
    Canvas canvas(){ return canvas; }
    void attach(StackPane layers, Node spacer, Node workspace, Stage stage){
        this.spacer = spacer; this.workspace = workspace; this.stage = stage;
        canvas.widthProperty().bind(layers.widthProperty()); canvas.heightProperty().bind(layers.heightProperty());
        canvas.widthProperty().addListener((o,a,b)->{ if(enabled) draw(false); });
        canvas.heightProperty().addListener((o,a,b)->{ if(enabled) draw(false); });
        if (spacer != null) spacer.layoutBoundsProperty().addListener((o,a,b)->{ if(enabled && !animated) draw(false); });
        if (workspace != null) workspace.layoutBoundsProperty().addListener((o,a,b)->{ if(enabled && !animated) draw(false); });
        stage.showingProperty().addListener((o,a,b)->refresh());
        stage.iconifiedProperty().addListener((o,a,b)->refresh());
        stage.focusedProperty().addListener((o,a,b)->refresh());
    }
    void configure(boolean enabled, boolean light, boolean animated){
        this.enabled = enabled; this.light = light; this.animated = animated; refresh();
    }
    private void refresh(){
        frames.stop(); canvas.setVisible(enabled);
        if(!enabled){ clear(); return; }
        draw(false);
        if(animated && stage!=null && stage.isShowing() && !stage.isIconified() && stage.isFocused()) frames.play();
    }
    private void clear(){ canvas.getGraphicsContext2D().clearRect(0,0,canvas.getWidth(),canvas.getHeight()); }
    private Bounds bounds(Node node){ return node==null||node.getScene()==null||canvas.getScene()==null?null:canvas.sceneToLocal(node.localToScene(node.getLayoutBounds())); }

    private void reseed(int i, boolean randomY){
        x[i] = random.nextDouble();
        y[i] = randomY ? random.nextDouble() : 1.02 + random.nextDouble() * .15;
        speed[i] = .09 + random.nextDouble() * .16;
        size[i] = 1.6 + random.nextDouble() * 2.8;
        drift[i] = .5 + random.nextDouble() * 1.2;
        phase[i] = random.nextDouble() * Math.PI * 2;
    }
    private void draw(boolean advance){
        clear(); if(!enabled || canvas.getScene()==null) return;
        if(advance) time += .04;
        Bounds side = bounds(spacer), work = bounds(workspace);
        GraphicsContext g = canvas.getGraphicsContext2D();
        for(int i=0;i<COUNT;i++){
            double left, top, w, h;
            if(i<24){ if(side==null) continue; left=side.getMinX()+7; top=side.getMinY()+8; w=side.getWidth()-14; h=side.getHeight()-16; }
            else { if(work==null) continue; left= i<38 ? work.getMinX()+3 : work.getMaxX()-24; top=work.getMinY()+8; w=10; h=work.getHeight()-16; }
            if(w<4||h<12) continue;
            if(advance){ y[i] -= speed[i] * .04; if(y[i] < -0.12) reseed(i, false); }
            double px = left + w*(.15 + .7*x[i]) + Math.sin(time * drift[i] + phase[i]) * Math.min(5, Math.max(1.5, w*.15));
            double py = top + h*y[i];
            double r = size[i];
            Color core = light ? Color.rgb(255,189,89,.85) : Color.rgb(255,212,138,.92);
            Color mid = light ? Color.rgb(251,146,60,.52) : Color.rgb(249,115,22,.60);
            Color glow = light ? Color.rgb(234,88,12,.20) : Color.rgb(251,146,60,.24);
            g.setFill(glow); g.fillOval(px-r*1.6, py-r*1.6, r*3.2, r*3.2);
            g.setFill(mid); g.fillOval(px-r, py-r*1.25, r*2.0, r*2.4);
            g.setFill(core); g.fillOval(px-r*.45, py-r*.7, r*.9, r*1.15);
            if(i%11==0){
                g.setStroke(light?Color.rgb(255,214,153,.32):Color.rgb(255,215,150,.38));
                g.setLineWidth(.8);
                g.strokeLine(px, py+r*.8, px, py+r*2.2);
            }
        }
    }
    void close(){ frames.stop(); clear(); }
}
