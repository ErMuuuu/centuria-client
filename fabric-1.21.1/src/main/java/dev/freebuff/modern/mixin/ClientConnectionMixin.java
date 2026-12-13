package dev.freebuff.modern.mixin;

import dev.freebuff.modern.ModernHooks;
import dev.freebuff.modern.ModernState;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Packet flow interception at {@link ClientConnection} — the single funnel
 * both directions pass through on 1.21.1.
 *
 * <p>Target notes:</p>
 * <ul>
 *   <li><b>Send:</b> {@code send(Packet)} (public) delegates to
 *       {@code sendInternal}; hooking both catches direct + scheduled sends.
 *       Cancel only at HEAD of {@code send} so internal retries are unaffected.</li>
 *   <li><b>Receive:</b> packets arrive via Netty into {@code channelRead0};
 *       yarn names it with its full descriptor — if the receive hook stops
 *       matching after a version bump, remap the descriptor below (it is the
 *       only string with a signature in this file).</li>
 * </ul>
 */
@Mixin(ClientConnection.class)
public abstract class ClientConnectionMixin {

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/PacketCallbacks;Z)V", at = @At("HEAD"), cancellable = true)
    private void freebuff$onSend(Packet<?> packet, net.minecraft.network.PacketCallbacks callbacks,
                                 boolean flush, CallbackInfo ci) {
        if (ModernState.started && !ModernHooks.onPacket(packet, true)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/packet/Packet;)V",
            at = @At("HEAD"), cancellable = true)
    private void freebuff$onReceive(io.netty.channel.ChannelHandlerContext context, Packet<?> packet,
                                    CallbackInfo ci) {
        if (ModernState.started && !ModernHooks.onPacket(packet, false)) {
            ci.cancel();
        }
    }
}
