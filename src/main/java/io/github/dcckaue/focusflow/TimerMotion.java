package io.github.dcckaue.focusflow;

import javafx.animation.*;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Shape;
import javafx.util.Duration;

/** Decorative effects only; the monotonic countdown remains authoritative. */
final class TimerMotion {
    private final StackPane dial;
    private final Shape arc, full;
    private final DropShadow glow = new DropShadow(0, Color.TRANSPARENT);
    private final javafx.beans.property.ObjectProperty<Color> tint = new javafx.beans.property.SimpleObjectProperty<>(Color.web("#9865ed"));
    private Timeline transition;
    private SequentialTransition celebration;
    private FocusTimer.State previous;
    private boolean wasRest;
    TimerMotion(StackPane dial, Shape arc, Shape full) {
        this.dial=dial; this.arc=arc; this.full=full;
        arc.strokeProperty().bind(tint); full.strokeProperty().bind(tint);
        glow.colorProperty().bind(tint);
        arc.setEffect(glow); full.setEffect(glow);
    }
    void state(boolean resting, FocusTimer.State state) {
        if (previous==state && wasRest==resting) return;
        previous=state; wasRest=resting;
        if(transition!=null) transition.stop();
        Color target=state==FocusTimer.State.PAUSED?Color.web("#94a3b8"):resting?Color.web("#34bfa3"):Color.web("#9865ed");
        if(!MotionSettings.decorative(MotionSettings.Effect.TIMER) || !ViewportMotion.visible(dial)){tint.set(target);glow.setRadius(MotionSettings.decorative(MotionSettings.Effect.TIMER) && state==FocusTimer.State.RUNNING ? 9 : 0);return;}
        transition=new Timeline(new KeyFrame(Duration.millis(MotionSettings.duration(240)),
            new KeyValue(tint,target,Interpolator.EASE_BOTH),
            new KeyValue(glow.radiusProperty(),state==FocusTimer.State.RUNNING?9.0:0.0,Interpolator.EASE_BOTH)));
        transition.play();
    }
    void refresh(){previous=null;stop();}
    void completed() {
        if(!MotionSettings.decorative(MotionSettings.Effect.TIMER))return;
        if(celebration!=null) celebration.stop();
        dial.setScaleX(1); dial.setScaleY(1);
        ScaleTransition up=new ScaleTransition(Duration.millis(MotionSettings.duration(160)),dial);
        up.setToX(1.045); up.setToY(1.045); up.setInterpolator(Interpolator.EASE_OUT);
        ScaleTransition down=new ScaleTransition(Duration.millis(MotionSettings.duration(240)),dial);
        down.setToX(1); down.setToY(1); down.setInterpolator(Interpolator.EASE_BOTH);
        celebration=new SequentialTransition(up,down); celebration.play();
    }
    void stop(){if(transition!=null)transition.stop();if(celebration!=null)celebration.stop();dial.setScaleX(1);dial.setScaleY(1);}
}
