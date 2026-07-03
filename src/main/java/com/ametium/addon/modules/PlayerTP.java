package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

public class PlayerTP extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgTP = settings.createGroup("Teleport");

    private final Setting<TargetMode> targetMode = sgGeneral.add(new EnumSetting.Builder<TargetMode>()
        .name("target-mode")
        .defaultValue(TargetMode.Nearest)
        .build());
    private final Setting<String> specificPlayer = sgGeneral.add(new StringSetting.Builder()
        .name("specific-player")
        .defaultValue("")
        .visible(() -> targetMode.get() == TargetMode.Specific)
        .build());
    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .defaultValue(200.0)
        .min(1.0)
        .max(200.0)
        .build());
    private final Setting<Double> maxStepSize = sgGeneral.add(new DoubleSetting.Builder()
        .name("max-step-size")
        .defaultValue(200.0)
        .min(0.1)
        .max(200.0)
        .build());
    private final Setting<Boolean> ignoreFriends = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-friends")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> disableAtTarget = sgGeneral.add(new BoolSetting.Builder()
        .name("disable-at-target")
        .defaultValue(false)
        .build());
    private final Setting<TpMode> tpMode = sgTP.add(new EnumSetting.Builder<TpMode>()
        .name("tp-mode")
        .defaultValue(TpMode.Vanilla)
        .build());
    private final Setting<Integer> vanillaPackets = sgTP.add(new IntSetting.Builder()
        .name("vanilla-packets")
        .defaultValue(4)
        .min(1)
        .sliderMax(20)
        .visible(() -> tpMode.get() == TpMode.Vanilla)
        .build());
    private final Setting<Integer> paperPackets = sgTP.add(new IntSetting.Builder()
        .name("paper-packets")
        .defaultValue(5)
        .min(1)
        .sliderMax(20)
        .visible(() -> tpMode.get() == TpMode.Paper)
        .build());

    private PlayerEntity target;

    public PlayerTP() {
        super(AmetiumAddon.Ametium, "PlayerTP", "Automatically teleport to any player.");
    }

    public void onActivate() {
        target = null;
    }

    public void onDeactivate() {
        if (mc.player != null) {
            mc.player.setVelocity(0.0, 0.0, 0.0);
        }
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (target == null || !target.isAlive()) {
            target = getTarget();
            return;
        }
        if (playerDistanceTo(target) <= 0.5) {
            if (disableAtTarget.get()) {
                toggle();
            }
            return;
        }
        doTeleport();
    }

    private void doTeleport() {
        Vec3d startPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        Vec3d destPos = new Vec3d(Math.floor(target.getX()) + 0.5, Math.floor(target.getY()), Math.floor(target.getZ()) + 0.5);
        if (invalid(destPos)) {
            destPos = findNearestValid(destPos);
            if (destPos == null) {
                return;
            }
        }
        Vec3d[] clip = {startPos, destPos};
        boolean found = false;
        if (hasClearPath(startPos, destPos)) {
            found = true;
        } else {
            for (double maxY = Math.max(startPos.y, destPos.y), y = maxY + 1.0; y < maxY + 50.0; ++y) {
                Vec3d up1 = new Vec3d(startPos.x, y, startPos.z);
                Vec3d up2 = new Vec3d(destPos.x, y, destPos.z);
                if (!invalid(up1) && !invalid(up2) && hasClearPath(up1, up2)) {
                    clip[0] = up1;
                    clip[1] = up2;
                    found = true;
                    break;
                }
            }
        }
        if (!found) {
            ghostFallback(startPos, destPos);
            return;
        }
        for (int spoof = (tpMode.get() == TpMode.Vanilla) ? vanillaPackets.get() : paperPackets.get(), i = 0; i < spoof; ++i) {
            sendMove(startPos);
        }
        if (!clip[0].equals(startPos)) {
            sendMove(clip[0]);
        }
        if (!clip[1].equals(destPos)) {
            sendMove(clip[1]);
        }
        sendMove(destPos);
        mc.player.setPosition(destPos.x, destPos.y, destPos.z);
        mc.player.setVelocity(0.0, 0.0, 0.0);
    }

    private void ghostFallback(Vec3d startPos, Vec3d destPos) {
        double step = maxStepSize.get();
        double scanStep = 0.05;
        double vStep = 0.5;
        int maxClimb = 20;
        double toX = destPos.x;
        double toY = destPos.y;
        double toZ = destPos.z;
        double[] pos = sendPhaseXZ(startPos.x, startPos.y, startPos.z, toX, toZ, step, scanStep, vStep, maxClimb);
        sendPhaseY(pos[0], pos[1], pos[2], toX, toY, toZ, step, scanStep);
        mc.player.setPosition(toX, toY, toZ);
        mc.player.setVelocity(0.0, 0.0, 0.0);
    }

    private double[] sendPhaseXZ(double fromX, double fromY, double fromZ, double toX, double toZ, double step, double scanStep, double vStep, int maxClimb) {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        double distXZ = Math.sqrt(dx * dx + dz * dz);
        if (distXZ < 0.01) {
            return new double[]{fromX, fromY, fromZ};
        }
        double dirX = dx / distXZ;
        double dirZ = dz / distXZ;
        double curX = fromX;
        double curY = fromY;
        double curZ = fromZ;
        double traveled = 0.0;
        while (traveled < distXZ - 0.001) {
            double thisStep = Math.min(step, distXZ - traveled);
            double nx = curX + dirX * thisStep;
            double nz = curZ + dirZ * thisStep;
            if (!isSolid(nx, curY, nz)) {
                mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(nx, curY, nz, false, false));
                curX = nx;
                curZ = nz;
                traveled += thisStep;
            } else {
                boolean passed = false;
                for (int climb = 1; climb <= maxClimb; ++climb) {
                    double tryY = curY + climb * vStep;
                    if (!isSolid(nx, tryY, nz)) {
                        for (int c = 1; c <= climb; ++c) {
                            mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(curX, curY + c * vStep, curZ, false, false));
                        }
                        curY = tryY;
                        mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(nx, curY, nz, false, false));
                        curX = nx;
                        curZ = nz;
                        traveled += thisStep;
                        passed = true;
                        break;
                    }
                }
                if (passed) {
                    continue;
                }
                double scanX;
                double scanZ;
                double scanned;

                // what the fuck man
                for (scanX = curX + dirX * scanStep, scanZ = curZ + dirZ * scanStep, scanned = scanStep; isSolid(scanX, curY, scanZ) && traveled + scanned < distXZ; scanX += dirX * scanStep, scanZ += dirZ * scanStep, scanned += scanStep) {
                }

                if (isSolid(scanX, curY, scanZ)) {
                    break;
                }
                mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(scanX, curY, scanZ, false, false));
                curX = scanX;
                curZ = scanZ;
                traveled += scanned;
            }
        }
        return new double[]{curX, curY, curZ};
    }

    private void sendPhaseY(double fromX, double fromY, double fromZ, double toX, double toY, double toZ, double step, double scanStep) {
        double dy = toY - fromY;
        double distY = Math.abs(dy);
        if (distY < 0.01) {
            mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(toX, toY, toZ, false, false));
            return;
        }
        double dirY = Math.signum(dy);
        double curY = fromY;
        double traveled = 0.0;
        while (traveled < distY - 0.001) {
            double thisStep = Math.min(step, distY - traveled);
            double ny = curY + dirY * thisStep;
            if (!isSolid(toX, ny, toZ)) {
                mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(toX, ny, toZ, false, false));
                curY = ny;
                traveled += thisStep;
            } else {
                double scanY;
                double scanned;

                // is pal good¿
                for (scanY = ny, scanned = thisStep; isSolid(toX, scanY, toZ) && traveled + scanned < distY; scanY += dirY * scanStep, scanned += scanStep) {
                }

                if (isSolid(toX, scanY, toZ)) {
                    break;
                }
                mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(toX, scanY, toZ, false, false));
                curY = scanY;
                traveled += scanned;
            }
        }
        mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(toX, toY, toZ, false, false));
        mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(toX, toY, toZ, false, false));
    }

    private void sendMove(Vec3d pos) {
        if (mc.getNetworkHandler() == null) {
            return;
        }
        mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.Full(pos.x, pos.y, pos.z, mc.player.getYaw(), mc.player.getPitch(), false, false));
    }

    private boolean invalid(Vec3d pos) {
        if (mc.world == null) {
            return true;
        }
        BlockPos bp = BlockPos.ofFloored(pos);
        if (mc.world.getChunk(bp.getX() >> 4, bp.getZ() >> 4) == null) {
            return true;
        }
        Vec3d playerPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        Box box = mc.player.getBoundingBox().offset(pos.subtract(playerPos));
        for (BlockPos b : BlockPos.iterate(BlockPos.ofFloored(box.minX, box.minY, box.minZ), BlockPos.ofFloored(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = mc.world.getBlockState(b);
            if (state.isOf(Blocks.LAVA)) {
                return true;
            }
            if (!state.getCollisionShape(mc.world, b).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private Vec3d findNearestValid(Vec3d desired) {
        for (int x = -2; x <= 2; ++x) {
            for (int y = -2; y <= 2; ++y) {
                for (int z = -2; z <= 2; ++z) {
                    Vec3d test = desired.add(x, y, z);
                    if (!invalid(test)) {
                        return test;
                    }
                }
            }
        }
        return null;
    }

    private boolean hasClearPath(Vec3d start, Vec3d end) {
        double dist = start.distanceTo(end);
        for (int steps = (int) (dist * 2.5), i = 0; i <= steps; ++i) {
            if (invalid(start.lerp(end, i / (double) steps))) {
                return false;
            }
        }
        return true;
    }

    private boolean isSolid(double x, double y, double z) {
        if (mc.world == null || mc.player == null) {
            return false;
        }
        Box original = mc.player.getBoundingBox();
        double w = (original.maxX - original.minX) / 2.0;
        double h = original.maxY - original.minY;
        Box box = new Box(x - w, y, z - w, x + w, y + h, z + w);
        return !mc.world.isSpaceEmpty(box);
    }

    private double playerDistanceTo(PlayerEntity p) {
        if (mc.player == null) {
            return 0.0;
        }
        double dx = p.getX() - mc.player.getX();
        double dy = p.getY() - mc.player.getY();
        double dz = p.getZ() - mc.player.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private PlayerEntity getTarget() {
        if (mc.world == null) {
            return null;
        }
        List<PlayerEntity> players = mc.world.getPlayers().stream().filter(p -> {
            if (p == mc.player || !p.isAlive()) {
                return false;
            } else if (ignoreFriends.get() && Friends.get().isFriend(p)) {
                return false;
            } else {
                return playerDistanceTo(p) <= range.get();
            }
        }).collect(Collectors.toList());
        if (targetMode.get() == TargetMode.Nearest) {
            return players.stream().min(Comparator.comparingDouble((ToDoubleFunction<? super PlayerEntity>) this::playerDistanceTo)).orElse(null);
        }
        if (specificPlayer.get().isEmpty()) {
            return null;
        }
        return players.stream().filter(p -> p.getName().getString().equalsIgnoreCase(specificPlayer.get())).findFirst().orElse(null);
    }

    public String getInfoString() {
        if (mc.player == null || target == null) {
            return null;
        }
        return String.format("%s %.1fm", target.getName().getString(), playerDistanceTo(target));
    }

    public enum TargetMode {
        Nearest,
        Specific
    }

    public enum TpMode {
        Vanilla,
        Paper
    }
}
