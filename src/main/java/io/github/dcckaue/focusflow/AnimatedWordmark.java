package io.github.dcckaue.focusflow;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Map;

/** Block 3D lettering rendered in Java, with a static, clean JavaFX clock. */
final class AnimatedWordmark implements AutoCloseable {
    private static final double W = 640, H = 145, FIT = 187;
    private static final Map<Character, String[]> GLYPHS = Map.of(
        'F', new String[]{"11111111","11111111","11100000","11100000","11111110","11111110","11100000","11100000","11100000","11100000"},
        'o', new String[]{"00000000","00000000","01111110","11111111","11100111","11100111","11100111","11100111","11111111","01111110"},
        'c', new String[]{"00000000","00000000","01111111","11111111","11100000","11100000","11100000","11100000","11111111","01111111"},
        'u', new String[]{"00000000","00000000","11100111","11100111","11100111","11100111","11100111","11100111","11111111","01111111"},
        's', new String[]{"00000000","00000000","01111111","11111111","11100000","11111110","01111111","00000111","11111111","11111110"},
        'l', new String[]{"11100","11100","11100","11100","11100","11100","11100","11100","11111","01111"},
        'w', new String[]{"00000000000","00000000000","11100000111","11100000111","11101110111","11101110111","11111111111","11111011111","01110001110","01110001110"}
    );
    private final Stage stage;
    private final VBox root;
    private final Canvas canvas = new Canvas(FIT, FIT*H/W);
    private final Canvas left = new Canvas(10,10), right = new Canvas(10,10);
    private final WritableImage word = new WritableImage((int)W,(int)H);
    private final WritableImage crystal = new WritableImage(7,7);
    private final Timeline ticker;
    private final javafx.beans.value.ChangeListener<Boolean> visibilityListener = (o,a,b) -> refresh();
    private boolean enabled, closed;
    private double spread;
    private long lastTick;

    AnimatedWordmark(Stage stage, Label subtitle) {
        this.stage = stage;
        buildWord();
        for(int y=0;y<7;y++) for(int x=0;x<7;x++) {
            if(Math.abs(x-3)+Math.abs(y-3)<=3) {
                int c=x==3&&y==3?0xfff0ff:y<3?0xd7baff:0xa276ec;
                rect(crystal,x,y,1,1,c);
            }
        }
        canvas.setMouseTransparent(true);
        canvas.setAccessibleText("FocusFlow");
        StackPane holder = new StackPane(canvas);
        holder.setMinWidth(0);
        holder.setPrefSize(FIT,FIT*H/W);
        holder.setMaxWidth(FIT);
        holder.widthProperty().addListener((o,a,b)->{
            double width=Math.min(FIT,b.doubleValue());
            if(width>0) { canvas.setWidth(width); canvas.setHeight(width*H/W); render(); }
        });
        for(Canvas ornament : new Canvas[]{left,right}) {
            ornament.setMouseTransparent(true);
            ornament.getGraphicsContext2D().setImageSmoothing(true);
            ornament.getGraphicsContext2D().drawImage(crystal,1,1,8,8);
        }
        subtitle.setAlignment(Pos.CENTER);
        subtitle.setMinWidth(0);
        HBox slogan = new HBox(5,left,subtitle,right);
        slogan.setAlignment(Pos.CENTER);
        root = new VBox(5,holder,slogan);
        root.setAlignment(Pos.CENTER);
        root.setMinWidth(0);
        ticker = new Timeline(new KeyFrame(Duration.millis(50), e->tick()));
        ticker.setCycleCount(Animation.INDEFINITE);
        stage.showingProperty().addListener(visibilityListener);
        stage.iconifiedProperty().addListener(visibilityListener);
        configure(MotionSettings.decorative(MotionSettings.Effect.NAVIGATION));
    }
    VBox node(){ return root; }

    private static void rect(WritableImage image,int x,int y,int w,int h,int rgb) {
        int x0=Math.max(0,x), y0=Math.max(0,y), x1=Math.min((int)image.getWidth(),x+w), y1=Math.min((int)image.getHeight(),y+h);
        var writer=image.getPixelWriter();
        for(int yy=y0;yy<y1;yy++) for(int xx=x0;xx<x1;xx++) writer.setArgb(xx,yy,0xff000000|rgb);
    }
    private static int mix(int a,int b,double t) {
        t=Math.max(0,Math.min(1,t));
        int r=(int)Math.round(((a>>16)&255)*(1-t)+((b>>16)&255)*t);
        int g=(int)Math.round(((a>>8)&255)*(1-t)+((b>>8)&255)*t);
        int bl=(int)Math.round((a&255)*(1-t)+(b&255)*t);
        return (r<<16)|(g<<8)|bl;
    }
    private void buildWord(){
        // Block 3D (model 15): six-unit grid, thick glyphs and fixed extrusion.
        // Draw the solid depth first, then the gradient face, so counters stay legible.
        final int cell=6, top=39, start=154, depth=8;
        final String label="FocusFlow";
        for(int pass=depth;pass>=0;pass--) {
            int x=start;
            for(char ch:label.toCharArray()) {
                String[] glyph=GLYPHS.get(ch);
                for(int y=0;y<glyph.length;y++) for(int col=0;col<glyph[y].length();col++) {
                    if(glyph[y].charAt(col)!='1')continue;
                    int px=x+col*cell, py=top+y*cell;
                    if(pass>0) {
                        rect(word,px,py+pass,cell,cell,0x482973);
                    }else{
                        for(int row=0;row<cell;row++) {
                            double t=(py+row-20.0)/90.0;
                            int color=t<.48?mix(0xe4d1ff,0xbd95fa,t/.48):mix(0xbd95fa,0x9362df,(t-.48)/.52);
                            rect(word,px,py+row,cell,1,color);
                        }
                    }
                }
                x+=(glyph[0].length()+1)*cell;
            }
        }
    }
    /** Simple clock: no external artwork, orbit, glow, or moving hands. */
    private void clock(GraphicsContext gc) {
        gc.save();
        gc.setLineCap(StrokeLineCap.ROUND);
        // Centered in the original 145-unit symbol slot. Draw at the
        // actual canvas scale so the strokes stay clean in the sidebar.
        final double cx = 72.5, cy = 72.5, r = 47;
        gc.setStroke(Color.web("#482973"));
        gc.setLineWidth(9);
        gc.strokeOval(cx-r, cy-r+4, r*2, r*2);
        gc.setStroke(Color.web("#BD95FA"));
        gc.setLineWidth(6.5);
        gc.strokeOval(cx-r, cy-r, r*2, r*2);
        gc.setStroke(Color.web("#A98AE8"));
        gc.setLineWidth(4.0);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            gc.strokeLine(cx + Math.sin(a)*34, cy - Math.cos(a)*34,
                          cx + Math.sin(a)*38, cy - Math.cos(a)*38);
        }
        gc.setStroke(Color.web("#E4D1FF"));
        gc.setLineWidth(7);
        gc.strokeLine(cx, cy, cx-17, cy-16);
        gc.strokeLine(cx, cy, cx+24, cy-23);
        gc.setFill(Color.web("#E4D1FF"));
        gc.fillOval(cx-4,cy-4,8,8);
        gc.restore();
    }
    private void render(){
        GraphicsContext gc=canvas.getGraphicsContext2D();
        gc.setTransform(1,0,0,1,0,0);
        gc.clearRect(0,0,canvas.getWidth(),canvas.getHeight());
        gc.save();gc.scale(canvas.getWidth()/W,canvas.getHeight()/H);
        gc.setImageSmoothing(true);
        gc.drawImage(word,0,0);
        clock(gc);
        gc.setGlobalAlpha(1);gc.restore();
    }
    private void tick(){
        long now=System.nanoTime();
        double dt=lastTick==0?50:Math.max(0,Math.min(100,(now-lastTick)/1_000_000.0));
        lastTick=now;
        double target=root.isHover()?7:0;
        spread+=(target-spread)*(1-Math.exp(-dt/150));
        if(Math.abs(target-spread)<.05)spread=target;
        left.setTranslateX(-spread);right.setTranslateX(spread);
        left.setRotate(-spread/7*90);right.setRotate(spread/7*90);
    }
    void configure(boolean value){enabled=value;refresh();}
    private void refresh(){
        if(closed)return;
        if(enabled&&stage.isShowing()&&!stage.isIconified()){
            if(ticker.getStatus()!=Animation.Status.RUNNING){lastTick=0;ticker.play();}
        }else{
            ticker.pause();lastTick=0;
            if(!enabled){spread=0;left.setTranslateX(0);right.setTranslateX(0);left.setRotate(0);right.setRotate(0);}
        }
        render();
    }
    @Override public void close(){
        closed=true;ticker.stop();
        stage.showingProperty().removeListener(visibilityListener);
        stage.iconifiedProperty().removeListener(visibilityListener);
    }
}
