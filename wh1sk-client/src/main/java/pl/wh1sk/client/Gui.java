package pl.wh1sk.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.HashMap;
import java.util.Map;

// wygląd menu: cień, zaokrąglone rogi, podświetlanie i przełączniki
public class Gui {
    private static double mouseX;
    private static double mouseY;

    private static final Map<String, float[]> ANIM = new HashMap<>();
    private static long lastFrame;
    private static long openStart;
    private static long viewStart;
    private static String view = "";
    private static float step = 1;

    // 0..1, szybko na początku i łagodnie na końcu
    private static float ease(float t) {
        float u = 1 - Math.max(0, Math.min(1, t));
        return 1 - u * u * u;
    }

    // przezroczystość (minimum 5, bo tekst z zerem Minecraft rysuje w pełni)
    private static int fade(int color, float p) {
        int alpha = Math.max(5, Math.round((color >>> 24) * p));
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    // pozycja myszy w układzie menu
    public static void mouse(double x, double y) {
        mouseX = x;
        mouseY = y;
    }

    public static void panel(DrawContext context, TextRenderer text, int w, int h,
                             int background, int accent, String title) {
        long now = System.currentTimeMillis();
        if (now - lastFrame > 250) { // menu właśnie otwarte
            openStart = now;
            view = "";
            ANIM.clear();
        }
        step = Math.min(1f, (now - lastFrame) / 140f);
        lastFrame = now;
        // okno wjeżdża od dołu (MenuScreen robi potem pop)
        context.getMatrices().translate(0f, (1 - ease((now - openStart) / 450f)) * 24, 0f);

        for (int i = 6; i > 0; i--) { // miękki cień
            round(context, -i, -i + 2, w + 2 * i, h + 2 * i, 12 + i, 0x14000000);
        }
        round(context, 0, 0, w, h, 12, background);
        for (int row = 0; row < 22; row++) { // pasek tytułu z okrągłymi rogami
            int in = inset(row, 1000, 12);
            context.fill(in, row, w - in, row + 1, mix(accent, 0xFF000000, 0.45f * row / 22));
        }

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
        long now = System.currentTimeMillis();
        // pierwszy przycisk treści mówi, w którym widoku jesteśmy
        if (x == 10 && y == 46) {
            String current = label.split(":")[0].replaceAll("[0-9%]", "");
            if (!current.equals(view)) {
                view = current;
                viewStart = now;
                ANIM.clear();
            }
        }
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;

        // kolor i podświetlenie zmieniają się płynnie
        String key = x + "," + y;
        float[] a = ANIM.get(key);
        if (a == null) {
            a = new float[]{(color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF,
                    0, label.endsWith(": ON") ? 1 : 0};
            ANIM.put(key, a);
        }
        for (int i = 0; i < 3; i++) a[i] += (((color >> (16 - 8 * i)) & 0xFF) - a[i]) * step;
        a[3] += ((hover ? 1 : 0) - a[3]) * step;
        a[4] += ((label.endsWith(": ON") ? 1 : 0) - a[4]) * step;

        int base = (color & 0xFF000000) | (Math.round(a[0]) << 16) | (Math.round(a[1]) << 8) | Math.round(a[2]);
        int fill = mix(base, 0xFFFFFFFF, 0.18f * a[3]);

        // nowa kategoria: przyciski wsuwają się po kolei
        float p = y >= 40 ? ease((now - viewStart - (y - 46)) / 350f) : 1;
        x -= Math.round((1 - p) * 10);
        fill = fade(fill, p);

        if (a[3] > 0.05f) round(context, x - 1, y - 1, w + 2, h + 2, fade(0xB0FFFFFF, a[3] * p)); // obwódka
        round(context, x, y, w, h, fill);
        context.fill(x + h / 2, y + 1, x + w - h / 2, y + 2, fade(0x30FFFFFF, p)); // połysk u góry

        boolean on = label.endsWith(": ON");
        boolean off = label.endsWith(": OFF");
        int textY = y + (h - 8) / 2;
        boolean shadow = !isLight(fill);

        if (on || off) { // nazwa po lewej, przełącznik po prawej
            String name = label.substring(0, label.lastIndexOf(':'));
            context.drawText(text, name, x + 7, textY, fade(readable(fill), p), shadow);
            int sx = x + w - 25;
            int sy = y + (h - 10) / 2;
            round(context, sx, sy, 20, 10, fade(mix(0xFF55555F, 0xFF35C759, a[4]), p));
            int knob = sx + 1 + Math.round(10 * a[4]);
            round(context, knob, sy + 1, 8, 8, fade(0xFFFFFFFF, p));
        } else {
            context.drawText(text, label, x + (w - text.getWidth(label)) / 2, textY, fade(readable(fill), p), shadow);
        }
    }

    // w pełni okrągłe końce
    private static void round(DrawContext context, int x, int y, int w, int h, int color) {
        round(context, x, y, w, h, h / 2, color);
    }

    // prostokąt z rogami o promieniu r, rysowany linijka po linijce
    private static void round(DrawContext context, int x, int y, int w, int h, int r, int color) {
        for (int row = 0; row < h; row++) {
            int in = inset(row, h, r);
            context.fill(x + in, y + row, x + w - in, y + row + 1, color);
        }
    }

    // o ile skrócić linijkę, żeby róg był okrągły
    private static int inset(int row, int h, int r) {
        double d = r - Math.min(row, h - 1 - row) - 0.5;
        return d <= 0 ? 0 : (int) Math.round(r - Math.sqrt(r * r - d * d));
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
