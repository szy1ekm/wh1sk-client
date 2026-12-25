package pl.wh1sk.client;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;

public class ViewModel {
    public static boolean enabled = false;
    public static float x = 0;
    public static float y = 0;
    public static float z = 0;
    public static float size = 1.0f;

    public static int hand = 0; // 0 = z gry, 1 = prawa, 2 = lewa
    public static final String[] HANDS = {"Z gry", "Prawa", "Lewa"};

    // na którą rękę działają X/Y/Z i rozmiar: 0 = obie, 1 = tylko prawa, 2 = tylko lewa
    public static int side = 0;
    public static final String[] SIDES = {"obie", "tylko prawa", "tylko lewa"};

    public static boolean applies(Arm arm) {
        if (side == 1) return arm == Arm.RIGHT;
        if (side == 2) return arm == Arm.LEFT;
        return true;
    }

    // ręka, w której mod pokazuje przedmiot
    public static Arm arm(PlayerEntity player) {
        if (enabled && hand == 1) return Arm.RIGHT;
        if (enabled && hand == 2) return Arm.LEFT;
        return player.getMainArm();
    }
}
