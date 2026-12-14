package io.github.dcckaue.focusflow;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;

/** Non-activating desktop notification, independent of the main JavaFX window. */
final class DesktopToast {
    private JWindow window;
    private Timer animation, expiry;
    private long generation;
    void show(String title, String message, String accent, boolean light, boolean motion) {
        EventQueue.invokeLater(() -> { try { display(title,message,Color.decode(accent),light,motion); } catch(RuntimeException ex) { dispose(); } });
    }
    void close() { EventQueue.invokeLater(this::dispose); }
    private void dispose() {
        generation++;
        if(animation!=null) animation.stop();
        if(expiry!=null) expiry.stop();
        if(window!=null){window.dispose();window=null;}
    }
    private static String escape(String text) { return text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\n","<br>"); }
    private void display(String title,String message,Color accent,boolean light,boolean motion) {
        dispose();
        Color bg=light?new Color(250,251,255):new Color(27,30,41);
        Color fg=light?new Color(30,41,59):new Color(245,247,255);
        Color muted=light?new Color(71,85,105):new Color(175,184,204);
        var gc=GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        window=new JWindow(gc); window.setFocusableWindowState(false); window.setAutoRequestFocus(false); window.setAlwaysOnTop(true);
        JPanel panel=new JPanel(new BorderLayout(12,0));panel.setBackground(bg);panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,4,0,0,accent),BorderFactory.createEmptyBorder(15,14,15,12)));
        boolean completed=title.equals("Pomodoro concluído")||title.equals("Descanso concluído");
        JPanel mark=new JPanel(){@Override protected void paintComponent(Graphics g){super.paintComponent(g);Graphics2D a=(Graphics2D)g.create();a.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);a.setColor(new Color(accent.getRed(),accent.getGreen(),accent.getBlue(),45));a.fillRoundRect(0,0,40,40,12,12);a.setColor(accent);a.setStroke(new BasicStroke(2.4f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));a.drawOval(9,9,22,22);if(completed){a.drawLine(14,20,18,24);a.drawLine(18,24,26,16);}else{a.drawLine(20,18,20,25);a.fillOval(19,13,2,2);}a.dispose();}};
        mark.setOpaque(false);mark.setPreferredSize(new Dimension(40,40)); JPanel iconHolder=new JPanel(new BorderLayout());iconHolder.setOpaque(false);iconHolder.add(mark,BorderLayout.NORTH);panel.add(iconHolder,BorderLayout.WEST);
        JPanel text=new JPanel();text.setOpaque(false);text.setLayout(new BoxLayout(text,BoxLayout.Y_AXIS));
        JLabel brand=new JLabel("FOCUSFLOW");brand.setForeground(muted);brand.setFont(new Font("Dialog",Font.BOLD,10));text.add(brand);text.add(Box.createVerticalStrut(5));
        JLabel heading=new JLabel("<html><div style='width:240px'>"+escape(title)+"</div></html>");heading.setForeground(fg);heading.setFont(new Font("Dialog",Font.BOLD,15));text.add(heading);text.add(Box.createVerticalStrut(5));
        JLabel detail=new JLabel("<html><div style='width:240px'>"+escape(message)+"</div></html>");detail.setForeground(muted);detail.setFont(new Font("Dialog",Font.PLAIN,12));text.add(detail);panel.add(text,BorderLayout.CENTER);
        JButton dismiss=new JButton("×");dismiss.setForeground(muted);dismiss.setFont(new Font("Dialog",Font.PLAIN,20));dismiss.setBorderPainted(false);dismiss.setContentAreaFilled(false);dismiss.setFocusable(false);dismiss.setMargin(new Insets(0,4,0,4));dismiss.setToolTipText("Fechar notificação");dismiss.addActionListener(e->dispose());JPanel right=new JPanel(new BorderLayout());right.setOpaque(false);right.add(dismiss,BorderLayout.NORTH);panel.add(right,BorderLayout.EAST);
        window.setContentPane(panel);window.pack();try{window.setShape(new RoundRectangle2D.Double(0,0,window.getWidth(),window.getHeight(),22,22));}catch(RuntimeException ignored){}
        Rectangle bounds=gc.getBounds();Insets insets=Toolkit.getDefaultToolkit().getScreenInsets(gc);int x=bounds.x+bounds.width-insets.right-window.getWidth()-18,y=bounds.y+bounds.height-insets.bottom-window.getHeight()-18;
        window.setLocation(x,y+(motion?16:0));window.setVisible(true);long id=generation;
        if(motion){long begin=System.nanoTime();animation=new Timer(16,e->{if(id!=generation||window==null){((Timer)e.getSource()).stop();return;}double p=Math.min(1,(System.nanoTime()-begin)/220_000_000.0);window.setLocation(x,y+(int)(16*Math.pow(1-p,3)));if(p>=1)((Timer)e.getSource()).stop();});animation.start();}
        expiry=new Timer(6500,e->{if(id!=generation||window==null)return;if(!motion){dispose();return;}long begin=System.nanoTime();if(animation!=null)animation.stop();animation=new Timer(16,a->{if(id!=generation||window==null){((Timer)a.getSource()).stop();return;}double p=Math.min(1,(System.nanoTime()-begin)/180_000_000.0);window.setLocation(x+(int)(55*p*p),y);if(p>=1)dispose();});animation.start();});expiry.setRepeats(false);expiry.start();
    }
}
