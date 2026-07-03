package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.misc.Keybind;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import java.util.Arrays;
import java.util.List;

public class SilentHand extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Item> customItem = sgGeneral.add(new ItemSetting.Builder()
        .name("item")
        .defaultValue(Items.FIREWORK_ROCKET)
        .filter(this::isUsable)
        .build());
    private final Setting<BindMode> bindMode = sgGeneral.add(new EnumSetting.Builder<BindMode>()
        .name("bind-mode")
        .defaultValue(BindMode.Keyboard)
        .build());
    private final Setting<Keybind> keybind = sgGeneral.add(new KeybindSetting.Builder()
        .name("key")
        .defaultValue(Keybind.fromKey(-1))
        .visible(() -> bindMode.get() == BindMode.Keyboard)
        .build());
    private final Setting<ClickMode> mouseButton = sgGeneral.add(new EnumSetting.Builder<ClickMode>()
        .name("mouse-button")
        .defaultValue(ClickMode.Right)
        .visible(() -> bindMode.get() == BindMode.Mouse)
        .build());
    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .defaultValue(1)
        .min(0)
        .sliderMax(50)
        .build());
    private final Setting<Integer> packetAmount = sgGeneral.add(new IntSetting.Builder()
        .name("clicks-per-tick")
        .defaultValue(1)
        .min(0)
        .sliderMax(50)
        .build());

    private int timer;
    private final List<Item> USABLE_ITEMS = Arrays.asList(
        Items.FIREWORK_ROCKET,
        Items.ENDER_PEARL,
        Items.EXPERIENCE_BOTTLE,
        Items.GOLDEN_APPLE,
        Items.ENCHANTED_GOLDEN_APPLE,
        Items.CHORUS_FRUIT,
        Items.POTION,
        Items.SPLASH_POTION,
        Items.LINGERING_POTION,
        Items.MILK_BUCKET,
        Items.WIND_CHARGE,
        Items.FIRE_CHARGE,
        Items.EGG,
        Items.SNOWBALL,
        Items.ENDER_EYE,
        Items.HONEY_BOTTLE,
        Items.TOTEM_OF_UNDYING,
        Items.SHIELD,
        Items.ELYTRA,
        Items.BOW,
        Items.CROSSBOW,
        Items.TRIDENT,
        Items.FISHING_ROD,
        Items.GOAT_HORN,
        Items.SPYGLASS,
        Items.BRUSH,
        Items.SUSPICIOUS_STEW,
        Items.MUSHROOM_STEW,
        Items.RABBIT_STEW,
        Items.BUCKET,
        Items.WATER_BUCKET,
        Items.LAVA_BUCKET
    );

    public SilentHand() {
        super(AmetiumAddon.Ametium, "SilentHand", "Silent usage for utility items.");
    }

    private boolean isUsable(Item item) {
        return USABLE_ITEMS.contains(item);
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.getNetworkHandler() == null || mc.currentScreen != null) {
            return;
        }
        if (timer > 0) {
            --timer;
        }
        boolean isPressed;
        if (bindMode.get() == BindMode.Keyboard) {
            isPressed = keybind.get().isPressed();
        } else {
            isPressed = switch (mouseButton.get().ordinal()) {
                default -> throw new MatchException(null, null);
                case 0 -> mc.options.attackKey.isPressed();
                case 1 -> mc.options.useKey.isPressed();
                case 2 -> mc.options.pickItemKey.isPressed();
                case 3 ->
                    mc.options.attackKey.isPressed() || mc.options.useKey.isPressed() || mc.options.pickItemKey.isPressed();
            };
        }
        if (isPressed && timer <= 0) {
            processUsage();
            timer = delay.get();
        }
    }

    private void processUsage() {
        FindItemResult result = InvUtils.findInHotbar(customItem.get());
        if (!result.found()) {
            return;
        }
        for (int i = 0; i < packetAmount.get(); ++i) {
            useItemSilently(result);
        }
    }

    private void useItemSilently(FindItemResult item) {
        int current = getActiveIndex();
        mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(item.slot()));
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        mc.player.swingHand(Hand.MAIN_HAND);
        mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(current));
    }

    private int getActiveIndex() {
        for (int i = 0; i < 9; ++i) {
            if (mc.player.getInventory().getStack(i) == mc.player.getMainHandStack()) {
                return i;
            }
        }
        return 0;
    }

    public enum BindMode {
        Keyboard,
        Mouse
    }

    public enum ClickMode {
        Left,
        Right,
        Middle,
        Any
    }
}
