package pl.wh1sk.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.item.ItemStack;

// mieniący się glow na przedmiocie w ręce, jak szkło w słońcu
public class Glow {
    public static boolean enabled = false;
    public static int style = 0;
    public static final String[] STYLES = {"Glow (zielono-żółty)", "Sapphire (niebiesko-fioletowy)",
            "Emerald (ciemno i jaśniej zielony)"};
    private static final int[][] COLORS = {
            {0x55FF55, 0xFFFF55},
            {0x2E6BFF, 0xA040FF},
            {0x0B5D2A, 0x2FA85A},
    };

    // zostaje puste, bo MenuScreen nadal to wywołuje
    public static void draw(DrawContext context, int x, int y, ItemStack stack) {
    }

    public static VertexConsumerProvider wrap(VertexConsumerProvider original, ItemStack stack) {
        if (!enabled || stack.isEmpty()) return original;

        return layer -> new Shimmer(original.getBuffer(layer));
    }

    // kolor w danym punkcie: przelewa się między dwoma odcieniami, a po nim sunie biały błysk
    private static int[] shimmer(int[] base, float x, float y) {
        double time = System.currentTimeMillis();
        double mix = (Math.sin(time / 450.0 + x * 7 - y * 5) + 1) / 2;
        double shine = Math.pow((Math.sin((x + y) * 9 - time / 220.0) + 1) / 2, 4);
        // co 2 sekundy krótki mocny rozbłysk, jak odbicie słońca
        double flash = Math.pow(Math.max(0, Math.sin(time / 320.0)), 24);
        double white = Math.min(1, shine + flash);

        int[] result = new int[3];
        for (int i = 0; i < 3; i++) {
            int shift = 16 - 8 * i;
            double tint = ((COLORS[style][0] >> shift) & 255) * (1 - mix)
                    + ((COLORS[style][1] >> shift) & 255) * mix;
            double colored = base[i] * 0.2 + tint * 0.8;
            result[i] = (int) Math.min(255, colored + (255 - colored) * white);
        }
        return result;
    }

    // przekazuje wierzchołki dalej i po drodze zmienia im kolor
    private static class Shimmer implements VertexConsumer {
        private final VertexConsumer target;
        private float x, y; // pozycja ostatniego wierzchołka

        Shimmer(VertexConsumer target) {
            this.target = target;
        }

        @Override
        public VertexConsumer vertex(float vx, float vy, float vz) {
            x = vx;
            y = vy;
            target.vertex(vx, vy, vz);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            int[] c = shimmer(new int[]{red, green, blue}, x, y);
            target.color(c[0], c[1], c[2], alpha);
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
            target.texture(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlay(int u, int v) {
            target.overlay(u, v);
            return this;
        }

        @Override
        public VertexConsumer light(int u, int v) {
            target.light(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float nx, float ny, float nz) {
            target.normal(nx, ny, nz);
            return this;
        }
    }
}
