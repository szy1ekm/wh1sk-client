package pl.wh1sk.client;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;
import net.minecraft.util.ActionResult;

// ukrywa wagoniki, obrazy i ramki i nie pozwala nic do nich włożyć
public class AntiTrap {
    public static boolean enabled = false;
    public static final String[] NAMES = {"Wagoniki", "Obrazy", "Item frame"};
    public static final boolean[] hide = {true, true, true};

    public static void register() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                world.isClient && hidden(entity) ? ActionResult.FAIL : ActionResult.PASS);
    }

    public static boolean hidden(Entity entity) {
        if (!enabled) return false;
        if (entity instanceof AbstractMinecartEntity) return hide[0];
        if (entity instanceof PaintingEntity) return hide[1];
        if (entity instanceof ItemFrameEntity) return hide[2]; // także świecące ramki
        return false;
    }
}
