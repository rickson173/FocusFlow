package io.github.dcckaue.focusflow;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Static high-contrast stopwatch rendered at the native Windows tray size. */
final class TrayIconArt {
    private TrayIconArt() {}
    static BufferedImage render(int width,int height,String accent){
        width=Math.max(16,width);height=Math.max(16,height);
        var image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            double scale=Math.min(width,height)/16.0;
            g.translate((width-16*scale)/2,(height-16*scale)/2);g.scale(scale,scale);
            Color color=Color.decode(accent);
            // Darken light theme accents for clear white hands at 16px.
            while(luminance(color)>.16)color=color.darker();
            g.setPaint(new GradientPaint(0,0,color,16,16,color.darker()));
            g.fill(new RoundRectangle2D.Double(.25,.25,15.5,15.5,5,5));
            g.setColor(new Color(255,255,255,65));g.setStroke(new BasicStroke(.6f));
            g.draw(new RoundRectangle2D.Double(.7,.7,14.6,14.6,4.6,4.6));
            g.setColor(Color.WHITE);g.setStroke(new BasicStroke(1.35f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.draw(new Ellipse2D.Double(3.2,4.5,9.6,9.6));
            g.draw(new Line2D.Double(6.3,2.3,9.7,2.3));g.draw(new Line2D.Double(8,2.7,8,4.3));
            var hands=new Path2D.Double();hands.moveTo(8,6.6);hands.lineTo(8,9.3);hands.lineTo(10.1,10.5);g.draw(hands);
        }finally{g.dispose();}
        return image;
    }
    private static double luminance(Color c){return .2126*linear(c.getRed())+.7152*linear(c.getGreen())+.0722*linear(c.getBlue());}
    private static double linear(int n){double x=n/255.0;return x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4);}
}
