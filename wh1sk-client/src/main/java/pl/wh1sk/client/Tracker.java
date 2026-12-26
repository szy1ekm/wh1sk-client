package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public final class Tracker {

    public static boolean enabled = false;

    private static final double RANGE = 100.0;
    private static boolean registered = false;

    private Tracker() {
    }

    public static void register() {
        if (registered) {
            return;
        }

        registered = true;
        WorldRenderEvents.AFTER_ENTITIES.register(Tracker::render);
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    private static void render(WorldRenderContext context) {

        MinecraftClient client = MinecraftClient.getInstance();

        if (!enabled
                || client.player == null
                || client.world == null
                || context.consumers() == null
                || context.matrixStack() == null
                || client.options.hudHidden) {
            return;
        }

        float tickDelta = context.tickCounter().getTickDelta(false);

        Vec3d camera = context.camera().getPos();

        MatrixStack matrices = context.matrixStack();
        MatrixStack.Entry entry = matrices.peek();

        VertexConsumer lines = context.consumers()
                .getBuffer(RenderLayer.getLines());

        Vec3d start = Vec3d.ZERO;

        for (PlayerEntity target : client.world.getPlayers()) {

            if (target == client.player) {
                continue;
            }

            if (target.isInvisible()
                    || target.isSpectator()) {
                continue;
            }

            if (client.player.squaredDistanceTo(target)
                    > RANGE * RANGE) {
                continue;
            }

            Vec3d targetPos = target.getLerpedPos(tickDelta)
                    .add(0.0, target.getHeight() / 2.0, 0.0)
                    .subtract(camera);

            Vec3d difference = targetPos.subtract(start);

            if (difference.lengthSquared() < 0.0001) {
                continue;
            }

            Vec3d direction = difference.normalize();

            lines.vertex(
                    entry.getPositionMatrix(),
                    (float) start.x,
                    (float) start.y,
                    (float) start.z
            )
            .color(255, 255, 255, 255)
            .normal(
                    entry,
                    (float) direction.x,
                    (float) direction.y,
                    (float) direction.z
            );

            lines.vertex(
                    entry.getPositionMatrix(),
                    (float) targetPos.x,
                    (float) targetPos.y,
                    (float) targetPos.z
            )
            .color(255, 255, 255, 255)
            .normal(
                    entry,
                    (float) direction.x,
                    (float) direction.y,
                    (float) direction.z
            );
        }
    }
}
