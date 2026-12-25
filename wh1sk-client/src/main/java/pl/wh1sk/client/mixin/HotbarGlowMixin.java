package pl.wh1sk.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.wh1sk.client.Glow;

@Mixin(InGameHud.class)
public class HotbarGlowMixin {
    @Inject(method = "renderHotbarItem", at = @At("HEAD"), require = 0)
    private void wh1sk$glow(DrawContext context, int x, int y, RenderTickCounter tickCounter,
                            PlayerEntity player, ItemStack stack, int seed, CallbackInfo ci) {
        Glow.draw(context, x, y, stack);
    }
}
