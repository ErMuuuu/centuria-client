package dev.freebuff.launcher.ui;

import com.sun.jna.Library;
import com.sun.jna.Native;
import javafx.application.Platform;
import javafx.scene.image.Image;
import org.slf4j.LoggerFactory;
import java.util.List;

/** Linux window identity must match the installed desktop-file ID. */
public final class DesktopIdentity {
    public static final String ID="CenturiaClient";
    public static final String NAME="Centuria Client";
    private static final boolean LINUX=System.getProperty("os.name","").startsWith("Linux");
    private static boolean prepared;
    private DesktopIdentity(){}

    interface Glib extends Library {
        void g_set_prgname(String name);
        void g_set_application_name(String name);
    }
    /** Run before GTK starts; no external programs or desktop settings are changed. */
    public static synchronized void beforeToolkit(){
        if(prepared)return;prepared=true;
        if(System.getProperty("os.name", "").startsWith("Windows")){
            try{com.sun.jna.platform.win32.COM.COMUtils.checkRC(com.sun.jna.platform.win32.Shell32.INSTANCE.SetCurrentProcessExplicitAppUserModelID(new com.sun.jna.WString(ID)));}
            catch(RuntimeException|LinkageError unavailable){LoggerFactory.getLogger(DesktopIdentity.class).warn("Could not set Windows taskbar identity");}
            return;
        }
        if(!LINUX)return;
        try{Glib glib=Native.load("glib-2.0",Glib.class);glib.g_set_prgname(ID);glib.g_set_application_name(NAME);}
        catch(RuntimeException|LinkageError unavailable){LoggerFactory.getLogger(DesktopIdentity.class).warn("Could not set Linux application name");}
    }
    /** LauncherImpl constructs the Application on the FX thread before assigning
     * its default class name. Set Glass's one-time name before that assignment.
     * This is isolated to the JavaFX 21 GTK adapter shipped with the launcher. */
    public static void beforeWindow(){
        if(!LINUX)return;beforeToolkit();
        if(!Platform.isFxApplicationThread())return;
        try{
            Class<?> glass=Class.forName("com.sun.glass.ui.Application");
            Object app=glass.getMethod("GetApplication").invoke(null);
            glass.getMethod("setName",String.class).invoke(app,ID);
        }catch(ReflectiveOperationException|RuntimeException unavailable){
            LoggerFactory.getLogger(DesktopIdentity.class).warn("Could not set GTK window identity");
        }
    }
    public static List<Image> windowIcons(boolean dark){
        return LINUX?(dark?LinuxIcons.DARK:LinuxIcons.LIGHT):List.of(BrandLogo.markImage(dark));
    }
    private static final class LinuxIcons {
        // Cache small window icons once per theme; do not decode artwork on every switch.
        private static final List<Image> DARK=icons("dark"),LIGHT=icons("light");
        private static List<Image> icons(String theme){return List.of(icon(theme,32),icon(theme,64),icon(theme,128),icon(theme,256));}
        private static Image icon(String theme,int size){return new Image(DesktopIdentity.class.getResource("/images/centuria-logo-"+theme+".png").toExternalForm(),size,size,true,true);}
    }
}
