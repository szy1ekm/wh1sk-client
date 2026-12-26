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
            {0.000f, -0.022f, 0.022f}, {0.040f, -0.034f, 0.024f}, {0.100f, -0.033f, 0.036f},
            {0.180f, -0.035f, 0.050f}, {0.250f, -0.036f, 0.066f}, {0.310f, -0.027f, 0.078f},
            {0.370f, -0.002f, 0.086f}, {0.420f, 0.035f, 0.090f}, {0.465f, 0.086f, 0.092f}};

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
        matrices.translate(0f, 0.10f, 0f);
        matrices.scale(1.45f, 1.45f, 1.45f); // wielkość noża
        turnY(matrices, -20f * side);
        turnZ(matrices, 28f * side);
        // obrót całego noża wokół środka rękojeści
        matrices.translate(0f, -0.12f, 0f);
        turnZ(matrices, -720f * rest * side);
        matrices.translate(0f, 0.12f, 0f);

        // druga rękojeść otwiera się i zamyka
        matrices.push();
        turnZ(matrices, (float) Math.sin(t * Math.PI * 3) * 150f * (1 - t) * side);
        handle(matrices, out, 1f);
        matrices.pop();

        handle(matrices, out, -1f);

        matrices.push();
        turnZ(matrices, 360f * rest * side); // ostrze kręci się na zawiasie
        matrices.scale(0.75f, 0.75f, 1f); // samo ostrze mniejsze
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
        int dark = shade(color, 0.55f);
        int light = blend(color, edge, 0.45f);
        float z = 0.008f;
        for (int i = 0; i < BLADE.length - 1; i++) {
            float[] a = BLADE[i];
            float[] b = BLADE[i + 1];
            float ma = a[1] + (a[2] - a[1]) * 0.45f; // linia szlifu
            float mb = b[1] + (b[2] - b[1]) * 0.45f;
            for (float face : new float[]{z, -z}) {
                strip(out, m, shade(color, 0.7f), a[0], a[1], ma, b[0], b[1], mb, face); // płaz
                strip(out, m, color, a[0], ma, a[2] - 0.008f, b[0], mb, b[2] - 0.008f, face); // szlif
                strip(out, m, edge, a[0], a[2] - 0.008f, a[2], b[0], b[2] - 0.008f, b[2], face); // ostrze
                strip(out, m, light, a[0], ma - 0.002f, ma + 0.002f, b[0], mb - 0.002f, mb + 0.002f,
                        face * 1.06f);
            }
            // boki
            quad(out, m, dark, a[1], a[0], -z, a[1], a[0], z, b[1], b[0], z, b[1], b[0], -z);
            quad(out, m, edge, a[2], a[0], -z, a[2], a[0], z, b[2], b[0], z, b[2], b[0], -z);
            // neonowa poświata
            int glow = 0x50000000 | (style == 3 ? EDGE[style] : NEON[style]);
            strip(out, m, glow, a[0], a[1] - 0.014f, a[1], b[0], b[1] - 0.014f, b[1], -z);
            strip(out, m, glow, a[0], a[2], a[2] + 0.014f, b[0], b[2], b[2] + 0.014f, -z);
        }
        // wzór: ukośne smugi na płazie
        for (int i = 0; i < 6; i++) {
            float y = 0.055f + i * 0.047f;
            float x = -0.022f + i * i * 0.0016f;
            quad(out, m, light, x, y, z + 0.0012f, x + 0.007f, y - 0.004f, z + 0.0012f,
                    x + 0.040f, y + 0.035f, z + 0.0012f, x + 0.033f, y + 0.041f, z + 0.0012f);
        }
        // ząbki na grzbiecie
        for (int i = 0; i < 5; i++) {
            float y = 0.045f + i * 0.014f;
            quad(out, m, edge, -0.033f, y, z, -0.046f, y + 0.008f, z, -0.033f, y + 0.011f, z,
                    -0.030f, y + 0.005f, z);
        }
        // kolec pod ostrzem i śruba
        quad(out, m, color, 0.020f, 0.012f, z, 0.052f, -0.004f, z, 0.050f, -0.040f, z, 0.034f, -0.012f, z);
        screw(out, m, 0f, 0.012f, z + 0.002f);
    }

    // wygięta rękojeść z wkładkami, otworami i śrubami
    private static void handle(MatrixStack matrices, VertexConsumer out, float dir) {
        Matrix4f m = matrices.peek().getPositionMatrix();
        int body = 0xFF17171D;
        int rim = 0xFF3A3A46;
        int inlay = 0xFF000000 | (style == 3 ? EDGE[style] : NEON[style]);
        int parts = 10;
        float length = 0.32f;
        for (int i = 0; i < parts; i++) {
            float y0 = 0.015f - length * i / parts;
            float y1 = 0.015f - length * (i + 1) / parts;
            float x0 = center(dir, i / (float) parts);
            float x1 = center(dir, (i + 1) / (float) parts);
            for (float face : new float[]{0.015f, -0.015f}) {
                strip(out, m, body, y0, x0 - 0.021f, x0 + 0.021f, y1, x1 - 0.021f, x1 + 0.021f, face);
                float edgeFace = face * 1.05f;
                strip(out, m, rim, y0, x0 - 0.021f, x0 - 0.016f, y1, x1 - 0.021f, x1 - 0.016f, edgeFace);
                strip(out, m, rim, y0, x0 + 0.016f, x0 + 0.021f, y1, x1 + 0.016f, x1 + 0.021f, edgeFace);
                if (i == 1 || i == 2 || i == 4 || i == 5 || i == 6) { // dwie wkładki
                    strip(out, m, inlay, y0, x0 - 0.009f, x0 + 0.009f, y1, x1 - 0.009f, x1 + 0.009f, edgeFace);
                    strip(out, m, shade(inlay, 0.6f), y0, x0 + 0.003f, x0 + 0.009f,
                            y1, x1 + 0.003f, x1 + 0.009f, face * 1.1f);
                }
            }
            quad(out, m, rim, x0 - 0.021f, y0, -0.015f, x0 - 0.021f, y0, 0.015f,
                    x1 - 0.021f, y1, 0.015f, x1 - 0.021f, y1, -0.015f);
            quad(out, m, rim, x0 + 0.021f, y0, -0.015f, x0 + 0.021f, y0, 0.015f,
                    x1 + 0.021f, y1, 0.015f, x1 + 0.021f, y1, -0.015f);
        }
        // otwory
        for (float at : new float[]{0.74f, 0.82f, 0.90f}) {
            float x = center(dir, at);
            float y = 0.015f - length * at;
            diamond(out, m, rim, x, y, 0.0090f, 0.0170f);
            diamond(out, m, 0xFF000000, x, y, 0.0058f, 0.0178f);
        }
        screw(out, m, center(dir, 0.04f), 0.002f, 0.018f);
        screw(out, m, center(dir, 0.96f), 0.015f - length * 0.96f, 0.018f);
        if (dir < 0) { // zatrzask na końcu
            float x = center(dir, 1f);
            box(out, m, x - 0.004f, -0.345f, x + 0.004f, -0.305f, 0.006f, 0xFF9A9AA8);
            box(out, m, x - 0.013f, -0.353f, x + 0.013f, -0.343f, 0.008f, 0xFFD6D6E0);
        }
    }

    // środek rękojeści: rozchodzi się i łagodnie wygina
    private static float center(float dir, float t) {
        return dir * 0.023f + 0.075f * t * t;
    }

    private static void strip(VertexConsumer out, Matrix4f m, int color, float y0, float l0, float r0,
                              float y1, float l1, float r1, float z) {
        quad(out, m, color, l0, y0, z, r0, y0, z, r1, y1, z, l1, y1, z);
    }

    private static void diamond(VertexConsumer out, Matrix4f m, int color, float x, float y, float r, float z) {
        quad(out, m, color, x - r, y, z, x, y - r, z, x + r, y, z, x, y + r, z);
    }

    private static void screw(VertexConsumer out, Matrix4f m, float x, float y, float z) {
        diamond(out, m, 0xFFE8E8F0, x, y, 0.010f, z);
        diamond(out, m, 0xFF55555F, x, y, 0.004f, z + 0.001f);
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

    private static int blend(int a, int b, float t) {
        int result = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = (a >> shift) & 255;
            int to = (b >> shift) & 255;
            result |= (int) (from + (to - from) * t) << shift;
        }
        return result;
    }

    private static int shade(int color, float f) {
        int r = (int) (((color >> 16) & 255) * f);
        int g = (int) (((color >> 8) & 255) * f);
        int b = (int) ((color & 255) * f);
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }
}
