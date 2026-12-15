package io.github.dcckaue.focusflow;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.Memory;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Optional Windows integration; unsupported systems retain normal JavaFX decorations. */
final class WindowsChrome {
    private WindowsChrome() {}
    private static final boolean WINDOWS = System.getProperty("os.name", "").startsWith("Windows");
    private static Pointer smallIcon, largeIcon;
    static boolean isSupported() { return WINDOWS; }
    public interface Shell extends StdCallLibrary {
        int SetCurrentProcessExplicitAppUserModelID(WString id);
    }
    public interface Windows extends StdCallLibrary {
        interface EnumProc extends StdCallCallback { boolean callback(Pointer hwnd, Pointer data); }
        boolean EnumWindows(EnumProc callback, Pointer data);
        int GetWindowThreadProcessId(Pointer hwnd, IntByReference pid);
        int GetWindowTextW(Pointer hwnd, char[] text, int capacity);
        Pointer LoadImageW(Pointer instance, WString name, int type, int width, int height, int flags);
        Pointer SendMessageW(Pointer hwnd, int message, Pointer wParam, Pointer lParam);
    }
    public interface Dwm extends StdCallLibrary {
        int DwmSetWindowAttribute(Pointer hwnd, int attribute, Pointer value, int size);
    }
    static void prepare() {
        if (!WINDOWS) return;
        try {
            // Do not change the public installer's existing taskbar/shortcut identity.
            if (GitHubUpdates.development()) Native.load("shell32", Shell.class)
                    .SetCurrentProcessExplicitAppUserModelID(new WString("AmpereWeb.FocusFlow.Dev"));
        } catch (RuntimeException | LinkageError ignored) { }
    }
    private static void loadIcons(Windows api) throws java.io.IOException {
        if (smallIcon != null && largeIcon != null) return;
        try (var in = WindowsChrome.class.getResourceAsStream("/icons/focusflow.ico")) {
            if (in == null) return;
            Path ico = Files.createTempFile("focusflow-window-", ".ico");
            try {
                Files.copy(in, ico, StandardCopyOption.REPLACE_EXISTING);
                if (smallIcon == null) smallIcon = api.LoadImageW(null,new WString(ico.toString()),1,16,16,0x10);
                if (largeIcon == null) largeIcon = api.LoadImageW(null,new WString(ico.toString()),1,32,32,0x10);
            } finally { try { Files.deleteIfExists(ico); } catch (java.io.IOException ignored) { ico.toFile().deleteOnExit(); } }
        }
    }
    static void apply(String title, boolean dark) {
        if (!WINDOWS || title == null || title.isBlank()) return;
        try {
            Windows api = Native.load("user32", Windows.class);
            Pointer[] found = {null};
            long processId = ProcessHandle.current().pid();
            api.EnumWindows((hwnd, data) -> {
                var pid = new IntByReference(); api.GetWindowThreadProcessId(hwnd,pid);
                if (Integer.toUnsignedLong(pid.getValue()) != processId) return true;
                char[] text = new char[1024];
                int n = api.GetWindowTextW(hwnd,text,text.length);
                if (n > 0 && title.equals(new String(text,0,n))) { found[0]=hwnd; return false; }
                return true;
            }, null);
            if (found[0] == null) return;
            try {
                loadIcons(api);
                // WM_SETICON: set both caption and Alt-Tab/taskbar window icon.
                if (smallIcon != null) api.SendMessageW(found[0],0x80,null,smallIcon);
                if (largeIcon != null) api.SendMessageW(found[0],0x80,Pointer.createConstant(1),largeIcon);
            } catch (java.io.IOException | RuntimeException | LinkageError ignored) { }
            try {
                Dwm dwm = Native.load("dwmapi", Dwm.class);
                try (Memory value = new Memory(4)) {
                    value.setInt(0,dark ? 1 : 0);
                    // Windows 10/11: try the current attribute and then the older one.
                    if (dwm.DwmSetWindowAttribute(found[0],20,value,4) != 0)
                        dwm.DwmSetWindowAttribute(found[0],19,value,4);
                    // Windows 11 can explicitly preserve caption colors even when
                    // the system redraws active/inactive decorations. Older Windows
                    // ignores these attributes; immersive dark mode remains above.
                    value.setInt(0, dark ? 0x00181818 : 0xFFFFFFFF);
                    dwm.DwmSetWindowAttribute(found[0],35,value,4);
                    value.setInt(0, dark ? 0x00F0F0F0 : 0xFFFFFFFF);
                    dwm.DwmSetWindowAttribute(found[0],36,value,4);
                }
            } catch (RuntimeException | LinkageError ignored) { }
        } catch (RuntimeException | LinkageError ignored) { }
    }
}
