package dev.freebuff.centuria;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint: loads the shared toggle state at startup so features
 * the user enabled in the launcher are active from the first frame.
 */
public final class CenturiaFeaturesClient implements ClientModInitializer {

    public static final Logger LOG = LoggerFactory.getLogger("centuriafeatures");

    @Override
    public void onInitializeClient() {
        FeatureState.load();
        dev.freebuff.core.discord.DiscordRPC.get().start();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client ->
                dev.freebuff.core.discord.DiscordRPC.get().setInGame(client.world != null));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(client ->
                dev.freebuff.core.discord.DiscordRPC.get().shutdown());
        LOG.info("Centuria features loaded (fullbright={}, nightvision={}, nohurtcam={}, zoom={}, freelook={}, toggleSprint={}, toggleSneak={})",
                FeatureState.fullbright(), FeatureState.nightvision(), FeatureState.nohurtcam(),
                FeatureState.zoom(), FeatureState.freelook(),
                FeatureState.toggleSprint(), FeatureState.toggleSneak());
    }
}
