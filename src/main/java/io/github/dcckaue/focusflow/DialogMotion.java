package io.github.dcckaue.focusflow;

import javafx.animation.*;
import javafx.scene.Node;
import javafx.scene.control.Dialog;
import javafx.util.Duration;
import java.util.Optional;

/** Decorative motion only: never delays dialog results or persistence. */
final class DialogMotion {
    private DialogMotion() {}
    private static final Object ACTIVE = new Object();

    static <T> Optional<T> show(Dialog<T> dialog) {
        Node pane = dialog.getDialogPane();
        var previous = dialog.getOnShown();
        dialog.setOnShown(event -> {
            if (previous != null) previous.handle(event);
            enter(pane, 200, 0, 0.98);
        });
        try { return dialog.showAndWait(); }
        finally { stop(pane); dialog.setOnShown(previous); }
    }

    static void enter(Node node, int millis, double offset, double scale) {
        stop(node);
        if(!MotionSettings.enabled(MotionSettings.Effect.DIALOGS))return;
        node.setOpacity(0.55);
        node.setTranslateY(offset);
        node.setScaleX(scale); node.setScaleY(scale);
        FadeTransition fade = new FadeTransition(Duration.millis(MotionSettings.duration(millis)), node);
        fade.setToValue(1); fade.setInterpolator(Interpolator.EASE_OUT);
        TranslateTransition slide = new TranslateTransition(Duration.millis(MotionSettings.duration(millis)), node);
        slide.setToY(0); slide.setInterpolator(Interpolator.EASE_OUT);
        ScaleTransition zoom = new ScaleTransition(Duration.millis(MotionSettings.duration(millis)), node);
        zoom.setToX(1); zoom.setToY(1); zoom.setInterpolator(Interpolator.EASE_OUT);
        ParallelTransition motion = new ParallelTransition(fade, slide, zoom);
        node.getProperties().put(ACTIVE, motion);
        motion.setOnFinished(e -> { if (node.getProperties().get(ACTIVE) == motion) node.getProperties().remove(ACTIVE); });
        motion.play();
    }

    static void hideBanner(Node node) {
        stop(node);
        if(!MotionSettings.enabled(MotionSettings.Effect.DIALOGS)){node.setVisible(false);node.setManaged(false);return;}
        FadeTransition fade = new FadeTransition(Duration.millis(MotionSettings.duration(180)), node);
        fade.setToValue(0);
        TranslateTransition slide = new TranslateTransition(Duration.millis(MotionSettings.duration(180)), node);
        slide.setToY(-8);
        ParallelTransition motion = new ParallelTransition(fade, slide);
        node.getProperties().put(ACTIVE, motion);
        motion.setOnFinished(e -> {
            if (node.getProperties().get(ACTIVE) != motion) return;
            node.setVisible(false); node.setManaged(false); stop(node);
        });
        motion.play();
    }

    private static void stop(Node node) {
        Object old = node.getProperties().remove(ACTIVE);
        if (old instanceof Animation a) a.stop();
        node.setOpacity(1); node.setTranslateY(0); node.setScaleX(1); node.setScaleY(1);
    }
}
