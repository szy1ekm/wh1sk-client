package pl.wh1sk.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import pl.wh1sk.client.module.Module;
import pl.wh1sk.client.module.ModuleManager;

public class MenuScreen extends Screen {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 180;
    private static final float SCALE = 2.0f; // powiększenie GUI

    // pozycja po przesunięciu (zapamiętana do wyłączenia gry)
    private static float offsetX = 0;
    private static float offsetY = 0;
    private boolean dragging = false;

    private static final String[] CATEGORIES = {"Main", "Game", "Visuals", "HUD"};
    private static int selected = 0;

    public MenuScreen() {
        super(Text.literal("MEDUZA CLIENT"));
    }

    // 2x, ale mniej, jeśli okno jest za małe
    private float scale() {
        return Math.min(SCALE, Math.min(width / (float) WIDTH, height / (float) HEIGHT));
    }

    private float left() {
        float x = (width - WIDTH * scale()) / 2 + offsetX;
        // kawałek okna zawsze zostaje na ekranie
        return Math.max(40 - WIDTH * scale(), Math.min(x, width - 40));
    }

    private float top() {
        float y = (height - HEIGHT * scale()) / 2 + offsetY;
        return Math.max(0, Math.min(y, height - 22 * scale()));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        double mx = (mouseX - left()) / scale();
        double my = (mouseY - top()) / scale();

        context.getMatrices().push();
        context.getMatrices().translate(left(), top(), 0);
        context.getMatrices().scale(scale(), scale(), 1);

        // tło i nagłówek
        context.fill(0, 0, WIDTH, HEIGHT, 0xE0200808);
        context.fill(0, 0, WIDTH, 22, 0xFFC01818);
        context.drawCenteredTextWithShadow(textRenderer, title, WIDTH / 2, 7, 0xFFFFFFFF);

        // kategorie obok siebie
        for (int i = 0; i < CATEGORIES.length; i++) {
            int cx = 8 + i * 56; // szerokość 50 + odstęp 6
            context.fill(cx, 27, cx + 50, 40, i == selected ? 0xFFE02828 : 0xFF6A1010);
            context.drawCenteredTextWithShadow(textRenderer, CATEGORIES[i], cx + 25, 30, 0xFFFFFFFF);
        }

        // moduły
        int y = 46;
        for (Module module : ModuleManager.MODULES) {
            if (selected != 0) break; // na razie moduły są tylko w Main
            boolean hover = mx >= 10 && mx < WIDTH - 10 && my >= y && my < y + 20;
            int color = module.isEnabled() ? 0xFFE02828 : (hover ? 0xFF5A1818 : 0xFF3A1010);
            context.fill(10, y, WIDTH - 10, y + 20, color);
            String label = module.getName() + (module.isEnabled() ? ": ON" : ": OFF");
            context.drawCenteredTextWithShadow(textRenderer, label, WIDTH / 2, y + 6, 0xFFFFFFFF);
            y += 22;
        }
        if (selected != 0 || ModuleManager.MODULES.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "Brak modułów", WIDTH / 2, HEIGHT / 2 + 10, 0xFFBB8888);
        }

        context.getMatrices().pop();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = (mouseX - left()) / scale();
        double my = (mouseY - top()) / scale();
        // złapanie za nagłówek
        if (button == 0 && mx >= 0 && mx < WIDTH && my >= 0 && my < 22) {
            dragging = true;
            return true;
        }
        // kliknięcie w kategorię
        for (int i = 0; i < CATEGORIES.length; i++) {
            int cx = 8 + i * 56;
            if (button == 0 && mx >= cx && mx < cx + 50 && my >= 27 && my < 40) {
                selected = i;
                return true;
            }
        }
        int y = 46;
        for (Module module : ModuleManager.MODULES) {
            if (selected != 0) break;
            if (button == 0 && mx >= 10 && mx < WIDTH - 10 && my >= y && my < y + 20) {
                module.toggle();
                return true;
            }
            y += 22;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging) {
            // liczone od faktycznej pozycji, żeby nie "uciekało" za krawędź
            float x = left() + (float) deltaX;
            float y = top() + (float) deltaY;
            offsetX = x - (width - WIDTH * scale()) / 2;
            offsetY = y - (height - HEIGHT * scale()) / 2;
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
