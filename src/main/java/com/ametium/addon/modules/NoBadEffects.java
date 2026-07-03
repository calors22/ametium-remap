package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;

public class NoBadEffects extends Module {
    private final SettingGroup sgMovement = settings.createGroup("Movement");
    private final SettingGroup sgVisuals = settings.createGroup("Visuals");

    private final Setting<Boolean> levitation = sgMovement.add(new BoolSetting.Builder()
        .name("anti-levitation")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> slowFalling = sgMovement.add(new BoolSetting.Builder()
        .name("anti-slow-falling")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> darkness = sgVisuals.add(new BoolSetting.Builder()
        .name("anti-darkness")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> blindness = sgVisuals.add(new BoolSetting.Builder()
        .name("anti-blindness")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> nausea = sgVisuals.add(new BoolSetting.Builder()
        .name("anti-nausea")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> miningFatigue = sgVisuals.add(new BoolSetting.Builder()
        .name("anti-mining-fatigue")
        .defaultValue(true)
        .build());

    public NoBadEffects() {
        super(AmetiumAddon.Ametium, "NoBadEffects", "Removes active negative effects.");
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null) {
            return;
        }
        if (levitation.get() && mc.player.hasStatusEffect(StatusEffects.LEVITATION)) {
            mc.player.removeStatusEffect(StatusEffects.LEVITATION);
            Vec3d vel = mc.player.getVelocity();
            if (vel.y > 0.0) {
                mc.player.setVelocity(vel.x, 0.0, vel.z);
            }
        }
        if (slowFalling.get() && mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING)) {
            mc.player.removeStatusEffect(StatusEffects.SLOW_FALLING);
        }
        if (darkness.get() && mc.player.hasStatusEffect(StatusEffects.DARKNESS)) {
            mc.player.removeStatusEffect(StatusEffects.DARKNESS);
        }
        if (blindness.get() && mc.player.hasStatusEffect(StatusEffects.BLINDNESS)) {
            mc.player.removeStatusEffect(StatusEffects.BLINDNESS);
        }
        if (nausea.get() && mc.player.hasStatusEffect(StatusEffects.NAUSEA)) {
            mc.player.removeStatusEffect(StatusEffects.NAUSEA);
        }
        if (miningFatigue.get() && mc.player.hasStatusEffect(StatusEffects.MINING_FATIGUE)) {
            mc.player.removeStatusEffect(StatusEffects.MINING_FATIGUE);
        }
    }
}
