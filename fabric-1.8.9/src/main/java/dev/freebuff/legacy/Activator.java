package dev.freebuff.legacy;

import dev.freebuff.core.ClientBootstrap;
import dev.freebuff.core.discord.DiscordRPC;
import dev.freebuff.legacy.adapter.LegacyAdapter;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.MinecraftClient;

/**
 * Fabric client entrypoint for the legacy (1.8.9) target.
 * Starts Discord Rich Presence in a separate thread and hooks into world load events.
 */
public final class Activator implements ClientModInitializer {

    /** Set once the core has started (checked by mixins before hooking). */
    public static boolean started;

    @Override
    public void onInitializeClient() {
        LegacyAdapter adapter = new LegacyAdapter();
        ClientBootstrap.start(adapter, LegacyHooks::openScreen);
        LegacyHooks.init(adapter);
        started = true;

        DiscordRPC.get().start();
    }
}