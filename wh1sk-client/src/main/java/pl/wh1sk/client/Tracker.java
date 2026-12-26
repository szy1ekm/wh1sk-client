package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public class Tracker {

    public static boolean enabled = false;
    private static final double RANGE = 100.0;

    private Tracker() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (!enabled) return;

            MinecraftClient client = MinecraftClient.getInstance();

            if (client.player == null || client.world == null) return;

            MatrixStack matrices = context.matrixStack();
            VertexConsumerProvider consumers = context.consumers();
            Camera camera = context.camera();

            if (matrices == null || consumers == null) return;

            Vec3d cameraPos = camera.getPos();

            VertexConsumer vertex = consumers.getBuffer(
                    RenderLayer.getLines()
            );

            matrices.push();

            matrices.translate(
                    -cameraPos.x,
                    -cameraPos.y,
                    -cameraPos.z
            );

            for (PlayerEntity player : client.world.getPlayers()) {

                if (player == client.player) continue;
                if (player.isRemoved()) continue;

                double distance = client.player.distanceTo(player);

                if (distance > RANGE) continue;

                Vec3d start = cameraPos;
                Vec3d end = player.getPos().add(
                        0,
                        player.getHeight() / 2.0,
                        0
                );

                float r = distance < 30 ? 0.0f : 1.0f;
                float g = distance < 30 ? 1.0f : 0.3f;
                float b = 0.0f;

                drawLine(
                        vertex,
                        matrices,
                        start,
                        end,
                        r,
                        g,
                        b
                );
            }

            matrices.pop();
        });
    }

    private static void drawLine(
            VertexConsumer vertex,
            MatrixStack matrices,
            Vec3d start,
            Vec3d end,
            float r,
            float g,
            float b
    ) {
        MatrixStack.Entry entry = matrices.peek();

        vertex.vertex(entry, (float) start.x, (float) start.y, (float) start.z)
                .color(r, g, b, 1.0f)
                .normal(entry, 0, 1, 0);

        vertex.vertex(entry, (float) end.x, (float) end.y, (float) end.z)
                .color(r, g, b, 1.0f)
                .normal(entry, 0, 1, 0);
    }
}
