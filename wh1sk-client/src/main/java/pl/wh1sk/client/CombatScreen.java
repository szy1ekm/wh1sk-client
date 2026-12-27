package pl.wh1sk.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/** Combat: lewy przycisk włącza, prawy otwiera ustawienia. */
public class CombatScreen extends Screen {
    private record Row(Class<?> owner, String field, String label, float min, float max) {}

    private static Row row(Class<?> c, String field, String label) {
        return new Row(c, field, label, 0, 0);
    }

    private static final Row[] TRAP = {
            row(AutoTrap.class, "enabled", "AutoTrap"),
            row(AutoTrap.class, "targetBy", "Target By"),
            row(AutoTrap.class, "movingPlayers", "MovingPlayers"),
            row(AutoTrap.class, "placeTiming", "Place Timing"),
            new Row(AutoTrap.class, "blocksPerTick", "Block/Tick", 1, 12),
            new Row(AutoTrap.class, "placeDelay", "Delay/Place", 0, 10),
            row(AutoTrap.class, "trapMode", "Trap Mode"),
            row(AutoTrap.class, "noFly", "NoFly"),
            new Row(AutoTrap.class, "range", "Range", 0, 7),
            row(AutoTrap.class, "interact", "Interact"),
            row(AutoTrap.class, "rotate", "Rotate"),
            row(AutoTrap.class, "swing", "Swing"),
            row(AutoTrap.class, "onEat", "Pause On Eat"),
            row(AutoTrap.class, "onBreak", "Pause On Break"),
    };

    private static final Row[] WEB = {
            row(AutoWeb.class, "enabled", "AutoWeb"),
            new Row(AutoWeb.class, "range", "Range", 1, 7),
            new Row(AutoWeb.class, "wallRange", "WallRange", 1, 7),
            row(AutoWeb.class, "placeTiming", "PlaceTiming"),
            new Row(AutoWeb.class, "blocksPerTick", "Block/Tick", 1, 12),
            new Row(AutoWeb.class, "placeDelay", "Delay/Place", 0, 10),
            row(AutoWeb.class, "interact", "Interact"),
            row(AutoWeb.class, "rotate", "Rotate"),
            row(AutoWeb.class, "head", "Head"),
            row(AutoWeb.class, "leggs", "Leggs"),
            row(AutoWeb.class, "surround", "Surround"),
            row(AutoWeb.class, "upperSurround", "UpperSurround"),
    };

    private final Screen parent;
    private Row[] open = null; // otwarte ustawienia

    public CombatScreen(Screen parent) {
        super(Text.literal("Combat"));
        this.parent = parent;
    }

    private Row[] rows() {
        return open != null ? open : new Row[]{TRAP[0], WEB[0]};
    }

    private int rowX(int i) {
        return width / 2 - 154 + (i % 2) * 156;
    }

    private int rowY(int i) {
        return 40 + (i / 2) * 22;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        String title = open == null ? "Combat (prawy: ustawienia, Esc: wróć)"
                : open[0].label() + " (lewy: więcej, prawy: mniej, Esc: wróć)";
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 24, 0xFFFFFFFF);
        Row[] rows = rows();
        for (int i = 0; i < rows.length; i++) {
            Object value = get(rows[i]);
            String shown = value instanceof Boolean b ? (b ? "ON" : "OFF") : String.valueOf(value);
            context.fill(rowX(i), rowY(i), rowX(i) + 152, rowY(i) + 19,
                    Boolean.TRUE.equals(value) ? 0xFFC01818 : 0xC0101010);
            context.drawCenteredTextWithShadow(textRenderer, rows[i].label() + ": " + shown,
                    rowX(i) + 76, rowY(i) + 6, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Row[] rows = rows();
        for (int i = 0; i < rows.length; i++) {
            if (mouseX < rowX(i) || mouseX >= rowX(i) + 152
                    || mouseY < rowY(i) || mouseY >= rowY(i) + 19) continue;
            if (button != 0 && button != 1) return true;
            if (open == null && button == 1) open = i == 0 ? TRAP : WEB;
            else change(rows[i], button == 0 ? 1 : -1);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static Field field(Row r) throws NoSuchFieldException {
        return r.owner().getField(r.field());
    }

    private static Object get(Row r) {
        try {
            Object v = field(r).get(null);
            return v instanceof Float f ? String.format(Locale.ROOT, "%.1f", f) : v;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void change(Row r, int step) {
        try {
            Field f = field(r);
            Object v = f.get(null);
            if (v instanceof Boolean b) {
                f.set(null, !b);
            } else if (v instanceof Integer n) {
                f.set(null, (int) Math.max(r.min(), Math.min(r.max(), n + step)));
            } else if (v instanceof Float n) {
                f.set(null, Math.max(r.min(), Math.min(r.max(), n + step * 0.5f)));
            } else if (v instanceof Enum<?> e) {
                Object[] all = e.getDeclaringClass().getEnumConstants();
                f.set(null, all[Math.floorMod(e.ordinal() + step, all.length)]);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("wh1sk-combat.properties");
    }

    private static void save() {
        Properties p = new Properties();
        try {
            for (Row[] rows : new Row[][]{TRAP, WEB}) {
                for (Row r : rows) {
                    p.setProperty(rows[0].label() + "." + r.field(), String.valueOf(field(r).get(null)));
                }
            }
            try (OutputStream out = Files.newOutputStream(file())) {
                p.store(out, "Combat");
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file())) {
            p.load(in);
            for (Row[] rows : new Row[][]{TRAP, WEB}) {
                for (Row r : rows) {
                    String s = p.getProperty(rows[0].label() + "." + r.field());
                    if (s == null) continue;
                    Field f = field(r);
                    Object v = f.get(null);
                    if (v instanceof Boolean) f.set(null, Boolean.parseBoolean(s));
                    else if (v instanceof Integer) f.set(null, Integer.parseInt(s));
                    else if (v instanceof Float) f.set(null, Float.parseFloat(s));
                    else if (v instanceof Enum<?> e) {
                        for (Object o : e.getDeclaringClass().getEnumConstants()) {
                            if (o.toString().equals(s)) f.set(null, o);
                        }
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    @Override
    public void close() {
        if (open != null) open = null;
        else client.setScreen(parent);
    }

    @Override
    public void removed() {
        save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
