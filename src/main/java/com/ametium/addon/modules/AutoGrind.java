package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.game.OpenScreenEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screen.ingame.GrindstoneScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GrindstoneScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import java.util.ArrayList;
import java.util.List;

public class AutoGrind extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Speed> speed = sgGeneral.add(new EnumSetting.Builder<Speed>()
        .name("speed")
        .defaultValue(Speed.Delay)
        .build());
    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .defaultValue(1)
        .min(0)
        .max(5)
        .visible(() -> speed.get() == Speed.Delay)
        .build());
    private final Setting<Boolean> autoClose = sgGeneral.add(new BoolSetting.Builder()
        .name("auto-close")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> silent = sgGeneral.add(new BoolSetting.Builder()
        .name("silent")
        .defaultValue(true)
        .build());

    private boolean active;
    private int timer;
    private final List<Integer> itemsToProcess = new ArrayList<>();
    private int currentIndex;
    private int processedCount;
    private boolean waiting;

    public AutoGrind() {
        super(AmetiumAddon.Ametium, "AutoGrind", "Automatically disenchant items.");
    }

    @EventHandler
    private void onOpenScreen(OpenScreenEvent event) {
        if (event.screen instanceof GrindstoneScreen) {
            startProcess();
        }
    }

    private void startProcess() {
        if (!(mc.player.currentScreenHandler instanceof GrindstoneScreenHandler)) {
            return;
        }
        active = true;
        timer = 2;
        currentIndex = 0;
        processedCount = 0;
        waiting = false;
        itemsToProcess.clear();
    }

    private void scanInventory() {
        itemsToProcess.clear();
        if (mc.player == null || !(mc.player.currentScreenHandler instanceof GrindstoneScreenHandler handler)) {
            return;
        }
        for (int i = 3; i < 39; ++i) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!stack.isEmpty() && !stack.getEnchantments().isEmpty()) {
                itemsToProcess.add(i);
            }
        }
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (!active || mc.player == null || !(mc.player.currentScreenHandler instanceof GrindstoneScreenHandler handler)) {
            active = false;
            return;
        }
        if (speed.get() == Speed.Instant) {
            doInstant();
            return;
        }
        if (timer > 0) {
            --timer;
            if (timer == 0 && itemsToProcess.isEmpty()) {
                scanInventory();
            }
            return;
        }
        if (!handler.getSlot(2).getStack().isEmpty()) {
            mc.interactionManager.clickSlot(handler.syncId, 2, 0, SlotActionType.QUICK_MOVE, mc.player);
            ++processedCount;
            waiting = false;
            timer = delay.get();
            return;
        }
        if (waiting) {
            return;
        }
        if (handler.getSlot(0).getStack().isEmpty() && currentIndex < itemsToProcess.size()) {
            int slot = itemsToProcess.get(currentIndex);
            mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
            ++currentIndex;
            waiting = true;
            timer = delay.get();
        } else if (currentIndex >= itemsToProcess.size() && handler.getSlot(0).getStack().isEmpty() && handler.getSlot(2).getStack().isEmpty()) {
            finish();
        }
    }

    private void doInstant() {
        scanInventory();
        GrindstoneScreenHandler handler = (GrindstoneScreenHandler) mc.player.currentScreenHandler;
        for (int slot : itemsToProcess) {
            mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
            mc.interactionManager.clickSlot(handler.syncId, 2, 0, SlotActionType.QUICK_MOVE, mc.player);
            ++processedCount;
        }
        finish();
    }

    private void finish() {
        if (!(boolean) silent.get() && processedCount > 0) {
            info("Processed " + processedCount + " items.");
        }
        if (autoClose.get()) {
            mc.player.closeHandledScreen();
        }
        active = false;
    }

    public enum Speed {
        Delay,
        Instant
    }
}
