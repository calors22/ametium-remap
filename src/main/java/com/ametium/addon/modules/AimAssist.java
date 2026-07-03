package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.entity.EntityUtils;
import meteordevelopment.meteorclient.utils.entity.SortPriority;
import meteordevelopment.meteorclient.utils.entity.TargetUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class AimAssist extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgTarget = settings.createGroup("Target");
    private final SettingGroup sgAim = settings.createGroup("Aim");

    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .defaultValue(5.0)
        .min(1.0)
        .max(20.0)
        .sliderMax(20.0)
        .build());
    private final Setting<Double> fov = sgGeneral.add(new DoubleSetting.Builder()
        .name("fov")
        .defaultValue(180.0)
        .min(0.0)
        .max(360.0)
        .sliderMax(360.0)
        .build());
    private final Setting<Boolean> predict = sgGeneral.add(new BoolSetting.Builder()
        .name("predict")
        .defaultValue(true)
        .build());
    private final Setting<Set<EntityType<?>>> entities = sgTarget.add(new EntityTypeListSetting.Builder()
        .name("entities")
        .onlyAttackable()
        .defaultValue(EntityType.PLAYER)
        .build());
    private final Setting<Double> wallsRange = sgTarget.add(new DoubleSetting.Builder()
        .name("walls-range")
        .defaultValue(5.0)
        .min(0.0)
        .max(10.0)
        .sliderMax(10.0)
        .build());
    private final Setting<SortPriority> priority = sgTarget.add(new EnumSetting.Builder<SortPriority>()
        .name("priority")
        .defaultValue(SortPriority.ClosestAngle)
        .build());
    private final Setting<Boolean> ignoreNamed = sgTarget.add(new BoolSetting.Builder()
        .name("ignore-named")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> ignoreInvisible = sgTarget.add(new BoolSetting.Builder()
        .name("ignore-invisible")
        .defaultValue(false)
        .build());
    private final Setting<AimMode> aimMode = sgAim.add(new EnumSetting.Builder<AimMode>()
        .name("aim-mode")
        .defaultValue(AimMode.Smooth)
        .build());
    private final Setting<Double> smoothSpeed = sgAim.add(new DoubleSetting.Builder()
        .name("smooth-speed")
        .defaultValue(0.5)
        .min(0.1)
        .max(10000.0)
        .sliderRange(0.1, 1.0)
        .visible(() -> aimMode.get() == AimMode.Smooth)
        .build());
    private final Setting<Boolean> onlyWhenLooking = sgAim.add(new BoolSetting.Builder()
        .name("only-when-looking")
        .defaultValue(false)
        .build());
    private final Setting<Double> lookingAngle = sgAim.add(new DoubleSetting.Builder()
        .name("looking-angle")
        .defaultValue(30.0)
        .min(5.0)
        .max(90.0)
        .sliderRange(5.0, 90.0)
        .visible(onlyWhenLooking::get)
        .build());

    private final List<Entity> targets = new ArrayList<>();
    private Entity currentTarget;
    private float targetYaw;
    private float targetPitch;

    public AimAssist() {
        super(AmetiumAddon.Ametium, "AimAssist", "Help to automatically aim at nearby entities.");
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) {
            return;
        }

        updateTargets();
        if (targets.isEmpty()) {
            currentTarget = null;
            return;
        }
        currentTarget = targets.getFirst();

        if (currentTarget instanceof LivingEntity target) {
            calculateRotation(target);
            applyRotation();
        }
    }

    private void updateTargets() {
        targets.clear();
        TargetUtils.getList(targets, this::isValid, priority.get(), 1);
    }

    private boolean isValid(Entity e) {
        if (e == mc.player) {
            return false;
        }
        if (!e.isAlive()) {
            return false;
        }
        if (!entities.get().contains(e.getType())) {
            return false;
        }
        double dist = mc.player.distanceTo(e);
        if (dist > range.get()) {
            return false;
        }
        if (!mc.player.canSee(e) && dist > wallsRange.get()) {
            return false;
        }
        if (ignoreNamed.get() && e.hasCustomName()) {
            return false;
        }
        if (ignoreInvisible.get() && e.isInvisible()) {
            return false;
        }
        if (fov.get() < 360.0 && !inFOV(e)) {
            return false;
        }
        if (e instanceof PlayerEntity p) {
            return !p.isCreative() && !p.isSpectator();
        }
        return true;
    }

    private boolean inFOV(Entity e) {
        Vec3d playerView = mc.player.getRotationVec(1.0f);
        Vec3d toEntity = e.getEyePos().subtract(mc.player.getEyePos()).normalize();
        double angle = Math.acos(MathHelper.clamp(playerView.dotProduct(toEntity), -1.0, 1.0)) * 57.29577951308232;
        return angle <= fov.get() / 2.0;
    }

    private void calculateRotation(LivingEntity target) {
        Vec3d eyes = mc.player.getEyePos();
        Vec3d targetPos = target.getEyePos();
        if (predict.get() && target.getVelocity().length() > 0.1) {
            double dist = eyes.distanceTo(targetPos);
            double time = Math.min(dist / 10.0, 1.0);
            targetPos = targetPos.add(target.getVelocity().multiply(time * 0.5));
        }
        Vec3d toTarget = targetPos.subtract(eyes);
        if (toTarget.length() < 0.1) {
            return;
        }
        targetYaw = (float) (Math.toDegrees(Math.atan2(toTarget.z, toTarget.x)) - 90.0);
        targetPitch = (float) (-Math.toDegrees(Math.atan2(toTarget.y, Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z))));
        targetPitch = MathHelper.clamp(targetPitch, -90.0f, 90.0f);
    }

    private void applyRotation() {
        if (onlyWhenLooking.get()) {
            float yawDiff = Math.abs(MathHelper.wrapDegrees(targetYaw - mc.player.getYaw()));
            float pitchDiff = Math.abs(MathHelper.wrapDegrees(targetPitch - mc.player.getPitch()));
            if (yawDiff > lookingAngle.get() || pitchDiff > lookingAngle.get()) {
                return;
            }
        }
        if (aimMode.get() == AimMode.Instant) {
            mc.player.setYaw(targetYaw);
            mc.player.setPitch(targetPitch);
        } else {
            float currentYaw = mc.player.getYaw();
            float currentPitch = mc.player.getPitch();
            float yawDiff2 = MathHelper.wrapDegrees(targetYaw - currentYaw);
            float pitchDiff2 = MathHelper.wrapDegrees(targetPitch - currentPitch);
            float step = smoothSpeed.get().floatValue();
            float newYaw = currentYaw + yawDiff2 * step;
            float newPitch = currentPitch + pitchDiff2 * step;
            mc.player.setYaw(newYaw);
            mc.player.setPitch(MathHelper.clamp(newPitch, -90.0f, 90.0f));
        }
    }

    public String getInfoString() {
        return (currentTarget != null) ? EntityUtils.getName(currentTarget) : null;
    }

    public enum AimMode {
        Instant,
        Smooth
    }
}
