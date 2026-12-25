package pl.wh1sk.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import pl.wh1sk.client.module.Module;
import pl.wh1sk.client.module.ModuleManager;

public class MenuScreen extends Screen {
    private static final int WIDTH = 220;
    private static final int HEIGHT = 180;
    private static final float SCALE = 2.0f; // powiększenie GUI

    public MenuScreen() {
        super(Text.literal("MEDUZA CLIENT"));
    }

    // 2x, ale mniej, jeśli okno jest za małe
    private float scale() {
        return Math.min(SCALE, Math.min(width / (float) WIDTH, height / (float) HEIGHT));
    }

    private float left() {
        return (width - WIDTH * scale()) / 2;
    }

    private float top() {
        return (height - HEIGHT * scale()) / 2;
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

        // kategoria
        context.fill(10, 27, WIDTH - 10, 41, 0xFF7A1010);
        context.drawCenteredTextWithShadow(textRenderer, "Ogólne", WIDTH / 2, 30, 0xFFFFFFFF);

        // moduły
        int y = 46;
        for (Module module : ModuleManager.MODULES) {
            boolean hover = mx >= 10 && mx < WIDTH - 10 && my >= y && my < y + 20;
            int color = module.isEnabled() ? 0xFFE02828 : (hover ? 0xFF5A1818 : 0xFF3A1010);
            context.fill(10, y, WIDTH - 10, y + 20, color);
            String label = module.getName() + (module.isEnabled() ? ": ON" : ": OFF");
            context.drawCenteredTextWithShadow(textRenderer, label, WIDTH / 2, y + 6, 0xFFFFFFFF);
            y += 22;
        }
        if (ModuleManager.MODULES.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "Brak modułów", WIDTH / 2, HEIGHT / 2 + 10, 0xFFBB8888);
        }

        context.getMatrices().pop();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = (mouseX - left()) / scale();
        double my = (mouseY - top()) / scale();
        int y = 46;
        for (Module module : ModuleManager.MODULES) {
            if (button == 0 && mx >= 10 && mx < WIDTH - 10 && my >= y && my < y + 20) {
                module.toggle();
                return true;
            }
            y += 22;
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
