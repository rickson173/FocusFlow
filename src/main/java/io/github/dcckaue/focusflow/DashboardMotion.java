package io.github.dcckaue.focusflow;

import javafx.animation.*;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Node;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.util.Duration;
import java.util.function.LongFunction;

/** Finite dashboard effects. Detached nodes stop their animations. */
final class DashboardMotion {
    private DashboardMotion() {}

    private static void play(Node node, Animation animation, Runnable reset) {
        node.sceneProperty().addListener((obs, before, after) -> {
            if (after == null && before != null) {
                animation.stop();
                reset.run();
            }
        });
        ViewportMotion.once(node, () -> MotionSettings.enabled(MotionSettings.Effect.DASHBOARD), animation::play, reset);
    }

    static Label counter(long target, LongFunction<String> format) {
        Label label = new Label(format.apply(0));
        if (!MotionSettings.decorative(MotionSettings.Effect.DASHBOARD)) {label.setText(format.apply(target));return label;}
        if (target == 0) return label;
        var value = new SimpleDoubleProperty(0);
        value.addListener((obs, before, after) -> label.setText(format.apply(Math.round(after.doubleValue()))));
        Timeline motion = new Timeline(new KeyFrame(Duration.millis(MotionSettings.duration(800)),
                new KeyValue(value, (double) target, Interpolator.EASE_OUT)));
        motion.setOnFinished(e -> label.setText(format.apply(target)));
        play(label, motion, () -> label.setText(format.apply(target)));
        return label;
    }

    static ProgressBar progress(double target) {
        ProgressBar bar = new ProgressBar(0);
        if(!MotionSettings.decorative(MotionSettings.Effect.DASHBOARD)){bar.setProgress(target);return bar;}
        Timeline motion = new Timeline(new KeyFrame(Duration.millis(MotionSettings.duration(450)),
                new KeyValue(bar.progressProperty(), target, Interpolator.EASE_OUT)));
        play(bar, motion, () -> bar.setProgress(target));
        return bar;
    }

    static void reveal(Node node, int millis) {
        if(!MotionSettings.enabled(MotionSettings.Effect.DASHBOARD))return;
        node.setOpacity(0.72);
        FadeTransition fade = new FadeTransition(Duration.millis(MotionSettings.duration(millis)), node);
        fade.setToValue(1);
        play(node, fade, () -> node.setOpacity(1));
    }

    static void heatCell(Node node, int column, int row) {
        if (!MotionSettings.decorative(MotionSettings.Effect.DASHBOARD)) { node.setOpacity(1); return; }
        node.setOpacity(0.25);
        FadeTransition fade = new FadeTransition(Duration.millis(MotionSettings.duration(520)), node);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);
        fade.setDelay(Duration.millis((column % 6) * 42 + row * 16));
        play(node, fade, () -> node.setOpacity(1));
    }

    static void bars(XYChart.Series<String, Number> series) {
        if(!MotionSettings.decorative(MotionSettings.Effect.DASHBOARD))return;
        int index = 0;
        for (var data : series.getData()) {
            final int delay = Math.min(index++ * 25, 200);
            if (data.getNode() != null) grow(data.getNode(), delay);
            else data.nodeProperty().addListener((obs, before, after) -> {
                if (after != null) grow(after, delay);
            });
        }
    }

    private static void grow(Node node, int delay) {
        // Keep the actual chart data and axis stable. Pivot at the bottom of each bar.
        var scale = new javafx.scene.transform.Scale(1, 0.02);
        scale.pivotYProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                () -> node.getLayoutBounds().getMaxY(), node.layoutBoundsProperty()));
        node.setOpacity(0);
        Timeline motion = new Timeline(new KeyFrame(Duration.millis(MotionSettings.duration(550)),
                new KeyValue(scale.yProperty(), 1, Interpolator.EASE_OUT)));
        motion.setDelay(Duration.millis(delay));
        Runnable reset = () -> {
            node.setOpacity(1);
            scale.pivotYProperty().unbind();
            node.getTransforms().remove(scale);
        };
        motion.setOnFinished(e -> reset.run());
        ViewportMotion.once(node, () -> MotionSettings.decorative(MotionSettings.Effect.DASHBOARD), () -> {
            node.getTransforms().add(scale); node.setOpacity(1);
            node.sceneProperty().addListener((o,a,b) -> { if(b==null && a!=null){motion.stop(); reset.run();} });
            motion.play();
        }, reset);
    }
}
