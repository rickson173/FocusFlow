package io.github.dcckaue.focusflow;

import javax.swing.JComponent;
import java.awt.*;
import java.awt.geom.*;

/** Compact, DPI-aware artwork for the click-through desktop timer. */
final class FloatingClockFace extends JComponent {
    static final int WIDTH = 194, HEIGHT = 84;
    private String time = "50:00", state = "FOCO";
    private double progress;
    private Color accent = Color.decode("#8b5cf6");
    private boolean light;

    FloatingClockFace() { setOpaque(false); setPreferredSize(new Dimension(WIDTH, HEIGHT)); }

    void update(String value, String phase, double fraction, String hex, boolean lightTheme) {
        Color next = Color.decode(hex);
        double clamped = Double.isFinite(fraction) ? Math.max(0, Math.min(1, fraction)) : 0;
        if (time.equals(value) && state.equals(phase) && Math.abs(progress-clamped)<0.000001 && accent.equals(next) && light==lightTheme) return;
        time=value; state=phase; progress=clamped; accent=next; light=lightTheme; repaint();
    }
    private static Color mix(Color a, Color b, double t) {
        return new Color((int)Math.round(a.getRed()*(1-t)+b.getRed()*t), (int)Math.round(a.getGreen()*(1-t)+b.getGreen()*t), (int)Math.round(a.getBlue()*(1-t)+b.getBlue()*t));
    }
    @Override protected void paintComponent(Graphics raw) {
        Graphics2D g=(Graphics2D)raw.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.scale(getWidth()/(double)WIDTH,getHeight()/(double)HEIGHT);
            Color surface=Color.decode(light?"#ffffff":"#191c27");
            Color text=Color.decode(light?"#192032":"#f4f5fb");
            boolean paused=state.equals("PAUSADO"), rest=state.equals("DESCANSO");
            Color tone=paused?Color.decode(light?"#64748b":"#a3acc1"):rest?Color.decode(light?"#087d72":"#34d3ba"):accent;
            Color label=light?mix(tone,Color.BLACK,.30):mix(tone,Color.WHITE,.28);
            // Fully opaque interior, transparent corners; subtle edge instead of a translucent rectangle.
            RoundRectangle2D card=new RoundRectangle2D.Double(1,1,WIDTH-2,HEIGHT-2,23,23);
            g.setColor(surface);g.fill(card);g.setColor(mix(surface,tone,.32));g.setStroke(new BasicStroke(1.2f));g.draw(card);
            // Progress follows actual elapsed session time, including pause/debug acceleration.
            double cx=35,cy=42,r=21;
            g.setColor(mix(surface,tone,.10));g.fill(new Ellipse2D.Double(cx-r,cy-r,r*2,r*2));
            g.setStroke(new BasicStroke(3.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.setColor(mix(surface,tone,.23));g.draw(new Ellipse2D.Double(cx-r,cy-r,r*2,r*2));
            g.setColor(tone);
            if(progress>=.999999)g.draw(new Ellipse2D.Double(cx-r,cy-r,r*2,r*2));
            else if(progress>0)g.draw(new Arc2D.Double(cx-r,cy-r,r*2,r*2,90,-360*progress,Arc2D.OPEN));
            g.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            if(paused){g.draw(new Line2D.Double(cx-3,cy-6,cx-3,cy+6));g.draw(new Line2D.Double(cx+3,cy-6,cx+3,cy+6));}
            else if(rest){g.draw(new RoundRectangle2D.Double(cx-7,cy-4,12,10,4,4));g.draw(new Arc2D.Double(cx+3,cy-3,7,6,-90,180,Arc2D.OPEN));g.draw(new Line2D.Double(cx-8,cy+9,cx+7,cy+9));}
            else {g.draw(new Ellipse2D.Double(cx-8,cy-8,16,16));g.draw(new Line2D.Double(cx,cy,cx,cy-5));g.draw(new Line2D.Double(cx,cy,cx+4,cy+2));}
            g.setFont(new Font("Segoe UI",Font.BOLD,10));g.setColor(label);g.fill(new Ellipse2D.Double(68,17,5,5));g.drawString(UiLanguage.text(state, "en".equals(java.util.prefs.Preferences.userNodeForPackage(Main.class).get("ui.language", "pt"))),79,23);
            g.setColor(text);g.setFont(new Font("Segoe UI",Font.BOLD,30));
            while(g.getFontMetrics().stringWidth(time)>WIDTH-80 && g.getFont().getSize()>16)g.setFont(g.getFont().deriveFont((float)g.getFont().getSize()-1));
            g.drawString(time,68,53);
            g.setColor(mix(surface,tone,.23));g.fill(new RoundRectangle2D.Double(68,64,109,4,4,4));
            if(progress>0){g.setColor(tone);g.fill(new RoundRectangle2D.Double(68,64,109*progress,4,4,4));}
        } finally {g.dispose();}
    }
}
