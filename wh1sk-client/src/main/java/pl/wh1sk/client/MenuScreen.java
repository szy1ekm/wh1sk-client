package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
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

    // elementy HUD z własnym rozmiarem i pozycją
    private static class HudItem {
        final String name;
        boolean on = false;
        float scale = 1.0f;
        float x = 0; // przesunięcie od domyślnego miejsca
        float y = 0;

        HudItem(String name) {
            this.name = name;
        }
    }

    private static final HudItem INVENTORY = new HudItem("Inventory");
    private static final HudItem POTIONS = new HudItem("Potions");
    private static final HudItem ARMOR = new HudItem("Armor");
    private static final EquipmentSlot[] ARMOR_SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private HudItem editing = null; // otwarte ustawienia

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
        if (INVENTORY.on) drawInventory(context, client);
        if (POTIONS.on) drawPotions(context, client, false);
        if (ARMOR.on) drawArmor(context, client, false);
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

    // ustawia pozycję i skalę elementu; po rysowaniu trzeba zrobić pop()
    private static void place(DrawContext context, HudItem e, float baseX, float baseY, int w, int h) {
        float maxX = Math.max(0, context.getScaledWindowWidth() - w * e.scale);
        float maxY = Math.max(0, context.getScaledWindowHeight() - h * e.scale);
        float x = Math.max(0, Math.min(baseX + e.x, maxX));
        float y = Math.max(0, Math.min(baseY + e.y, maxY));
        e.x = x - baseX; // żeby pozycja nie uciekała poza ekran
        e.y = y - baseY;

        context.getMatrices().push();
        context.getMatrices().translate(x, y, 0);
        context.getMatrices().scale(e.scale, e.scale, 1);
    }

    // 3 rzędy ekwipunku (sloty 9-35) nad paskiem z itemami
    private static void drawInventory(DrawContext context, MinecraftClient client) {
        if (client.player == null) return;
        HudItem e = INVENTORY;
        place(context, e, (context.getScaledWindowWidth() - 162 * e.scale) / 2,
                context.getScaledWindowHeight() - 60 - 54 * e.scale, 162, 54);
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

    // aktywne efekty: nazwa, poziom i czas
    private static void drawPotions(DrawContext context, MinecraftClient client, boolean preview) {
        if (client.player == null) return;
        java.util.List<String> lines = new java.util.ArrayList<>();
        for (StatusEffectInstance effect : client.player.getStatusEffects()) {
            int seconds = effect.getDuration() / 20;
            String time = effect.isInfinite() ? "∞" : String.format("%d:%02d", seconds / 60, seconds % 60);
            lines.add(effect.getEffectType().value().getName().getString()
                    + " " + (effect.getAmplifier() + 1) + "  " + time);
        }
        if (lines.isEmpty()) {
            if (!preview) return;
            lines.add("Brak efektów");
        }
        int w = 0;
        for (String line : lines) w = Math.max(w, client.textRenderer.getWidth(line));
        // domyślnie w prawym górnym rogu
        place(context, POTIONS, context.getScaledWindowWidth() - w * POTIONS.scale - 5, 5, w, lines.size() * 11);
        for (int i = 0; i < lines.size(); i++) {
            context.drawTextWithShadow(client.textRenderer, lines.get(i), 0, i * 11, 0xFFFFFFFF);
        }
        context.getMatrices().pop();
    }

    // założona zbroja i ile wytrzymałości zostało
    private static void drawArmor(DrawContext context, MinecraftClient client, boolean preview) {
        if (client.player == null) return;
        java.util.List<ItemStack> armor = new java.util.ArrayList<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = client.player.getEquippedStack(slot);
            if (!stack.isEmpty()) armor.add(stack);
        }
        if (armor.isEmpty() && !preview) return;
        int w = 90;
        int h = Math.max(1, armor.size()) * 18;
        // domyślnie po lewej na środku
        place(context, ARMOR, 5, (context.getScaledWindowHeight() - h * ARMOR.scale) / 2, w, h);
        if (armor.isEmpty()) {
            context.drawTextWithShadow(client.textRenderer, "Brak zbroi", 0, 5, 0xFFFFFFFF);
        }
        for (int i = 0; i < armor.size(); i++) {
            ItemStack stack = armor.get(i);
            context.drawItem(stack, 0, i * 18);
            context.drawStackOverlay(client.textRenderer, stack, 0, i * 18);
            if (stack.isDamageable()) {
                int left = stack.getMaxDamage() - stack.getDamage();
                int percent = left * 100 / stack.getMaxDamage();
                int textColor = percent > 50 ? 0xFF55FF55 : percent > 20 ? 0xFFFFFF55 : 0xFFFF5555;
                context.drawTextWithShadow(client.textRenderer, left + " (" + percent + "%)",
                        20, i * 18 + 5, textColor);
            }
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
        if (editing != null) {
            int half = (w - 24) / 2;
            int right = 14 + half;
            box(context, 10, 46, w - 20, 20, theme[1], "< Wróć (" + editing.name + ")");
            box(context, 10, 68, half, 20, theme[2], "Mniejsze (-)");
            box(context, right, 68, half, 20, theme[2], "Większe (+) " + Math.round(editing.scale * 100) + "%");
            box(context, 10, 90, half, 20, theme[2], "W lewo");
            box(context, right, 90, half, 20, theme[2], "W prawo");
            box(context, 10, 112, half, 20, theme[2], "W górę");
            box(context, right, 112, half, 20, theme[2], "W dół");
            box(context, 10, 134, w - 20, 20, theme[2], "Reset");
        } else if (selected == 0) {
            for (Module module : ModuleManager.MODULES) {
                String label = module.getName() + (module.isEnabled() ? ": ON" : ": OFF");
                box(context, 10, y, w - 20, 20, module.isEnabled() ? theme[1] : theme[2], label);
                y += 22;
            }
            if (ModuleManager.MODULES.isEmpty()) {
                context.drawText(textRenderer, "Brak modułów", (w - textRenderer.getWidth("Brak modułów")) / 2,
                        panelHeight() / 2, theme[3], false);
            }
        } else if (selected == GAME) {
            for (int i = 0; i < STATS.length; i++) {
                String label = STATS[i] + (statOn[i] ? ": ON" : ": OFF");
                box(context, 10, y, w - 20, 20, statOn[i] ? theme[1] : theme[2], label);
                y += 22;
            }
            toggleBox(context, POTIONS, y, w);
            toggleBox(context, ARMOR, y + 22, w);
        } else if (selected == HUD) {
            toggleBox(context, INVENTORY, y, w);
        } else if (selected == VISUALS) {
            box(context, 10, y, w - 20, 20, theme[2], "Kolor: " + COLOR_NAMES[color]);
            if (colorsOpen) {
                for (int i = 0; i < COLOR_NAMES.length; i++) {
                    y += 22;
                    box(context, 24, y, w - 48, 20, i == color ? theme[1] : theme[2], COLOR_NAMES[i]);
                }
            }
        }

        context.getMatrices().pop();

        // podgląd w czasie ustawiania
        if (editing != null && client != null) {
            if (editing == INVENTORY) drawInventory(context, client);
            if (editing == POTIONS) drawPotions(context, client, true);
            if (editing == ARMOR) drawArmor(context, client, true);
        }
    }

    private void toggleBox(DrawContext context, HudItem e, int y, int w) {
        box(context, 10, y, w - 20, 20, e.on ? THEMES[color][1] : THEMES[color][2],
                e.name + (e.on ? ": ON" : ": OFF"));
    }

    // lewy przycisk włącza, prawy otwiera ustawienia
    private boolean clickItem(HudItem e, double mx, double my, int y, int button) {
        if (!inside(mx, my, 10, y, panelWidth() - 20, 20)) return false;
        if (button == 0) e.on = !e.on;
        if (button == 1) editing = e;
        return true;
    }

    private boolean clickSettings(double mx, double my) {
        int w = panelWidth();
        int half = (w - 24) / 2;
        int right = 14 + half;
        HudItem e = editing;
        if (inside(mx, my, 10, 46, w - 20, 20)) editing = null;
        else if (inside(mx, my, 10, 68, half, 20)) e.scale = Math.max(0.5f, e.scale - 0.1f);
        else if (inside(mx, my, right, 68, half, 20)) e.scale = Math.min(2.0f, e.scale + 0.1f);
        else if (inside(mx, my, 10, 90, half, 20)) e.x -= 10;
        else if (inside(mx, my, right, 90, half, 20)) e.x += 10;
        else if (inside(mx, my, 10, 112, half, 20)) e.y -= 10;
        else if (inside(mx, my, right, 112, half, 20)) e.y += 10;
        else if (inside(mx, my, 10, 134, w - 20, 20)) {
            e.scale = 1.0f;
            e.x = 0;
            e.y = 0;
        } else return false;
        return true;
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
                editing = null;
                return true;
            }
        }
        if (editing != null) {
            if (button == 0 && clickSettings(mx, my)) return true;
            return super.mouseClicked(mouseX, mouseY, button);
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
        if (selected == GAME) {
            if (clickItem(POTIONS, mx, my, 112, button)) return true;
            if (clickItem(ARMOR, mx, my, 134, button)) return true;
        }
        if (selected == HUD && clickItem(INVENTORY, mx, my, 46, button)) return true;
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
