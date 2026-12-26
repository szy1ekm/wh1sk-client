package pl.wh1sk.client.mixin;

import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.wh1sk.client.AntiTrap;

@Mixin(EntityRenderDispatcher.class)
public class AntiTrapMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void wh1sk$antiTrap(Entity entity, Frustum frustum, double x, double y, double z,
                                CallbackInfoReturnable<Boolean> cir) {
        if (AntiTrap.hidden(entity)) cir.setReturnValue(false);
    }
}
