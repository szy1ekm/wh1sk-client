package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import pl.wh1sk.client.module.Module;
import pl.wh1sk.client.module.ModuleManager;

public class MenuScreen extends Screen {
    private static final String[] CATEGORIES = {"Main", "Game", "Visuals", "HUD"};
    private static final int GAME = 1;
    private static final int VISUALS = 2;
    private static final int TAB_WIDTH = 60;

    private static final String[] STATS = {"FPS", "Ping", "TPS"};
    private static final boolean[] statOn = new boolean[STATS.length];
    private static long sampleTime = 0;
    private static long sampleTicks = 0;
    private static float tps = -1;

    // rejestruje napisy na ekranie przy pierwszym otwarciu menu
    static {
        HudRenderCallback.EVENT.register((context, tickCounter) -> renderStats(context));
    }

    private static final String[] COLOR_NAMES = {"Czerwony", "Czarny", "Biały", "Różowy", "Niebieski"};
    // dla każdego koloru: tło, pasek/aktywny, przycisk, tekst
    private static final int[][] THEMES = {
            {0xE0200808, 0xFFC01818, 0xFF6A1010, 0xFFFFFFFF},
            {0xF0050505, 0xFF404040, 0xFF1C1C1C, 0xFFFFFFFF},
            {0xF0F4F4F4, 0xFFFFFFFF, 0xFFCFCFCF, 0xFF101010},
            {0xE0300A20, 0xFFE8489C, 0xFF8A2A5E, 0xFFFFFFFF},
            {0xE0081028, 0xFF1F5FD0, 0xFF12306A, 0xFFFFFFFF},
    };

    // zapamiętane do wyłączenia gry
    private static int color = 0;
    private static int selected = 0;
    private static float offsetX = 0;
    private static float offsetY = 0;

    private boolean colorsOpen = false;
    private boolean dragging = false;

    private static void renderStats(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.options.hudHidden) return;
        updateTps(client);
        int y = 5;
        for (int i = 0; i < STATS.length; i++) {
            if (!statOn[i]) continue;
            String value;
            if (i == 0) {
                value = String.valueOf(client.getCurrentFps());
            } else if (i == 1) {
                PlayerListEntry entry = client.getNetworkHandler() == null ? null
                        : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                value = entry == null ? "..." : entry.getLatency() + " ms";
            } else {
                value = tps < 0 ? "..." : String.format("~%.1f", tps);
            }
            context.drawTextWithShadow(client.textRenderer, STATS[i] + ": " + value, 5, y, 0xFFFFFFFF);
            y += 11;
        }
    }

    // przybliżone TPS: ile ticków świata minęło przez około 5 sekund
    private static void updateTps(MinecraftClient client) {
        long now = System.currentTimeMillis();
        long ticks = client.world.getTime();
        long passed = now - sampleTime;
        if (passed < 5000) return;
        if (passed < 7000 && ticks >= sampleTicks) {
            tps = Math.min(20f, (ticks - sampleTicks) * 1000f / passed);
        } else {
            tps = -1;
        }
        sampleTime = now;
        sampleTicks = ticks;
    }

    // równe odstępy, ostatnia kategoria dotyka prawej krawędzi
    private int tabX(int i) {
        int gap = (panelWidth() - CATEGORIES.length * TAB_WIDTH) / CATEGORIES.length;
        return panelWidth() - (CATEGORIES.length - i) * TAB_WIDTH - (CATEGORIES.length - 1 - i) * gap;
    }

    public MenuScreen() {
        super(Text.literal("MEDUZA CLIENT"));
    }

    // wielkość tekstu i przycisków (max 2x)
    private float scale() {
        return Math.min(2.0f, Math.min(width * 0.92f / 320, height * 0.9f / 180));
    }

    // okno zajmuje prawie cały ekran
    private int panelWidth() {
        return (int) (width * 0.92f / scale());
    }

    private int panelHeight() {
        return (int) (height * 0.9f / scale());
    }

    private float left() {
        float x = (width - panelWidth() * scale()) / 2 + offsetX;
        return Math.max(40 - panelWidth() * scale(), Math.min(x, width - 40));
    }

    private float top() {
        float y = (height - panelHeight() * scale()) / 2 + offsetY;
        return Math.max(0, Math.min(y, height - 22 * scale()));
    }

    private void box(DrawContext context, int x, int y, int w, int h, int fill, String label) {
        context.fill(x, y, x + w, y + h, fill);
        context.drawText(textRenderer, label, x + (w - textRenderer.getWidth(label)) / 2,
                y + (h - 8) / 2, THEMES[color][3], false);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        int[] theme = THEMES[color];
        int w = panelWidth();

        context.getMatrices().push();
        context.getMatrices().translate(left(), top(), 0);
        context.getMatrices().scale(scale(), scale(), 1);

        context.fill(0, 0, w, panelHeight(), theme[0]);
        box(context, 0, 0, w, 22, theme[1], title.getString());

        for (int i = 0; i < CATEGORIES.length; i++) {
            box(context, tabX(i), 27, TAB_WIDTH, 13, i == selected ? theme[1] : theme[2], CATEGORIES[i]);
        }

        int y = 46;
        if (selected == 0) {
            for (Module module : ModuleManager.MODULES) {
                String label = module.getName() + (module.isEnabled() ? ": ON" : ": OFF");
                box(context, 10, y, w - 20, 20, module.isEnabled() ? theme[1] : theme[2], label);
                y += 22;
            }
        }
        if (selected == GAME) {
            for (int i = 0; i < STATS.length; i++) {
                String label = STATS[i] + (statOn[i] ? ": ON" : ": OFF");
                box(context, 10, y + i * 22, w - 20, 20, statOn[i] ? theme[1] : theme[2], label);
            }
        }
        if (selected == VISUALS) {
            box(context, 10, y, w - 20, 20, theme[2], "Kolor: " + COLOR_NAMES[color]);
            if (colorsOpen) {
                for (int i = 0; i < COLOR_NAMES.length; i++) {
                    y += 22;
                    box(context, 24, y, w - 48, 20, i == color ? theme[1] : theme[2], COLOR_NAMES[i]);
                }
            }
        } else if (selected != GAME && (selected != 0 || ModuleManager.MODULES.isEmpty())) {
            context.drawText(textRenderer, "Brak modułów", (w - textRenderer.getWidth("Brak modułów")) / 2,
                    panelHeight() / 2, theme[3], false);
        }

        context.getMatrices().pop();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = (mouseX - left()) / scale();
        double my = (mouseY - top()) / scale();
        int w = panelWidth();

        if (button == 0 && inside(mx, my, 0, 0, w, 22)) {
            dragging = true;
            return true;
        }
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (button == 0 && inside(mx, my, tabX(i), 27, TAB_WIDTH, 13)) {
                selected = i;
                colorsOpen = false;
                return true;
            }
        }
        if (selected == 0) {
            int y = 46;
            for (Module module : ModuleManager.MODULES) {
                if (button == 0 && inside(mx, my, 10, y, w - 20, 20)) {
                    module.toggle();
                    return true;
                }
                y += 22;
            }
        }
        if (selected == GAME) {
            for (int i = 0; i < STATS.length; i++) {
                if (button == 0 && inside(mx, my, 10, 46 + i * 22, w - 20, 20)) {
                    statOn[i] = !statOn[i];
                    return true;
                }
            }
        }
        if (selected == VISUALS) {
            // prawy przycisk rozwija i zwija listę
            if (button == 1 && inside(mx, my, 10, 46, w - 20, 20)) {
                colorsOpen = !colorsOpen;
                return true;
            }
            if (button == 0 && colorsOpen) {
                for (int i = 0; i < COLOR_NAMES.length; i++) {
                    if (inside(mx, my, 24, 68 + i * 22, w - 48, 20)) {
                        color = i;
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging) {
            float x = left() + (float) deltaX;
            float y = top() + (float) deltaY;
            offsetX = x - (width - panelWidth() * scale()) / 2;
            offsetY = y - (height - panelHeight() * scale()) / 2;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (Wh1skClient.menuKey.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
