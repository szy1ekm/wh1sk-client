package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Tracker {

    public static boolean enabled = false;

    private Tracker() {}

    public static void register() {
        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            if (!enabled) return;

            MinecraftClient client = MinecraftClient.getInstance();

            if (client.player == null || client.world == null) return;
            if (client.options.hudHidden) return;

            render(context, client);
        });
    }

    private static void render(
            DrawContext context,
            MinecraftClient client
    ) {
        List<PlayerEntity> players = new ArrayList<>();

        for (PlayerEntity player : client.world.getPlayers()) {
            if (player == client.player) continue;
            if (player.isRemoved()) continue;

            players.add(player);
        }

        players.sort(Comparator.comparingDouble(
                player -> client.player.squaredDistanceTo(player)
        ));

        int x = 8;
        int y = 40;

        context.drawTextWithShadow(
                client.textRenderer,
                "Player Tracker",
                x,
                y,
                0xFFFF5555
        );

        y += 14;

        for (PlayerEntity player : players) {
            double distance = Math.sqrt(
                    client.player.squaredDistanceTo(player)
            );

            String line = player.getName().getString()
                    + " - "
                    + String.format("%.1f m", distance);

            context.drawTextWithShadow(
                    client.textRenderer,
                    line,
                    x,
                    y,
                    0xFFFFFFFF
            );

            y += 11;
        }
    }
}
