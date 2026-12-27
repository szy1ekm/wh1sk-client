package pl.wh1sk.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

public class CombatModules implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        AutoTrap.init();
        AutoWeb.init();
        CombatScreen.load();

        // przycisk "Combat" w lewym górnym rogu menu
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof MenuScreen)) return;

            ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, delta) -> {
                context.fill(4, 4, 74, 22, 0xFFC01818);
                context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer,
                        "Combat", 39, 9, 0xFFFFFFFF);
            });

            ScreenMouseEvents.allowMouseClick(screen).register((s, mouseX, mouseY, button) -> {
                if (button == 0 && mouseX >= 4 && mouseX < 74 && mouseY >= 4 && mouseY < 22) {
                    MinecraftClient.getInstance().setScreen(new CombatScreen(s));
                    return false;
                }
                return true;
            });
        });

        KeyBinding trapKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("AutoTrap", -1, "MEDUZA client"));
        KeyBinding webKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("AutoWeb", -1, "MEDUZA client"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (trapKey.wasPressed()) AutoTrap.enabled = !AutoTrap.enabled;
            while (webKey.wasPressed()) AutoWeb.enabled = !AutoWeb.enabled;
        });
    }
}
