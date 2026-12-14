package io.github.dcckaue.focusflow;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.util.HashMap;
import java.util.Map;

/** Non-interactive animated logo, stopped whenever the window is not active. */
final class AnimatedBrandClock {
    private static final int SCALE=2;
    private final Canvas canvas=new Canvas(PixelClockArt.SIZE*SCALE,PixelClockArt.SIZE*SCALE);
    private final Map<Integer,Color> colors=new HashMap<>();
    private int tick;
    private final Timeline timer=new Timeline(new KeyFrame(Duration.millis(125),e->{tick=(tick+1)%96;draw(true);}));
    private Stage stage;
    private PixelClockArt.Theme theme=PixelClockArt.Theme.CLASSIC;
    private boolean animated;
    AnimatedBrandClock(){
        canvas.setMouseTransparent(true);canvas.setFocusTraversable(false);
        timer.setCycleCount(Animation.INDEFINITE);draw(false);
    }
    Canvas node(){return canvas;}
    void attach(Stage value){
        stage=value;
        stage.showingProperty().addListener((o,a,b)->refresh());
        stage.focusedProperty().addListener((o,a,b)->refresh());
        stage.iconifiedProperty().addListener((o,a,b)->refresh());
        refresh();
    }
    void configure(PixelClockArt.Theme value,boolean motion){
        if(theme!=value)tick=0;
        theme=value;animated=motion;refresh();
    }
    private void refresh(){
        timer.stop();
        boolean active=animated && stage!=null && stage.isShowing() && stage.isFocused() && !stage.isIconified();
        draw(active);
        if(active)timer.play();
    }
    private void draw(boolean moving){
        GraphicsContext g=canvas.getGraphicsContext2D();g.clearRect(0,0,canvas.getWidth(),canvas.getHeight());
        int[] frame=PixelClockArt.frame(theme,tick,moving);
        for(int i=0;i<frame.length;i++){
            int c=frame[i];if(c==0)continue;
            g.setFill(colors.computeIfAbsent(c,v->Color.rgb((v>>>16)&255,(v>>>8)&255,v&255)));
            g.fillRect((i%PixelClockArt.SIZE)*SCALE,(i/PixelClockArt.SIZE)*SCALE,SCALE,SCALE);
        }
    }
    void close(){timer.stop();}
}
