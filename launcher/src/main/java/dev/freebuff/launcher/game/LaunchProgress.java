package dev.freebuff.launcher.game;

/** Structured progress, independent of the language and diagnostic log text. */
public record LaunchProgress(Stage stage,long done,long total,boolean bytes) {
    public enum Stage { AUTHENTICATION, MINECRAFT, MODS, JAVA, LIBRARIES, FABRIC, ASSETS, STARTING }
    public double fraction(){return total>0?Math.min(1,Math.max(0,done/(double)total)):-1;}
    public String key(){return "ux.stage."+stage.name().toLowerCase(java.util.Locale.ROOT);}
    public static LaunchProgress stage(Stage stage){return new LaunchProgress(stage,0,0,false);}
}
