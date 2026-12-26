package pl.wh1sk.client;

import net.minecraft.client.MinecraftClient;

// ukrywa twój nick w napisach widocznych na twoim ekranie
public class NameProtect {
    public static boolean enabled = false;
    private static final String REPLACEMENT = "Gracz";

    public static String apply(String text) {
        if (!enabled) return text;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getSession() == null) return text;
        String name = client.getSession().getUsername();
        if (name == null || name.isEmpty()) return text;
        return text.replace(name, REPLACEMENT);
    }
}
