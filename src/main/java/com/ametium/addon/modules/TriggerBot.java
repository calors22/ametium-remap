package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import java.util.Set;

public class TriggerBot extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgTargets = settings.createGroup("Targets");
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .defaultValue(6.0)
        .min(1.0)
        .max(6.0)
        .build());
    private final Setting<Integer> attackDelay = sgGeneral.add(new IntSetting.Builder()
        .name("attack-delay")
        .defaultValue(11)
        .min(0)
        .max(20)
        .build());
    private final Setting<Set<EntityType<?>>> entities = sgTargets.add(new EntityTypeListSetting.Builder()
        .name("targets")
        .defaultValue(EntityType.PLAYER)
        .build());
    private final Setting<Boolean> ignoreFriends = sgTargets.add(new BoolSetting.Builder()
        .name("ignore-friends")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> render = sgRender.add(new BoolSetting.Builder()
        .name("render")
        .defaultValue(true)
        .build());
    private final Setting<SettingColor> sideColor = sgRender.add(new ColorSetting.Builder()
        .name("side-color")
        .defaultValue(new SettingColor(90, 0, 150, 10))
        .build());
    private final Setting<SettingColor> lineColor = sgRender.add(new ColorSetting.Builder()
        .name("line-color")
        .defaultValue(new SettingColor(90, 0, 150, 255))
        .build());

    private Entity currentTarget;
    private Entity lastTarget;
    private int delayTimer;

    public TriggerBot() {
        super(AmetiumAddon.Ametium, "TriggerBot", "Attacks selected entities in your crosshair.");
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        findTarget();
        if (currentTarget != null) {
            if (currentTarget != lastTarget) {
                attack(currentTarget);
                delayTimer = attackDelay.get();
            } else if (delayTimer > 0) {
                --delayTimer;
            } else {
                attack(currentTarget);
                delayTimer = attackDelay.get();
            }
        } else if (mc.options.attackKey.isPressed()) {
            mc.options.attackKey.setPressed(false);
        }
        lastTarget = currentTarget;
    }

    private void findTarget() {
        if (mc.targetedEntity instanceof LivingEntity entity) {
            if (isValid(entity) && mc.player.distanceTo(entity) <= range.get()) {
                currentTarget = entity;
                return;
            }
        }
        currentTarget = null;
    }

    private void attack(Entity target) {
        mc.options.attackKey.setPressed(true);
        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private boolean isValid(LivingEntity entity) {
        if (!entity.isAlive()) {
            return false;
        }
        if (entity == mc.player) {
            return false;
        }
        if (!entities.get().contains(entity.getType())) {
            return false;
        }
        if (ignoreFriends.get() && entity instanceof PlayerEntity player) {
            if (Friends.get().isFriend(player)) {
                return false;
            }
        }
        return true;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (render.get() && currentTarget != null) {
            event.renderer.box(currentTarget.getBoundingBox(), sideColor.get(), lineColor.get(), ShapeMode.Both, 0);
        }
    }

    public void onDeactivate() {
        if (mc.options.attackKey.isPressed()) {
            mc.options.attackKey.setPressed(false);
        }
        currentTarget = null;
        lastTarget = null;
    }
}
