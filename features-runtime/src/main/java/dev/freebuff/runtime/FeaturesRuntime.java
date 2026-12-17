package dev.freebuff.runtime;
import net.fabricmc.api.ClientModInitializer;
public final class FeaturesRuntime implements ClientModInitializer {
    public void onInitializeClient(){ RuntimeHooks.init(); RuntimeProxy.requireHook(); }
}
