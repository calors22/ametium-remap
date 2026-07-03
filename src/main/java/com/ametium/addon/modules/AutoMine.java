package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.entity.player.StartBreakingBlockEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.ArrayList;
import java.util.List;

public class AutoMine extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgSurround = settings.createGroup("Break Surrounds");
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Double> speedMultiplier = sgGeneral.add(new DoubleSetting.Builder()
        .name("Speed")
        .defaultValue(1.3)
        .min(0.001)
        .sliderMax(1.0)
        .build());
    private final Setting<AutoSwitch> autoSwitch = sgGeneral.add(new EnumSetting.Builder<AutoSwitch>()
        .name("Auto Switch")
        .defaultValue(AutoSwitch.Silent)
        .build());
    private final Setting<Boolean> instaRebreak = sgGeneral.add(new BoolSetting.Builder()
        .name("Instant Rebreak")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> multiMine = sgGeneral.add(new BoolSetting.Builder()
        .name("Multiple Mine")
        .defaultValue(false)
        .build());
    private final Setting<Integer> maxBlocks = sgGeneral.add(new IntSetting.Builder()
        .name("Max Blocks")
        .defaultValue(5)
        .min(2)
        .sliderMax(20)
        .visible(multiMine::get)
        .build());
    private final Setting<Boolean> breakSurround = sgSurround.add(new BoolSetting.Builder()
        .name("Break Surrounds")
        .defaultValue(false)
        .build());
    private final Setting<Double> enemyRange = sgSurround.add(new DoubleSetting.Builder()
        .name("Enemy Range")
        .defaultValue(6.0)
        .min(1.0)
        .sliderMax(6.0)
        .visible(breakSurround::get)
        .build());
    private final Setting<Boolean> antiSelfSurround = sgSurround.add(new BoolSetting.Builder()
        .name("Anti Self-Surround")
        .defaultValue(true)
        .visible(breakSurround::get)
        .build());
    private final Setting<Boolean> ignoreFriends = sgSurround.add(new BoolSetting.Builder()
        .name("Ignore Friends")
        .defaultValue(true)
        .visible(breakSurround::get)
        .build());
    private final Setting<Boolean> antiUnbreakable = sgSurround.add(new BoolSetting.Builder()
        .name("Anti-Bedrock")
        .defaultValue(true)
        .visible(breakSurround::get)
        .build());
    private final Setting<SettingColor> lineStartColor = sgRender.add(new ColorSetting.Builder()
        .name("line-start-color")
        .defaultValue(new SettingColor(255, 0, 0, 150))
        .build());
    private final Setting<SettingColor> fillStartColor = sgRender.add(new ColorSetting.Builder()
        .name("fill-start-color")
        .defaultValue(new SettingColor(255, 0, 0, 25))
        .build());
    private final Setting<SettingColor> lineEndColor = sgRender.add(new ColorSetting.Builder()
        .name("line-end-color")
        .defaultValue(new SettingColor(0, 255, 0, 150))
        .build());
    private final Setting<SettingColor> fillEndColor = sgRender.add(new ColorSetting.Builder()
        .name("fill-end-color")
        .defaultValue(new SettingColor(0, 255, 0, 25))
        .build());
    private final Setting<SettingColor> queuedLineColor = sgRender.add(new ColorSetting.Builder()
        .name("queued-line-color")
        .defaultValue(new SettingColor(255, 0, 0, 150))
        .visible(multiMine::get)
        .build());
    private final Setting<SettingColor> queuedFillColor = sgRender.add(new ColorSetting.Builder()
        .name("queued-fill-color")
        .defaultValue(new SettingColor(255, 0, 0, 25))
        .visible(multiMine::get)
        .build());

    private final List<MineEntry> queue = new ArrayList<>();
    private MineEntry current;

    public AutoMine() {
        super(AmetiumAddon.Ametium, "AutoMine", "High-Speed PacketMine");
    }

    public void onDeactivate() {
        current = null;
        queue.clear();
    }

    @EventHandler
    private void onStartBreaking(StartBreakingBlockEvent event) {
        event.cancel();
        BlockPos pos = event.blockPos;
        Direction dir = event.direction;
        if (current != null && current.pos.equals(pos)) {
            return;
        }
        for (MineEntry e : queue) {
            if (e.pos.equals(pos)) {
                return;
            }
        }
        if (!multiMine.get()) {
            current = new MineEntry(pos, dir);
            queue.clear();
            sendStart(current);
            return;
        }
        if (current == null) {
            sendStart(current = new MineEntry(pos, dir));
        } else if (queue.size() < maxBlocks.get() - 1) {
            queue.add(new MineEntry(pos, dir));
        }
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.world == null || mc.player == null) {
            return;
        }
        if (breakSurround.get() && current == null) {
            PlayerEntity target = getClosestEnemy();
            if (target != null) {
                BlockPos targetSurround = getTargetSurroundBlock(target);
                if (targetSurround != null) {
                    sendStart(current = new MineEntry(targetSurround, Direction.UP));
                }
            }
        }
        if (current == null) {
            return;
        }
        BlockState state = mc.world.getBlockState(current.pos);
        if (state.isAir()) {
            if (instaRebreak.get() && queue.isEmpty()) {
                current.progress = 1.0;
            } else {
                promoteNext();
            }
            return;
        }
        MineEntry current = this.current;
        current.progress += getMiningSpeed(state);
        if (current.progress >= 1.0) {
            sendStop(current, state);
            if (!(boolean) instaRebreak.get() || !queue.isEmpty()) {
                promoteNext();
            }
        }
    }

    private PlayerEntity getClosestEnemy() {
        PlayerEntity closest = null;
        double closestDist = enemyRange.get();
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player) {
                if (!player.isAlive()) {
                    continue;
                }
                if (ignoreFriends.get() && Friends.get().isFriend(player)) {
                    continue;
                }
                double dist = mc.player.distanceTo(player);
                if (dist >= closestDist) {
                    continue;
                }
                closestDist = dist;
                closest = player;
            }
        }
        return closest;
    }

    private BlockPos getTargetSurroundBlock(PlayerEntity target) {
        BlockPos targetPos = target.getBlockPos();
        BlockPos myPos = mc.player.getBlockPos();
        BlockPos[] array = new BlockPos[]{targetPos.north(), targetPos.south(), targetPos.east(), targetPos.west()};
        for (BlockPos pos : array) {
            BlockState state = mc.world.getBlockState(pos);
            Label_0231:
            {
                if (!state.isAir()) {
                    if (antiUnbreakable.get()) {
                        if (state.isOf(Blocks.BEDROCK) || state.isOf(Blocks.END_PORTAL_FRAME)) {
                            break Label_0231;
                        }
                        if (state.getHardness(mc.world, pos) <= 0.0f) {
                            break Label_0231;
                        }
                    }
                    if (antiSelfSurround.get()) {
                        if (pos.equals(myPos.north()) || pos.equals(myPos.south()) || pos.equals(myPos.east())) {
                            break Label_0231;
                        }
                        if (pos.equals(myPos.west())) {
                            break Label_0231;
                        }
                    }
                    return pos;
                }
            }
        }
        return null;
    }

    private void promoteNext() {
        if (!queue.isEmpty()) {
            current = queue.remove(0);
            current.progress = 0.0;
            sendStart(current);
        } else {
            current = null;
        }
    }

    private void sendStart(MineEntry entry) {
        mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, entry.pos, entry.dir));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void sendStop(MineEntry entry, BlockState state) {
        FindItemResult tool = InvUtils.findInHotbar(stack -> stack.getMiningSpeedMultiplier(state) > 1.0f);
        if (tool.found()) {
            int currentSlot = mc.player.getInventory().getSelectedSlot();
            if (autoSwitch.get() == AutoSwitch.Silent) {
                mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(tool.slot()));
                mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, entry.pos, entry.dir));
                mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(currentSlot));
            } else {
                mc.player.getInventory().setSelectedSlot(tool.slot());
                mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(tool.slot()));
                mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, entry.pos, entry.dir));
            }
        } else {
            mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, entry.pos, entry.dir));
        }
    }

    private double getMiningSpeed(BlockState state) {
        float hardness = state.getHardness(mc.world, current.pos);
        if (hardness <= 0.0f) {
            return 1.0;
        }
        ItemStack stack;
        FindItemResult tool = InvUtils.findInHotbar(stack2 -> stack2.getMiningSpeedMultiplier(state) > 1.0f);
        stack = (tool.found() ? mc.player.getInventory().getStack(tool.slot()) : mc.player.getMainHandStack());
        float breakSpeed = stack.getMiningSpeedMultiplier(state);
        if (breakSpeed > 1.0f) {
            breakSpeed += 26.0f;
        }
        float speed = breakSpeed / hardness / 30.0f;
        if (!mc.player.isOnGround()) {
            speed /= 5.0f;
        }
        return speed * speedMultiplier.get();
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (current != null) {
            renderEntry(event, current, false);
        }
        if (multiMine.get()) {
            for (MineEntry entry : queue) {
                renderEntry(event, entry, true);
            }
        }
    }

    private void renderEntry(Render3DEvent event, MineEntry entry, boolean isQueued) {
        if (isQueued) {
            SettingColor lc = queuedLineColor.get();
            SettingColor fc = queuedFillColor.get();
            event.renderer.box(entry.pos.getX(), entry.pos.getY(), entry.pos.getZ(), entry.pos.getX() + 1.0, entry.pos.getY() + 1.0, entry.pos.getZ() + 1.0, new Color(fc.r, fc.g, fc.b, fc.a), new Color(lc.r, lc.g, lc.b, lc.a), ShapeMode.Both, 0);
            return;
        }
        double size = Math.min(entry.progress, 1.0);
        double shrink = (1.0 - size) / 2.0;
        SettingColor ls = lineStartColor.get();
        SettingColor le = lineEndColor.get();
        SettingColor fs = fillStartColor.get();
        SettingColor fe = fillEndColor.get();
        Color lineC = new Color((int) (ls.r + (le.r - ls.r) * size), (int) (ls.g + (le.g - ls.g) * size), (int) (ls.b + (le.b - ls.b) * size), (int) (ls.a + (le.a - ls.a) * size));
        Color fillC = new Color((int) (fs.r + (fe.r - fs.r) * size), (int) (fs.g + (fe.g - fs.g) * size), (int) (fs.b + (fe.b - fs.b) * size), (int) (fs.a + (fe.a - fs.a) * size));
        event.renderer.box(entry.pos.getX() + shrink, entry.pos.getY() + shrink, entry.pos.getZ() + shrink, entry.pos.getX() + 1.0 - shrink, entry.pos.getY() + 1.0 - shrink, entry.pos.getZ() + 1.0 - shrink, fillC, lineC, ShapeMode.Both, 0);
    }

    public enum AutoSwitch {
        Normal,
        Silent
    }

    private static class MineEntry {
        BlockPos pos;
        Direction dir;
        double progress;

        MineEntry(BlockPos pos, Direction dir) {
            this.pos = pos;
            this.dir = dir;
            progress = 0.0;
        }
    }
}
