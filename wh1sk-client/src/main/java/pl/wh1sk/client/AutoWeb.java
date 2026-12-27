package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** AutoWeb, category Combat. Call init() once from your client initializer. */
public final class AutoWeb {
    public enum PlaceTiming { Default, Vanilla }
    public enum Interact { Vanilla, Strict, Legit, AirPlace }
    public enum Rotate { None, Default }

    public static boolean enabled = false;
    public static int range = 5;                  // "Range" 1-7
    public static int wallRange = 5;              // "WallRange" 1-7
    public static PlaceTiming placeTiming = PlaceTiming.Default; // "PlaceTiming"
    public static int blocksPerTick = 8;          // "Block/Tick" 1-12
    public static int placeDelay = 3;             // "Delay/Place" 0-10
    public static Interact interact = Interact.Strict; // "Interact"
    public static Rotate rotate = Rotate.None;    // "Rotate"
    // "Selection"
    public static boolean head = true;            // "Head"
    public static boolean leggs = true;           // "Leggs"
    public static boolean surround = true;        // "Surround"
    public static boolean upperSurround = false;  // "UpperSurround"

    private static int delay = 0;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(AutoWeb::tick);
    }

    private static void tick(MinecraftClient mc) {
        if (!enabled || mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (delay > 0) { delay--; return; }

        PlayerEntity target = mc.world.getPlayers().stream()
                .map(p -> (PlayerEntity) p)
                .filter(p -> p != mc.player && p.isAlive() && !p.isSpectator())
                .filter(p -> mc.player.distanceTo(p) <= range)
                .min(Comparator.comparingDouble(p -> mc.player.squaredDistanceTo(p)))
                .orElse(null);
        if (target == null) return;

        int slot = findWebSlot(mc);
        if (slot < 0) return;

        int limit = placeTiming == PlaceTiming.Vanilla ? 1 : blocksPerTick;
        int placed = 0;
        int oldSlot = mc.player.getInventory().selectedSlot;

        for (BlockPos pos : positions(target.getBlockPos())) {
            if (placed >= limit) break;
            BlockHitResult hit = hitFor(mc, pos);
            if (hit == null) continue;
            if (placed == 0) select(mc, slot);
            if (rotate == Rotate.Default) look(mc, hit.getPos());
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            placed++;
        }

        if (placed > 0) {
            select(mc, oldSlot);
            delay = placeDelay;
        }
    }

    private static List<BlockPos> positions(BlockPos feet) {
        List<BlockPos> list = new ArrayList<>();
        if (leggs) list.add(feet);
        if (head) list.add(feet.up());
        if (surround) {
            for (Direction d : Direction.Type.HORIZONTAL) list.add(feet.offset(d));
        }
        if (upperSurround) {
            for (Direction d : Direction.Type.HORIZONTAL) list.add(feet.offset(d).up());
        }
        return list;
    }

    private static BlockHitResult hitFor(MinecraftClient mc, BlockPos pos) {
        if (!mc.world.getBlockState(pos).isReplaceable()) return null;
        if (mc.world.getBlockState(pos).isOf(Blocks.COBWEB)) return null;

        Vec3d eyes = mc.player.getEyePos();
        double distance = eyes.distanceTo(pos.toCenterPos());
        if (distance > range) return null;

        // behind a wall the shorter WallRange applies
        BlockHitResult ray = mc.world.raycast(new RaycastContext(eyes,
                pos.toCenterPos().add(0, 0.5, 0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        if (ray.getType() == HitResult.Type.BLOCK && !ray.getBlockPos().equals(pos)
                && distance > wallRange) return null;

        for (Direction d : Direction.values()) {
            BlockPos neighbor = pos.offset(d);
            if (mc.world.getBlockState(neighbor).isReplaceable()) continue;
            Direction face = d.getOpposite();
            Vec3d point = neighbor.toCenterPos().add(Vec3d.of(face.getVector()).multiply(0.5));
            return new BlockHitResult(point, face, neighbor, false);
        }
        if (interact == Interact.AirPlace) {
            return new BlockHitResult(pos.toCenterPos(), Direction.UP, pos, false);
        }
        return null;
    }

    private static int findWebSlot(MinecraftClient mc) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.COBWEB)) return i;
        }
        return -1;
    }

    private static void select(MinecraftClient mc, int slot) {
        mc.player.getInventory().selectedSlot = slot;
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    private static void look(MinecraftClient mc, Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                yaw, pitch, mc.player.isOnGround(), mc.player.horizontalCollision));
    }
}
