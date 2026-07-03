package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.entity.player.AttackEntityEvent;
import meteordevelopment.meteorclient.mixininterface.IPlayerMoveC2SPacket;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.Hand;

public class AutoMace extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> packets = sgGeneral.add(new IntSetting.Builder()
        .name("spoof-packets")
        .defaultValue(4)
        .min(1)
        .sliderMax(10)
        .build());
    private final Setting<Integer> h1 = sgGeneral.add(new IntSetting.Builder()
        .name("hit-1")
        .defaultValue(40)
        .min(1)
        .build());
    private final Setting<Integer> h2 = sgGeneral.add(new IntSetting.Builder()
        .name("hit-2")
        .defaultValue(60)
        .min(1)
        .build());
    private final Setting<Integer> h3 = sgGeneral.add(new IntSetting.Builder()
        .name("hit-3")
        .defaultValue(160)
        .min(1)
        .build());
    private final Setting<SwitchMode> switchMode = sgGeneral.add(new EnumSetting.Builder<SwitchMode>()
        .name("auto-switch")
        .defaultValue(SwitchMode.Silent)
        .build());

    public AutoMace() {
        super(AmetiumAddon.Ametium, "AutoMace", "Instantly kills using mace.");
    }

    @EventHandler
    private void onAttackEntity(AttackEntityEvent event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        FindItemResult mace = InvUtils.findInHotbar(s -> s.getItem().toString().toLowerCase().contains("mace"));
        if (!mace.found()) {
            return;
        }
        boolean hasMaceInHand = mc.player.getMainHandStack().getItem().toString().toLowerCase().contains("mace");
        if (!hasMaceInHand && switchMode.get() != SwitchMode.None) {
            InvUtils.swap(mace.slot(), switchMode.get() == SwitchMode.Silent);
        }
        hitEntity(event.entity);
        if (!hasMaceInHand && switchMode.get() == SwitchMode.Silent) {
            InvUtils.swapBack();
        }
    }

    public void hitEntity(Entity target) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        int[] array = new int[]{h1.get(), h2.get(), h3.get()};
        for (int h : array) {
            spoofTp(h);
            mc.getNetworkHandler().sendPacket(PlayerInteractEntityC2SPacket.attack(target, mc.player.isSneaking()));
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private void spoofTp(int h) {
        double x = mc.player.getX();
        double y = mc.player.getY();
        double z = mc.player.getZ();
        for (int i = 0; i < packets.get(); ++i) {
            mc.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.OnGroundOnly(false, false));
        }
        PlayerMoveC2SPacket.PositionAndOnGround up = new PlayerMoveC2SPacket.PositionAndOnGround(x, y + h, z, false, false);
        PlayerMoveC2SPacket.PositionAndOnGround down = new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, false, false);
        ((IPlayerMoveC2SPacket) up).meteor$setTag(1337);
        ((IPlayerMoveC2SPacket) down).meteor$setTag(1337);
        mc.getNetworkHandler().sendPacket(up);
        mc.getNetworkHandler().sendPacket(down);
    }

    public enum SwitchMode {
        None,
        Normal,
        Silent
    }
}
