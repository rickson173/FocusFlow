package io.github.dcckaue.focusflow;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/** Keeps native Dialog results, validation, modality and keyboard behavior. */
final class ModernDialog {
    private ModernDialog() {}
    static void prepare(Dialog<?> dialog, Window owner, Node glyph, String color) {
        DialogPane pane = dialog.getDialogPane();
        if (dialog.getOwner() == null && owner != null) dialog.initOwner(owner);
        dialog.initStyle(StageStyle.TRANSPARENT);
        pane.getStyleClass().add("modern-dialog");
        StackPane tile = new StackPane(glyph);
        tile.setMinSize(42,42); tile.setPrefSize(42,42); tile.setMaxSize(42,42);
        tile.setStyle("-fx-background-color: " + color + "22; -fx-background-radius: 12;");
        Label title = new Label(dialog.getTitle() == null || dialog.getTitle().isBlank() ? "FocusFlow" : dialog.getTitle());
        title.getStyleClass().add("modern-dialog-title"); title.setWrapText(true);
        HBox.setHgrow(title, Priority.ALWAYS); title.setMaxWidth(Double.MAX_VALUE);
        Button close = new Button("×"); close.getStyleClass().add("modern-dialog-close");
        close.setAccessibleText("Fechar janela"); close.setTooltip(new Tooltip("Fechar"));
        close.setOnAction(e -> {
            for (ButtonType type : pane.getButtonTypes()) {
                if (type.getButtonData().isCancelButton() && pane.lookupButton(type) instanceof Button b) { b.fire(); return; }
            }
            if (pane.getButtonTypes().size() == 1 && pane.lookupButton(pane.getButtonTypes().get(0)) instanceof Button b) { b.fire(); return; }
            dialog.close();
        });
        HBox header = new HBox(12, tile, title, close); header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("modern-dialog-header");
        double[] drag = new double[2];
        header.setOnMousePressed(e -> { drag[0] = e.getScreenX() - dialog.getX(); drag[1] = e.getScreenY() - dialog.getY(); });
        header.setOnMouseDragged(e -> { if (e.isPrimaryButtonDown()) { dialog.setX(e.getScreenX()-drag[0]); dialog.setY(e.getScreenY()-drag[1]); } });
        pane.setHeader(header);
        if (pane.getScene()!=null) pane.getScene().setFill(Color.TRANSPARENT);
        pane.sceneProperty().addListener((o,a,b) -> { if(b!=null) b.setFill(Color.TRANSPARENT); });
        var previous = dialog.getOnShowing();
        dialog.setOnShowing(e -> { if(previous!=null) previous.handle(e); if(pane.getScene()!=null) pane.getScene().setFill(Color.TRANSPARENT); });
    }
}
