package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import java.util.Arrays;
import java.util.List;

public class SuperTotem extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgFood = settings.createGroup("Food");

    private final Setting<Integer> delayTicks = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .defaultValue(0)
        .min(0)
        .sliderMax(10)
        .build());
    private final Setting<Mode> mode = sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("mode")
        .defaultValue(Mode.Offhand)
        .build());
    private final Setting<Boolean> eatFood = sgFood.add(new BoolSetting.Builder()
        .name("auto-eat")
        .defaultValue(false)
        .build());
    private final Setting<Integer> holdDelay = sgFood.add(new IntSetting.Builder()
        .name("hold-delay-ms")
        .defaultValue(100)
        .min(0)
        .sliderMax(1000)
        .visible(eatFood::get)
        .build());
    private final Setting<EatHand> eatHand = sgFood.add(new EnumSetting.Builder<EatHand>()
        .name("eat-hand")
        .defaultValue(EatHand.OffHand)
        .visible(eatFood::get)
        .build());
    private final Setting<List<Item>> foodItems = sgFood.add(new ItemListSetting.Builder()
        .name("foods")
        .defaultValue(Arrays.asList(
            Items.ENCHANTED_GOLDEN_APPLE,
            Items.GOLDEN_APPLE
        ))
        .filter(item -> item.getComponents().get(DataComponentTypes.FOOD) != null)
        .visible(eatFood::get)
        .build());

    private int tickTimer;
    private boolean isEatingFood;
    private int previousFoodSlot = -1;
    private long rightClickStart = -1L;

    public SuperTotem() {
        super(AmetiumAddon.Ametium, "SuperTotem", "Better AutoTotem.");
    }

    public void onDeactivate() {
        if (isEatingFood && previousFoodSlot != -1) {
            InvUtils.swap(previousFoodSlot, false);
        }
        isEatingFood = false;
        previousFoodSlot = -1;
        rightClickStart = -1L;
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null) {
            return;
        }
        handleFoodSwitch();
        ++tickTimer;
        if (tickTimer < delayTicks.get()) {
            return;
        }
        tickTimer = 0;
        switch (mode.get().ordinal()) {
            case 0: {
                handleOffhand();
                break;
            }
            case 1: {
                handleMainHand();
                break;
            }
            case 2: {
                handleBoth();
                break;
            }
        }
    }

    private void handleFoodSwitch() {
        if (!eatFood.get()) {
            return;
        }
        if (foodItems.get().isEmpty()) {
            return;
        }
        boolean holdingRightClick = mc.options.useKey.isPressed();
        if (holdingRightClick) {
            if (isHoldingSelectedFood()) {
                return;
            }
            if (!isEatingFood) {
                if (rightClickStart == -1L) {
                    rightClickStart = System.currentTimeMillis();
                }
                if (System.currentTimeMillis() - rightClickStart < holdDelay.get()) {
                    return;
                }
            }
            FindItemResult food = InvUtils.find(itemStack -> foodItems.get().contains(itemStack.getItem()));
            if (!food.found() || !food.isHotbar()) {
                return;
            }
            if (eatHand.get() == EatHand.OffHand) {
                InvUtils.move().from(food.slot()).toOffhand();
                isEatingFood = true;
            } else {
                if (!isEatingFood) {
                    previousFoodSlot = mc.player.getInventory().getSelectedSlot();
                    isEatingFood = true;
                }
                InvUtils.swap(food.slot(), false);
            }
        } else {
            rightClickStart = -1L;
            if (isEatingFood) {
                if (eatHand.get() != EatHand.OffHand) {
                    if (previousFoodSlot != -1) {
                        InvUtils.swap(previousFoodSlot, false);
                    }
                }
                isEatingFood = false;
                previousFoodSlot = -1;
            }
        }
    }

    private boolean isHoldingSelectedFood() {
        if (eatHand.get() == EatHand.OffHand) {
            return foodItems.get().contains(mc.player.getOffHandStack().getItem());
        }
        return foodItems.get().contains(mc.player.getMainHandStack().getItem());
    }

    private void handleOffhand() {
        if (isEatingFood && eatHand.get() == EatHand.OffHand) {
            return;
        }
        if (mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING) {
            return;
        }
        FindItemResult totem = InvUtils.find(Items.TOTEM_OF_UNDYING);
        if (!totem.found()) {
            return;
        }
        InvUtils.move().from(totem.slot()).toOffhand();
    }

    private void handleMainHand() {
        if (isEatingFood) {
            return;
        }
        if (mc.player.getMainHandStack().getItem() == Items.TOTEM_OF_UNDYING) {
            return;
        }
        FindItemResult totem = InvUtils.find(Items.TOTEM_OF_UNDYING);
        if (!totem.found()) {
            return;
        }
        if (totem.isHotbar()) {
            InvUtils.swap(totem.slot(), false);
        } else {
            int firstEmptySlot = -1;
            for (int i = 0; i < 9; ++i) {
                if (mc.player.getInventory().getStack(i).isEmpty()) {
                    firstEmptySlot = i;
                    break;
                }
            }
            if (firstEmptySlot != -1) {
                InvUtils.move().from(totem.slot()).to(firstEmptySlot);
            } else {
                InvUtils.move().from(totem.slot()).to(0);
            }
        }
    }

    private void handleBoth() {
        if (isEatingFood) {
            return;
        }
        boolean offhandHasTotem = mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING;
        boolean mainhandHasTotem = mc.player.getMainHandStack().getItem() == Items.TOTEM_OF_UNDYING;
        FindItemResult allTotems = InvUtils.find(Items.TOTEM_OF_UNDYING);
        if (allTotems.count() < 2) {
            if (!offhandHasTotem) {
                InvUtils.move().from(allTotems.slot()).toOffhand();
            }
            return;
        }
        if (!offhandHasTotem) {
            InvUtils.move().from(allTotems.slot()).toOffhand();
        } else if (!mainhandHasTotem) {
            FindItemResult totem = InvUtils.find(itemStack -> itemStack.getItem() == Items.TOTEM_OF_UNDYING, 0, 35);
            if (totem.found()) {
                if (totem.isHotbar()) {
                    InvUtils.swap(totem.slot(), false);
                } else {
                    int firstEmptySlot = -1;
                    for (int i = 0; i < 9; ++i) {
                        if (mc.player.getInventory().getStack(i).isEmpty()) {
                            firstEmptySlot = i;
                            break;
                        }
                    }
                    if (firstEmptySlot != -1) {
                        InvUtils.move().from(totem.slot()).to(firstEmptySlot);
                    } else {
                        InvUtils.move().from(totem.slot()).to(0);
                    }
                }
            }
        }
    }

    public String getInfoString() {
        int totems = InvUtils.find(new Item[]{Items.TOTEM_OF_UNDYING}).count();
        return totems + " totems";
    }

    public enum EatHand {
        MainHand,
        OffHand
    }

    public enum Mode {
        Offhand,
        MainHand,
        Both
    }
}
