package dev.freebuff.legacy.adapter;

import dev.freebuff.core.render.item.ItemOps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * {@link ItemOps} for 1.8.9 (legacy yarn). Armor slots 0..3 map to
 * {@code getArmorSlot(3 - slot)} (the 1.8.9 armor array indexes
 * 3=helmet … 0=boots).
 */
public final class LegacyItems implements ItemOps {

    @Override
    public void drawArmorSlot(int slot, float x, float y, float size, boolean overlayCount) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }
        ItemStack stack = client.player.getArmorSlot(3 - slot);
        if (stack == null || stack.count <= 0) {
            return;
        }
        float scale = size / 16f;
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0);
        GL11.glScalef(scale, scale, 1);
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        DiffuseLighting.disable();
        client.getItemRenderer().renderInGuiWithOverrides(stack, 0, 0);
        if (overlayCount) {
            client.getItemRenderer().renderGuiItemOverlay(client.textRenderer, stack, 0, 0);
        }
        DiffuseLighting.enable();
        GL11.glDisable(GL12.GL_RESCALE_NORMAL);
        GL11.glPopMatrix();
    }

    @Override
    public boolean hasArmorSlot(int slot) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return false;
        }
        ItemStack stack = client.player.getArmorSlot(3 - slot);
        return stack != null && stack.count > 0;
    }

    @Override
    public float armorSlotDurability(int slot) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return -1f;
        }
        ItemStack stack = client.player.getArmorSlot(3 - slot);
        if (stack == null || !stack.isDamageable()) {
            return -1f;
        }
        int max = stack.getMaxDamage();
        if (max <= 0) {
            return -1f;
        }
        return MathHelper.clamp((max - stack.getDamage()) / (float) max, 0f, 1f);
    }
}
