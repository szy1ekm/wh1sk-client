package pl.wh1sk.client.mixin;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import pl.wh1sk.client.Knife;

@Mixin(HeldItemRenderer.class)
public class KnifeMixin {
    // podmienia samo rysowanie miecza, reszta (machanie, View Model) zostaje
    @Redirect(method = "renderFirstPersonItem", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"))
    private void wh1sk$knife(HeldItemRenderer renderer, LivingEntity entity, ItemStack stack,
                             ModelTransformationMode mode, boolean leftHanded, MatrixStack matrices,
                             VertexConsumerProvider buffers, int light) {
        if (Knife.applies(stack)) {
            Knife.render(stack, leftHanded, matrices, buffers);
        } else {
            Knife.other(leftHanded);
            renderer.renderItem(entity, stack, mode, leftHanded, matrices, buffers, light);
        }
    }
}
