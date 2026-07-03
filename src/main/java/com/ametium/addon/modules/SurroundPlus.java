package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.Rotations;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.List;

public class SurroundPlus extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgBlock = settings.createGroup("Block Filter");
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Integer> blocksPerTick = sgGeneral.add(new IntSetting.Builder()
        .name("blocks-per-tick")
        .defaultValue(10)
        .min(1)
        .max(20)
        .sliderMax(10)
        .build());
    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("place-delay")
        .defaultValue(0)
        .min(0)
        .max(20)
        .sliderMax(10)
        .build());
    private final Setting<Boolean> doubleHeight = sgGeneral.add(new BoolSetting.Builder()
        .name("double-height")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> forceCenter = sgGeneral.add(new BoolSetting.Builder()
        .name("force-center")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> rotate = sgGeneral.add(new BoolSetting.Builder()
        .name("rotate")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> floor = sgGeneral.add(new BoolSetting.Builder()
        .name("place-floor")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> top = sgGeneral.add(new BoolSetting.Builder()
        .name("place-top")
        .defaultValue(false)
        .build());
    private final Setting<List<Block>> blocks = sgBlock.add(new BlockListSetting.Builder()
        .name("blocks")
        .defaultValue(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN)
        .build());
    private final Setting<ShapeMode> shapeMode = sgRender.add(new EnumSetting.Builder<ShapeMode>()
        .name("shape-mode")
        .defaultValue(ShapeMode.Sides)
        .build());
    private final Setting<SettingColor> sideColor = sgRender.add(new ColorSetting.Builder()
        .name("side-color")
        .defaultValue(new SettingColor(90, 0, 150, 35))
        .build());
    private final Setting<SettingColor> lineColor = sgRender.add(new ColorSetting.Builder()
        .name("line-color")
        .defaultValue(new SettingColor(90, 0, 150, 255))
        .build());

    private final List<BlockPos> renderBlocks = new ArrayList<>();
    private int delayTimer;

    public SurroundPlus() {
        super(AmetiumAddon.Ametium, "Surround+", "Better surround.");
    }

    public void onActivate() {
        delayTimer = 0;
        if (forceCenter.get() && mc.player != null) {
            alignToCenter();
        }
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (delayTimer > 0) {
            --delayTimer;
            return;
        }
        if (forceCenter.get()) {
            double currentX = mc.player.getX();
            double currentZ = mc.player.getZ();
            if (Math.abs(currentX - (Math.floor(currentX) + 0.5)) > 0.01 || Math.abs(currentZ - (Math.floor(currentZ) + 0.5)) > 0.01) {
                alignToCenter();
            }
        }
        int slot = findTargetBlock();
        if (slot == -1) {
            return;
        }
        renderBlocks.clear();
        List<BlockPos> targets = getTargetPositions();
        int placedCount = 0;
        boolean placedAny = false;
        for (BlockPos pos : targets) {
            if (placedCount >= blocksPerTick.get()) {
                break;
            }
            if (!mc.world.getBlockState(pos).isReplaceable()) {
                continue;
            }
            executePlacement(pos, slot);
            renderBlocks.add(pos);
            ++placedCount;
            placedAny = true;
        }
        if (placedAny) {
            delayTimer = delay.get();
        }
    }

    private void alignToCenter() {
        double centerX = Math.floor(mc.player.getX()) + 0.5;
        double centerZ = Math.floor(mc.player.getZ()) + 0.5;
        mc.player.setPosition(centerX, mc.player.getY(), centerZ);
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(centerX, mc.player.getY(), centerZ, mc.player.isOnGround(), false));
    }

    private void executePlacement(BlockPos pos, int slot) {
        if (rotate.get()) {
            Rotations.rotate(Rotations.getYaw(pos), Rotations.getPitch(pos), 0, () -> placeBlock(pos, slot));
        } else {
            placeBlock(pos, slot);
        }
    }

    private void placeBlock(BlockPos pos, int slot) {
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot, 40, SlotActionType.SWAP, mc.player);
        BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false);
        mc.interactionManager.interactBlock(mc.player, Hand.OFF_HAND, hit);
        mc.player.swingHand(Hand.OFF_HAND);
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot, 40, SlotActionType.SWAP, mc.player);
    }

    private List<BlockPos> getTargetPositions() {
        List<BlockPos> positions = new ArrayList<>();
        BlockPos playerPos = mc.player.getBlockPos();
        if (floor.get()) {
            positions.add(playerPos.down());
        }
        if (top.get()) {
            positions.add(playerPos.up(2));
        }
        addCrossPositions(positions, playerPos);
        if (doubleHeight.get()) {
            addCrossPositions(positions, playerPos.up());
        }
        return positions;
    }

    private void addCrossPositions(List<BlockPos> list, BlockPos p) {
        list.add(p.north());
        list.add(p.south());
        list.add(p.east());
        list.add(p.west());
    }

    private int findTargetBlock() {
        for (int i = 0; i < mc.player.playerScreenHandler.slots.size(); ++i) {
            ItemStack stack = mc.player.playerScreenHandler.getSlot(i).getStack();
            if (!stack.isEmpty() && blocks.get().contains(Block.getBlockFromItem(stack.getItem()))) {
                return i;
            }
        }
        return -1;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (renderBlocks.isEmpty()) {
            return;
        }
        for (BlockPos pos : renderBlocks) {
            event.renderer.box(pos, sideColor.get(), lineColor.get(), shapeMode.get(), 0);
        }
    }
}
