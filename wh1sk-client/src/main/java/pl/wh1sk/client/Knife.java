package pl.wh1sk.client;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

// nóż motylkowy rysowany zamiast miecza
public class Knife {
    public static boolean enabled = false;
    public static int style = 0;
    public static final String[] STYLES = {"Zielony", "Niebieski", "Różowy", "Czarny", "Biały"};
    private static final int[] NEON = {0x39FF14, 0x1FB6FF, 0xFF2BD6, 0x101014, 0xF4FBFF};
    private static final int[] EDGE = {0xD8FFD0, 0xD0F4FF, 0xFFD0F4, 0xB14CFF, 0xFFFFFF};

    // ostrze: wysokość, lewa i prawa krawędź
    private static final float[][] BLADE = {
            {0.00f, -0.026f, 0.026f}, {0.11f, -0.030f, 0.032f}, {0.23f, -0.028f, 0.044f},
            {0.31f, -0.006f, 0.052f}, {0.38f, 0.044f, 0.054f}};

    private static final long SPIN_MS = 900;
    private static final Item[] last = new Item[2];
    private static final long[] lastDraw = new long[2];
    private static final long[] start = new long[2];

    public static boolean applies(ItemStack stack) {
        return enabled && stack.isIn(ItemTags.SWORDS);
    }

    // zapamiętuje, że w ręce jest coś innego niż miecz
    public static void other(boolean left) {
        last[left ? 1 : 0] = null;
    }

    public static void render(ItemStack stack, boolean left, MatrixStack matrices, VertexConsumerProvider buffers) {
        int hand = left ? 1 : 0;
        long now = System.currentTimeMillis();
        if (stack.getItem() != last[hand] || now - lastDraw[hand] > 200) start[hand] = now; // wyciągnięcie
        last[hand] = stack.getItem();
        lastDraw[hand] = now;

        float t = Math.min(1f, (now - start[hand]) / (float) SPIN_MS);
        float rest = (1 - t) * (1 - t) * (1 - t); // 1 na początku, 0 na końcu
        float side = left ? -1f : 1f;
        VertexConsumer out = buffers.getBuffer(RenderLayer.getDebugQuads());

        matrices.push();
        matrices.translate(0f, 0.08f, 0f);
        turnY(matrices, -20f * side);
        turnZ(matrices, 28f * side);
        // obrót całego noża wokół środka rękojeści
        matrices.translate(0f, -0.12f, 0f);
        turnZ(matrices, -720f * rest * side);
        matrices.translate(0f, 0.12f, 0f);

        // druga rękojeść otwiera się i zamyka
        matrices.push();
        turnZ(matrices, (float) Math.sin(t * Math.PI * 3) * 150f * (1 - t) * side);
        handle(matrices, out, 0.027f, 0.012f);
        matrices.pop();

        handle(matrices, out, -0.027f, -0.012f);

        matrices.push();
        turnZ(matrices, 360f * rest * side); // ostrze kręci się na zawiasie
        blade(matrices, out);
        matrices.pop();

        matrices.pop();
    }

    private static void turnY(MatrixStack matrices, float degrees) {
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(degrees));
    }

    private static void turnZ(MatrixStack matrices, float degrees) {
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(degrees));
    }

    private static void blade(MatrixStack matrices, VertexConsumer out) {
        Matrix4f m = matrices.peek().getPositionMatrix();
        int color = 0xFF000000 | NEON[style];
        int edge = 0xFF000000 | EDGE[style];
        int dark = shade(color, 0.6f);
        float z = 0.009f;
        for (int i = 0; i < BLADE.length - 1; i++) {
            float[] a = BLADE[i];
            float[] b = BLADE[i + 1];
            quad(out, m, color, a[1], a[0], z, a[2], a[0], z, b[2], b[0], z, b[1], b[0], z); // przód
            quad(out, m, dark, a[1], a[0], -z, a[2], a[0], -z, b[2], b[0], -z, b[1], b[0], -z); // tył
            quad(out, m, dark, a[1], a[0], -z, a[1], a[0], z, b[1], b[0], z, b[1], b[0], -z); // grzbiet
            quad(out, m, edge, a[2], a[0], -z, a[2], a[0], z, b[2], b[0], z, b[2], b[0], -z); // ostra krawędź
            // jasna linia i neonowa poświata
            quad(out, m, edge, a[2] - 0.007f, a[0], z + 0.001f, a[2], a[0], z + 0.001f,
                    b[2], b[0], z + 0.001f, b[2] - 0.007f, b[0], z + 0.001f);
            int glow = 0x55000000 | (EDGE[style] == 0xB14CFF ? EDGE[style] : NEON[style]);
            quad(out, m, glow, a[1] - 0.016f, a[0], -z, a[1], a[0], -z, b[1], b[0], -z, b[1] - 0.016f, b[0], -z);
            quad(out, m, glow, a[2], a[0], -z, a[2] + 0.016f, a[0], -z, b[2] + 0.016f, b[0], -z, b[2], b[0], -z);
        }
    }

    // ciemna rękojeść z neonowym paskiem i śrubkami
    private static void handle(MatrixStack matrices, VertexConsumer out, float x, float bend) {
        Matrix4f m = matrices.peek().getPositionMatrix();
        box(out, m, x - 0.017f, -0.14f, x + 0.017f, 0.015f, 0.016f, 0xFF1A1A20);
        box(out, m, x + bend - 0.017f, -0.29f, x + bend + 0.017f, -0.14f, 0.016f, 0xFF1A1A20);
        int stripe = 0xFF000000 | (style == 3 ? EDGE[style] : NEON[style]);
        box(out, m, x - 0.005f, -0.135f, x + 0.005f, -0.035f, 0.018f, stripe);
        box(out, m, x + bend - 0.005f, -0.26f, x + bend + 0.005f, -0.155f, 0.018f, stripe);
        box(out, m, x - 0.006f, -0.012f, x + 0.006f, 0.000f, 0.020f, 0xFFE8E8F0);
        box(out, m, x + bend - 0.006f, -0.282f, x + bend + 0.006f, -0.270f, 0.020f, 0xFFE8E8F0);
    }

    private static void box(VertexConsumer out, Matrix4f m, float x1, float y1, float x2, float y2,
                            float z, int color) {
        int dark = shade(color, 0.6f);
        quad(out, m, color, x1, y1, z, x2, y1, z, x2, y2, z, x1, y2, z);
        quad(out, m, dark, x1, y1, -z, x2, y1, -z, x2, y2, -z, x1, y2, -z);
        quad(out, m, dark, x1, y1, -z, x1, y1, z, x1, y2, z, x1, y2, -z);
        quad(out, m, dark, x2, y1, -z, x2, y1, z, x2, y2, z, x2, y2, -z);
        quad(out, m, dark, x1, y2, -z, x2, y2, -z, x2, y2, z, x1, y2, z);
        quad(out, m, dark, x1, y1, -z, x2, y1, -z, x2, y1, z, x1, y1, z);
    }

    private static void quad(VertexConsumer out, Matrix4f m, int color,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4) {
        out.vertex(m, x1, y1, z1).color(color);
        out.vertex(m, x2, y2, z2).color(color);
        out.vertex(m, x3, y3, z3).color(color);
        out.vertex(m, x4, y4, z4).color(color);
    }

    private static int shade(int color, float f) {
        int r = (int) (((color >> 16) & 255) * f);
        int g = (int) (((color >> 8) & 255) * f);
        int b = (int) ((color & 255) * f);
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }
}
