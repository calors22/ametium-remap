package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.*;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class SuperAura extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgTargeting = settings.createGroup("Targeting");

    private final Setting<AuraMode> auraMode = sgGeneral.add(new EnumSetting.Builder<AuraMode>()
        .name("mode")
        .defaultValue(AuraMode.Infinite)
        .build());
    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .defaultValue(30.0)
        .min(1.0)
        .sliderMax(100.0)
        .build());
    private final Setting<Integer> hitDelay = sgGeneral.add(new IntSetting.Builder()
        .name("hit-delay")
        .defaultValue(11)
        .min(0)
        .sliderMax(20)
        .build());
    private final Setting<Boolean> ignoreFriends = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-friends")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> disableOnLeave = sgGeneral.add(new BoolSetting.Builder()
        .name("disable-on-leave")
        .defaultValue(true)
        .build());
    private final Setting<SwitchMode> switchMode = sgGeneral.add(new EnumSetting.Builder<SwitchMode>()
        .name("auto-switch")
        .defaultValue(SwitchMode.Silent)
        .build());
    private final Setting<SwingMode> swingMode = sgGeneral.add(new EnumSetting.Builder<SwingMode>()
        .name("swing-mode")
        .defaultValue(SwingMode.Client)
        .build());
    private final Setting<Set<EntityType<?>>> targets = sgTargeting.add(new EntityTypeListSetting.Builder()
        .name("targets")
        .defaultValue(EntityType.PLAYER)
        .build());
    private final Setting<List<Item>> weapons = sgTargeting.add(new ItemListSetting.Builder()
        .name("weapons")
        .defaultValue(List.of(Items.NETHERITE_SWORD, Items.NETHERITE_AXE, Items.MACE))
        .filter(item -> {
            String path = Registries.ITEM.getId(item).getPath();
            return path.endsWith("_sword") || path.endsWith("_axe") || path.equals("mace");
        })
        .build());
    private final Setting<Integer> maxTargets = sgTargeting.add(new IntSetting.Builder()
        .name("max-targets")
        .defaultValue(5)
        .min(1)
        .build());
    private final Setting<TargetPriority> priority = sgTargeting.add(new EnumSetting.Builder<TargetPriority>()
        .name("priority")
        .defaultValue(TargetPriority.Closest)
        .build());

    private int delayTimer;
    private boolean isAttacking;

    public SuperAura() {
        super(AmetiumAddon.Ametium, "SuperAura", "High Reach Kill Aura");
    }

    public void onActivate() {
        delayTimer = 0;
        isAttacking = false;
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        if (disableOnLeave.get()) {
            toggle();
        }
    }

    @EventHandler
    private void onReceivePacket(PacketEvent.Receive event) {
        if (event.packet instanceof PlayerPositionLookS2CPacket posLook) {
            if (isAttacking) {
                mc.getNetworkHandler().sendPacket(new TeleportConfirmC2SPacket(posLook.teleportId()));
                event.cancel();
            }
        }
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null) {
            return;
        }
        if (delayTimer > 0) {
            --delayTimer;
            return;
        }
        List<Entity> targets = getTargets();
        if (targets.isEmpty()) {
            isAttacking = false;
            return;
        }
        isAttacking = true;
        FindItemResult weapon = InvUtils.findInHotbar(itemStack -> weapons.get().contains(itemStack.getItem()));
        boolean hadWeaponInHand = weapons.get().contains(mc.player.getMainHandStack().getItem());
        int currentSlot = mc.player.getInventory().getSelectedSlot();
        if (!hadWeaponInHand && switchMode.get() != SwitchMode.None && weapon.found()) {
            if (switchMode.get() == SwitchMode.Silent) {
                mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(weapon.slot()));
            } else {
                InvUtils.swap(weapon.slot(), false);
            }
        }
        for (Entity target : targets) {
            if (ignoreFriends.get() && target instanceof PlayerEntity && Friends.get().isFriend((PlayerEntity) target)) {
                continue;
            }
            double oX = mc.player.getX();
            double oY = mc.player.getY();
            double oZ = mc.player.getZ();
            float yaw = mc.player.getYaw();
            float pitch = mc.player.getPitch();
            if (auraMode.get() == AuraMode.Infinite) {
                double dist = mc.player.distanceTo(target);
                int steps = (int) Math.ceil(dist / 8.5);
                for (int i = 1; i <= steps; ++i) {
                    double lerp = i / (double) steps;
                    sendGhostPos(oX + (target.getX() - oX) * lerp, oY + (target.getY() - oY) * lerp, oZ + (target.getZ() - oZ) * lerp, yaw, pitch);
                }
                mc.getNetworkHandler().sendPacket(PlayerInteractEntityC2SPacket.attack(target, mc.player.isSneaking()));
                swing();
                for (int i = steps; i >= 0; --i) {
                    double lerp = i / (double) steps;
                    sendGhostPos(oX + (target.getX() - oX) * lerp, oY + (target.getY() - oY) * lerp, oZ + (target.getZ() - oZ) * lerp, yaw, pitch);
                }
                sendGhostPos(oX, oY, oZ, yaw, pitch);
            } else {
                if (mc.player.distanceTo(target) > Math.min(range.get(), 7.0)) {
                    continue;
                }
                mc.getNetworkHandler().sendPacket(PlayerInteractEntityC2SPacket.attack(target, mc.player.isSneaking()));
                swing();
            }
        }
        if (!hadWeaponInHand && switchMode.get() == SwitchMode.Silent && weapon.found()) {
            mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(currentSlot));
        } else if (!hadWeaponInHand && switchMode.get() == SwitchMode.Normal && weapon.found()) {
            InvUtils.swap(currentSlot, false);
        }
        delayTimer = hitDelay.get();
    }

    private void swing() {
        if (swingMode.get() == SwingMode.Client) {
            mc.player.swingHand(Hand.MAIN_HAND);
        } else if (swingMode.get() == SwingMode.Packet) {
            mc.getNetworkHandler().sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
        }
    }

    private List<Entity> getTargets() {
        List<Entity> list = new ArrayList<>();
        for (Entity entity : mc.world.getEntities()) {
            if (entity != mc.player && entity.isAlive() && entity instanceof LivingEntity && targets.get().contains(entity.getType()) && mc.player.distanceTo(entity) <= range.get()) {
                list.add(entity);
            }
        }

        list.sort((a, b) -> switch (priority.get().ordinal()) { // cfr
            default -> throw new MatchException(null, null);
            case 0 -> Double.compare(mc.player.distanceTo(a), mc.player.distanceTo(b));
            case 1 -> Double.compare(mc.player.distanceTo(b), mc.player.distanceTo(a));
            case 2 -> Float.compare(((LivingEntity) a).getHealth(), ((LivingEntity) b).getHealth());
            case 3 -> Float.compare(((LivingEntity) b).getHealth(), ((LivingEntity) a).getHealth());
        });
        return list.subList(0, Math.min(maxTargets.get(), list.size()));
    }

    private void sendGhostPos(double x, double y, double z, float yaw, float pitch) {
        mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.Full(x, y, z, yaw, pitch, true, false));
    }

    public enum AuraMode {
        Infinite,
        Normal
    }

    public enum SwitchMode {
        None,
        Normal,
        Silent
    }

    public enum TargetPriority {
        Closest,
        Farthest,
        LowestHealth,
        HighestHealth
    }

    public enum SwingMode {
        Packet,
        Client,
        None
    }
}
