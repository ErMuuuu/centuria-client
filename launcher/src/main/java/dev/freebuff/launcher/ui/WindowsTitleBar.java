package dev.freebuff.launcher.ui;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.ptr.IntByReference;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Makes the native window frame follow the app theme.
 *
 * <p>JavaFX always draws the standard Windows caption bar with the system's
 * light chrome unless the app opts into immersive dark mode through DWM.
 * Without this the launcher shows a white strip above a near-black UI. The
 * attribute only exists on Windows 10 1903+; older systems simply keep the
 * default frame, so failures are swallowed.</p>
 */
public final class WindowsTitleBar {

    private static final boolean WINDOWS =
            System.getProperty("os.name", "").toLowerCase().contains("win");

    /** DWM attribute on Windows 10 2004+ and the pre-2004 fallback. */
    private static final int DWMWA_USE_IMMERSIVE_DARK_MODE = 20;
    private static final int DWMWA_USE_IMMERSIVE_DARK_MODE_OLD = 19;

    private static final int SWP_NOSIZE = 0x0001;
    private static final int SWP_NOMOVE = 0x0002;
    private static final int SWP_NOZORDER = 0x0004;
    private static final int SWP_NOACTIVATE = 0x0010;
    private static final int SWP_FRAMECHANGED = 0x0020;

    private interface DwmApi extends Library {
        DwmApi INSTANCE = Native.load("dwmapi", DwmApi.class);

        int DwmSetWindowAttribute(WinDef.HWND hwnd, int attribute,
                                  Pointer value, int size);
    }

    private WindowsTitleBar() {
    }

    /**
     * Applies the frame color, retrying once shortly after {@code show()}
     * because the native window may not exist yet on the first pulse.
     */
    public static void apply(Stage stage, boolean dark) {
        if (!WINDOWS || stage == null) {
            return;
        }
        applyOnce(stage, dark);
        PauseTransition retry = new PauseTransition(Duration.millis(450));
        retry.setOnFinished(e -> applyOnce(stage, dark));
        retry.play();
    }

    private static void applyOnce(Stage stage, boolean dark) {
        Platform.runLater(() -> {
            if (!stage.isShowing()) {
                return;
            }
            WinDef.HWND hwnd = User32.INSTANCE.FindWindow(null, stage.getTitle());
            if (hwnd == null) {
                return;
            }
            IntByReference flag = new IntByReference(dark ? 1 : 0);
            int result = DwmApi.INSTANCE.DwmSetWindowAttribute(hwnd,
                    DWMWA_USE_IMMERSIVE_DARK_MODE, flag.getPointer(), 4);
            if (result != 0) {
                DwmApi.INSTANCE.DwmSetWindowAttribute(hwnd,
                        DWMWA_USE_IMMERSIVE_DARK_MODE_OLD, flag.getPointer(), 4);
            }
            // Repaint the non-client area so the new color shows immediately.
            User32.INSTANCE.SetWindowPos(hwnd, null, 0, 0, 0, 0,
                    SWP_NOSIZE | SWP_NOMOVE | SWP_NOZORDER
                            | SWP_NOACTIVATE | SWP_FRAMECHANGED);
        });
    }
}
