package io.github.dcckaue.focusflow;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;
import java.util.function.Function;

/** Client-side window decorations; all operations run only in response to window/input events. */
final class CustomWindowChrome {
    private static final double EDGE = 5, CORNER = 14;
    private final javafx.scene.shape.Rectangle outline = new javafx.scene.shape.Rectangle();
    private String shellBg = "#181b24", shellBorder = "#2b3040";
    private final Stage stage;
    private final BorderPane shell = new BorderPane();
    private final HBox bar = new HBox();
    private final HBox drag = new HBox(9);
    private final Button minimize, maximize, close;
    private final SVGPath maxGlyph;
    private final Function<String,String> tr;
    private double pressX, pressY, startX, startY, startW, startH, dragOffsetX, dragOffsetY;
    private boolean moving, restoreOnDrag;
    private int resize, hoverEdge;
    private String fg = "#e8eaf2", hover = "#303442";

    CustomWindowChrome(Stage stage, Node content, Runnable closeAction, Function<String,String> tr) {
        this.stage = stage; this.tr = tr;
        shell.setCenter(content); shell.setTop(bar);
        bar.setAlignment(Pos.CENTER_LEFT); bar.setMinHeight(38); bar.setPrefHeight(38); bar.setMaxHeight(38);
        drag.setAlignment(Pos.CENTER_LEFT); drag.setPadding(new Insets(0, 12, 0, 12));
        drag.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(drag, Priority.ALWAYS);
        var iconUrl = getClass().getResource("/icons/focusflow.png");
        if (iconUrl != null) {
            ImageView icon = new ImageView(new Image(iconUrl.toExternalForm(), 19, 19, true, true));
            icon.setMouseTransparent(true); drag.getChildren().add(icon);
        }
        Label title = new Label(); title.textProperty().bind(stage.titleProperty());
        title.setStyle("-fx-font-size: 12px; -fx-font-weight: bold;"); title.setMouseTransparent(true);
        drag.getChildren().add(title);
        minimize = control("M2 7 H12", "Minimizar", () -> stage.setIconified(true));
        maximize = control("M2 2 H12 V12 H2 Z", "Maximizar", this::toggleMaximize);
        maxGlyph = (SVGPath) maximize.getGraphic();
        close = control("M3 3 L11 11 M11 3 L3 11", "Fechar", closeAction);
        bar.getChildren().addAll(drag, minimize, maximize, close);
        stage.maximizedProperty().addListener((o,a,b) -> {
            maxGlyph.setContent(b ? "M2 5 H9 V12 H2 Z M5 5 V2 H12 V9 H9" : "M2 2 H12 V12 H2 Z");
            maximize.setAccessibleText(tr.apply(b ? "Restaurar" : "Maximizar"));
            maximize.setTooltip(new Tooltip(maximize.getAccessibleText()));
            updateOutline();
        });
        stage.fullScreenProperty().addListener((o,a,b)->{bar.setVisible(!b);bar.setManaged(!b);updateOutline();});
        outline.widthProperty().bind(shell.widthProperty());
        outline.heightProperty().bind(shell.heightProperty());
        outline.setSmooth(true);
        shell.setClip(outline);
        updateOutline();
        drag.setOnMousePressed(e -> {
            if(e.getButton()!=MouseButton.PRIMARY || resize!=0 || stage.isFullScreen()) return;
            if(e.getClickCount()==2) { moving=false; toggleMaximize(); e.consume(); return; }
            moving=true; restoreOnDrag=stage.isMaximized(); pressX=e.getScreenX(); pressY=e.getScreenY();
            dragOffsetX=pressX-stage.getX(); dragOffsetY=pressY-stage.getY(); e.consume();
        });
        drag.setOnMouseDragged(e -> {
            if(!moving || !e.isPrimaryButtonDown())return;
            if(restoreOnDrag) {
                if(Math.hypot(e.getScreenX()-pressX,e.getScreenY()-pressY)<6)return;
                double ratio=Math.max(0,Math.min(1,dragOffsetX/Math.max(1,stage.getWidth())));
                stage.setMaximized(false); restoreOnDrag=false;
                dragOffsetX=Math.min(stage.getWidth()-30,Math.max(30,stage.getWidth()*ratio));
                dragOffsetY=Math.min(30,Math.max(5,dragOffsetY));
            }
            stage.setX(e.getScreenX()-dragOffsetX); stage.setY(e.getScreenY()-dragOffsetY); e.consume();
        });
        drag.setOnMouseReleased(e->{moving=false;restoreOnDrag=false;});
        theme(false,false,false,false);
    }
    private Button control(String path, String name, Runnable action) {
        SVGPath glyph=new SVGPath(); glyph.setContent(path);glyph.setFill(null);glyph.setStrokeWidth(1.25);
        Button button=new Button();button.setGraphic(glyph);button.setMinSize(44,38);button.setPrefSize(44,38);button.setMaxSize(44,38);
        button.setAccessibleText(tr.apply(name));button.setTooltip(new Tooltip(tr.apply(name)));button.setOnAction(e->action.run());
        button.hoverProperty().addListener((o,a,b)->paint(button));button.focusedProperty().addListener((o,a,b)->paint(button));
        return button;
    }
    private void toggleMaximize(){ if(!stage.isFullScreen()) stage.setMaximized(!stage.isMaximized()); }
    BorderPane root(){return shell;}
    void theme(boolean light, boolean snow, boolean fire, boolean cosmic){
        String bg=light?"#e9edf5":"#181b24", border=light?"#d6dce8":"#2b3040";
        fg=light?"#26334a":"#e8eaf2";hover=light?"#d6dce8":"#303442";
        if(snow){bg=light?"#e4f2f9":"#192f43";border=light?"#bfd8e6":"#365367";fg=light?"#193b50":"#e5f2fa";hover=light?"#cce3ef":"#29475b";}
        if(fire){bg=light?"#fff0e5":"#2b1712";border=light?"#f0c3a1":"#5b3428";fg=light?"#5a2414":"#fff1e8";hover=light?"#ffe4d0":"#40261f";}
        if(cosmic){bg=light?"#efebfa":"#191a35";border=light?"#d1c4e8":"#423857";fg=light?"#33234f":"#f2ecff";hover=light?"#e4dcf5":"#34304e";}
        shellBg=bg; shellBorder=border; updateOutline();
        bar.setStyle("-fx-background-color: "+bg+"; -fx-border-color: transparent transparent "+border+" transparent;");
        for(Node n:drag.getChildren())if(n instanceof Label l)l.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: "+fg+";");
        paint(minimize);paint(maximize);paint(close);
    }
    private void updateOutline(){
        boolean flat=stage.isMaximized()||stage.isFullScreen();
        double radius=flat?0:CORNER;
        outline.setArcWidth(radius*2); outline.setArcHeight(radius*2);
        shell.setPadding(flat?Insets.EMPTY:new Insets(EDGE));
        shell.setStyle("-fx-background-color: "+shellBg+"; -fx-background-radius: "+radius+
            "; -fx-border-color: "+(flat?"transparent":shellBorder)+"; -fx-border-width: 1; -fx-border-radius: "+radius+";");
    }
    private void paint(Button b){
        boolean hot=b.isHover(), red=b==close&&hot;
        b.setStyle("-fx-background-color: "+(red?"#c42b36":hot?hover:"transparent")+"; -fx-background-radius: 5; -fx-padding: 0; -fx-border-color: "+(b.isFocused()?"-fx-accent":"transparent")+"; -fx-border-radius: 5;");
        ((SVGPath)b.getGraphic()).setStroke(javafx.scene.paint.Color.web(red?"#ffffff":fg));
    }
    private int edge(MouseEvent e, Scene scene){
        if(stage.isMaximized()||stage.isFullScreen()||!stage.isResizable())return 0;
        int x=e.getSceneX()<EDGE?1:e.getSceneX()>=scene.getWidth()-EDGE?2:0;
        int y=e.getSceneY()<EDGE?4:e.getSceneY()>=scene.getHeight()-EDGE?8:0;
        return x|y;
    }
    private Cursor cursor(int edge){return switch(edge){case 1,2->Cursor.H_RESIZE;case 4,8->Cursor.V_RESIZE;case 5,10->Cursor.NW_RESIZE;case 6,9->Cursor.NE_RESIZE;default->Cursor.DEFAULT;};}
    void install(Scene scene){
        scene.addEventFilter(MouseEvent.MOUSE_MOVED,e->{int next=edge(e,scene);if(next!=hoverEdge){hoverEdge=next;scene.setCursor(cursor(next));}});
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED,e->{if(e.getButton()!=MouseButton.PRIMARY)return;resize=edge(e,scene);if(resize==0)return;pressX=e.getScreenX();pressY=e.getScreenY();startX=stage.getX();startY=stage.getY();startW=stage.getWidth();startH=stage.getHeight();e.consume();});
        scene.addEventFilter(MouseEvent.MOUSE_DRAGGED,e->{if(resize==0)return;double dx=e.getScreenX()-pressX,dy=e.getScreenY()-pressY;
            if((resize&1)!=0){double w=Math.max(stage.getMinWidth(),Math.min(stage.getMaxWidth(),startW-dx));stage.setWidth(w);stage.setX(startX+startW-w);}
            if((resize&2)!=0)stage.setWidth(Math.max(stage.getMinWidth(),Math.min(stage.getMaxWidth(),startW+dx)));
            if((resize&4)!=0){double h=Math.max(stage.getMinHeight(),Math.min(stage.getMaxHeight(),startH-dy));stage.setHeight(h);stage.setY(startY+startH-h);}
            if((resize&8)!=0)stage.setHeight(Math.max(stage.getMinHeight(),Math.min(stage.getMaxHeight(),startH+dy)));e.consume();});
        scene.addEventFilter(MouseEvent.MOUSE_RELEASED,e->{if(resize!=0){resize=0;e.consume();}moving=false;restoreOnDrag=false;});
    }
}
