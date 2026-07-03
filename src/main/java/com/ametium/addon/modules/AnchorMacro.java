package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

public class AnchorMacro extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgBinds = settings.createGroup("Binds");

    private final Setting<Mode> mode = sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("Delay Mode")
        .defaultValue(Mode.Auto)
        .build());
    private final Setting<Integer> manualDelay = sgGeneral.add(new IntSetting.Builder()
        .name("Delay")
        .defaultValue(1)
        .min(0)
        .max(10)
        .visible(() -> mode.get() == Mode.Custom)
        .build());
    private final Setting<Integer> glowstoneSlot = sgBinds.add(new IntSetting.Builder()
        .name("glowstone-slot")
        .defaultValue(2)
        .min(1)
        .max(9)
        .build());
    private final Setting<Integer> ExplodeSlot = sgBinds.add(new IntSetting.Builder()
        .name("explode-slot")
        .defaultValue(1)
        .min(1)
        .max(9)
        .build());

    private int timer;
    private boolean charged;

    public AnchorMacro() {
        super(AmetiumAddon.Ametium, "AnchorMacro", "Legit AnchorMacro.");
    }

    public void onActivate() {
        timer = 0;
        charged = false;
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null || mc.crosshairTarget == null) {
            return;
        }
        HitResult crosshairTarget = mc.crosshairTarget;
        if (!(crosshairTarget instanceof BlockHitResult hit)) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (!mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)) {
            charged = false;
            return;
        }
        if (mode.get() == Mode.Auto) {
            Auto(hit, pos);
        } else {
            Custom(hit);
        }
    }

    private void Auto(BlockHitResult hit, BlockPos pos) {
        int charges = mc.world.getBlockState(pos).get(RespawnAnchorBlock.CHARGES);
        if (charges == 0) {
            InvUtils.swap(glowstoneSlot.get() - 1, false);
            if (mc.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
                Click(hit);
            }
        } else {
            InvUtils.swap(ExplodeSlot.get() - 1, false);
            Click(hit);
        }
    }

    private void Custom(BlockHitResult hit) {
        if (timer > 0) {
            --timer;
            return;
        }
        if (!charged) {
            InvUtils.swap(glowstoneSlot.get() - 1, false);
            if (mc.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
                Click(hit);
                charged = true;
                timer = manualDelay.get();
            }
        } else {
            InvUtils.swap(ExplodeSlot.get() - 1, false);
            Click(hit);
            charged = false;
            timer = manualDelay.get();
        }
    }

    private void Click(BlockHitResult hit) {
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    public enum Mode {
        Auto,
        Custom
    }
}
