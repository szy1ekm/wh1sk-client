package pl.wh1sk.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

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

    // zmiana widoku uruchamia animację
    public static void view(String current) {
        if (!current.equals(view)) {
            view = current;
            viewStart = System.currentTimeMillis();
            ANIM.clear();
        }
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

        round(context, 0, 0, w, h, 12, (background & 0xFFFFFF) | 0xB0000000);
        // pasek tytułu: okrągły u góry, prosty na dole
        shape(context, 0, 0, w, 22, 11, accent, mix(accent, 0xFF000000, 0.45f), false);

        // ruszająca się, mieniąca linia pod tytułem
        long time = System.currentTimeMillis();
        for (int x = 2; x < w - 2; x += 2) {
            float wave = (float) (Math.sin(x / 25.0 - time / 350.0) + 1) / 2;
            context.fill(x, 22, Math.min(x + 2, w - 2), 24, mix(accent, 0xFFFFFFFF, wave));
        }

        Text heading = smooth(title);
        context.drawText(text, heading, (w - text.getWidth(heading)) / 2, 7, readable(accent), false);
    }

    public static void button(DrawContext context, TextRenderer text, int x, int y, int w, int h,
                              int color, String label) {
        long now = System.currentTimeMillis();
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

        boolean on = label.endsWith(": ON");
        boolean off = label.endsWith(": OFF");
        int textY = y + (h - 8) / 2;
        boolean row = y >= 40; // wiersz modułu, a nie kategoria

        if (row) {
            fill = fade(fill, 0.75f); // półprzezroczyste tło
        }
        round(context, x, y, w, h, 8, fill);

        int textColor = fade(readable(fill | 0xFF000000), p);
        Text styled = smooth(on || off ? label.substring(0, label.lastIndexOf(':')) : label);
        int textX = row ? x + 9 : x + (w - text.getWidth(styled)) / 2;
        context.drawText(text, styled, textX, textY, textColor, false);

        if (a[4] > 0.02f) { // niebieski pasek = włączone
            int bar = Math.round((h - 8) * a[4]);
            context.fill(x + w - 10, y + (h - bar) / 2, x + w - 8, y + (h + bar) / 2, fade(0xFF1E90FF, p));
        }
    }

    // gładka czcionka z assets/wh1sk/font
    private static final Identifier FONT = Identifier.of("wh1sk", "smooth");

    private static Text smooth(String value) {
        boolean loaded = MinecraftClient.getInstance().getResourceManager()
                .getResource(Identifier.of("wh1sk", "font/smooth.json")).isPresent();
        return loaded ? Text.literal(value).setStyle(Style.EMPTY.withFont(FONT)) : Text.literal(value);
    }

    // w pełni okrągłe końce
    private static void round(DrawContext context, int x, int y, int w, int h, int color) {
        shape(context, x, y, w, h, h / 2f, color, color, true);
    }

    private static void round(DrawContext context, int x, int y, int w, int h, int r, int color) {
        shape(context, x, y, w, h, r, color, color, true);
    }

    // rysuje w prawdziwych pikselach ekranu i wygładza brzegi
    private static void shape(DrawContext context, int x, int y, int w, int h, float r,
                              int top, int bottom, boolean roundBottom) {
        float f = (float) MinecraftClient.getInstance().getWindow().getScaleFactor()
                * context.getMatrices().peek().getPositionMatrix().m00();
        int width = Math.round(w * f);
        int height = Math.round(h * f);
        float radius = Math.min(r * f, Math.min(width / 2f, roundBottom ? height / 2f : height));

        context.getMatrices().push();
        context.getMatrices().translate((float) x, (float) y, 0f);
        context.getMatrices().scale(1 / f, 1 / f, 1f);
        for (int row = 0; row < height; row++) {
            int edge = roundBottom ? Math.min(row, height - 1 - row) : row;
            float d = radius - edge - 0.5f;
            float in = d <= 0 ? 0 : radius - (float) Math.sqrt(Math.max(0, radius * radius - d * d));
            int full = (int) Math.ceil(in);
            int color = top == bottom ? top : mix(top, bottom, (float) row / height);
            context.fill(full, row, width - full, row + 1, color);
            float part = full - in; // półprzezroczysty piksel na łuku
            if (part > 0.02f) {
                int soft = (Math.round((color >>> 24) * part) << 24) | (color & 0xFFFFFF);
                context.fill(full - 1, row, full, row + 1, soft);
                context.fill(width - full, row, width - full + 1, row + 1, soft);
            }
        }
        context.getMatrices().pop();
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
