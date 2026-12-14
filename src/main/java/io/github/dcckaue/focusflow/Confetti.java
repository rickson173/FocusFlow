package io.github.dcckaue.focusflow;

import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import java.util.Random;

/** A bounded, non-interactive celebration overlay. All calls run on the FX thread. */
final class Confetti {
    private static final double DURATION = 3.2;
    private static final Color[] COLORS = {Color.web("#a78bfa"), Color.web("#38bdf8"),
            Color.web("#34d399"), Color.web("#fbbf24"), Color.web("#f472b6"), Color.web("#fb7185")};
    private final Random random = new Random();
    private final Canvas canvas = new Canvas() {
        @Override public boolean isResizable() { return true; }
        @Override public double prefWidth(double h) { return 0; }
        @Override public double prefHeight(double w) { return 0; }
        @Override public double minWidth(double h) { return 0; }
        @Override public double minHeight(double w) { return 0; }
        @Override public double maxWidth(double h) { return Double.MAX_VALUE; }
        @Override public double maxHeight(double w) { return Double.MAX_VALUE; }
        @Override public void resize(double w, double h) { setWidth(w); setHeight(h); }
    };
    private Particle[] particles;
    private long started;
    private final AnimationTimer animation = new AnimationTimer() {
        @Override public void handle(long now) {
            var scene = canvas.getScene();
            if (scene == null || scene.getWindow() == null || !scene.getWindow().isShowing()
                    || (scene.getWindow() instanceof javafx.stage.Stage stage && stage.isIconified())
                    || !MotionSettings.decorative(MotionSettings.Effect.TIMER)) { Confetti.this.stop(); return; }
            if (started == 0) started = now;
            double t = (now - started) / 1_000_000_000.0;
            if (t >= DURATION) { Confetti.this.stop(); return; }
            draw(t);
        }
    };
    Confetti() { canvas.setMouseTransparent(true); canvas.setFocusTraversable(false); }
    Canvas canvas() { return canvas; }
    void play() {
        stop();
        var scene = canvas.getScene();
        if (scene == null || scene.getWindow() == null || !scene.getWindow().isShowing()) return;
        if (scene.getWindow() instanceof javafx.stage.Stage stage && stage.isIconified()) return;
        if (canvas.getWidth() <= 0 || canvas.getHeight() <= 0) return;
        particles = new Particle[100];
        for (int i=0; i<particles.length; i++) {
            particles[i] = new Particle(random.nextDouble(), random.nextDouble()*0.9,
                    130+random.nextDouble()*160, (random.nextDouble()-.5)*100,
                    random.nextDouble()*360, (random.nextDouble()-.5)*540,
                    5+random.nextDouble()*5, COLORS[random.nextInt(COLORS.length)]);
        }
        animation.start();
    }
    void stop() {
        animation.stop(); started=0; particles=null;
        canvas.getGraphicsContext2D().clearRect(0,0,canvas.getWidth(),canvas.getHeight());
    }
    private void draw(double t) {
        GraphicsContext g=canvas.getGraphicsContext2D();
        double w=canvas.getWidth(), h=canvas.getHeight();
        g.clearRect(0,0,w,h);
        g.save();
        g.setGlobalAlpha(Math.min(1, Math.max(0,(DURATION-t)/0.65)));
        for (Particle p:particles) {
            double age=t-p.delay(); if(age<0) continue;
            double x=p.x()*w+p.drift()*age+12*Math.sin(age*5+p.angle());
            double y=-15+p.speed()*age+65*age*age;
            if(y>h+20) continue;
            g.save(); g.translate(x,y); g.rotate(p.angle()+p.spin()*age);
            g.setFill(p.color());
            double flip=.3+.7*Math.abs(Math.cos(age*8+p.angle()));
            g.fillRoundRect(-p.size()/2,-p.size()*flip/3,p.size(),p.size()*flip*.65,2,2);
            g.restore();
        }
        g.restore();
    }
    private record Particle(double x,double delay,double speed,double drift,double angle,double spin,double size,Color color) {}
}
