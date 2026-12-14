package io.github.dcckaue.focusflow;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;

/** Windows-only floating timer. All Swing/native window operations run on the EDT. */
final class FloatingClock {
    private JWindow overlay;
    private FloatingClockFace face;
    private boolean failed;
    static boolean isWindows(){return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");}
    void update(boolean visible,String value,String state,double progress,String accent,boolean light){
        if(!isWindows())return;
        EventQueue.invokeLater(()->{
            if(!visible){if(overlay!=null)overlay.setVisible(false);return;}
            if(failed)return;
            try{
                if(overlay==null)create();
                face.update(value,state,progress,accent,light);
                if(!overlay.isVisible()){
                    place(); makeClickThrough(); overlay.setVisible(true); makeClickThrough();
                }
            }catch(RuntimeException|LinkageError ex){failed=true;dispose();System.err.println("Contador flutuante indisponível: "+ex);}
        });
    }
    private void create(){
        GraphicsDevice device=GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        overlay=new JWindow(device.getDefaultConfiguration());overlay.setFocusableWindowState(false);overlay.setAutoRequestFocus(false);overlay.setAlwaysOnTop(true);
        face=new FloatingClockFace();
        if(device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)){
            overlay.setBackground(new Color(0,0,0,0));
        } else {
            overlay.setBackground(new Color(25,28,39));
            if(device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT))overlay.setShape(new RoundRectangle2D.Double(1,1,FloatingClockFace.WIDTH-2,FloatingClockFace.HEIGHT-2,23,23));
            if(device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT))overlay.setOpacity(.98f);
        }
        overlay.setContentPane(face);overlay.setSize(FloatingClockFace.WIDTH,FloatingClockFace.HEIGHT);overlay.addNotify();
    }
    private void place(){
        GraphicsConfiguration gc=overlay.getGraphicsConfiguration();
        Rectangle b=gc.getBounds();Insets in=Toolkit.getDefaultToolkit().getScreenInsets(gc);
        overlay.setLocation(b.x+b.width-in.right-overlay.getWidth()-16,b.y+in.top+16);
    }
    private void makeClickThrough(){
        HWND hwnd=new HWND(Native.getWindowPointer(overlay));
        User32 user=User32.INSTANCE;
        int index=-20; // GWL_EXSTYLE
        int flags=0x00080000 | 0x00000020 | 0x08000000 | 0x00000080; // LAYERED, TRANSPARENT, NOACTIVATE, TOOLWINDOW
        int old=user.GetWindowLong(hwnd,index);user.SetWindowLong(hwnd,index,old|flags);
        if((user.GetWindowLong(hwnd,index)&flags)!=flags)throw new IllegalStateException("Windows não habilitou a passagem de cliques");
    }
    private void dispose(){if(overlay!=null){overlay.dispose();overlay=null;face=null;}}
    void close(){EventQueue.invokeLater(this::dispose);}
}
