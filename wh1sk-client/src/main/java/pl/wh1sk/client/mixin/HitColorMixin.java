package pl.wh1sk.client.mixin;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.wh1sk.client.HitColor;

@Mixin(WorldRenderer.class)
public class HitColorMixin {
    @ModifyVariable(method = "renderEntity", at = @At("HEAD"), argsOnly = true)
    private VertexConsumerProvider wh1sk$hitColor(VertexConsumerProvider value, Entity entity, double cameraX,
            double cameraY, double cameraZ, float tickDelta, MatrixStack matrices, VertexConsumerProvider buffers) {
        return HitColor.wrap(value, entity);
    }
}
