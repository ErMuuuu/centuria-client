package dev.freebuff.modern.adapter;

import dev.freebuff.core.render.item.ItemOps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

/**
 * {@link ItemOps} for the modern target. Armor slots 0..3 map to
 * {@code EquipmentSlot} HEAD/CHEST/LEGS/FEET.
 */
public final class ModernItems implements ItemOps {

    @Override
    public void drawArmorSlot(int slot, float x, float y, float size, boolean overlayCount) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }
        DrawContext context = ModernDraw.Holder.context;
        if (context == null) {
            return;
        }
        ItemStack stack = client.player.getEquippedStack(equipmentSlot(slot));
        if (stack.isEmpty()) {
            return;
        }
        MatrixStack matrices = context.getMatrices();
        matrices.push();
        float scale = size / 16f;
        matrices.translate(x, y, 0);
        matrices.scale(scale, scale, 1);
        context.drawItem(stack, 0, 0);
        if (overlayCount) {
            // Count/durability overlay (vanilla inventory style).
            context.drawItemInSlot(client.textRenderer, stack, 0, 0);
        }
        matrices.pop();
    }

    @Override
    public boolean hasArmorSlot(int slot) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return false;
        }
        return !client.player.getEquippedStack(equipmentSlot(slot)).isEmpty();
    }

    @Override
    public float armorSlotDurability(int slot) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return -1f;
        }
        ItemStack stack = client.player.getEquippedStack(equipmentSlot(slot));
        if (stack.isEmpty() || !stack.contains(DataComponentTypes.MAX_DAMAGE)) {
            return -1f;
        }
        int max = stack.get(DataComponentTypes.MAX_DAMAGE);
        int damage = stack.getOrDefault(DataComponentTypes.DAMAGE, 0);
        if (max <= 0) {
            return -1f;
        }
        return MathHelper.clamp(1f - damage / (float) max, 0f, 1f);
    }

    private static net.minecraft.entity.EquipmentSlot equipmentSlot(int slot) {
        return switch (slot) {
            case 0 -> net.minecraft.entity.EquipmentSlot.HEAD;
            case 1 -> net.minecraft.entity.EquipmentSlot.CHEST;
            case 2 -> net.minecraft.entity.EquipmentSlot.LEGS;
            default -> net.minecraft.entity.EquipmentSlot.FEET;
        };
    }
}
