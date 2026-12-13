package dev.freebuff.modern;

import dev.freebuff.core.ClientBootstrap;
import dev.freebuff.core.discord.DiscordRPC;
import dev.freebuff.modern.adapter.ModernAdapter;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * Fabric client entrypoint for the modern target.
 * Starts Discord Rich Presence in a separate thread and hooks into world load events.
 */
public final class Activator implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ModernAdapter adapter = new ModernAdapter();
        ClientBootstrap.start(adapter, ModernHooks::openScreen);
        ModernHooks.init(adapter);
        ModernState.started = true;

        DiscordRPC.get().start();

        // Jump key tracking without a mixin.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null) {
                adapter.input().setJumpHeld(client.options.jumpKey.isPressed());
            }
        });
    }
}
