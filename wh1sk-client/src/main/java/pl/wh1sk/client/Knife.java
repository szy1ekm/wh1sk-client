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

    public static int inspectKey = 70; // GLFW: klawisz F

    // zwykłe trzymanie (dla prawej ręki) - zmień te liczby, jeśli nóż leży źle
    private static final float HOLD_X = 0.02f;     // + w prawo
    private static final float HOLD_Y = 0.15f;     // + w górę
    private static final float HOLD_TILT = -55f;   // pochylenie ostrza do przodu
    private static final float HOLD_LEAN = 22f;    // przechył do środka ekranu
    private static final float HOLD_TURN = -30f;   // ile widać bok ostrza

    // ostrze: wysokość, lewa (ostra) i prawa krawędź
    private static final float[][] BLADE = {
            {0.000f, -0.022f, 0.022f}, {0.060f, -0.025f, 0.027f}, {0.120f, -0.033f, 0.036f},
            {0.175f, -0.035f, 0.052f}, {0.225f, -0.028f, 0.066f}, {0.270f, -0.010f, 0.074f},
            {0.310f, 0.018f, 0.079f}, {0.345f, 0.056f, 0.081f}, {0.362f, 0.080f, 0.082f}};

    private static final long SPIN_MS = 800;
    private static final long INSPECT_MS = 2600;
    private static final Item[] last = new Item[2];
    private static final long[] lastDraw = new long[2];
    private static final long[] start = new long[2];
    private static long inspectStart = 0;

    public static void inspect() {
        long now = System.currentTimeMillis();
        // ponowne naciśnięcie w trakcie nie zaczyna od nowa (bez przeskoku)
        if (enabled && now - inspectStart >= INSPECT_MS) inspectStart = now;
    }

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
        if (stack.getItem() != last[hand] || now - lastDraw[hand] > 200) { // wyciągnięcie
            start[hand] = now;
            inspectStart = 0;
        }
        last[hand] = stack.getItem();
        lastDraw[hand] = now;

        float t = Math.min(1f, (now - start[hand]) / (float) SPIN_MS);
        float rest = (1 - t) * (1 - t) * (1 - t); // 1 na początku, 0 na końcu
        float side = left ? -1f : 1f;

        // oglądanie: płynne wejście i wyjście
        float i = (now - inspectStart) / (float) INSPECT_MS;
        float look = i < 1 ? smooth(Math.min(i, 1 - i) / 0.22f) : 0;
        // 0 = zwykłe trzymanie, 1 = rozłożony wygląd
        float open = i < 1 ? smooth(Math.min(i, 1 - i) / 0.18f) : 0;
        float flip = i > 0.55f && i < 0.82f ? smooth((i - 0.55f) / 0.27f) : 0;

        VertexConsumer out = buffers.getBuffer(RenderLayer.getDebugQuads());

        matrices.push();
        // przejście: zwykłe trzymanie -> wygląd przy oglądaniu
        matrices.translate(mix(HOLD_X * side, -0.30f * look * side, open),
                mix(HOLD_Y, 0.14f + 0.10f * look, open), 0.05f * look);
        matrices.scale(1.65f, 1.65f, 1.65f); // wielkość noża
        turnY(matrices, mix(HOLD_TURN * side,
                -18f * side + (float) Math.sin(i * Math.PI * 2.4) * 65f * look * side, open));
        turnZ(matrices, mix(HOLD_LEAN * side, -32f * side + 55f * look * side, open));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mix(HOLD_TILT, 0f, open)));
        // obrót przy wyciąganiu, wokół środka noża
        matrices.translate(0f, -0.08f, 0f);
        turnZ(matrices, -720f * rest * side);
        matrices.translate(0f, 0.08f, 0f);

        // lewa rękojeść, rozłożona szerzej (robi salto przy oglądaniu)
        matrices.push();
        // przy trzymaniu rękojeści są złożone razem
        matrices.translate(-0.018f * side * open, 0f, mix(0.017f, 0.004f, open));
        turnZ(matrices, (-40f * open - 360f * flip) * side + (float) Math.sin(t * Math.PI * 3) * 140f * (1 - t) * side);
        handle(matrices, out, -0.040f * side);
        matrices.pop();

        // prawa rękojeść
        matrices.push();
        matrices.translate(0.018f * side * open, 0f, mix(-0.017f, -0.004f, open));
        turnZ(matrices, 12f * side * open);
        handle(matrices, out, -0.045f * side);
        matrices.pop();

        matrices.push();
        turnZ(matrices, 360f * rest * side); // ostrze kręci się na zawiasie
        matrices.scale(side, 1f, 1f);
        blade(matrices, out);
        matrices.pop();

        matrices.pop();
    }

    private static float mix(float from, float to, float t) {
        return from + (to - from) * t;
    }

    private static float smooth(float x) {
        float v = Math.max(0f, Math.min(1f, x));
        return v * v * (3 - 2 * v);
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
        float z = 0.008f;
        for (int i = 0; i < BLADE.length - 1; i++) {
            float[] a = BLADE[i];
            float[] b = BLADE[i + 1];
            float ma = a[1] + (a[2] - a[1]) * 0.55f;
            float mb = b[1] + (b[2] - b[1]) * 0.55f;
            for (float face : new float[]{z, -z}) {
                strip(out, m, color, a[0], a[1], ma, b[0], b[1], mb, face);
                strip(out, m, shade(color, 0.78f), a[0], ma, a[2], b[0], mb, b[2], face);
                // jasna linia wzdłuż ostrej krawędzi
                strip(out, m, edge, a[0], a[1], a[1] + 0.006f, b[0], b[1], b[1] + 0.006f, face * 1.1f);
                if (i >= 1 && i <= 4) { // rowek
                    strip(out, m, shade(color, 0.55f), a[0], ma - 0.002f, ma + 0.003f,
                            b[0], mb - 0.002f, mb + 0.003f, face * 1.15f);
                }
            }
            quad(out, m, edge, a[1], a[0], -z, a[1], a[0], z, b[1], b[0], z, b[1], b[0], -z);
            quad(out, m, shade(color, 0.6f), a[2], a[0], -z, a[2], a[0], z, b[2], b[0], z, b[2], b[0], -z);
            int glow = 0x38000000 | (style == 3 ? EDGE[style] : NEON[style]);
            strip(out, m, glow, a[0], a[1] - 0.012f, a[1], b[0], b[1] - 0.012f, b[1], -z);
            strip(out, m, glow, a[0], a[2], a[2] + 0.012f, b[0], b[2], b[2] + 0.012f, -z);
        }
        // mały jelec z boku
        quad(out, m, color, -0.020f, 0.022f, z, -0.060f, 0.014f, z, -0.062f, -0.002f, z, -0.020f, 0.004f, z);
    }

    // czarna wygięta rękojeść z długim zaokrąglonym paskiem i śrubkami
    private static void handle(MatrixStack matrices, VertexConsumer out, float bend) {
        Matrix4f m = matrices.peek().getPositionMatrix();
        int body = 0xFF121217;
        int inlay = 0xFF000000 | (style == 3 ? EDGE[style] : NEON[style]);
        int parts = 12;
        float length = 0.32f;
        float half = 0.024f;
        float z = 0.015f;
        for (int i = 0; i < parts; i++) {
            float ta = i / (float) parts;
            float tb = (i + 1) / (float) parts;
            float ya = 0.012f - length * ta;
            float yb = 0.012f - length * tb;
            float xa = bend * ta * ta;
            float xb = bend * tb * tb;
            for (float face : new float[]{z, -z}) {
                strip(out, m, body, ya, xa - half, xa + half, yb, xb - half, xb + half, face);
                if (i >= 3 && i <= 9) {
                    strip(out, m, inlay, ya, xa - 0.009f, xa + 0.009f, yb, xb - 0.009f, xb + 0.009f, face * 1.1f);
                }
            }
            quad(out, m, 0xFF2C2C36, xa - half, ya, -z, xa - half, ya, z, xb - half, yb, z, xb - half, yb, -z);
            quad(out, m, 0xFF2C2C36, xa + half, ya, -z, xa + half, ya, z, xb + half, yb, z, xb + half, yb, -z);
        }
        // zaokrąglone końce paska i rękojeści
        for (float at : new float[]{3f / parts, 10f / parts}) {
            diamond(out, m, inlay, bend * at * at, 0.012f - length * at, 0.009f, z * 1.12f);
        }
        float endX = bend;
        float endY = 0.012f - length;
        diamond(out, m, body, endX, endY, half, z);
        diamond(out, m, body, 0f, 0.012f, half, z);
        screw(out, m, 0f, 0.008f, z * 1.25f);
        screw(out, m, bend * 0.94f * 0.94f, 0.012f - length * 0.94f, z * 1.25f);
    }

    private static void strip(VertexConsumer out, Matrix4f m, int color, float y0, float l0, float r0,
                              float y1, float l1, float r1, float z) {
        quad(out, m, color, l0, y0, z, r0, y0, z, r1, y1, z, l1, y1, z);
    }

    private static void diamond(VertexConsumer out, Matrix4f m, int color, float x, float y, float r, float z) {
        quad(out, m, color, x - r, y, z, x, y - r, z, x + r, y, z, x, y + r, z);
    }

    private static void screw(VertexConsumer out, Matrix4f m, float x, float y, float z) {
        diamond(out, m, 0xFF55555F, x, y, 0.014f, z);
        diamond(out, m, 0xFFF4F4FA, x, y, 0.009f, z + 0.001f);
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
