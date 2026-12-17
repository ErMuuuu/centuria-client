package dev.freebuff.launcher.features;

import java.util.List;
import java.util.Set;

/**
 * Curated "client features" in the Lunar Client / Feather Client sense:
 * popular quality-of-life gameplay mods the user can toggle per modpack.
 *
 * <p>Seven of them (freelook, zoom, togglesprint, togglesneak, fullbright,
 * nightvision, nohurtcam) are
 * <b>built-in</b>: they are implemented by the shared Centuria runtime
 * {@code centuria-features.jar} (with the vanilla pause-menu Features button),
 * so toggling never touches Modrinth — the launcher stages the mod and the
 * in-game screen reads {@code config/centuriafeatures.json}. The rest resolve
 * through Modrinth per pack. Either way, toggle-off moves jars to
 * {@code disabled_mods/} — files are never deleted.</p>
 */
public final class FeatureCatalog {

    /** One toggleable feature: a stable id (for i18n + persistence) + slug. */
    public record FeatureDef(String id, String slug) {
        /** i18n key of the display name, e.g. {@code features.freelook.title}. */
        public String titleKey() {
            return "features." + this.id + ".title";
        }

        /** i18n key of the one-line description. */
        public String descKey() {
            return "features." + this.id + ".desc";
        }

        /** true when served by the bundled Centuria runtime. */
        public boolean builtin() {
            return BUILTIN_IDS.contains(this.id);
        }
    }

    /** Ids implemented by the shared in-game runtime. */
    public static final Set<String> BUILTIN_IDS = Set.of(
            "freelook", "zoom", "togglesprint", "togglesneak",
            "fullbright", "nightvision", "nohurtcam");

    public static final List<FeatureDef> FEATURES = List.of(
            new FeatureDef("freelook", "freecam"),
            new FeatureDef("zoom", "zoomify"),
            new FeatureDef("togglesprint", "togglesprint"),
            new FeatureDef("togglesneak", ""),
            new FeatureDef("fullbright", "fullbright-fabric"),
            new FeatureDef("nightvision", ""),
            new FeatureDef("nohurtcam", ""),
            new FeatureDef("dynamiclights", "lambdynamiclights"),
            new FeatureDef("animations", "not-enough-animations"),
            new FeatureDef("skin3d", "3dskinlayers"),
            new FeatureDef("smoothanim", "fastanim"),
            new FeatureDef("minimap", "xaeros-minimap"),
            new FeatureDef("worldmap", "xaeros-world-map"),
            new FeatureDef("voicechat", "simple-voice-chat"),
            new FeatureDef("replay", "replaymod"),
            new FeatureDef("shulkerpreview", "shulkerboxtooltip"),
            new FeatureDef("chatheads", "chat-heads"),
            new FeatureDef("saturation", "appleskin"),
            new FeatureDef("itemphysics", "itemphysic-lite"));

    private FeatureCatalog() {
    }
}
