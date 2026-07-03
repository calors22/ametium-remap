package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

public class CrystalMacro extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Integer> breakDelay = sgGeneral.add(new IntSetting.Builder()
        .name("Break Delay")
        .defaultValue(0)
        .min(0)
        .max(10)
        .build());
    private final Setting<Boolean> renderPlace = sgRender.add(new BoolSetting.Builder()
        .name("render-place")
        .defaultValue(true)
        .build());
    private final Setting<ShapeMode> placeRenderMode = sgRender.add(new EnumSetting.Builder<ShapeMode>()
        .name("place-mode")
        .defaultValue(ShapeMode.Sides)
        .visible(renderPlace::get)
        .build());
    private final Setting<SettingColor> placeFillColor = sgRender.add(new ColorSetting.Builder()
        .name("place-fill")
        .defaultValue(new SettingColor(90, 0, 150, 50))
        .visible(renderPlace::get)
        .build());
    private final Setting<SettingColor> placeOutlineColor = sgRender.add(new ColorSetting.Builder()
        .name("place-outline")
        .defaultValue(new SettingColor(90, 0, 150, 255))
        .visible(renderPlace::get)
        .build());

    private int placeTimer;
    private int breakTimer;
    private BlockPos bestBase;
    private Entity target;

    public CrystalMacro() {
        super(AmetiumAddon.Ametium, "CrystalMacro", "Legit AutoCrystal.");
    }

    public void onActivate() {
        placeTimer = 0;
        breakTimer = 0;
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null || mc.crosshairTarget == null) {
            return;
        }
        if (placeTimer > 0) {
            --placeTimer;
        }
        if (breakTimer > 0) {
            --breakTimer;
        }
        bestBase = null;
        target = null;
        if (mc.crosshairTarget instanceof EntityHitResult entityHit) {
            Entity entity = entityHit.getEntity();
            if (entity instanceof EndCrystalEntity crystal) {
                target = crystal;
                if (breakTimer <= 0) {
                    attackCrystal(crystal);
                    breakTimer = breakDelay.get();
                }
                return;
            }
        }
        if (mc.crosshairTarget instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            if ((mc.world.getBlockState(pos).isOf(Blocks.OBSIDIAN) || mc.world.getBlockState(pos).isOf(Blocks.BEDROCK)) && mc.options.useKey.isPressed() && mc.player.getMainHandStack().isOf(Items.END_CRYSTAL) && placeTimer <= 0) {
                bestBase = pos;
                placeCrystal(blockHit);
            }
        }
    }

    @EventHandler
    private void onRender3D(Render3DEvent e) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (renderPlace.get() && bestBase != null) {
            e.renderer.box(bestBase, placeFillColor.get(), placeOutlineColor.get(), placeRenderMode.get(), 0);
        }
    }

    public String getInfoString() {
        return (target != null) ? target.getName().getString() : null;
    }

    private void placeCrystal(BlockHitResult hit) {
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void attackCrystal(Entity entity) {
        mc.interactionManager.attackEntity(mc.player, entity);
        mc.player.swingHand(Hand.MAIN_HAND);
    }
}
