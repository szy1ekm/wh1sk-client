package pl.wh1sk.client.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.wh1sk.client.Glow;

@Mixin(HeldItemRenderer.class)
public class HandGlowMixin {
    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true)
    private VertexConsumerProvider wh1sk$handGlow(VertexConsumerProvider value, AbstractClientPlayerEntity player,
            float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider buffers, int light) {
        return Glow.wrap(value, item);
    }

    // pełna jasność: przedmiot świeci też w ciemności
    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true)
    private int wh1sk$brightLight(int light) {
        return Glow.enabled ? 0xF000F0 : light;
    }

    // przesuwający się połysk jak na zaklętym przedmiocie (na kopii, prawdziwy się nie zmienia)
    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack wh1sk$glint(ItemStack item) {
        if (!Glow.enabled || item.isEmpty()) return item;
        ItemStack copy = item.copy();
        copy.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return copy;
    }
}
