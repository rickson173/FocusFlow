package io.github.dcckaue.focusflow;

import javafx.animation.Interpolator;
import javafx.animation.ScaleTransition;
import javafx.collections.ListChangeListener;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.input.MouseEvent;
import javafx.stage.Window;
import javafx.util.Duration;

/** Decorative feedback only: never consumes an event or changes control actions. */
final class MicroInteractions {
    private static final Object SCENE_KEY = new Object();
    private static final Object CONTROL_KEY = new Object();
    private static boolean started;

    static void install(Scene main) {
        attach(main);
        if (started) return;
        started = true;
        Window.getWindows().addListener((ListChangeListener<Window>) change -> {
            while (change.next()) {
                if (change.wasAdded()) for (Window window : change.getAddedSubList()) attach(window.getScene());
            }
        });
        for (Window window : Window.getWindows()) attach(window.getScene());
    }

    private static void attach(Scene scene) {
        if (scene == null || scene.getProperties().putIfAbsent(SCENE_KEY, Boolean.TRUE) != null) return;
        scene.addEventFilter(MouseEvent.MOUSE_ENTERED_TARGET, event -> {
            if (event.getTarget() instanceof Node node) register(findControl(node));
        });
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getTarget() instanceof Node node) register(findControl(node));
        });
        scene.focusOwnerProperty().addListener((o, old, current) -> register(findControl(current)));
        register(findControl(scene.getFocusOwner()));
    }

    private static ButtonBase findControl(Node node) {
        while (node != null) {
            if (node instanceof ButtonBase control) return control;
            node = node.getParent();
        }
        return null;
    }

    private static void register(ButtonBase control) {
        if (control == null || control.getStyleClass().contains("nav") ||
                control.getProperties().putIfAbsent(CONTROL_KEY, Boolean.TRUE) != null) return;
        ScaleTransition transition = new ScaleTransition(Duration.millis(MotionSettings.duration(120)), control);
        transition.setInterpolator(Interpolator.EASE_BOTH);
        Runnable update = () -> {
            transition.stop();
            boolean enabled = MotionSettings.decorative(MotionSettings.Effect.CONTROLS) && !control.isDisabled() && control.getScene() != null;
            boolean pressed = enabled && control.isArmed();
            boolean hover = enabled && control.isHover() && control instanceof Button
                    && !control.getStyleClass().contains("calendar-day");
            double scale = pressed ? 0.975 : hover ? 1.012 : 1.0;
            if (!enabled) { control.setScaleX(1); control.setScaleY(1); return; }
            transition.setDuration(Duration.millis(MotionSettings.duration(pressed ? 85 : 120)));
            transition.setToX(scale); transition.setToY(scale); transition.playFromStart();
        };
        control.hoverProperty().addListener((o,a,b) -> update.run());
        control.armedProperty().addListener((o,a,b) -> update.run());
        control.disabledProperty().addListener((o,a,b) -> update.run());
        control.sceneProperty().addListener((o,a,b) -> update.run());
        update.run();
    }
}
