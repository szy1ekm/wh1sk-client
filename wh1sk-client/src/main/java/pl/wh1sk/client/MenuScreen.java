package pl.wh1sk.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import pl.wh1sk.client.module.Module;
import pl.wh1sk.client.module.ModuleManager;

public class MenuScreen extends Screen {
    private static final int WIDTH = 220;
    private static final int HEIGHT = 180;

    public MenuScreen() {
        super(Text.literal("MEDUZA CLIENT"));
    }

    @Override
    protected void init() {
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2 + 30;
        for (Module module : ModuleManager.MODULES) {
            addDrawableChild(ButtonWidget.builder(label(module), button -> {
                module.toggle();
                button.setMessage(label(module));
            }).dimensions(x + 10, y, WIDTH - 20, 20).build());
            y += 24;
        }
    }

    private static Text label(Module module) {
        return Text.literal(module.getName() + (module.isEnabled() ? ": ON" : ": OFF"));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2;
        context.fill(x, y, x + WIDTH, y + HEIGHT, 0xE0101018);
        context.fill(x, y, x + WIDTH, y + 22, 0xFF6A2CF5);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, y + 7, 0xFFFFFFFF);
        if (ModuleManager.MODULES.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "Brak modułów", width / 2, y + HEIGHT / 2, 0xFF888888);
        }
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
