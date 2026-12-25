package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.item.ItemStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import pl.wh1sk.client.module.Module;
import pl.wh1sk.client.module.ModuleManager;

public class MenuScreen extends Screen {
    private static final String[] CATEGORIES = {"Main", "Game", "Visuals", "HUD"};
    private static final int GAME = 1;
    private static final int VISUALS = 2;
    private static final int TAB_WIDTH = 60;
    private static final int HUD = 3;

    private static boolean inventoryOn = false;
    private static float invScale = 1.0f;
    private static int invX = 0; // przesunięcie od miejsca nad hotbarem
    private static int invY = 0;
    private boolean inventoryOpen = false;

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
        if (inventoryOn) drawInventory(context, client);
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

    // 3 rzędy ekwipunku (sloty 9-35) nad paskiem z itemami
    private static void drawInventory(DrawContext context, MinecraftClient client) {
        if (client.player == null) return;
        int screenW = context.getScaledWindowWidth();
        int screenH = context.getScaledWindowHeight();
        float x = (screenW - 162 * invScale) / 2 + invX;
        float y = screenH - 60 - 54 * invScale + invY;
        x = Math.max(0, Math.min(x, screenW - 162 * invScale));
        y = Math.max(0, Math.min(y, screenH - 54 * invScale));

        context.getMatrices().push();
        context.getMatrices().translate(x, y, 0);
        context.getMatrices().scale(invScale, invScale, 1);
        for (int i = 0; i < 27; i++) {
            int sx = (i % 9) * 18;
            int sy = (i / 9) * 18;
            context.fill(sx, sy, sx + 17, sy + 17, 0x90000000);
            ItemStack stack = client.player.getInventory().getStack(9 + i);
            context.drawItem(stack, sx, sy);
            context.drawStackOverlay(client.textRenderer, stack, sx, sy);
        }
        context.getMatrices().pop();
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
        if (selected == HUD) {
            box(context, 10, y, w - 20, 20, inventoryOn ? theme[1] : theme[2],
                    "Inventory" + (inventoryOn ? ": ON" : ": OFF"));
            if (inventoryOpen) {
                int half = (w - 24) / 2;
                int right = 14 + half;
                box(context, 10, 68, half, 20, theme[2], "Mniejsze (-)");
                box(context, right, 68, half, 20, theme[2], "Większe (+) " + Math.round(invScale * 100) + "%");
                box(context, 10, 90, half, 20, theme[2], "W lewo");
                box(context, right, 90, half, 20, theme[2], "W prawo");
                box(context, 10, 112, half, 20, theme[2], "W górę");
                box(context, right, 112, half, 20, theme[2], "W dół");
                box(context, 10, 134, w - 20, 20, theme[2], "Reset");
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
        } else if (selected != HUD && selected != GAME && (selected != 0 || ModuleManager.MODULES.isEmpty())) {
            context.drawText(textRenderer, "Brak modułów", (w - textRenderer.getWidth("Brak modułów")) / 2,
                    panelHeight() / 2, theme[3], false);
        }

        context.getMatrices().pop();

        // podgląd w czasie ustawiania
        if (selected == HUD && inventoryOpen && client != null) {
            drawInventory(context, client);
        }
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
        if (selected == HUD) {
            if (inside(mx, my, 10, 46, w - 20, 20)) {
                if (button == 0) inventoryOn = !inventoryOn;
                if (button == 1) inventoryOpen = !inventoryOpen;
                return true;
            }
            if (button == 0 && inventoryOpen) {
                int half = (w - 24) / 2;
                int right = 14 + half;
                if (inside(mx, my, 10, 68, half, 20)) invScale = Math.max(0.5f, invScale - 0.1f);
                else if (inside(mx, my, right, 68, half, 20)) invScale = Math.min(2.0f, invScale + 0.1f);
                else if (inside(mx, my, 10, 90, half, 20)) invX -= 10;
                else if (inside(mx, my, right, 90, half, 20)) invX += 10;
                else if (inside(mx, my, 10, 112, half, 20)) invY -= 10;
                else if (inside(mx, my, right, 112, half, 20)) invY += 10;
                else if (inside(mx, my, 10, 134, w - 20, 20)) {
                    invScale = 1.0f;
                    invX = 0;
                    invY = 0;
                } else return super.mouseClicked(mouseX, mouseY, button);
                return true;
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
