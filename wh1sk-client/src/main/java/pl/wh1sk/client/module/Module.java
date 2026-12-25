package pl.wh1sk.client.module;

import net.minecraft.client.MinecraftClient;

public abstract class Module {
    private final String name;
    private boolean enabled;

    protected Module(String name) {
        this.name = name;
    }

    public String getName() { return name; }

    public boolean isEnabled() { return enabled; }

    public void toggle() { enabled = !enabled; }

    public void onTick(MinecraftClient client) {}
}
