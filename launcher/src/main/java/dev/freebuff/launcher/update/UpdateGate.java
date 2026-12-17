package dev.freebuff.launcher.update;

import dev.freebuff.launcher.game.MinecraftLaunchEngine;
import java.io.IOException;

/** Updates and game preparation are mutually exclusive; running games are never killed. */
public final class UpdateGate {
    private static int preparing;
    private static boolean updating;
    private UpdateGate() { }
    public static synchronized void beginLaunch() throws IOException {
        if(updating)throw new IOException("Client update in progress");
        preparing++;
    }
    public static synchronized void endLaunch(){preparing--;}
    public static synchronized boolean beginUpdate(){
        if(updating||preparing!=0||MinecraftLaunchEngine.hasRunningGames())return false;
        updating=true;return true;
    }
    public static synchronized void cancelUpdate(){updating=false;}
}
