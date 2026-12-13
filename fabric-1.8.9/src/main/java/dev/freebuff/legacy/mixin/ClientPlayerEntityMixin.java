package dev.freebuff.legacy.mixin;

import dev.freebuff.core.event.EventManager;
import dev.freebuff.core.event.EventMotionUpdate;
import dev.freebuff.legacy.Activator;
import net.minecraft.entity.player.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Publishes {@code EventMotionUpdate} around the local player's movement
 * update ({@code ClientPlayerEntity.tickMovement} — MCP {@code onLivingUpdate}).
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {

    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void freebuff$onMotionPre(CallbackInfo ci) {
        if (!Activator.started) {
            return;
        }
        ClientPlayerEntity player = (ClientPlayerEntity) (Object) this;
        EventMotionUpdate e = EventManager.bus().singletonFor(EventMotionUpdate.class);
        e.phase = EventMotionUpdate.Phase.PRE;
        e.yaw = player.yaw;
        e.pitch = player.pitch;
        e.onGround = player.onGround;
        e.sprinting = player.isSprinting();
        EventManager.post(e);
    }

    @Inject(method = "tickMovement", at = @At("RETURN"))
    private void freebuff$onMotionPost(CallbackInfo ci) {
        if (!Activator.started) {
            return;
        }
        ClientPlayerEntity player = (ClientPlayerEntity) (Object) this;
        EventMotionUpdate e = EventManager.bus().singletonFor(EventMotionUpdate.class);
        e.phase = EventMotionUpdate.Phase.POST;
        e.yaw = player.yaw;
        e.pitch = player.pitch;
        e.onGround = player.onGround;
        e.sprinting = player.isSprinting();
        EventManager.post(e);
    }
}
