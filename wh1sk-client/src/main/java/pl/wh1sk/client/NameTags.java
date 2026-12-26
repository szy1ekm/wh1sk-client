package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.Vec3d;

public class NameTags {

    public static boolean enabled = false;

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

            if (armor.isEmpty()) {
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

            // IKONY ZBROI
            float step = 0.42f;

            for (int i = 0; i < armor.size(); i++) {

                ItemStack stack = armor.get(i);

                float x = (i - (armor.size() - 1) / 2f) * step;

                matrices.push();
                matrices.translate(x, 0.22f, 0f);
                matrices.scale(0.36f, 0.36f, 0.01f);

                client.getItemRenderer().renderItem(
                        stack,
                        ModelTransformationMode.GUI,
                        LightmapTextureManager.MAX_LIGHT_COORDINATE,
                        net.minecraft.client.render.OverlayTexture.DEFAULT_UV,
                        matrices,
                        context.consumers(),
                        client.world,
                        0
                );

                matrices.pop();
            }

            matrices.pop();
        }
    }
}
