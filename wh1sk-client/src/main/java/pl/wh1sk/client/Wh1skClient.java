package pl.wh1sk.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import pl.wh1sk.client.module.Module;
import pl.wh1sk.client.module.ModuleManager;

public class Wh1skClient implements ClientModInitializer {
    public static KeyBinding menuKey;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.wh1sk.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_P, "category.wh1sk"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new MenuScreen());
                }
            }
            for (Module module : ModuleManager.MODULES) {
                if (module.isEnabled()) module.onTick(client);
            }
        });
        MenuScreen.initConfig();
    }
}
