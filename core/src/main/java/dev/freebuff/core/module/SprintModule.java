package dev.freebuff.core.module;

import dev.freebuff.core.event.EventMotionUpdate;
import dev.freebuff.core.event.Subscribe;
import dev.freebuff.core.setting.BooleanSetting;
import dev.freebuff.core.setting.ModeSetting;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.core.version.VersionProvider;

/**
 * Sprint module — example feature driven by {@link EventMotionUpdate}.
 *
 * <p>Modes:</p>
 * <ul>
 *   <li><b>Legit</b> — sprints only when vanilla conditions hold (forward
 *       input, not sneaking, no horizontal collision, hunger OK).</li>
 *   <li><b>Omni</b> — sprints while moving in any direction.</li>
 *   <li><b>Directional</b> — only forward movement sprints.</li>
 *   <li><b>Multi</b> — also sprints while a GUI is open.</li>
 *   <li><b>Server</b> — asserts sprint state every tick regardless of input.</li>
 * </ul>
 */
public final class SprintModule extends Module {

    private final ModeSetting mode = register(new ModeSetting(
            "Mode",
            new String[]{"Legit", "Omni", "Directional", "Multi", "Server"},
            "Legit"));

    private final BooleanSetting stopOnHunger = register(new BooleanSetting(
            "Stop on hunger", "Do not sprint below 6 food", true));

    private final BooleanSetting stopOnBlindness = register(new BooleanSetting(
            "Stop on blindness", "Do not sprint while blind", true));

    private final BooleanSetting guiAllowed = register(new BooleanSetting(
            "Sprint in GUIs", "Keep sprinting while a screen is open", false));

    private boolean wantSprint;

    public SprintModule() {
        super("Sprint", "Automatically sprints for you", Category.MOVEMENT);
    }

    @Override
    protected void onEnable() {
        this.wantSprint = false;
    }

    @Override
    protected void onDisable() {
        // Never leave the player stuck sprinting after the module turns off.
        this.applySprint(false);
    }

    @Subscribe
    public void onMotion(EventMotionUpdate event) {
        if (event.phase != EventMotionUpdate.Phase.PRE) {
            return;
        }
        MinecraftAdapter mc = VersionProvider.get();

        boolean moving = Math.abs(mc.inputForward()) > 0.0f || Math.abs(mc.inputStrafe()) > 0.0f;
        boolean forward = mc.inputForward() > 0.0f;

        boolean allowed;
        switch (this.mode.get()) {
            case "Omni":
                allowed = moving;
                break;
            case "Directional":
                allowed = forward;
                break;
            case "Multi":
                allowed = moving || mc.isScreenOpen();
                break;
            case "Server":
                allowed = true;
                break;
            case "Legit":
            default:
                allowed = forward && !mc.isSneaking() && !mc.isCollidedHorizontally();
                break;
        }

        boolean hungerOk = !this.stopOnHunger.isEnabled() || mc.food() >= 6;
        boolean blindOk = !this.stopOnBlindness.isEnabled() || !mc.isBlind();
        boolean guiOk = this.guiAllowed.isEnabled() || !mc.isScreenOpen();

        this.wantSprint = allowed && hungerOk && blindOk && guiOk;
        this.applySprint(this.wantSprint);
    }

    private void applySprint(boolean sprint) {
        VersionProvider.get().setSprinting(sprint);
    }
}
