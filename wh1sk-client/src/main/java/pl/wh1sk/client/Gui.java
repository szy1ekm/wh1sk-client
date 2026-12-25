package pl.wh1sk.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

// wygląd menu: cień, zaokrąglone rogi, podświetlanie i przełączniki
public class Gui {
    private static double mouseX;
    private static double mouseY;

    // pozycja myszy w układzie menu
    public static void mouse(double x, double y) {
        mouseX = x;
        mouseY = y;
    }

    public static void panel(DrawContext context, TextRenderer text, int w, int h,
                             int background, int accent, String title) {
        for (int i = 6; i > 0; i--) { // miękki cień
            round(context, -i, -i + 2, w + 2 * i, h + 2 * i, 0x14000000);
        }
        round(context, 0, 0, w, h, background);
        context.fillGradient(2, 2, w - 2, 22, accent, mix(accent, 0xFF000000, 0.45f));

        // ruszająca się, mieniąca linia pod tytułem
        long time = System.currentTimeMillis();
        for (int x = 2; x < w - 2; x += 2) {
            float wave = (float) (Math.sin(x / 25.0 - time / 350.0) + 1) / 2;
            context.fill(x, 22, Math.min(x + 2, w - 2), 24, mix(accent, 0xFFFFFFFF, wave));
        }

        context.drawText(text, title, (w - text.getWidth(title)) / 2, 8, readable(accent), !isLight(accent));
    }

    public static void button(DrawContext context, TextRenderer text, int x, int y, int w, int h,
                              int color, String label) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int fill = hover ? mix(color, 0xFFFFFFFF, 0.18f) : color;

        if (hover) round(context, x - 1, y - 1, w + 2, h + 2, 0xB0FFFFFF); // obwódka
        round(context, x, y, w, h, fill);
        context.fill(x + 2, y + 1, x + w - 2, y + 2, 0x30FFFFFF); // połysk u góry

        boolean on = label.endsWith(": ON");
        boolean off = label.endsWith(": OFF");
        int textY = y + (h - 8) / 2;
        boolean shadow = !isLight(fill);

        if (on || off) { // nazwa po lewej, przełącznik po prawej
            String name = label.substring(0, label.lastIndexOf(':'));
            context.drawText(text, name, x + 7, textY, readable(fill), shadow);
            int sx = x + w - 25;
            int sy = y + (h - 10) / 2;
            round(context, sx, sy, 20, 10, on ? 0xFF35C759 : 0xFF55555F);
            int knob = on ? sx + 11 : sx + 1;
            round(context, knob, sy + 1, 8, 8, 0xFFFFFFFF);
        } else {
            context.drawText(text, label, x + (w - text.getWidth(label)) / 2, textY, readable(fill), shadow);
        }
    }

    // prostokąt z zaokrąglonymi rogami
    private static void round(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x + 2, y, x + w - 2, y + 1, color);
        context.fill(x + 1, y + 1, x + w - 1, y + 2, color);
        context.fill(x, y + 2, x + w, y + h - 2, color);
        context.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        context.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    private static int mix(int a, int b, float t) {
        int result = a & 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = (a >> shift) & 0xFF;
            int to = (b >> shift) & 0xFF;
            result |= Math.round(from + (to - from) * t) << shift;
        }
        return result;
    }

    private static boolean isLight(int c) {
        return (((c >> 16) & 0xFF) * 3 + ((c >> 8) & 0xFF) * 6 + (c & 0xFF)) / 10 > 140;
    }

    private static int readable(int fill) {
        return isLight(fill) ? 0xFF101010 : 0xFFFFFFFF;
    }
}
