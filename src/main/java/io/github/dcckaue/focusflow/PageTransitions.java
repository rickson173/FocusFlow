package io.github.dcckaue.focusflow;

import javafx.animation.*;
import javafx.scene.Node;
import javafx.util.Duration;

/** UI-only transitions; never delays navigation or changes application state. */
final class PageTransitions {
    private ParallelTransition running;
    void enter(Node page, int direction) {
        reset(page);
        if(!MotionSettings.enabled(MotionSettings.Effect.NAVIGATION)) return;
        page.setOpacity(0.55);
        page.setTranslateX(direction * 12.0);
        FadeTransition fade = new FadeTransition(Duration.millis(MotionSettings.duration(220)), page);
        fade.setToValue(1); fade.setInterpolator(Interpolator.EASE_OUT);
        TranslateTransition slide = new TranslateTransition(Duration.millis(MotionSettings.duration(220)), page);
        slide.setToX(0); slide.setInterpolator(Interpolator.EASE_OUT);
        running = new ParallelTransition(fade, slide);
        running.play();
    }
    void reset(Node page) {
        if (running != null) { running.stop(); running = null; }
        page.setOpacity(1); page.setTranslateX(0);
    }
}
