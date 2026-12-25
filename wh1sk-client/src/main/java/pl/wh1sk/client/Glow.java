package pl.wh1sk.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.item.ItemStack;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

// pulsujący glow na przedmiocie trzymanym w ręce
public class Glow {
    public static boolean enabled = false;
    public static int style = 0;
    public static final String[] STYLES = {"Glow (zielono-żółty)", "Sapphire (niebiesko-fioletowy)",
            "Emerald (ciemno i jaśniej zielony)"};
    // dla każdego stylu: dwa kolory, między którymi przechodzi glow
    private static final int[][] COLORS = {
            {0x55FF55, 0xFFFF55},
            {0x2E6BFF, 0xA040FF},
            {0x0B5D2A, 0x2FA85A},
    };

    // zostaje puste, bo MenuScreen nadal to wywołuje
    public static void draw(DrawContext context, int x, int y, ItemStack stack) {
    }

    public static VertexConsumerProvider wrap(VertexConsumerProvider original, ItemStack stack) {
        if (!enabled || stack.isEmpty()) return original;

        long time = System.currentTimeMillis();
        double wave = (Math.sin(time / 300.0) + 1) / 2;
        double mix = (Math.sin(time / 700.0) + 1) / 2;
        double strength = 0.45 + 0.4 * wave; // siła koloru

        int[] tint = new int[3];
        for (int i = 0; i < 3; i++) {
            int shift = 16 - 8 * i;
            tint[i] = (int) (((COLORS[style][0] >> shift) & 255) * (1 - mix)
                    + ((COLORS[style][1] >> shift) & 255) * mix);
        }

        InvocationHandler handler = (proxy, method, args) -> {
            Object result = method.invoke(original, args);
            return result instanceof VertexConsumer consumer ? tinted(consumer, tint, strength) : result;
        };
        return (VertexConsumerProvider) Proxy.newProxyInstance(VertexConsumerProvider.class.getClassLoader(),
                new Class<?>[]{VertexConsumerProvider.class}, handler);
    }

    private static VertexConsumer tinted(VertexConsumer target, int[] tint, double strength) {
        InvocationHandler handler = (proxy, method, args) -> {
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);

            Class<?>[] p = method.getParameterTypes();
            // color(r, g, b, a): mieszamy z kolorem glow
            if (p.length == 4 && p[0] == int.class && p[1] == int.class
                    && p[2] == int.class && p[3] == int.class) {
                args = args.clone();
                for (int i = 0; i < 3; i++) {
                    args[i] = (int) ((Integer) args[i] * (1 - strength) + tint[i] * strength);
                }
            }
            Object result = method.invoke(target, args);
            return result == target ? proxy : result;
        };
        return (VertexConsumer) Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
                new Class<?>[]{VertexConsumer.class}, handler);
    }
}
