package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.entity.DamageUtils;
import meteordevelopment.meteorclient.utils.entity.SortPriority;
import meteordevelopment.meteorclient.utils.entity.TargetUtils;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.player.Rotations;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.meteorclient.utils.world.BlockUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.Set;

public class SuperAnchor extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgTarget = settings.createGroup("Target");
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .defaultValue(7.0)
        .min(0.0)
        .sliderMax(7.0)
        .build());
    private final Setting<Double> minDamage = sgGeneral.add(new DoubleSetting.Builder()
        .name("min-damage")
        .defaultValue(2.0)
        .min(0.0)
        .sliderMax(36.0)
        .build());
    private final Setting<Double> maxSelfDamage = sgGeneral.add(new DoubleSetting.Builder()
        .name("max-self-damage")
        .defaultValue(8.0)
        .min(0.0)
        .sliderMax(36.0)
        .build());
    private final Setting<Integer> attackDelay = sgGeneral.add(new IntSetting.Builder()
        .name("attack-delay")
        .defaultValue(0)
        .min(0)
        .max(20)
        .sliderMax(10)
        .build());
    private final Setting<Boolean> pauseOnEat = sgGeneral.add(new BoolSetting.Builder()
        .name("pause-on-eat")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> autoRefill = sgGeneral.add(new BoolSetting.Builder()
        .name("auto-refill")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> rotate = sgGeneral.add(new BoolSetting.Builder()
        .name("rotate")
        .defaultValue(false)
        .build());
    private final Setting<Set<EntityType<?>>> entities = sgTarget.add(new EntityTypeListSetting.Builder()
        .name("entities")
        .defaultValue(EntityType.PLAYER)
        .build());
    private final Setting<SortPriority> priority = sgTarget.add(new EnumSetting.Builder<SortPriority>()
        .name("priority")
        .defaultValue(SortPriority.LowestHealth)
        .build());
    private final Setting<Boolean> ignoreFriends = sgTarget.add(new BoolSetting.Builder()
        .name("ignore-friends")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> ignoreNamed = sgTarget.add(new BoolSetting.Builder()
        .name("ignore-named")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> ignoreTamed = sgTarget.add(new BoolSetting.Builder()
        .name("ignore-tamed")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> render = sgRender.add(new BoolSetting.Builder()
        .name("render")
        .defaultValue(true)
        .build());
    private final Setting<ShapeMode> shapeMode = sgRender.add(new EnumSetting.Builder<ShapeMode>()
        .name("shape-mode")
        .defaultValue(ShapeMode.Both)
        .visible(render::get)
        .build());
    private final Setting<SettingColor> sideColor = sgRender.add(new ColorSetting.Builder()
        .name("side-color")
        .defaultValue(new SettingColor(90, 0, 150, 40))
        .visible(render::get)
        .build());
    private final Setting<SettingColor> lineColor = sgRender.add(new ColorSetting.Builder()
        .name("line-color")
        .defaultValue(new SettingColor(90, 0, 150, 255))
        .visible(render::get)
        .build());
    private final Setting<SwingMode> swingMode = sgRender.add(new EnumSetting.Builder<SwingMode>()
        .name("swing-mode")
        .defaultValue(SwingMode.Packet)
        .build());

    private Entity target;
    private BlockPos renderPos;
    private int delayCounter;
    private int anchorHotbarSlot = -1;
    private int glowstoneHotbarSlot = -1;

    public SuperAnchor() {
        super(AmetiumAddon.Ametium, "SuperAnchor", "High-speed AnchorAura");
    }

    public void onActivate() {
        target = null;
        renderPos = null;
        delayCounter = 0;
        anchorHotbarSlot = -1;
        glowstoneHotbarSlot = -1;
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.world.getRegistryKey() == World.NETHER) {
            return;
        }
        if (pauseOnEat.get() && mc.player.isUsingItem()) {
            target = null;
            renderPos = null;
            return;
        }
        target = TargetUtils.get(e -> {
            if (!(e instanceof LivingEntity) || e == mc.player || !e.isAlive()) {
                return false;
            } else if (!entities.get().contains(e.getType())) {
                return false;
            } else if (e.distanceTo(mc.player) > range.get()) {
                return false;
            } else {
                if (ignoreFriends.get() && e instanceof PlayerEntity p) {
                    if (Friends.get().isFriend(p)) {
                        return false;
                    }
                }
                if (ignoreNamed.get() && e.hasCustomName()) {
                    return false;
                } else {
                    if (ignoreTamed.get() && e instanceof TameableEntity t) {
                        if (t.isTamed()) {
                            return false;
                        }
                    }
                    if (e instanceof PlayerEntity p2) {
                        if (!Friends.get().shouldAttack(p2)) {
                            return false;
                        }
                    }
                    return true;
                }
            }
        }, priority.get());
        if (target == null) {
            renderPos = null;
            delayCounter = 0;
            return;
        }
        if (delayCounter < attackDelay.get()) {
            ++delayCounter;
            return;
        }
        delayCounter = 0;
        double bestDmg = -1.0;
        BlockPos best = null;
        int radius = (int) Math.ceil(range.get());
        double rangeSq = range.get() * range.get();
        BlockPos origin = mc.player.getBlockPos();
        for (int x = -radius; x <= radius; ++x) {
            for (int y = -radius; y <= radius; ++y) {
                for (int z = -radius; z <= radius; ++z) {
                    BlockPos pos = origin.add(x, y, z);
                    double distSq = mc.player.getEyePos().squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                    if (distSq <= rangeSq) {
                        BlockState bs = mc.world.getBlockState(pos);
                        boolean isAnchor = bs.getBlock() == Blocks.RESPAWN_ANCHOR;
                        if (isAnchor || BlockUtils.canPlace(pos)) {
                            if (target instanceof PlayerEntity playerTarget) {
                                float targetDmg = DamageUtils.anchorDamage(playerTarget, Vec3d.ofCenter(pos));
                                if (targetDmg >= minDamage.get()) {
                                    float selfDmg = DamageUtils.anchorDamage(mc.player, Vec3d.ofCenter(pos));
                                    if (selfDmg <= maxSelfDamage.get()) {
                                        if (targetDmg > bestDmg) {
                                            bestDmg = targetDmg;
                                            best = pos;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (best == null) {
            renderPos = null;
            return;
        }
        fireOneTick(renderPos = best);
    }

    private FindItemResult ensureInHotbar(Item item, int preferredSlot) {
        FindItemResult hotbar = InvUtils.findInHotbar(item);
        if (hotbar.found()) {
            return hotbar;
        }
        if (!autoRefill.get()) {
            return hotbar;
        }
        FindItemResult inv = InvUtils.find(item);
        if (!inv.found()) {
            return inv;
        }
        InvUtils.move().from(inv.slot()).toHotbar(preferredSlot);
        return InvUtils.findInHotbar(item);
    }

    private void fireOneTick(BlockPos pos) {
        BlockState bs = mc.world.getBlockState(pos);
        boolean isAnchor = bs.getBlock() == Blocks.RESPAWN_ANCHOR;
        int charges = (isAnchor ? bs.get(Properties.CHARGES) : 0);
        FindItemResult anchorHotbar = InvUtils.findInHotbar(Items.RESPAWN_ANCHOR);
        FindItemResult glowstoneHotbar = InvUtils.findInHotbar(Items.GLOWSTONE);
        if (anchorHotbar.found()) {
            anchorHotbarSlot = anchorHotbar.slot();
        }
        if (glowstoneHotbar.found()) {
            glowstoneHotbarSlot = glowstoneHotbar.slot();
        }
        FindItemResult anchorItem = ensureInHotbar(Items.RESPAWN_ANCHOR, (anchorHotbarSlot != -1) ? anchorHotbarSlot : 6);
        FindItemResult glowstoneItem = ensureInHotbar(Items.GLOWSTONE, (glowstoneHotbarSlot != -1) ? glowstoneHotbarSlot : 7);
        FindItemResult otherItem = InvUtils.findInHotbar(stack -> stack.getItem() != Items.GLOWSTONE && stack.getItem() != Items.RESPAWN_ANCHOR);
        boolean anchorPresent = isAnchor || anchorItem.found();
        boolean glowstonePresent = glowstoneItem.found();
        if (!anchorPresent || !glowstonePresent) {
            return;
        }
        if (rotate.get()) {
            sendRotationPacket(pos);
        }
        BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false);
        boolean justPlaced = false;
        if (!isAnchor && anchorItem.found()) {
            InvUtils.swap(anchorItem.slot(), true);
            sendBlock(hit);
            InvUtils.swapBack();
            justPlaced = true;
        }
        boolean holdingGlowstone = mc.player.getMainHandStack().getItem() == Items.GLOWSTONE;
        if ((justPlaced || charges == 0) && glowstoneItem.found() && !holdingGlowstone) {
            InvUtils.swap(glowstoneItem.slot(), true);
            sendBlock(hit);
            InvUtils.swapBack();
        }
        boolean willHaveCharge = justPlaced || charges > 0 || holdingGlowstone;
        if (willHaveCharge && otherItem.found()) {
            InvUtils.swap(otherItem.slot(), true);
            sendBlock(hit);
            InvUtils.swapBack();
        }
    }

    private void sendBlock(BlockHitResult hit) {
        mc.player.networkHandler.sendPacket(new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, hit, 0));
        doSwing(Hand.MAIN_HAND);
    }

    private void doSwing(Hand hand) {
        switch (swingMode.get().ordinal()) {
            case 0: {
                mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(hand));
                break;
            }
            case 1: {
                mc.player.swingHand(hand);
                break;
            }
        }
    }

    private void sendRotationPacket(BlockPos pos) {
        Vec3d center = Vec3d.ofCenter(pos);
        float yaw = (float) Rotations.getYaw(center);
        float pitch = (float) Rotations.getPitch(center);
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch, mc.player.isOnGround(), mc.player.horizontalCollision));
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (render.get() && renderPos != null) {
            event.renderer.box(renderPos, sideColor.get(), lineColor.get(), shapeMode.get(), 0);
        }
    }

    public enum SwingMode {
        Packet,
        Client,
        None
    }
}
