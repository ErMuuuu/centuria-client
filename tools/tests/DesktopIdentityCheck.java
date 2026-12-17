import com.sun.jna.platform.win32.Ole32;
import com.sun.jna.platform.win32.Shell32;
import com.sun.jna.platform.win32.COM.COMUtils;
import com.sun.jna.ptr.PointerByReference;
import dev.freebuff.launcher.ui.DesktopIdentity;

/** Check the native process AppID that Explorer uses for taskbar grouping. */
public final class DesktopIdentityCheck {
    public static void main(String[] args) {
        DesktopIdentity.beforeToolkit();
        if (!System.getProperty("os.name", "").startsWith("Windows")) return;
        var id = new PointerByReference();
        COMUtils.checkRC(Shell32.INSTANCE.GetCurrentProcessExplicitAppUserModelID(id));
        try {
            if (!DesktopIdentity.ID.equals(id.getValue().getWideString(0)))
                throw new AssertionError("Unexpected native taskbar AppUserModelID");
        } finally { Ole32.INSTANCE.CoTaskMemFree(id.getValue()); }
        System.out.println("PASS: native Windows taskbar AppUserModelID=CenturiaClient");
    }
}
