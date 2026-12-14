package io.github.dcckaue.focusflow;

import javafx.animation.*;
import javafx.scene.Node;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/** Short, bounded animations for planning views. All calls run on the FX thread. */
final class CardAnimations {
    private static final String KEY = "focusflow.card.motion";
    private CardAnimations() {}
    private static void stop(Node node) {
        ViewportMotion.cancel(node);
        Object old = node.getProperties().remove(KEY);
        if (old instanceof Animation animation) animation.stop();
    }
    private static void play(Node node, Animation animation, Runnable finish) {
        node.getProperties().put(KEY, animation);
        animation.setOnFinished(e -> {
            if (node.getProperties().get(KEY) == animation) {
                node.getProperties().remove(KEY); finish.run();
            }
        });
        animation.play();
    }
    static void enter(Node card, int index) {
        if (!MotionSettings.decorative(MotionSettings.Effect.CARDS)) return;
        stop(card);
        card.setOpacity(0.35); card.setTranslateY(7);
        var fade = new FadeTransition(Duration.millis(MotionSettings.duration(200)), card); fade.setToValue(1);
        var move = new TranslateTransition(Duration.millis(MotionSettings.duration(220)), card); move.setToY(0); move.setInterpolator(Interpolator.EASE_OUT);
        var animation = new ParallelTransition(fade, move);
        animation.setDelay(Duration.millis(Math.min(index, 5)*24));
        Runnable reset = () -> { card.setOpacity(1); card.setTranslateY(0); };
        ViewportMotion.once(card, () -> MotionSettings.decorative(MotionSettings.Effect.CARDS), () -> play(card, animation, reset), reset);
    }
    static void leave(Node card, Runnable finished) {
        stop(card); if(!MotionSettings.enabled(MotionSettings.Effect.CARDS)){finished.run();return;} card.setDisable(true);
        var fade = new FadeTransition(Duration.millis(MotionSettings.duration(160)), card); fade.setToValue(0);
        var move = new TranslateTransition(Duration.millis(MotionSettings.duration(160)), card); move.setToX(8);
        play(card, new ParallelTransition(fade, move), finished);
    }
    static void progress(ProgressBar bar, double target) {
        stop(bar); if(!MotionSettings.decorative(MotionSettings.Effect.CARDS)){bar.setProgress(target);return;}
        var animation = new Timeline(new KeyFrame(Duration.millis(MotionSettings.duration(380)),
            new KeyValue(bar.progressProperty(), target, Interpolator.EASE_OUT)));
        ViewportMotion.once(bar, () -> MotionSettings.decorative(MotionSettings.Effect.CARDS), () -> play(bar, animation, () -> bar.setProgress(target)), () -> bar.setProgress(target));
    }
    static void expand(Region body, boolean open) {
        double current = body.isManaged() ? body.getHeight() : 0;
        if (body.getProperties().get(KEY) instanceof Animation && body.getMaxHeight() >= 0) current = body.getMaxHeight();
        stop(body);
        if(!MotionSettings.enabled(MotionSettings.Effect.CARDS)){body.setManaged(open);body.setVisible(open);body.setOpacity(1);body.setClip(null);body.setMinHeight(Region.USE_COMPUTED_SIZE);body.setPrefHeight(Region.USE_COMPUTED_SIZE);body.setMaxHeight(Region.USE_COMPUTED_SIZE);return;}
        body.setVisible(true); body.setManaged(true); body.setPrefHeight(Region.USE_COMPUTED_SIZE); body.setMaxHeight(Region.USE_COMPUTED_SIZE); body.applyCss();
        double target = Math.max(0, body.prefHeight(body.getWidth() > 0 ? body.getWidth() : -1));
        if (open && target <= 0) target = 420;
        var clip = new Rectangle(); clip.widthProperty().bind(body.widthProperty()); clip.heightProperty().bind(body.heightProperty());
        body.setClip(clip); body.setMinHeight(0); body.setMaxHeight(current); body.setPrefHeight(current);
        var animation = new Timeline(new KeyFrame(Duration.millis(MotionSettings.duration(260)),
            new KeyValue(body.maxHeightProperty(), open ? target : 0, Interpolator.EASE_BOTH),
            new KeyValue(body.prefHeightProperty(), open ? target : 0, Interpolator.EASE_BOTH),
            new KeyValue(body.opacityProperty(), open ? 1 : 0, Interpolator.EASE_BOTH)));
        if (open && current == 0) body.setOpacity(0);
        play(body, animation, () -> {
            body.setManaged(open); body.setVisible(open); body.setOpacity(1);
            body.setMinHeight(Region.USE_COMPUTED_SIZE); body.setPrefHeight(Region.USE_COMPUTED_SIZE);
            body.setMaxHeight(Region.USE_COMPUTED_SIZE); body.setClip(null);
        });
    }
}
