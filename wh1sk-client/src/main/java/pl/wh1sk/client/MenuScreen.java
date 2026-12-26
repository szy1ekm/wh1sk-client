package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import pl.wh1sk.client.module.Module;
import pl.wh1sk.client.module.ModuleManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class MenuScreen extends Screen {
    private static final String[] CATEGORIES = {"Player", "Game", "Visuals", "HUD"};
    private static final int GAME = 1;
    private static final int VISUALS = 2;
    private static final int TAB_WIDTH = 60;
    private static final int HUD = 3;

    // elementy HUD z własnym rozmiarem i pozycją
    private static class HudItem {
        final String name;
        boolean on = false;
        float scale = 1.0f;
        float x = 0; // przesunięcie od domyślnego miejsca
        float y = 0;
        float left, top, width, height; // gdzie był ostatnio narysowany

        HudItem(String name) {
            this.name = name;
        }
    }

    private static final HudItem INVENTORY = new HudItem("Inventory");
    private static final HudItem POTIONS = new HudItem("Potions");
    private static final HudItem ARMOR = new HudItem("Armor");
    private static final EquipmentSlot[] ARMOR_SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final HudItem CPS = new HudItem("CPS");
    private static final HudItem HOUR = new HudItem("Hour");
    private static final HudItem USE = new HudItem("Use");
    private static final HudItem COORDS = new HudItem("Koordynaty");
    private static final HudItem ARRAY_LIST = new HudItem("ArrayList");
    private static final HudItem SWORD_INFO = new HudItem("SwordInfo");
    private static net.minecraft.entity.player.PlayerEntity swordTarget; // na kogo ostatnio patrzyłeś
    private static long swordSeen = 0;
    private static final HudItem HEARTS = new HudItem("Hearts");
    private static final HudItem FPS_POS = new HudItem("FPS");
    private static final HudItem PING_POS = new HudItem("Ping");
    private static final HudItem TPS_POS = new HudItem("TPS");
    private static final HudItem[] STAT_ITEMS = {FPS_POS, PING_POS, TPS_POS};
    private static final HudItem[] HUD_ITEMS = {INVENTORY, POTIONS, ARMOR, CPS, HOUR, USE, COORDS, ARRAY_LIST, SWORD_INFO, HEARTS};
    private static final HudItem[] MOVABLE = {INVENTORY, POTIONS, ARMOR, CPS, HOUR, USE, COORDS, ARRAY_LIST, SWORD_INFO, HEARTS, FPS_POS, PING_POS, TPS_POS};

    private boolean hudEdit = false; // otwarty edytor HUD
    private HudItem grabbed = null; // element ciągnięty myszą

    // format wytrzymałości: 0 = cyfry i %, 1 = tylko %, 2 = tylko cyfry
    private static final String[] MODES = {"cyfry i %", "tylko %", "tylko cyfry"};
    private static int armorMode = 0;
    private static int useMode = 1;

    private static int brightness = 100; // jasność GUI w %

    private static final java.util.ArrayDeque<Long> leftClicks = new java.util.ArrayDeque<>();
    private static final java.util.ArrayDeque<Long> rightClicks = new java.util.ArrayDeque<>();
    private static boolean leftDown = false;
    private static boolean rightDown = false;

    private HudItem editing = null; // otwarte ustawienia
    private boolean editingView = false;
    private boolean editingBrightness = false;
    private boolean editingGlow = false;
    private boolean editingKnife = false;
    private boolean editingEffect = false;
    private boolean editingBinds = false;
    private boolean editingAntiTrap = false;
    private boolean editingHitColor = false;
    private String waiting = null; // moduł, który czeka na klawisz

    private static boolean noSignGui = false; // nie otwiera edycji tabliczek
    private static boolean bindsOn = true;
    private static boolean lookHeld = false;
    private static final String INSPECT = "oglądanie noża";
    private static final java.util.Map<String, Integer> BINDS = new java.util.LinkedHashMap<>();
    private static final java.util.Set<String> held = new java.util.HashSet<>();

    private static final String[] STATS = {"FPS", "Ping", "TPS"};
    private static final boolean[] statOn = new boolean[STATS.length];
    private static long sampleTime = 0;
    private static long sampleTicks = 0;
    private static float tps = -1;

    // rejestruje napisy na ekranie
    static {
        HitEffect.register();
        AntiTrap.register();
        NameTags.register();
        Tracker.register();
        HitColor.register();
        // zamyka okno tabliczki od razu po otwarciu (tekst zostaje bez zmian)
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (noSignGui
                    && client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen) {
                client.setScreen(null);
            }
        });
        HudRenderCallback.EVENT.register((context, tickCounter) -> renderStats(context));
        HudRenderCallback.EVENT.register((context, tickCounter) -> pollBinds());
    }

    private static final String[] COLOR_NAMES = {"Czerwony", "Czarny", "Biały", "Różowy", "Niebieski"};
    // dla każdego koloru: tło, pasek/aktywny, przycisk
    private static final int[][] THEMES = {
            {0xE0200808, 0xFFC01818, 0xFF6A1010},
            {0xF0050505, 0xFF404040, 0xFF1C1C1C},
            {0xF0F4F4F4, 0xFFFFFFFF, 0xFFCFCFCF},
            {0xE0300A20, 0xFFE8489C, 0xFF8A2A5E},
            {0xE0081028, 0xFF1F5FD0, 0xFF12306A},
    };

    // zapisywane w pliku config/wh1sk-client.properties
    private static int color = 0;
    private static int selected = 0;
    private static float offsetX = 0;
    private static float offsetY = 0;

    private boolean colorsOpen = false;
    private boolean dragging = false;

    // wywołaj raz przy starcie gry (w Wh1skClient)
    public static void initConfig() {
        load();
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
    }

    private static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("wh1sk-client.properties");
    }

    private static void save() {
        Properties p = new Properties();
        p.setProperty("brightness", String.valueOf(brightness));
        p.setProperty("color", String.valueOf(color));
        p.setProperty("offsetX", String.valueOf(offsetX));
        p.setProperty("offsetY", String.valueOf(offsetY));
        for (int i = 0; i < STATS.length; i++) p.setProperty("stat." + STATS[i], String.valueOf(statOn[i]));
        for (HudItem e : STAT_ITEMS) {
            p.setProperty(e.name + ".scale", String.valueOf(e.scale));
            p.setProperty(e.name + ".x", String.valueOf(e.x));
            p.setProperty(e.name + ".y", String.valueOf(e.y));
        }
        for (HudItem e : HUD_ITEMS) {
            p.setProperty(e.name + ".on", String.valueOf(e.on));
            p.setProperty(e.name + ".scale", String.valueOf(e.scale));
            p.setProperty(e.name + ".x", String.valueOf(e.x));
            p.setProperty(e.name + ".y", String.valueOf(e.y));
        }
        p.setProperty("view.enabled", String.valueOf(ViewModel.enabled));
        p.setProperty("view.x", String.valueOf(ViewModel.x));
        p.setProperty("view.y", String.valueOf(ViewModel.y));
        p.setProperty("view.z", String.valueOf(ViewModel.z));
        p.setProperty("view.size", String.valueOf(ViewModel.size));
        p.setProperty("view.hand", String.valueOf(ViewModel.hand));
        p.setProperty("view.side", String.valueOf(ViewModel.side));
        p.setProperty("glow.enabled", String.valueOf(Glow.enabled));
        p.setProperty("glow.style", String.valueOf(Glow.style));
        p.setProperty("knife.enabled", String.valueOf(Knife.enabled));
        p.setProperty("knife.style", String.valueOf(Knife.style));
        p.setProperty("effect.enabled", String.valueOf(HitEffect.enabled));
        p.setProperty("effect.style", String.valueOf(HitEffect.style));
        p.setProperty("knife.key", String.valueOf(Knife.inspectKey));
        p.setProperty("antitrap.enabled", String.valueOf(AntiTrap.enabled));
        for (int i = 0; i < AntiTrap.hide.length; i++) p.setProperty("antitrap." + i, String.valueOf(AntiTrap.hide[i]));
        p.setProperty("nosigngui.enabled", String.valueOf(noSignGui));
        p.setProperty("nametags.enabled", String.valueOf(NameTags.enabled));
        p.setProperty("nametags.percent", String.valueOf(NameTags.percent));
        p.setProperty("hitcolor.enabled", String.valueOf(HitColor.enabled));
        p.setProperty("hitcolor.style", String.valueOf(HitColor.style));
        p.setProperty("tracker.enabled", String.valueOf(Tracker.enabled));
        p.setProperty("nameprotect.enabled", String.valueOf(NameProtect.enabled));
        p.setProperty("binds.enabled", String.valueOf(bindsOn));
        for (var bind : BINDS.entrySet()) p.setProperty("bind." + bind.getKey(), String.valueOf(bind.getValue()));
        p.setProperty("armor.mode", String.valueOf(armorMode));
        p.setProperty("use.mode", String.valueOf(useMode));
        try (OutputStream out = Files.newOutputStream(configFile())) {
            p.store(out, "WH1SK CLIENT");
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }

    private static void load() {
        if (!Files.exists(configFile())) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(configFile())) {
            p.load(in);
        } catch (IOException | IllegalArgumentException ex) {
            ex.printStackTrace();
            return;
        }
        brightness = (int) number(p, "brightness", 100, 1, 200);
        color = (int) number(p, "color", 0, 0, THEMES.length - 1);
        offsetX = number(p, "offsetX", 0, -10000, 10000);
        offsetY = number(p, "offsetY", 0, -10000, 10000);
        for (int i = 0; i < STATS.length; i++) statOn[i] = Boolean.parseBoolean(p.getProperty("stat." + STATS[i]));
        for (HudItem e : STAT_ITEMS) {
            e.scale = number(p, e.name + ".scale", 1, 0.5f, 2);
            e.x = number(p, e.name + ".x", 0, -10000, 10000);
            e.y = number(p, e.name + ".y", 0, -10000, 10000);
        }
        for (HudItem e : HUD_ITEMS) {
            e.on = Boolean.parseBoolean(p.getProperty(e.name + ".on"));
            e.scale = number(p, e.name + ".scale", 1, 0.5f, 2);
            e.x = number(p, e.name + ".x", 0, -10000, 10000);
            e.y = number(p, e.name + ".y", 0, -10000, 10000);
        }
        ViewModel.enabled = Boolean.parseBoolean(p.getProperty("view.enabled"));
        ViewModel.x = number(p, "view.x", 0, -100, 100);
        ViewModel.y = number(p, "view.y", 0, -100, 100);
        ViewModel.z = number(p, "view.z", 0, -100, 100);
        ViewModel.size = number(p, "view.size", 1, 0.2f, 3);
        ViewModel.hand = (int) number(p, "view.hand", 0, 0, 2);
        ViewModel.side = (int) number(p, "view.side", 0, 0, 2);
        Glow.enabled = Boolean.parseBoolean(p.getProperty("glow.enabled"));
        Glow.style = (int) number(p, "glow.style", 0, 0, Glow.STYLES.length - 1);
        Knife.enabled = Boolean.parseBoolean(p.getProperty("knife.enabled"));
        Knife.style = (int) number(p, "knife.style", 0, 0, Knife.STYLES.length - 1);
        HitEffect.enabled = Boolean.parseBoolean(p.getProperty("effect.enabled"));
        HitEffect.style = (int) number(p, "effect.style", 0, 0, HitEffect.STYLES.length - 1);
        Knife.inspectKey = (int) number(p, "knife.key", GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_LAST);
        NameProtect.enabled = Boolean.parseBoolean(p.getProperty("nameprotect.enabled"));
        Tracker.enabled = Boolean.parseBoolean(p.getProperty("tracker.enabled"));
        HitColor.enabled = Boolean.parseBoolean(p.getProperty("hitcolor.enabled"));
        HitColor.style = (int) number(p, "hitcolor.style", 4, 0, HitColor.STYLES.length - 1);
        NameTags.enabled = Boolean.parseBoolean(p.getProperty("nametags.enabled"));
        NameTags.percent = Boolean.parseBoolean(p.getProperty("nametags.percent", "true"));
        noSignGui = Boolean.parseBoolean(p.getProperty("nosigngui.enabled"));
        AntiTrap.enabled = Boolean.parseBoolean(p.getProperty("antitrap.enabled"));
        for (int i = 0; i < AntiTrap.hide.length; i++) {
            AntiTrap.hide[i] = Boolean.parseBoolean(p.getProperty("antitrap." + i, "true"));
        }
        bindsOn = Boolean.parseBoolean(p.getProperty("binds.enabled", "true"));
        BINDS.clear();
        for (String key : p.stringPropertyNames()) {
            if (!key.startsWith("bind.")) continue;
            int code = (int) number(p, key, -1, -1, GLFW.GLFW_KEY_LAST);
            if (code >= 0) BINDS.put(key.substring(5), code);
        }
        armorMode = (int) number(p, "armor.mode", 0, 0, 2);
        useMode = (int) number(p, "use.mode", 1, 0, 2);
    }

    // liczba z pliku, a gdy jej brak albo jest zepsuta, wartość domyślna
    private static float number(Properties p, String key, float def, float min, float max) {
        try {
            float v = Float.parseFloat(p.getProperty(key, String.valueOf(def)));
            return Float.isFinite(v) ? Math.max(min, Math.min(max, v)) : def;
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    // włącza moduły klawiszami, gdy nie jest otwarte żadne okno
    private static void pollBinds() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        long handle = client.getWindow().getHandle();

        // oglądanie noża
        boolean look = GLFW.glfwGetKey(handle, Knife.inspectKey) == GLFW.GLFW_PRESS;
        if (look && !lookHeld && client.currentScreen == null) Knife.inspect();
        lookHeld = look;

        for (var bind : BINDS.entrySet()) {
            boolean down = GLFW.glfwGetKey(handle, bind.getValue()) == GLFW.GLFW_PRESS;
            if (!down) {
                held.remove(bind.getKey());
            } else if (held.add(bind.getKey()) && bindsOn && client.currentScreen == null) {
                toggle(bind.getKey());
            }
        }
    }

    private static void toggle(String id) {
        for (int i = 0; i < STATS.length; i++) {
            if (STATS[i].equals(id)) {
                statOn[i] = !statOn[i];
                return;
            }
        }
        for (HudItem e : HUD_ITEMS) {
            if (e.name.equals(id)) {
                e.on = !e.on;
                return;
            }
        }
        switch (id) {
            case "View Model" -> ViewModel.enabled = !ViewModel.enabled;
            case "Glow" -> Glow.enabled = !Glow.enabled;
            case "Knife" -> Knife.enabled = !Knife.enabled;
            case "Effect" -> HitEffect.enabled = !HitEffect.enabled;
            case "AntiTrap" -> AntiTrap.enabled = !AntiTrap.enabled;
            case "NoSignGui" -> noSignGui = !noSignGui;
            case "NameTags" -> NameTags.enabled = !NameTags.enabled;
            case "HitColor" -> HitColor.enabled = !HitColor.enabled;
            case "Tracker" -> Tracker.enabled = !Tracker.enabled;
            case "NameProtect" -> NameProtect.enabled = !NameProtect.enabled;
            default -> {
                for (Module module : ModuleManager.MODULES) {
                    if (module.getName().equals(id)) module.toggle();
                }
            }
        }
    }

    // nazwa modułu pod myszą (do bindowania kółkiem)
    private String moduleAt(double mx, double my) {
        if (selected == 0) {
            if (onDot(mx, my, 0)) return "NameProtect";
            if (onDot(mx, my, 2)) return "AntiTrap";
            if (onDot(mx, my, 3)) return "NoSignGui";
            if (onDot(mx, my, 4)) return "NameTags";
            if (onDot(mx, my, 5)) return "HitColor";
            if (onDot(mx, my, 6)) return "Tracker";
            int y = 134;
            for (Module module : ModuleManager.MODULES) {
                if (inside(mx, my, 10, y, panelWidth() - 20, 20)) return module.getName();
                y += 22;
            }
        } else if (selected == GAME) {
            String[] names = {STATS[0], STATS[1], STATS[2], POTIONS.name, USE.name, ARMOR.name,
                    "View Model", CPS.name, HOUR.name, COORDS.name, SWORD_INFO.name, HEARTS.name};
            for (int n = 0; n < names.length; n++) {
                if (onDot(mx, my, n)) return names[n];
            }
        } else if (selected == HUD) {
            if (onDot(mx, my, 0)) return INVENTORY.name;
            if (onDot(mx, my, 2)) return ARRAY_LIST.name;
        } else if (selected == VISUALS) {
            if (onDot(mx, my, 2)) return "Glow";
            if (onDot(mx, my, 3)) return "Knife";
            if (onDot(mx, my, 4)) return "Effect";
        }
        return null;
    }

    private int bindW() {
        return (panelWidth() - 28) / 3;
    }

    private int bindX(int n) {
        return 10 + (n % 3) * (bindW() + 4);
    }

    private int bindY(int n) {
        return 68 + (n / 3) * 22;
    }

    // lewy zmienia klawisz, prawy usuwa bind
    private boolean clickBinds(double mx, double my, int button) {
        if (button == 0 && inside(mx, my, 10, 46, panelWidth() - 20, 20)) {
            editingBinds = false;
            waiting = null;
            return true;
        }
        int n = 0;
        for (String id : BINDS.keySet()) {
            if (inside(mx, my, bindX(n), bindY(n), bindW(), ROW_H)) {
                if (button == 0) waiting = id;
                if (button == 1) {
                    BINDS.remove(id);
                    waiting = null;
                }
                return true;
            }
            n++;
        }
        return false;
    }

    private static void renderStats(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.options.hudHidden) return;
        updateTps(client);
        if (INVENTORY.on) drawInventory(context, client);
        if (POTIONS.on) drawPotions(context, client, false);
        if (ARMOR.on) drawArmor(context, client, false);
        if (CPS.on) {
            countClicks(client);
            drawCps(context, client);
        }
        if (HOUR.on) drawHour(context, client);
        if (USE.on) drawUse(context, client, false);
        if (COORDS.on) drawCoords(context, client);
        for (int i = 0; i < STATS.length; i++) {
            if (statOn[i]) drawStat(context, client, i);
        }
        if (SWORD_INFO.on) drawSwordInfo(context, client, false);
        if (HEARTS.on) drawHearts(context, client, false);
        if (ARRAY_LIST.on) drawArrayList(context, client, false);
    }

    // pamięta gracza pod celownikiem jeszcze przez 3 sekundy
    private static void updateTarget(MinecraftClient client) {
        long now = System.currentTimeMillis();
        if (client.targetedEntity instanceof net.minecraft.entity.player.PlayerEntity other
                && !other.isInvisible()) {
            swordTarget = other;
            swordSeen = now;
        }
        if (swordTarget != null && (now - swordSeen > 3000 || swordTarget.isRemoved()
                || swordTarget.isInvisible() || swordTarget.getWorld() != client.world)) {
            swordTarget = null;
        }
    }

    // ile serc ma gracz, na którego patrzysz (żółte to dodatkowe serca)
    private static void drawHearts(DrawContext context, MinecraftClient client, boolean preview) {
        if (client.player == null) return;
        updateTarget(client);
        if (swordTarget == null && !preview) return;
        String text = "Hearts: brak celu";
        if (swordTarget != null) {
            text = swordTarget.getName().getString() + "  §c❤ " + heartsText(swordTarget.getHealth());
            if (swordTarget.getAbsorptionAmount() > 0) {
                text += " §e+" + heartsText(swordTarget.getAbsorptionAmount());
            }
        }
        // domyślnie na prawo od celownika, nad SwordInfo
        drawLabel(context, client, HEARTS, text, context.getScaledWindowWidth() / 2f + 20,
                context.getScaledWindowHeight() / 2f - 8);
    }

    // 2 punkty życia to jedno serce, zaokrąglone do połówek
    private static String heartsText(float health) {
        float hearts = (float) Math.ceil(health) / 2;
        return hearts == (int) hearts ? String.valueOf((int) hearts) : String.valueOf(hearts);
    }

    // enchanty i procent miecza gracza, na którego patrzysz
    private static void drawSwordInfo(DrawContext context, MinecraftClient client, boolean preview) {
        if (client.player == null) return;
        updateTarget(client);

        ItemStack stack = swordTarget == null ? ItemStack.EMPTY : swordTarget.getMainHandStack();
        boolean sword = stack.isIn(net.minecraft.registry.tag.ItemTags.SWORDS);
        if (!sword && !preview) return;

        java.util.List<Text> lines = new java.util.ArrayList<>();
        if (sword) {
            lines.add(Text.literal(swordTarget.getName().getString()));
            lines.add(stack.getName());
            if (stack.isDamageable()) {
                lines.add(Text.literal("Wytrzymałość: " + durabilityText(stack, 1)));
            }
            for (var entry : stack.getEnchantments().getEnchantmentEntries()) {
                lines.add(net.minecraft.enchantment.Enchantment.getName(entry.getKey(), entry.getIntValue()));
            }
            // procenty wpisane przez serwer w opisie miecza
            var lore = stack.get(net.minecraft.component.DataComponentTypes.LORE);
            if (lore != null) {
                for (Text line : lore.lines()) {
                    if (line.getString().contains("%")) lines.add(line);
                }
            }
        } else {
            lines.add(Text.literal("SwordInfo: brak celu"));
        }

        int w = 0;
        for (Text line : lines) w = Math.max(w, client.textRenderer.getWidth(line));
        // domyślnie na prawo od celownika
        place(context, SWORD_INFO, context.getScaledWindowWidth() / 2f + 20,
                context.getScaledWindowHeight() / 2f + 10, w + 8, lines.size() * 11 + 4);
        context.fill(0, 0, w + 8, lines.size() * 11 + 4, 0x90000000);
        for (int i = 0; i < lines.size(); i++) {
            context.drawTextWithShadow(client.textRenderer, lines.get(i), 4, i * 11 + 3, 0xFFFFFFFF);
        }
        context.getMatrices().pop();
    }

    // nazwy wszystkich włączonych modułów, od najdłuższej
    private static void drawArrayList(DrawContext context, MinecraftClient client, boolean preview) {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (Module module : ModuleManager.MODULES) {
            if (module.isEnabled()) names.add(module.getName());
        }
        if (NameProtect.enabled) names.add("NameProtect");
        if (Tracker.enabled) names.add("Tracker");
        if (HitColor.enabled) names.add("HitColor");
        if (NameTags.enabled) names.add("NameTags");
        if (noSignGui) names.add("NoSignGui");
        if (AntiTrap.enabled) names.add("AntiTrap");
        for (int i = 0; i < STATS.length; i++) {
            if (statOn[i]) names.add(STATS[i]);
        }
        for (HudItem e : HUD_ITEMS) {
            if (e != ARRAY_LIST && e.on) names.add(e.name);
        }
        if (ViewModel.enabled) names.add("View Model");
        if (Glow.enabled) names.add("Glow");
        if (Knife.enabled) names.add("Knife");
        if (HitEffect.enabled) names.add("Effect");
        if (names.isEmpty()) {
            if (!preview) return;
            names.add("Brak modułów");
        }
        names.sort((a, b) -> client.textRenderer.getWidth(b) - client.textRenderer.getWidth(a));

        int w = client.textRenderer.getWidth(names.get(0)) + 6;
        int h = names.size() * 11;
        // domyślnie po prawej, pod efektami mikstur
        place(context, ARRAY_LIST, context.getScaledWindowWidth() - w * ARRAY_LIST.scale - 2, 60, w, h);
        // po prawej stronie ekranu wyrównuje do prawej, po lewej do lewej
        boolean right = ARRAY_LIST.left + ARRAY_LIST.width / 2 > context.getScaledWindowWidth() / 2f;
        int accent = THEMES[color][1];
        for (int i = 0; i < names.size(); i++) {
            int textW = client.textRenderer.getWidth(names.get(i));
            int x = right ? w - textW - 6 : 0;
            int y = i * 11;
            context.fill(x, y, x + textW + 6, y + 11, 0x90000000);
            int bar = right ? x + textW + 4 : x;
            context.fill(bar, y, bar + 2, y + 11, accent);
            context.drawTextWithShadow(client.textRenderer, names.get(i), x + (right ? 2 : 4), y + 2, 0xFFFFFFFF);
        }
        context.getMatrices().pop();
    }

    private static void drawStat(DrawContext context, MinecraftClient client, int i) {
        String value;
        if (i == 0) {
            value = String.valueOf(client.getCurrentFps());
        } else if (i == 1) {
            PlayerListEntry entry = client.getNetworkHandler() == null ? null
                    : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            value = entry == null ? "..." : entry.getLatency() + " ms";
        } else {
            value = tps < 0 ? "..." : String.format("~%.1f", tps);
        }
        drawLabel(context, client, STAT_ITEMS[i], STATS[i] + ": " + value, 5, 5 + i * 11);
    }

    private static boolean shown(HudItem e) {
        for (int i = 0; i < STAT_ITEMS.length; i++) {
            if (STAT_ITEMS[i] == e) return statOn[i];
        }
        return e.on;
    }

    // podgląd wszystkich włączonych elementów z ramkami
    private void drawHudEditor(DrawContext context, int mouseX, int mouseY) {
        if (client == null || client.player == null) return;
        if (INVENTORY.on) drawInventory(context, client);
        if (POTIONS.on) drawPotions(context, client, true);
        if (ARMOR.on) drawArmor(context, client, true);
        if (CPS.on) drawCps(context, client);
        if (HOUR.on) drawHour(context, client);
        if (USE.on) drawUse(context, client, true);
        if (COORDS.on) drawCoords(context, client);
        for (int i = 0; i < STATS.length; i++) {
            if (statOn[i]) drawStat(context, client, i);
        }
        if (SWORD_INFO.on) drawSwordInfo(context, client, true);
        if (HEARTS.on) drawHearts(context, client, true);
        if (ARRAY_LIST.on) drawArrayList(context, client, true);
        for (HudItem e : MOVABLE) {
            if (!shown(e)) continue;
            boolean hover = e == grabbed || over(e, mouseX, mouseY);
            context.drawBorder((int) e.left - 2, (int) e.top - 2, (int) e.width + 4, (int) e.height + 4,
                    hover ? 0xFF1E90FF : 0x80FFFFFF);
        }
        String help = "Przeciągnij myszką | kółko: rozmiar | prawy: reset | Esc: wróć";
        context.drawTextWithShadow(textRenderer, help, (width - textRenderer.getWidth(help)) / 2,
                height / 2 - 20, 0xFFFFFFFF);
        String hint = "Widać tylko włączone moduły";
        context.drawTextWithShadow(textRenderer, hint, (width - textRenderer.getWidth(hint)) / 2,
                height / 2 - 8, 0xFFAAAAAA);
    }

    private static boolean over(HudItem e, double mx, double my) {
        return mx >= e.left - 2 && mx <= e.left + e.width + 2 && my >= e.top - 2 && my <= e.top + e.height + 2;
    }

    private static HudItem itemAt(double mx, double my) {
        for (int i = MOVABLE.length - 1; i >= 0; i--) {
            if (shown(MOVABLE[i]) && over(MOVABLE[i], mx, my)) return MOVABLE[i];
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        HudItem e = hudEdit ? itemAt(mouseX, mouseY) : null;
        if (e != null) {
            e.scale = Math.max(0.5f, Math.min(2.0f, e.scale + (float) Math.signum(vertical) * 0.1f));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    // ustawia pozycję i skalę elementu; po rysowaniu trzeba zrobić pop()
    private static void place(DrawContext context, HudItem e, float baseX, float baseY, int w, int h) {
        float maxX = Math.max(0, context.getScaledWindowWidth() - w * e.scale);
        float maxY = Math.max(0, context.getScaledWindowHeight() - h * e.scale);
        float x = Math.max(0, Math.min(baseX + e.x, maxX));
        float y = Math.max(0, Math.min(baseY + e.y, maxY));
        e.x = x - baseX; // żeby pozycja nie uciekała poza ekran
        e.y = y - baseY;
        e.left = x;
        e.top = y;
        e.width = w * e.scale;
        e.height = h * e.scale;

        context.getMatrices().push();
        context.getMatrices().translate(x, y, 0);
        context.getMatrices().scale(e.scale, e.scale, 1);
    }

    // 3 rzędy ekwipunku (sloty 9-35) nad paskiem z itemami
    private static void drawInventory(DrawContext context, MinecraftClient client) {
        if (client.player == null) return;
        HudItem e = INVENTORY;
        place(context, e, (context.getScaledWindowWidth() - 162 * e.scale) / 2,
                context.getScaledWindowHeight() - 60 - 54 * e.scale, 162, 54);
        for (int i = 0; i < 27; i++) {
            int sx = (i % 9) * 18;
            int sy = (i / 9) * 18;
            context.fill(sx, sy, sx + 17, sy + 17, 0x90000000);
            ItemStack stack = client.player.getInventory().getStack(9 + i);
            Glow.draw(context, sx, sy, stack);
            context.drawItem(stack, sx, sy);
            context.drawStackOverlay(client.textRenderer, stack, sx, sy);
        }
        context.getMatrices().pop();
    }

    // aktywne efekty: nazwa, poziom i czas
    private static void drawPotions(DrawContext context, MinecraftClient client, boolean preview) {
        if (client.player == null) return;
        java.util.List<String> lines = new java.util.ArrayList<>();
        for (StatusEffectInstance effect : client.player.getStatusEffects()) {
            int seconds = effect.getDuration() / 20;
            String time = effect.isInfinite() ? "∞" : String.format("%d:%02d", seconds / 60, seconds % 60);
            lines.add(effect.getEffectType().value().getName().getString()
                    + " " + (effect.getAmplifier() + 1) + "  " + time);
        }
        if (lines.isEmpty()) {
            if (!preview) return;
            lines.add("Brak efektów");
        }
        int w = 0;
        for (String line : lines) w = Math.max(w, client.textRenderer.getWidth(line));
        // domyślnie w prawym górnym rogu
        place(context, POTIONS, context.getScaledWindowWidth() - w * POTIONS.scale - 5, 5, w, lines.size() * 11);
        for (int i = 0; i < lines.size(); i++) {
            context.drawTextWithShadow(client.textRenderer, lines.get(i), 0, i * 11, 0xFFFFFFFF);
        }
        context.getMatrices().pop();
    }

    // ile wytrzymałości zostało, w wybranym formacie
    private static String durabilityText(ItemStack stack, int mode) {
        int left = stack.getMaxDamage() - stack.getDamage();
        int percent = left * 100 / stack.getMaxDamage();
        if (mode == 1) return percent + "%";
        if (mode == 2) return String.valueOf(left);
        return left + " (" + percent + "%)";
    }

    private static int durabilityColor(ItemStack stack) {
        int percent = (stack.getMaxDamage() - stack.getDamage()) * 100 / stack.getMaxDamage();
        return percent > 50 ? 0xFF55FF55 : percent > 20 ? 0xFFFFFF55 : 0xFFFF5555;
    }

    // założona zbroja i ile wytrzymałości zostało
    private static void drawArmor(DrawContext context, MinecraftClient client, boolean preview) {
        if (client.player == null) return;
        java.util.List<ItemStack> armor = new java.util.ArrayList<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = client.player.getEquippedStack(slot);
            if (!stack.isEmpty()) armor.add(stack);
        }
        if (armor.isEmpty() && !preview) return;
        int w = 90;
        int h = Math.max(1, armor.size()) * 18;
        // domyślnie po lewej na środku
        place(context, ARMOR, 5, (context.getScaledWindowHeight() - h * ARMOR.scale) / 2, w, h);
        if (armor.isEmpty()) {
            context.drawTextWithShadow(client.textRenderer, "Brak zbroi", 0, 5, 0xFFFFFFFF);
        }
        for (int i = 0; i < armor.size(); i++) {
            ItemStack stack = armor.get(i);
            context.drawItem(stack, 0, i * 18);
            context.drawStackOverlay(client.textRenderer, stack, 0, i * 18);
            if (stack.isDamageable()) {
                context.drawTextWithShadow(client.textRenderer, durabilityText(stack, armorMode),
                        20, i * 18 + 5, durabilityColor(stack));
            }
        }
        context.getMatrices().pop();
    }

    // wytrzymałość tego, co trzymasz w głównej ręce (kilof, miecz itd.)
    private static void drawUse(DrawContext context, MinecraftClient client, boolean preview) {
        if (client.player == null) return;
        ItemStack stack = client.player.getMainHandStack();
        boolean tool = !stack.isEmpty() && stack.isDamageable();
        if (!tool && !preview) return;
        String text = tool ? durabilityText(stack, useMode) : "Use: brak";
        int textX = tool ? 20 : 0;
        int w = textX + client.textRenderer.getWidth(text);
        // domyślnie na prawo od paska z itemami
        place(context, USE, context.getScaledWindowWidth() / 2f + 98,
                context.getScaledWindowHeight() - 19, w, 16);
        if (tool) context.drawItem(stack, 0, 0);
        context.drawTextWithShadow(client.textRenderer, text, textX, 4,
                tool ? durabilityColor(stack) : 0xFFFFFFFF);
        context.getMatrices().pop();
    }

    // liczy kliknięcia z ostatniej sekundy
    private static void countClicks(MinecraftClient client) {
        long handle = client.getWindow().getHandle();
        boolean playing = client.currentScreen == null;
        boolean left = playing && GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean right = playing && GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        long now = System.currentTimeMillis();
        if (left && !leftDown) leftClicks.add(now);
        if (right && !rightDown) rightClicks.add(now);
        leftDown = left;
        rightDown = right;
        while (!leftClicks.isEmpty() && now - leftClicks.peekFirst() > 1000) leftClicks.pollFirst();
        while (!rightClicks.isEmpty() && now - rightClicks.peekFirst() > 1000) rightClicks.pollFirst();
    }

    private static void drawCps(DrawContext context, MinecraftClient client) {
        drawLabel(context, client, CPS, "CPS: " + leftClicks.size() + " | " + rightClicks.size(), 5, 45);
    }

    // pozycja twojego gracza
    private static void drawCoords(DrawContext context, MinecraftClient client) {
        if (client.player == null) return;
        String text = "X: " + client.player.getBlockX() + "  Y: " + client.player.getBlockY()
                + "  Z: " + client.player.getBlockZ();
        drawLabel(context, client, COORDS, text, 5, 60);
    }

    private static void drawHour(DrawContext context, MinecraftClient client) {
        String time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
        float x = (context.getScaledWindowWidth() - client.textRenderer.getWidth(time) * HOUR.scale) / 2;
        drawLabel(context, client, HOUR, time, x, 5);
    }

    private static void drawLabel(DrawContext context, MinecraftClient client, HudItem e, String text,
                                  float baseX, float baseY) {
        place(context, e, baseX, baseY, client.textRenderer.getWidth(text), 9);
        context.drawTextWithShadow(client.textRenderer, text, 0, 0, 0xFFFFFFFF);
        context.getMatrices().pop();
    }

    // przybliżone TPS: ile ticków świata minęło przez około 5 sekund
    private static void updateTps(MinecraftClient client) {
        long now = System.currentTimeMillis();
        long ticks = client.world.getTime();
        long passed = now - sampleTime;
        if (passed < 5000) return;
        if (passed < 7000 && ticks >= sampleTicks) {
            tps = Math.min(20f, (ticks - sampleTicks) * 1000f / passed);
        } else {
            tps = -1;
        }
        sampleTime = now;
        sampleTicks = ticks;
    }

    // równe odstępy, ostatnia kategoria dotyka prawej krawędzi
    private int tabX(int i) {
        int gap = (panelWidth() - CATEGORIES.length * TAB_WIDTH) / CATEGORIES.length;
        return panelWidth() - (CATEGORIES.length - i) * TAB_WIDTH - (CATEGORIES.length - 1 - i) * gap;
    }

    public MenuScreen() {
        super(Text.literal("MEDUZA CLIENT"));
    }

    // wielkość tekstu i przycisków (max 2x)
    private float scale() {
        return Math.min(2.0f, Math.min(width * 0.92f / 320, height * 0.9f / 180));
    }

    // okno zajmuje prawie cały ekran
    private int panelWidth() {
        return (int) (width * 0.92f / scale());
    }

    private int panelHeight() {
        return (int) (height * 0.9f / scale());
    }

    private float left() {
        float x = (width - panelWidth() * scale()) / 2 + offsetX;
        return Math.max(40 - panelWidth() * scale(), Math.min(x, width - 40));
    }

    private float top() {
        float y = (height - panelHeight() * scale()) / 2 + offsetY;
        return Math.max(0, Math.min(y, height - 22 * scale()));
    }

    // poniżej 100% przyciemnia, powyżej rozjaśnia
    private static int shade(int argb) {
        float f = brightness / 100f;
        int result = argb & 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int c = (argb >> shift) & 0xFF;
            float v = f <= 1 ? c * (0.2f + 0.8f * f) : c + (255 - c) * (f - 1) * 0.7f;
            result |= Math.round(v) << shift;
        }
        return result;
    }

    // ciemny napis na jasnym tle, biały na ciemnym
    private static int textColor(int fill) {
        int light = (((fill >> 16) & 0xFF) * 3 + ((fill >> 8) & 0xFF) * 6 + (fill & 0xFF)) / 10;
        return light > 140 ? 0xFF101010 : 0xFFFFFFFF;
    }

    private void box(DrawContext context, int x, int y, int w, int h, int fill, String label) {
        Gui.button(context, textRenderer, x, y, w, h, shade(fill), label);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        if (hudEdit) { // bez rozmycia i bez okna menu
            drawHudEditor(context, mouseX, mouseY);
            return;
        }
        super.renderBackground(context, mouseX, mouseY, delta);
        int[] theme = THEMES[color];
        int w = panelWidth();

        context.getMatrices().push();
        context.getMatrices().translate(left(), top(), 0);
        context.getMatrices().scale(scale(), scale(), 1);

        Gui.mouse((mouseX - left()) / scale(), (mouseY - top()) / scale());
        Gui.panel(context, textRenderer, w, panelHeight(), shade(theme[0]), shade(theme[1]), title.getString());

        Gui.view(selected + " " + (editing == null ? "" : editing.name) + editingView + editingBrightness + editingGlow + editingKnife + editingBinds + editingEffect + editingAntiTrap + editingHitColor);
        if (!inSettings()) { // w ustawieniach jest tylko przycisk "Wróć"
            for (int i = 0; i < CATEGORIES.length; i++) {
                box(context, catX(i), 26, CAT_W, CAT_H, i == selected ? theme[1] : theme[2], CATEGORIES[i]);
            }
        }

        int y = 46;
        int half = (w - 24) / 2;
        int right = 14 + half;
        if (editingBinds) {
            box(context, 10, 46, w - 20, 20, theme[1], "< Wróć (lewy: zmień, prawy: usuń)");
            int n = 0;
            for (var bind : BINDS.entrySet()) {
                String key = InputUtil.fromKeyCode(bind.getValue(), 0).getLocalizedText().getString();
                box(context, bindX(n), bindY(n), bindW(), ROW_H, theme[2], bind.getKey() + " [" + key + "]");
                n++;
            }
            if (BINDS.isEmpty()) {
                box(context, 10, 68, w - 20, 20, theme[2], "Brak bindów: kliknij kółkiem na module");
            }
        } else if (editing != null) {
            box(context, 10, 46, w - 20, 20, theme[1], "< Wróć (" + editing.name + ")");
            box(context, 10, 68, half, 20, theme[2], "Mniejsze (-)");
            box(context, right, 68, half, 20, theme[2], "Większe (+) " + Math.round(editing.scale * 100) + "%");
            box(context, 10, 90, half, 20, theme[2], "W lewo");
            box(context, right, 90, half, 20, theme[2], "W prawo");
            box(context, 10, 112, half, 20, theme[2], "W górę");
            box(context, right, 112, half, 20, theme[2], "W dół");
            box(context, 10, 134, w - 20, 20, theme[2], "Reset");
            if (editing == ARMOR || editing == USE) {
                int mode = editing == ARMOR ? armorMode : useMode;
                box(context, 10, 156, w - 20, 20, theme[2], "Wytrzymałość: " + MODES[mode]);
            }
        } else if (editingView) {
            box(context, 10, 46, half, 20, theme[1], "< Wróć (View Model)");
            box(context, right, 46, half, 20, theme[2], "Działa na: " + ViewModel.SIDES[ViewModel.side]);
            box(context, 10, 68, half, 20, theme[2], "Mniejsze (-)");
            box(context, right, 68, half, 20, theme[2], "Większe (+) " + Math.round(ViewModel.size * 100) + "%");
            box(context, 10, 90, half, 20, theme[2], "X - (lewo)");
            box(context, right, 90, half, 20, theme[2], "X + (prawo) " + String.format("%.2f", ViewModel.x));
            box(context, 10, 112, half, 20, theme[2], "Y - (dół)");
            box(context, right, 112, half, 20, theme[2], "Y + (góra) " + String.format("%.2f", ViewModel.y));
            box(context, 10, 134, half, 20, theme[2], "Z - (dalej)");
            box(context, right, 134, half, 20, theme[2], "Z + (bliżej) " + String.format("%.2f", ViewModel.z));
            box(context, 10, 156, half, 20, theme[2], "Reset");
            box(context, right, 156, half, 20, theme[2], "Ręka: " + ViewModel.HANDS[ViewModel.hand]);
        } else if (editingBrightness) {
            box(context, 10, 46, w - 20, 20, theme[1], "< Wróć (Jasność " + brightness + "%)");
            box(context, 10, 68, half, 20, theme[2], "-10%");
            box(context, right, 68, half, 20, theme[2], "+10%");
            box(context, 10, 90, half, 20, theme[2], "-1%");
            box(context, right, 90, half, 20, theme[2], "+1%");
            box(context, 10, 112, w - 20, 20, theme[2], "Reset (100%)");
        } else if (editingKnife) {
            box(context, 10, 46, half, 20, theme[1], "< Wróć (Knife)");
            String lookKey = InputUtil.fromKeyCode(Knife.inspectKey, 0).getLocalizedText().getString();
            box(context, right, 46, half, 20, theme[2],
                    INSPECT.equals(waiting) ? "Naciśnij klawisz..." : "Oglądanie: " + lookKey);
            for (int i = 0; i < Knife.STYLES.length; i++) {
                box(context, 10, 68 + i * 22, w - 20, 20, i == Knife.style ? theme[1] : theme[2], Knife.STYLES[i]);
            }
        } else if (editingHitColor) {
            box(context, 10, 46, w - 20, 20, theme[1], "< Wróć (HitColor)");
            for (int i = 0; i < HitColor.STYLES.length; i++) { // dwie kolumny
                box(context, i % 2 == 0 ? 10 : right, 68 + (i / 2) * 22, half, 20,
                        i == HitColor.style ? theme[1] : theme[2], HitColor.STYLES[i]);
            }
        } else if (editingAntiTrap) {
            box(context, 10, 46, w - 20, 20, theme[1], "< Wróć (AntiTrap)");
            for (int i = 0; i < AntiTrap.NAMES.length; i++) {
                box(context, 10, 68 + i * 22, w - 20, 20, AntiTrap.hide[i] ? theme[1] : theme[2],
                        AntiTrap.NAMES[i] + (AntiTrap.hide[i] ? ": ukryte" : ": widoczne"));
            }
        } else if (editingEffect) {
            box(context, 10, 46, w - 20, 20, theme[1], "< Wróć (Effect)");
            for (int i = 0; i < HitEffect.STYLES.length; i++) {
                box(context, 10, 68 + i * 22, w - 20, 20, i == HitEffect.style ? theme[1] : theme[2], HitEffect.STYLES[i]);
            }
        } else if (editingGlow) {
            box(context, 10, 46, w - 20, 20, theme[1], "< Wróć (Glow)");
            for (int i = 0; i < Glow.STYLES.length; i++) {
                box(context, 10, 68 + i * 22, w - 20, 20, i == Glow.style ? theme[1] : theme[2], Glow.STYLES[i]);
            }
        } else if (selected == 0) {
            circle(context, 0, NameProtect.enabled, "NameProtect" + (NameProtect.enabled ? ": ON" : ": OFF"));
            circle(context, 1, bindsOn, "Bind" + (bindsOn ? ": ON" : ": OFF"));
            circle(context, 2, AntiTrap.enabled, "AntiTrap" + (AntiTrap.enabled ? ": ON" : ": OFF"));
            circle(context, 3, noSignGui, "NoSignGui" + (noSignGui ? ": ON" : ": OFF"));
            circle(context, 4, NameTags.enabled, "NameTags" + (NameTags.enabled ? ": ON" : ": OFF")
                    + (NameTags.percent ? " (%)" : " (cyfry)"));
            circle(context, 5, HitColor.enabled, "HitColor" + (HitColor.enabled ? ": ON" : ": OFF"));
            circle(context, 6, Tracker.enabled, "Tracker" + (Tracker.enabled ? ": ON" : ": OFF"));
            y = 134;
            for (Module module : ModuleManager.MODULES) {
                String label = module.getName() + (module.isEnabled() ? ": ON" : ": OFF");
                box(context, 10, y, w - 20, 20, module.isEnabled() ? theme[1] : theme[2], label);
                y += 22;
            }
        } else if (selected == GAME) {
            for (int n = 0; n < STATS.length; n++) {
                circle(context, n, statOn[n], STATS[n] + (statOn[n] ? ": ON" : ": OFF"));
            }
            toggleCircle(context, POTIONS, 3);
            toggleCircle(context, USE, 4);
            toggleCircle(context, ARMOR, 5);
            circle(context, 6, ViewModel.enabled, "View Model" + (ViewModel.enabled ? ": ON" : ": OFF"));
            toggleCircle(context, CPS, 7);
            toggleCircle(context, HOUR, 8);
            toggleCircle(context, COORDS, 9);
            toggleCircle(context, SWORD_INFO, 10);
            toggleCircle(context, HEARTS, 11);
        } else if (selected == HUD) {
            toggleCircle(context, INVENTORY, 0);
            circle(context, 1, false, "Edytor HUD");
            toggleCircle(context, ARRAY_LIST, 2);
        } else if (selected == VISUALS) {
            circle(context, 0, false, "Kolor: " + COLOR_NAMES[color]);
            circle(context, 1, false, "Jasność: " + brightness + "%");
            circle(context, 2, Glow.enabled, "Glow" + (Glow.enabled ? ": ON" : ": OFF"));
            circle(context, 3, Knife.enabled, "Knife" + (Knife.enabled ? ": ON" : ": OFF"));
            circle(context, 4, HitEffect.enabled, "Effect" + (HitEffect.enabled ? ": ON" : ": OFF"));
            if (colorsOpen) {
                for (int n = 0; n < COLOR_NAMES.length; n++) {
                    circle(context, 5 + n, n == color, COLOR_NAMES[n] + (n == color ? ": ON" : ": OFF"));
                }
            }
        }

        if (waiting != null && !INSPECT.equals(waiting)) {
            box(context, 10, 160, w - 20, 18, theme[1],
                    "Naciśnij klawisz: " + waiting + " (Esc = anuluj)");
        }

        context.getMatrices().pop();

        // podgląd w czasie ustawiania
        if (editing != null && client != null) {
            if (editing == INVENTORY) drawInventory(context, client);
            if (editing == POTIONS) drawPotions(context, client, true);
            if (editing == ARMOR) drawArmor(context, client, true);
            if (editing == CPS) drawCps(context, client);
            if (editing == HOUR) drawHour(context, client);
            if (editing == USE) drawUse(context, client, true);
            if (editing == COORDS) drawCoords(context, client);
            if (editing == ARRAY_LIST) drawArrayList(context, client, true);
            if (editing == SWORD_INFO) drawSwordInfo(context, client, true);
            if (editing == HEARTS) drawHearts(context, client, true);
        }
    }

    // koła: kategorie u góry, moduły w siatce po 5
    private static final int CAT_W = 64;
    private static final int CAT_H = 15;
    private static final int ROW_H = 19; // moduły w dwóch kolumnach

    private int catX(int i) {
        int total = CATEGORIES.length * CAT_W + (CATEGORIES.length - 1) * 10;
        return (panelWidth() - total) / 2 + i * (CAT_W + 10);
    }

    private int rowW() {
        return (panelWidth() - 24) / 2;
    }

    private int dotX(int n) {
        return 10 + (n % 2) * (rowW() + 4);
    }

    private int dotY(int n) {
        return 46 + (n / 2) * 22;
    }

    private boolean inSettings() {
        return editing != null || editingView || editingBrightness || editingGlow || editingKnife || editingBinds || editingEffect || editingAntiTrap || editingHitColor;
    }

    private boolean onDot(double mx, double my, int n) {
        return inside(mx, my, dotX(n), dotY(n), rowW(), ROW_H);
    }

    private void circle(DrawContext context, int n, boolean active, String label) {
        box(context, dotX(n), dotY(n), rowW(), ROW_H, THEMES[color][2], label);
    }

    private void toggleCircle(DrawContext context, HudItem e, int n) {
        circle(context, n, e.on, e.name + (e.on ? ": ON" : ": OFF"));
    }

    // lewy przycisk włącza, prawy otwiera ustawienia
    private boolean clickItem(HudItem e, double mx, double my, int n, int button) {
        if (!onDot(mx, my, n)) return false;
        if (button == 0) e.on = !e.on;
        if (button == 1) editing = e;
        return true;
    }

    private boolean clickSettings(double mx, double my) {
        int w = panelWidth();
        int half = (w - 24) / 2;
        int right = 14 + half;
        HudItem e = editing;
        if (inside(mx, my, 10, 46, w - 20, 20)) editing = null;
        else if (inside(mx, my, 10, 68, half, 20)) e.scale = Math.max(0.5f, e.scale - 0.1f);
        else if (inside(mx, my, right, 68, half, 20)) e.scale = Math.min(2.0f, e.scale + 0.1f);
        else if (inside(mx, my, 10, 90, half, 20)) e.x -= 10;
        else if (inside(mx, my, right, 90, half, 20)) e.x += 10;
        else if (inside(mx, my, 10, 112, half, 20)) e.y -= 10;
        else if (inside(mx, my, right, 112, half, 20)) e.y += 10;
        else if (inside(mx, my, 10, 134, w - 20, 20)) {
            e.scale = 1.0f;
            e.x = 0;
            e.y = 0;
        } else if (e == ARMOR && inside(mx, my, 10, 156, w - 20, 20)) {
            armorMode = (armorMode + 1) % MODES.length;
        } else if (e == USE && inside(mx, my, 10, 156, w - 20, 20)) {
            useMode = (useMode + 1) % MODES.length;
        } else return false;
        return true;
    }

    private boolean clickView(double mx, double my) {
        int w = panelWidth();
        int half = (w - 24) / 2;
        int right = 14 + half;
        if (inside(mx, my, 10, 46, half, 20)) editingView = false;
        else if (inside(mx, my, right, 46, half, 20)) {
            ViewModel.side = (ViewModel.side + 1) % ViewModel.SIDES.length;
        }
        else if (inside(mx, my, 10, 68, half, 20)) ViewModel.size = Math.max(0.2f, ViewModel.size - 0.1f);
        else if (inside(mx, my, right, 68, half, 20)) ViewModel.size = Math.min(3.0f, ViewModel.size + 0.1f);
        else if (inside(mx, my, 10, 90, half, 20)) ViewModel.x -= 0.05f;
        else if (inside(mx, my, right, 90, half, 20)) ViewModel.x += 0.05f;
        else if (inside(mx, my, 10, 112, half, 20)) ViewModel.y -= 0.05f;
        else if (inside(mx, my, right, 112, half, 20)) ViewModel.y += 0.05f;
        else if (inside(mx, my, 10, 134, half, 20)) ViewModel.z -= 0.05f;
        else if (inside(mx, my, right, 134, half, 20)) ViewModel.z += 0.05f;
        else if (inside(mx, my, 10, 156, half, 20)) {
            ViewModel.x = 0;
            ViewModel.y = 0;
            ViewModel.z = 0;
            ViewModel.size = 1.0f;
            ViewModel.hand = 0;
            ViewModel.side = 0;
        } else if (inside(mx, my, right, 156, half, 20)) {
            ViewModel.hand = (ViewModel.hand + 1) % ViewModel.HANDS.length;
        } else return false;
        return true;
    }

    private boolean clickBrightness(double mx, double my) {
        int w = panelWidth();
        int half = (w - 24) / 2;
        int right = 14 + half;
        int value = brightness;
        if (inside(mx, my, 10, 46, w - 20, 20)) editingBrightness = false;
        else if (inside(mx, my, 10, 68, half, 20)) value -= 10;
        else if (inside(mx, my, right, 68, half, 20)) value += 10;
        else if (inside(mx, my, 10, 90, half, 20)) value -= 1;
        else if (inside(mx, my, right, 90, half, 20)) value += 1;
        else if (inside(mx, my, 10, 112, w - 20, 20)) value = 100;
        else return false;
        brightness = Math.max(1, Math.min(200, value));
        return true;
    }

    private boolean clickKnife(double mx, double my) {
        int w = panelWidth();
        int half = (w - 24) / 2;
        if (inside(mx, my, 10, 46, half, 20)) {
            editingKnife = false;
            waiting = null;
            return true;
        }
        if (inside(mx, my, 14 + half, 46, half, 20)) {
            waiting = INSPECT;
            return true;
        }
        for (int i = 0; i < Knife.STYLES.length; i++) {
            if (inside(mx, my, 10, 68 + i * 22, w - 20, 20)) {
                Knife.style = i;
                Knife.enabled = true;
                return true;
            }
        }
        return false;
    }

    private boolean clickEffect(double mx, double my) {
        int w = panelWidth();
        if (inside(mx, my, 10, 46, w - 20, 20)) {
            editingEffect = false;
            return true;
        }
        for (int i = 0; i < HitEffect.STYLES.length; i++) {
            if (inside(mx, my, 10, 68 + i * 22, w - 20, 20)) {
                HitEffect.style = i;
                HitEffect.enabled = true;
                return true;
            }
        }
        return false;
    }

    private boolean clickHitColor(double mx, double my) {
        int w = panelWidth();
        int half = (w - 24) / 2;
        if (inside(mx, my, 10, 46, w - 20, 20)) {
            editingHitColor = false;
            return true;
        }
        for (int i = 0; i < HitColor.STYLES.length; i++) {
            if (inside(mx, my, i % 2 == 0 ? 10 : 14 + half, 68 + (i / 2) * 22, half, 20)) {
                HitColor.style = i;
                HitColor.enabled = true;
                return true;
            }
        }
        return false;
    }

    private boolean clickAntiTrap(double mx, double my) {
        int w = panelWidth();
        if (inside(mx, my, 10, 46, w - 20, 20)) {
            editingAntiTrap = false;
            return true;
        }
        for (int i = 0; i < AntiTrap.NAMES.length; i++) {
            if (inside(mx, my, 10, 68 + i * 22, w - 20, 20)) {
                AntiTrap.hide[i] = !AntiTrap.hide[i];
                return true;
            }
        }
        return false;
    }

    private boolean clickGlow(double mx, double my) {
        int w = panelWidth();
        if (inside(mx, my, 10, 46, w - 20, 20)) {
            editingGlow = false;
            return true;
        }
        for (int i = 0; i < Glow.STYLES.length; i++) {
            if (inside(mx, my, 10, 68 + i * 22, w - 20, 20)) {
                Glow.style = i;
                Glow.enabled = true; // żeby zmianę było widać
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (hudEdit) {
            HudItem e = itemAt(mouseX, mouseY);
            if (e != null && button == 0) grabbed = e;
            if (e != null && button == 1) {
                e.x = 0;
                e.y = 0;
                e.scale = 1.0f;
            }
            return true;
        }
        double mx = (mouseX - left()) / scale();
        double my = (mouseY - top()) / scale();
        int w = panelWidth();

        if (button == 0 && inside(mx, my, 0, 0, w, 22)) {
            dragging = true;
            return true;
        }
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (!inSettings() && button == 0 && inside(mx, my, catX(i), 26, CAT_W, CAT_H)) {
                selected = i;
                colorsOpen = false;
                editing = null;
                editingView = false;
                editingBrightness = false;
                editingGlow = false;
                editingKnife = false;
                editingEffect = false;
                editingAntiTrap = false;
                editingHitColor = false;
                waiting = null;
                return true;
            }
        }
        if (editingBinds) {
            if (clickBinds(mx, my, button)) return true;
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (!inSettings() && button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            String id = moduleAt(mx, my);
            if (id != null) {
                waiting = id;
                return true;
            }
        }
        if (inSettings()) {
            boolean used = button == 0 && (editingHitColor ? clickHitColor(mx, my) : editingAntiTrap ? clickAntiTrap(mx, my) : editing != null ? clickSettings(mx, my)
                    : editingView ? clickView(mx, my)
                    : editingGlow ? clickGlow(mx, my) : editingEffect ? clickEffect(mx, my) : editingKnife ? clickKnife(mx, my) : clickBrightness(mx, my));
            if (used) return true;
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (selected == 0) {
            if (button == 0 && onDot(mx, my, 0)) {
                NameProtect.enabled = !NameProtect.enabled;
                return true;
            }
            if (onDot(mx, my, 1)) {
                if (button == 0) bindsOn = !bindsOn;
                if (button == 1) editingBinds = true;
                return true;
            }
            if (onDot(mx, my, 2)) {
                if (button == 0) AntiTrap.enabled = !AntiTrap.enabled;
                if (button == 1) editingAntiTrap = true;
                return true;
            }
            if (onDot(mx, my, 4)) { // lewy włącza, prawy zmienia cyfry / procenty
                if (button == 0) NameTags.enabled = !NameTags.enabled;
                if (button == 1) NameTags.percent = !NameTags.percent;
                return true;
            }
            if (onDot(mx, my, 5)) {
                if (button == 0) HitColor.enabled = !HitColor.enabled;
                if (button == 1) editingHitColor = true;
                return true;
            }
            if (button == 0 && onDot(mx, my, 6)) {
                Tracker.enabled = !Tracker.enabled;
                return true;
            }
            if (button == 0 && onDot(mx, my, 3)) {
                noSignGui = !noSignGui;
                return true;
            }
            int y = 134;
            for (Module module : ModuleManager.MODULES) {
                if (button == 0 && inside(mx, my, 10, y, w - 20, 20)) {
                    module.toggle();
                    return true;
                }
                y += 22;
            }
        }
        if (selected == GAME) {
            for (int n = 0; n < STATS.length; n++) {
                if (button == 0 && onDot(mx, my, n)) {
                    statOn[n] = !statOn[n];
                    return true;
                }
            }
            if (onDot(mx, my, 6)) {
                if (button == 0) ViewModel.enabled = !ViewModel.enabled;
                if (button == 1) {
                    editingView = true;
                    ViewModel.enabled = true; // żeby zmiany było widać
                }
                return true;
            }
            if (clickItem(POTIONS, mx, my, 3, button)) return true;
            if (clickItem(USE, mx, my, 4, button)) return true;
            if (clickItem(ARMOR, mx, my, 5, button)) return true;
            if (clickItem(CPS, mx, my, 7, button)) return true;
            if (clickItem(HOUR, mx, my, 8, button)) return true;
            if (clickItem(COORDS, mx, my, 9, button)) return true;
            if (clickItem(SWORD_INFO, mx, my, 10, button)) return true;
            if (clickItem(HEARTS, mx, my, 11, button)) return true;
        }
        if (selected == HUD && clickItem(INVENTORY, mx, my, 0, button)) return true;
        if (selected == HUD && clickItem(ARRAY_LIST, mx, my, 2, button)) return true;
        if (selected == HUD && button == 0 && onDot(mx, my, 1)) {
            hudEdit = true;
            return true;
        }
        if (selected == VISUALS) {
            // Knife: lewy włącza, prawy otwiera wybór koloru
            if (onDot(mx, my, 3)) {
                if (button == 0) Knife.enabled = !Knife.enabled;
                if (button == 1) editingKnife = true;
                return true;
            }
            if (onDot(mx, my, 4)) {
                if (button == 0) HitEffect.enabled = !HitEffect.enabled;
                if (button == 1) editingEffect = true;
                return true;
            }
            // Glow: lewy włącza, prawy otwiera wybór koloru
            if (onDot(mx, my, 2)) {
                if (button == 0) Glow.enabled = !Glow.enabled;
                if (button == 1) editingGlow = true;
                return true;
            }
            // prawy przycisk rozwija i zwija listę
            if (button == 1 && onDot(mx, my, 0)) {
                colorsOpen = !colorsOpen;
                return true;
            }
            if (onDot(mx, my, 1)) {
                editingBrightness = true;
                return true;
            }
            if (button == 0 && colorsOpen) {
                for (int n = 0; n < COLOR_NAMES.length; n++) {
                    if (onDot(mx, my, 5 + n)) {
                        color = n;
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (hudEdit) {
            if (grabbed != null) {
                grabbed.x += (float) deltaX;
                grabbed.y += (float) deltaY;
            }
            return true;
        }
        if (dragging) {
            float x = left() + (float) deltaX;
            float y = top() + (float) deltaY;
            offsetX = x - (width - panelWidth() * scale()) / 2;
            offsetY = y - (height - panelHeight() * scale()) / 2;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        grabbed = null;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (hudEdit && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            hudEdit = false;
            grabbed = null;
            return true;
        }
        if (waiting != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                waiting = null;
            } else if (keyCode >= 0 && INSPECT.equals(waiting)) {
                if (!Wh1skClient.menuKey.matchesKey(keyCode, scanCode)) {
                    Knife.inspectKey = keyCode;
                    lookHeld = true;
                    waiting = null;
                }
            } else if (keyCode >= 0 && !Wh1skClient.menuKey.matchesKey(keyCode, scanCode)) {
                BINDS.put(waiting, keyCode);
                held.add(waiting); // nie przełącza od razu po zapisaniu
                bindsOn = true;
                waiting = null;
            }
            return true;
        }
        if (Wh1skClient.menuKey.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // zapis po każdym zamknięciu menu
    @Override
    public void removed() {
        save();
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
