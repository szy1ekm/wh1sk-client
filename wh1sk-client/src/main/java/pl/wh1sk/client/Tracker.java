package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public class Tracker {
    public static boolean enabled = false;

    private static final double RANGE = 100;

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(Tracker::render);
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();

        if (!enabled || context.consumers() == null
                || client.player == null || client.world == null
                || client.options.hudHidden) return;

        float tickDelta = context.tickCounter().getTickDelta(false);

        Vec3d camera = context.camera().getPos();
        Vec3d eye = client.player.getCameraPosVec(tickDelta);

        for (PlayerEntity player : client.world.getPlayers()) {

            if (player == client.player
                    || player.isInvisible()
                    || player.isSneaking()
                    || player.isSpectator()
                    || client.player.squaredDistanceTo(player) > RANGE * RANGE) {
                continue;
            }

            Vec3d middle = player.getLerpedPos(tickDelta)
                    .add(0, player.getHeight() / 2, 0);

            // Pomija graczy za ścianami
            if (!client.player.canSee(player)) continue;

            Vec3d from = new Vec3d(0, -0.5, 0);
            Vec3d to = middle.subtract(camera);

            Vec3d dir = to.subtract(from).normalize();

            MatrixStack.Entry entry = context.matrixStack().peek();

            VertexConsumer out = context.consumers()
                    .getBuffer(RenderLayer.getLines());

            for (Vec3d point : new Vec3d[]{from, to}) {
                out.vertex(entry.getPositionMatrix(),
                                (float) point.x,
                                (float) point.y,
                                (float) point.z)
                        .color(255, 255, 255, 220)
                        .normal(entry,
                                (float) dir.x,
                                (float) dir.y,
                                (float) dir.z);
            }
        }
    }
}
