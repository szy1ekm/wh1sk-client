package pl.wh1sk.client;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;

// uderzony przeciwnik na chwilę robi się cały w wybranym kolorze
public class HitColor {
    public static boolean enabled = false;
    public static int style = 4;
    public static final String[] STYLES = {"Czarny", "Biały", "Niebieski", "Różowy", "Czerwony", "Fioletowy"};
    private static final int[] COLORS = {0x101010, 0xFFFFFF, 0x2060FF, 0xFF4FD8, 0xFF1010, 0x9020FF};

    private static final long TIME_MS = 500;
    private static Entity target;
    private static long hitTime;

    public static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (enabled && world.isClient && entity instanceof LivingEntity) {
                target = entity;
                hitTime = System.currentTimeMillis();
            }
            return ActionResult.PASS;
        });
    }

    public static VertexConsumerProvider wrap(VertexConsumerProvider original, Entity entity) {
        if (!enabled || entity != target || System.currentTimeMillis() - hitTime > TIME_MS) return original;

        return layer -> {
            VertexConsumer consumer = original.getBuffer(layer);
            // tylko ciało i zbroja, nick zostaje bez zmian
            return layer.getVertexFormat() == VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL
                    ? new Painted(consumer) : consumer;
        };
    }

    private static class Painted implements VertexConsumer {
        private final VertexConsumer target;

        Painted(VertexConsumer target) {
            this.target = target;
        }

        @Override
        public VertexConsumer vertex(float x, float y, float z) {
            target.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            if (style == 1) { // biały robi się nakładką niżej
                target.color(red, green, blue, alpha);
            } else {
                int c = COLORS[style];
                target.color(red * ((c >> 16) & 255) / 255, green * ((c >> 8) & 255) / 255,
                        blue * (c & 255) / 255, alpha);
            }
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
            target.texture(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlay(int u, int v) {
            // v = 10 wyłącza zwykłe czerwone mignięcie, u = 15 wybiela
            target.overlay(style == 1 ? 15 : 0, 10);
            return this;
        }

        @Override
        public VertexConsumer light(int u, int v) {
            target.light(240, 240); // kolor widać też w ciemności
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            target.normal(x, y, z);
            return this;
        }
    }
}
