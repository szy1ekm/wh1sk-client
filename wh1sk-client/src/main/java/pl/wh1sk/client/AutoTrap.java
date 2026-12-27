package pl.wh1sk.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** AutoTrap, category Combat. Call init() once from your client initializer. */
public final class AutoTrap {
    public enum TargetBy { Distance, FOV, Health }
    public enum PlaceTiming { Default, Vanilla }
    public enum TrapMode { Full, Legs, Head }
    public enum Interact { Vanilla, Strict, Legit, AirPlace }
    public enum Rotate { None, Default }

    // Settings (names and defaults as in Better-Trees)
    public static boolean enabled = false;
    public static TargetBy targetBy = TargetBy.Distance;      // "Target By"
    public static boolean movingPlayers = false;              // "MovingPlayers"
    public static PlaceTiming placeTiming = PlaceTiming.Default; // "Place Timing"
    public static int blocksPerTick = 8;                      // "Block/Tick" 1-12
    public static int placeDelay = 3;                         // "Delay/Place" 0-10
    public static TrapMode trapMode = TrapMode.Full;          // "Trap Mode"
    public static boolean noFly = false;                      // "NoFly"
    public static float range = 5.0f;                         // "Range" 0-7
    public static Interact interact = Interact.Strict;        // "Interact"
    public static Rotate rotate = Rotate.None;                // "Rotate"
    public static boolean swing = false;                      // "Swing"
    public static boolean onEat = false;                      // Pause: "On Eat"
    public static boolean onBreak = false;                    // Pause: "On Break"

    private static int delay = 0;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(AutoTrap::tick);
    }

    private static void tick(MinecraftClient mc) {
        if (!enabled || mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (delay > 0) { delay--; return; }
        if (onEat && mc.player.isUsingItem()) return;
        if (onBreak && mc.interactionManager.isBreakingBlock()) return;

        PlayerEntity target = findTarget(mc);
        if (target == null) return;

        int slot = findBlockSlot(mc);
        if (slot < 0) return;

        int limit = placeTiming == PlaceTiming.Vanilla ? 1 : blocksPerTick;
        int placed = 0;
        int oldSlot = mc.player.getInventory().selectedSlot;

        for (BlockPos pos : positions(target)) {
            if (placed >= limit) break;
            if (noFly && pos.equals(target.getBlockPos().down())
                    && mc.world.getBlockState(pos.down()).isReplaceable()) continue;
            BlockHitResult hit = hitFor(mc, pos);
            if (hit == null) continue;
            if (placed == 0) select(mc, slot);
            if (rotate == Rotate.Default) look(mc, hit.getPos());
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            if (swing) mc.player.swingHand(Hand.MAIN_HAND);
            placed++;
        }

        if (placed > 0) {
            select(mc, oldSlot);
            delay = placeDelay;
        }
    }

    private static PlayerEntity findTarget(MinecraftClient mc) {
        Comparator<PlayerEntity> order = switch (targetBy) {
            case Distance -> Comparator.comparingDouble(p -> mc.player.squaredDistanceTo(p));
            case Health -> Comparator.comparingDouble(p -> p.getHealth() + p.getAbsorptionAmount());
            case FOV -> Comparator.comparingDouble(p -> {
                Vec3d dir = p.getEyePos().subtract(mc.player.getEyePos()).normalize();
                return -dir.dotProduct(mc.player.getRotationVec(1.0f));
            });
        };
        return mc.world.getPlayers().stream()
                .map(p -> (PlayerEntity) p)
                .filter(p -> p != mc.player && p.isAlive() && !p.isSpectator())
                .filter(p -> mc.player.distanceTo(p) <= range)
                .filter(p -> movingPlayers || p.getVelocity().lengthSquared() <= 0.08)
                .min(order)
                .orElse(null);
    }

    // Lower blocks first, so higher ones have something to attach to
    private static List<BlockPos> positions(PlayerEntity target) {
        BlockPos feet = target.getBlockPos();
        List<BlockPos> list = new ArrayList<>();
        List<Direction> sides = Direction.Type.HORIZONTAL.stream().toList();

        if (trapMode == TrapMode.Full) list.add(feet.down());
        if (trapMode != TrapMode.Head) {
            for (Direction d : sides) list.add(feet.offset(d));
        }
        if (trapMode != TrapMode.Legs) {
            for (Direction d : sides) list.add(feet.offset(d).up());
            // support column next to the head block
            list.add(feet.offset(Direction.NORTH).up(2));
            list.add(feet.up(2));
        }
        return list;
    }

    // Returns null if the block can't be placed there right now
    private static BlockHitResult hitFor(MinecraftClient mc, BlockPos pos) {
        if (!mc.world.getBlockState(pos).isReplaceable()) return null;
        if (!mc.world.canPlace(Blocks.OBSIDIAN.getDefaultState(), pos, ShapeContext.absent())) return null;
        if (mc.player.getEyePos().distanceTo(pos.toCenterPos()) > range) return null;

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

    private static int findBlockSlot(MinecraftClient mc) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.OBSIDIAN)) return i;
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
