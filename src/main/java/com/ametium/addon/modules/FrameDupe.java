package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import java.util.List;

public class FrameDupe extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Mode> mode = sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("mode")
        .defaultValue(Mode.WhiteList)
        .build());
    private final Setting<List<Item>> items = sgGeneral.add(new ItemListSetting.Builder()
        .name("items")
        .defaultValue(List.of(
            Items.SHULKER_BOX,
            Items.WHITE_SHULKER_BOX,
            Items.ORANGE_SHULKER_BOX,
            Items.MAGENTA_SHULKER_BOX,
            Items.LIGHT_BLUE_SHULKER_BOX,
            Items.YELLOW_SHULKER_BOX,
            Items.LIME_SHULKER_BOX,
            Items.PINK_SHULKER_BOX,
            Items.GRAY_SHULKER_BOX,
            Items.LIGHT_GRAY_SHULKER_BOX,
            Items.CYAN_SHULKER_BOX,
            Items.PURPLE_SHULKER_BOX,
            Items.BLUE_SHULKER_BOX,
            Items.BROWN_SHULKER_BOX,
            Items.GREEN_SHULKER_BOX,
            Items.RED_SHULKER_BOX,
            Items.BLACK_SHULKER_BOX
        ))
        .build());
    private final Setting<Integer> range = sgGeneral.add(new IntSetting.Builder()
        .name("range")
        .defaultValue(6)
        .min(0)
        .max(6)
        .build());
    private final Setting<Integer> ticks = sgGeneral.add(new IntSetting.Builder()
        .name("ticks")
        .defaultValue(0)
        .min(0)
        .max(10)
        .build());
    private final Setting<Boolean> autoPlace = sgGeneral.add(new BoolSetting.Builder()
        .name("auto-place")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> AutoRefill = sgGeneral.add(new BoolSetting.Builder()
        .name("AutoRefill")
        .defaultValue(false)
        .build());
    private final Setting<SettingColor> placeColor = sgRender.add(new ColorSetting.Builder()
        .name("place-color")
        .defaultValue(new SettingColor(0, 255, 0, 75))
        .build());
    private final Setting<SettingColor> breakColor = sgRender.add(new ColorSetting.Builder()
        .name("break-color")
        .defaultValue(new SettingColor(255, 0, 0, 75))
        .build());

    private int timer;
    private int renderTimer;
    private BlockPos lastPos;
    private Direction lastSide;
    private boolean isBreaking;

    public FrameDupe() {
        super(AmetiumAddon.Ametium, "Frame-Dupe", "Duplicates items using item frames.");
    }

    private void forceLookDown() {
        mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(), 90.0f, mc.player.isOnGround(), true));
    }

    private void restoreLook() {
        mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(), mc.player.getPitch(), mc.player.isOnGround(), true));
    }

    private int getItemSlot() {
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            boolean isMatch = items.get().contains(stack.getItem());
            if (mode.get() == Mode.WhiteList) {
                if (isMatch) {
                    return i;
                }
            } else if (!isMatch) {
                return i;
            }
        }
        if (AutoRefill.get()) {
            return refillFromInventory();
        }
        return -1;
    }

    private int refillFromInventory() { // cfr
        for (int i = 9; i < 36; ++i) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            boolean isMatch = items.get().contains(stack.getItem());
            if (!(mode.get() == Mode.WhiteList ? isMatch : !isMatch)) continue;
            InvUtils.move().from(i).toHotbar(8);
            return 8;
        }
        return -1;
    }

    private ItemFrameEntity getTargetFrame() {
        return mc.world.getEntitiesByClass(ItemFrameEntity.class, new Box(mc.player.getBlockPos()).expand(range.get()), e -> mc.player.distanceTo(e) <= range.get()).stream().findFirst().orElse(null);
    }

    private boolean findStrategicSpot() {
        BlockPos feet = mc.player.getBlockPos();
        int r = range.get();
        double bestDist = Double.MAX_VALUE;
        BlockPos bestPos = null;
        Direction bestSide = null;
        for (BlockPos pos : BlockPos.iterate(feet.add(-r, -r, -r), feet.add(r, r, r))) {
            double dist = feet.getSquaredDistance(pos);
            if (dist <= r * (double) r) {
                if (dist >= bestDist) {
                    continue;
                }
                if (!mc.world.getBlockState(pos).isAir()) {
                    continue;
                }
                for (Direction dir : Direction.values()) {
                    BlockPos neighbor = pos.offset(dir);
                    if (mc.world.getBlockState(neighbor).isSolidBlock(mc.world, neighbor)) {
                        bestDist = dist;
                        bestPos = neighbor;
                        bestSide = dir.getOpposite();
                        break;
                    }
                }
            }
        }
        if (bestPos == null) {
            return false;
        }
        lastPos = bestPos;
        lastSide = bestSide;
        return true;
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (renderTimer > 0) {
            --renderTimer;
        }
        ++timer;
        if (timer < ticks.get()) {
            return;
        }
        timer = 0;
        int slot = getItemSlot();
        if (slot == -1) {
            return;
        }
        ItemFrameEntity frame = getTargetFrame();
        if (frame == null) {
            if (autoPlace.get() && findStrategicSpot()) {
                placeFrame();
            }
            return;
        }
        lastPos = frame.getAttachedBlockPos();
        lastSide = frame.getHorizontalFacing();
        interactFrame(frame, slot);
        renderTimer = 5;
    }

    private void interactFrame(ItemFrameEntity frame, int slot) {
        InvUtils.swap(slot, true);
        forceLookDown();
        if (frame.getHeldItemStack().isEmpty()) {
            mc.interactionManager.interactEntity(mc.player, frame, Hand.MAIN_HAND);
            isBreaking = false;
        } else {
            mc.interactionManager.attackEntity(mc.player, frame);
            isBreaking = true;
        }
        restoreLook();
        InvUtils.swapBack();
    }

    private void placeFrame() {
        FindItemResult frame = InvUtils.findInHotbar(Items.ITEM_FRAME, Items.GLOW_ITEM_FRAME);
        if (!frame.found()) {
            return;
        }
        InvUtils.swap(frame.slot(), true);
        forceLookDown();
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(lastPos.toCenterPos(), lastSide, lastPos, false));
        restoreLook();
        InvUtils.swapBack();
    }

    private Box getRenderBox() {
        double x = lastPos.getX();
        double y = lastPos.getY();
        double z = lastPos.getZ();
        return switch (lastSide) {
            case UP -> new Box(x + 0.1, y, z + 0.1, x + 0.9, y + 0.05, z + 0.9);
            case DOWN -> new Box(x + 0.1, y, z + 0.1, x + 0.9, y + 0.05, z + 0.9); // ¿
            case NORTH -> new Box(x + 0.1, y, z, x + 0.9, y + 0.9, z + 0.05);
            case SOUTH -> new Box(x + 0.1, y, z + 0.95, x + 0.9, y + 0.9, z + 1.0);
            case WEST -> new Box(x, y, z + 0.1, x + 0.05, y + 0.9, z + 0.9);
            case EAST -> new Box(x + 0.95, y, z + 0.1, x + 1.0, y + 0.9, z + 0.9);
        };
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (lastPos == null || renderTimer <= 0) {
            return;
        }
        SettingColor color = isBreaking ? breakColor.get() : placeColor.get();
        event.renderer.box(getRenderBox(), color, color, ShapeMode.Both, 0);
    }

    public enum Mode {
        WhiteList,
        BlackList;
    }
}
