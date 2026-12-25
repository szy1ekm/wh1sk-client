package pl.wh1sk.client.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.wh1sk.client.ViewModel;

@Mixin(HeldItemRenderer.class)
public class ViewModelMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void meduza$before(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                               float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                               VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        matrices.push();
        if (!ViewModel.enabled) return;

        Arm arm = hand == Hand.MAIN_HAND ? ViewModel.arm(player) : ViewModel.arm(player).getOpposite();
        if (!ViewModel.applies(arm)) return;
        float side = arm == Arm.RIGHT ? 1.0f : -1.0f;

        matrices.translate(side * 0.56f + ViewModel.x, ViewModel.y - 0.52f, ViewModel.z - 0.72f);
        matrices.scale(ViewModel.size, ViewModel.size, ViewModel.size);
        matrices.translate(side * -0.56f, 0.52f, 0.72f);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void meduza$after(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                              float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                              VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        matrices.pop();
    }

    // przełącza rękę przy samym rysowaniu przedmiotu
    @Redirect(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;getMainArm()Lnet/minecraft/util/Arm;"))
    private Arm wh1sk$arm(AbstractClientPlayerEntity player) {
        return ViewModel.arm(player);
    }
}

