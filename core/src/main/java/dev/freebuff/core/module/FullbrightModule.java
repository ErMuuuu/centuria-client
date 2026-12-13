package dev.freebuff.core.module;

import dev.freebuff.core.event.EventShutdown;
import dev.freebuff.core.event.EventWorldLoad;
import dev.freebuff.core.event.Subscribe;
import dev.freebuff.core.setting.BooleanSetting;
import dev.freebuff.core.setting.ModeSetting;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.core.version.VersionProvider;

/**
 * Fullbright module — brightness control without permanently mutating the
 * user's options file.
 *
 * <p>Modes:</p>
 * <ul>
 *   <li><b>Gamma</b> — pushes the game's gamma option above its usual maximum
 *       (adapter clamps to the safe range and restores on disable).</li>
 *   <li><b>Low</b>/<b>Full</b> — presets mapping to fixed gamma levels.</li>
 * </ul>
 *
 * <p>The value is applied through {@link MinecraftAdapter#setGamma(float)} so
 * each adapter decides whether to write the option or patch the lightmap —
 * either way, {@link #onDisable()} restores the pre-enable value and shutdown
 * forces a restore so the user's saved options are never left modified.</p>
 */
public final class FullbrightModule extends Module {

    private final ModeSetting mode = register(new ModeSetting(
            "Mode",
            new String[]{"Gamma", "Low", "Full"},
            "Full"));

    private final BooleanSetting persistAcrossWorlds = register(new BooleanSetting(
            "Keep on world change", "Re-apply after loading a world", true));

    /** Gamma captured at enable-time so disable restores exactly. */
    private float previousGamma = -1.0f;

    public FullbrightModule() {
        super("Fullbright", "See in the dark", Category.RENDER);
    }

    @Override
    protected void onEnable() {
        MinecraftAdapter mc = VersionProvider.get();
        this.previousGamma = mc.gamma();
        this.apply();
    }

    @Override
    protected void onDisable() {
        this.restore();
    }

    @Subscribe
    public void onWorldLoad(EventWorldLoad event) {
        if (event.loaded && this.persistAcrossWorlds.isEnabled()) {
            // Options can be re-read per world on some targets.
            this.apply();
        }
    }

    @Subscribe
    public void onShutdown(EventShutdown event) {
        // Safety net: user options must never stay modified after exit.
        this.restore();
    }

    private void apply() {
        MinecraftAdapter mc = VersionProvider.get();
        switch (this.mode.get()) {
            case "Low":
                mc.setGamma(0.6f);
                break;
            case "Gamma":
                mc.setGamma(1.0f);
                break;
            case "Full":
            default:
                mc.setGamma(1.0f);
                break;
        }
    }

    private void restore() {
        if (this.previousGamma >= 0.0f) {
            VersionProvider.get().setGamma(this.previousGamma);
            this.previousGamma = -1.0f;
        }
    }
}
