package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public class NameTags {

    public static boolean enabled = false;
    public static boolean percent = true;

    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(NameTags::render);
    }

    private static void render(WorldRenderContext context) {

        MinecraftClient client = MinecraftClient.getInstance();

        if (!enabled || context.consumers() == null
                || client.player == null
                || client.world == null
                || client.options.hudHidden) {
            return;
        }

        float tickDelta = context.tickCounter().getTickDelta(false);
        Vec3d camera = context.camera().getPos();

        for (PlayerEntity player : client.world.getPlayers()) {

            if (player == client.player
                    || player.isSneaking()
                    || player.isInvisible()
                    || player.isSpectator()
                    || client.player.squaredDistanceTo(player) > 48 * 48) {
                continue;
            }

            List<ItemStack> armor = new ArrayList<>();

            for (EquipmentSlot slot : SLOTS) {
                ItemStack stack = player.getEquippedStack(slot);

                if (!stack.isEmpty()) {
                    armor.add(stack);
                }
            }

            List<ItemStack> held = new ArrayList<>();

            for (ItemStack stack : new ItemStack[]{
                    player.getMainHandStack(),
                    player.getOffHandStack()
            }) {
                if (!stack.isEmpty() && stack.getMaxCount() > 1) {
                    held.add(stack);
                }
            }

            if (armor.isEmpty() && held.isEmpty()) {
                continue;
            }

            Vec3d pos = player.getLerpedPos(tickDelta);

            MatrixStack matrices = context.matrixStack();
            matrices.push();

            matrices.translate(
                    pos.x - camera.x,
                    pos.y - camera.y + player.getHeight() + 0.85,
                    pos.z - camera.z
            );

            matrices.multiply(context.camera().getRotation());

            // NICK GRACZA
            String name = player.getName().getString();

            matrices.push();
            matrices.translate(0, 0.65f, 0);
            matrices.scale(0.025f, -0.025f, 0.025f);

            client.textRenderer.draw(
                    name,
                    -client.textRenderer.getWidth(name) / 2f,
                    0,
                    0xFFFFFFFF,
                    true,
                    matrices.peek().getPositionMatrix(),
                    context.consumers(),
                    TextRenderer.TextLayerType.NORMAL,
                    0x90000000,
                    LightmapTextureManager.MAX_LIGHT_COORDINATE
            );

            matrices.pop();

            float step = 0.42f;

            // ZBROJA I RZECZYWISTA WYTRZYMAŁOŚĆ
            for (int i = 0; i < armor.size(); i++) {

                ItemStack stack = armor.get(i);

                float x = (i - (armor.size() - 1) / 2f) * step;

                // IKONA PRZEDMIOTU
                matrices.push();
                matrices.translate(x, 0.22f, 0f);
                matrices.scale(0.36f, 0.36f, 0.01f);

                client.getItemRenderer().renderItem(
                        stack,
                        ModelTransformationMode.GUI,
                        LightmapTextureManager.MAX_LIGHT_COORDINATE,
                        OverlayTexture.DEFAULT_UV,
                        matrices,
                        context.consumers(),
                        client.world,
                        0
                );

                matrices.pop();

                // WYTRZYMAŁOŚĆ
                if (!stack.isDamageable()) {
                    continue;
                }

                int max = stack.getMaxDamage();
                int damage = stack.getDamage();

                int left = Math.max(0, max - damage);

                int share = Math.round(
                        (left * 100.0f) / max
                );

                String text = percent
                        ? share + "%"
                        : left + "/" + max;

                int color = share > 50
                        ? 0xFF55FF55
                        : share > 20
                        ? 0xFFFFFF55
                        : 0xFFFF5555;

                matrices.push();
                matrices.translate(x, 0f, 0f);
                matrices.scale(0.014f, -0.014f, 0.014f);

                client.textRenderer.draw(
                        text,
                        -client.textRenderer.getWidth(text) / 2f,
                        0,
                        color,
                        false,
                        matrices.peek().getPositionMatrix(),
                        context.consumers(),
                        TextRenderer.TextLayerType.NORMAL,
                        0x60000000,
                        LightmapTextureManager.MAX_LIGHT_COORDINATE
                );

                matrices.pop();
            }

            // PRZEDMIOTY W RĘKACH
            float heldY = armor.isEmpty() ? 0.22f : 0.66f;

            for (int i = 0; i < held.size(); i++) {

                ItemStack stack = held.get(i);

                float x = (i - (held.size() - 1) / 2f) * 0.8f;

                // IKONA
                matrices.push();
                matrices.translate(x - 0.14f, heldY, 0f);
                matrices.scale(0.36f, 0.36f, 0.01f);

                client.getItemRenderer().renderItem(
                        stack,
                        ModelTransformationMode.GUI,
                        LightmapTextureManager.MAX_LIGHT_COORDINATE,
                        OverlayTexture.DEFAULT_UV,
                        matrices,
                        context.consumers(),
                        client.world,
                        0
                );

                matrices.pop();

                // ILOŚĆ
                matrices.push();
                matrices.translate(x + 0.06f, heldY + 0.06f, 0f);
                matrices.scale(0.018f, -0.018f, 0.018f);

                client.textRenderer.draw(
                        "x" + stack.getCount(),
                        0,
                        0,
                        0xFFFFFFFF,
                        false,
                        matrices.peek().getPositionMatrix(),
                        context.consumers(),
                        TextRenderer.TextLayerType.NORMAL,
                        0x60000000,
                        LightmapTextureManager.MAX_LIGHT_COORDINATE
                );

                matrices.pop();
            }

            matrices.pop();
        }
    }
}
