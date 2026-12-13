package dev.freebuff.legacy.mixin;

import dev.freebuff.legacy.Activator;
import dev.freebuff.legacy.LegacyHooks;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Packet flow interception at {@link ClientConnection} (legacy-yarn name for
 * MCP {@code NetworkManager}) — the single funnel both directions pass
 * through on 1.8.9.
 */
@Mixin(ClientConnection.class)
public abstract class NetworkManagerMixin {

    @Inject(method = "send", at = @At("HEAD"), cancellable = true)
    private void freebuff$onSend(Packet<?> packet, CallbackInfo ci) {
        if (Activator.started && !LegacyHooks.onPacket(packet, true)) {
            ci.cancel();
        }
    }

    @Inject(method = "channelRead0", at = @At("HEAD"), cancellable = true)
    private void freebuff$onReceive(io.netty.channel.ChannelHandlerContext context, Packet<?> packet,
                                    CallbackInfo ci) {
        if (Activator.started && !LegacyHooks.onPacket(packet, false)) {
            ci.cancel();
        }
    }
}
