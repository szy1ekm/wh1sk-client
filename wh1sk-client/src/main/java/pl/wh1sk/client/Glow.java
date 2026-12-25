package pl.wh1sk.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

// pulsujące podświetlenie pod itemami w slotach
public class Glow {
    public static boolean enabled = false;
    public static int style = 0;
    public static final String[] STYLES = {"Glow (zielono-żółty)", "Sapphire (niebiesko-fioletowy)",
            "Emerald (ciemno i jaśniej zielony)"};
    // dla każdego stylu: kolor u góry i na dole
    private static final int[][] COLORS = {
            {0x55FF55, 0xFFFF55},
            {0x2E6BFF, 0xA040FF},
            {0x0B5D2A, 0x2FA85A},
    };

    public static void draw(DrawContext context, int x, int y, ItemStack stack) {
        if (!enabled || stack.isEmpty()) return;
        double wave = (Math.sin(System.currentTimeMillis() / 300.0) + 1) / 2; // 0..1
        int alpha = (int) (110 + 110 * wave) << 24;
        context.fillGradient(x, y, x + 16, y + 16, alpha | COLORS[style][0], alpha | COLORS[style][1]);
    }
}
