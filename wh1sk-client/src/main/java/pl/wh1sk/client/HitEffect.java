package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

// świecące kwadraty wokół tego, kogo uderzysz
public class HitEffect {
    public static boolean enabled = false;
    public static int style = 0;
    public static final String[] STYLES = {"Czerwony", "Niebieski", "Czarny", "Różowy", "Biały"};
    private static final int[] COLORS = {0xFF1744, 0x1FB6FF, 0x08080A, 0xFF4FD8, 0xFFFFFF};

    private static final long TIME_MS = 700;
    private static LivingEntity target;
    private static long hitTime;

    public static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (enabled && world.isClient && entity instanceof LivingEntity living) {
                target = living;
                hitTime = System.currentTimeMillis();
            }
            return ActionResult.PASS;
        });
        WorldRenderEvents.AFTER_ENTITIES.register(HitEffect::render);
    }

    private static void render(WorldRenderContext context) {
        if (!enabled || target == null || context.consumers() == null) return;
        float t = (System.currentTimeMillis() - hitTime) / (float) TIME_MS;
        if (t >= 1 || target.isRemoved()) {
            target = null;
            return;
        }
        Vec3d pos = target.getLerpedPos(context.tickCounter().getTickDelta(false));
        Vec3d camera = context.camera().getPos();
        float width = target.getWidth();
        float height = target.getHeight();
        float alpha = (1 - t) * (1 - t * 0.3f);
        float grow = 1 - (1 - t) * (1 - t); // szybko na początku
        VertexConsumer out = context.consumers().getBuffer(RenderLayer.getDebugQuads());
        MatrixStack matrices = context.matrixStack();

        matrices.push();
        matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        ring(matrices, out, height * 0.55f, width * (0.7f + grow * 0.7f), t * 180f, alpha);
        ring(matrices, out, height * (0.15f + grow * 0.7f), width * (0.9f + grow * 0.3f), -t * 140f + 45f, alpha * 0.8f);
        matrices.pop();
    }

    // kwadratowa ramka z poświatą: jasny środek i coraz słabsze warstwy
    private static void ring(MatrixStack matrices, VertexConsumer out, float y, float size,
                             float angle, float alpha) {
        matrices.push();
        matrices.translate(0f, y, 0f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
        Matrix4f m = matrices.peek().getPositionMatrix();
        float[][] layers = {{0.20f, 0.10f}, {0.12f, 0.20f}, {0.065f, 0.40f}, {0.025f, 1.0f}};
        for (int i = 0; i < layers.length; i++) {
            int color = ((int) (255 * layers[i][1] * alpha) << 24) | COLORS[style];
            frame(out, m, i * 0.002f, size - layers[i][0] / 2, size + layers[i][0] / 2, color);
        }
        matrices.pop();
    }

    private static void frame(VertexConsumer out, Matrix4f m, float y, float in, float far, int color) {
        quad(out, m, y, color, -far, -far, far, -far, in, -in, -in, -in);
        quad(out, m, y, color, far, -far, far, far, in, in, in, -in);
        quad(out, m, y, color, far, far, -far, far, -in, in, in, in);
        quad(out, m, y, color, -far, far, -far, -far, -in, -in, -in, in);
    }

    private static void quad(VertexConsumer out, Matrix4f m, float y, int color, float x1, float z1,
                             float x2, float z2, float x3, float z3, float x4, float z4) {
        out.vertex(m, x1, y, z1).color(color);
        out.vertex(m, x2, y, z2).color(color);
        out.vertex(m, x3, y, z3).color(color);
        out.vertex(m, x4, y, z4).color(color);
    }
}
