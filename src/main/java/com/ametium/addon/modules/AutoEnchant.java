package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.AnvilBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.*;

public class AutoEnchant extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgAdvanced = settings.createGroup("Advanced");

    private final Setting<Speed> speed = sgGeneral.add(new EnumSetting.Builder<Speed>()
        .name("speed")
        .defaultValue(Speed.Delay)
        .build());
    private final Setting<Integer> actionDelay = sgGeneral.add(new IntSetting.Builder()
        .name("action-delay")
        .defaultValue(1)
        .min(0)
        .max(20)
        .visible(() -> speed.get() == Speed.Delay)
        .build());
    private final Setting<Boolean> autoOpenAnvil = sgGeneral.add(new BoolSetting.Builder()
        .name("auto-open-anvil")
        .defaultValue(true)
        .build());
    private final Setting<Double> anvilRange = sgGeneral.add(new DoubleSetting.Builder()
        .name("anvil-range")
        .defaultValue(4.0)
        .min(1.0)
        .max(6.0)
        .visible(autoOpenAnvil::get)
        .build());
    private final Setting<Mode> mode = sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("mode")
        .defaultValue(Mode.Specific)
        .build());
    private final Setting<Set<RegistryKey<Enchantment>>> selectedEnchantments = sgGeneral.add(new EnchantmentListSetting.Builder()
        .name("selected-enchantments")
        .build());
    private final Setting<List<Item>> targetItems = sgGeneral.add(new ItemListSetting.Builder()
        .name("target-items")
        .defaultValue(Arrays.asList(
            Items.DIAMOND_SWORD,
            Items.NETHERITE_SWORD,
            Items.DIAMOND_PICKAXE,
            Items.NETHERITE_PICKAXE,
            Items.DIAMOND_AXE,
            Items.NETHERITE_AXE,
            Items.DIAMOND_HELMET,
            Items.DIAMOND_CHESTPLATE,
            Items.DIAMOND_LEGGINGS,
            Items.DIAMOND_BOOTS,
            Items.NETHERITE_HELMET,
            Items.NETHERITE_CHESTPLATE,
            Items.NETHERITE_LEGGINGS,
            Items.NETHERITE_BOOTS
        ))
        .visible(() -> mode.get() == Mode.Specific)
        .build());
    private final Setting<Boolean> preferHigher = sgAdvanced.add(new BoolSetting.Builder()
        .name("prefer-higher")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> autoTake = sgAdvanced.add(new BoolSetting.Builder()
        .name("auto-take")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> closeWhenDone = sgAdvanced.add(new BoolSetting.Builder()
        .name("close-when-done")
        .defaultValue(true)
        .build());
    private final Setting<Integer> maxEnchants = sgAdvanced.add(new IntSetting.Builder()
        .name("max-enchants")
        .defaultValue(0)
        .min(0)
        .max(20)
        .build());

    private final Set<Identifier> enabledEnchants = new HashSet<>();
    private int timer;
    private boolean processing;
    private final Set<Integer> processedItems = new HashSet<>();

    public AutoEnchant() {
        super(AmetiumAddon.Ametium, "AutoEnchant", "Automatically enchants items with anvils.");
    }

    public void onActivate() {
        enabledEnchants.clear();
        for (RegistryKey<Enchantment> key : selectedEnchantments.get()) {
            enabledEnchants.add(key.getValue());
        }
        timer = 0;
        processing = false;
        processedItems.clear();
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) {
            return;
        }

        ScreenHandler handler = mc.player.currentScreenHandler;
        boolean inAnvil = handler instanceof AnvilScreenHandler;
        if (inAnvil || !(boolean) autoOpenAnvil.get()) {
            if (inAnvil) {
                if (speed.get() == Speed.Instant) {
                    doInstant((AnvilScreenHandler) handler);
                } else {
                    if (timer > 0) {
                        --timer;
                        return;
                    }
                    handleAnvil((AnvilScreenHandler) handler);
                }
            }
            return;
        }
        if (timer > 0) {
            --timer;
            return;
        }
        findAndOpenAnvil();
    }

    private void findAndOpenAnvil() {
        BlockPos playerPos = mc.player.getBlockPos();
        BlockPos targetAnvil = null;
        double closest = Double.MAX_VALUE;
        for (int r = (int) Math.ceil(anvilRange.get()), x = -r; x <= r; ++x) {
            for (int y = -r; y <= r; ++y) {
                for (int z = -r; z <= r; ++z) {
                    BlockPos pos = playerPos.add(x, y, z);
                    if (mc.world.getBlockState(pos).getBlock() instanceof AnvilBlock) {
                        double dist = mc.player.squaredDistanceTo(Vec3d.ofCenter(pos));
                        if (dist < closest && dist <= anvilRange.get() * anvilRange.get()) {
                            closest = dist;
                            targetAnvil = pos;
                        }
                    }
                }
            }
        }
        if (targetAnvil != null) {
            BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(targetAnvil), Direction.UP, targetAnvil, false);
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            mc.player.swingHand(Hand.MAIN_HAND);
            timer = 5;
        }
    }

    private void handleAnvil(AnvilScreenHandler handler) {
        ItemStack result = handler.getSlot(2).getStack();
        if (!result.isEmpty() && autoTake.get()) {
            takeResult(handler);
            return;
        }
        if (tryEnchant(handler)) {
            timer = actionDelay.get();
        } else if (closeWhenDone.get() && !processing) {
            mc.player.closeHandledScreen();
        }
    }

    private void doInstant(AnvilScreenHandler handler) {
        while (tryEnchant(handler)) {
            takeResult(handler);
        }
        if (closeWhenDone.get()) {
            mc.player.closeHandledScreen();
        }
    }

    private boolean tryEnchant(AnvilScreenHandler handler) {
        List<Integer> items = new ArrayList<>();
        List<Integer> books = new ArrayList<>();
        Map<Integer, Integer> levels = new HashMap<>();
        for (int i = 0; i < handler.slots.size(); ++i) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!stack.isEmpty()) {
                if (stack.getItem() == Items.ENCHANTED_BOOK && isValidBook(stack)) {
                    books.add(i);
                    levels.put(i, getBookLevel(stack));
                } else if (isTargetItem(stack) && !processedItems.contains(i)) {
                    items.add(i);
                }
            }
        }
        if (items.isEmpty() || books.isEmpty()) {
            return false;
        }
        if (preferHigher.get()) {
            books.sort((a, b) -> Integer.compare(levels.getOrDefault(b, 0), levels.getOrDefault(a, 0)));
        }
        for (int itemSlot : items) {
            ItemStack item = handler.getSlot(itemSlot).getStack();
            if (maxEnchants.get() > 0 && getItemEnchantmentCount(item) >= maxEnchants.get()) {
                processedItems.add(itemSlot);
            } else {
                for (int bookSlot : books) {
                    ItemStack book = handler.getSlot(bookSlot).getStack();
                    if (isValidBookForItem(book, item)) {
                        if (itemHasEnchantment(item, book)) {
                            continue;
                        }
                        processing = true;
                        moveItem(handler, itemSlot, 0);
                        moveItem(handler, bookSlot, 1);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void takeResult(AnvilScreenHandler handler) {
        mc.interactionManager.clickSlot(handler.syncId, 2, 0, SlotActionType.QUICK_MOVE, mc.player);
        processing = false;
        timer = actionDelay.get();
    }

    private boolean isValidBook(ItemStack book) {
        ItemEnchantmentsComponent ench = book.get(DataComponentTypes.STORED_ENCHANTMENTS);
        if (ench == null || ench.isEmpty()) {
            return false;
        }
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : ench.getEnchantmentEntries()) {
            Optional<RegistryKey<Enchantment>> key = entry.getKey().getKey();
            if (key.isPresent() && enabledEnchants.contains(key.get().getValue())) {
                return true;
            }
        }
        return false;
    }

    private boolean isValidBookForItem(ItemStack book, ItemStack item) {
        ItemEnchantmentsComponent ench = book.get(DataComponentTypes.STORED_ENCHANTMENTS);
        if (ench == null || ench.isEmpty()) {
            return false;
        }
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : ench.getEnchantmentEntries()) {
            if (!entry.getKey().value().isAcceptableItem(item)) {
                return false;
            }
        }
        return true;
    }

    private boolean itemHasEnchantment(ItemStack item, ItemStack book) {
        ItemEnchantmentsComponent itemEnch = item.get(DataComponentTypes.ENCHANTMENTS);
        ItemEnchantmentsComponent bookEnch = book.get(DataComponentTypes.STORED_ENCHANTMENTS);
        if (itemEnch == null || bookEnch == null) {
            return false;
        }
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> be : bookEnch.getEnchantmentEntries()) {
            for (Object2IntMap.Entry<RegistryEntry<Enchantment>> ie : itemEnch.getEnchantmentEntries()) {
                if (ie.getKey().value() == be.getKey().value()) {
                    return true;
                }
            }
        }
        return false;
    }

    private int getItemEnchantmentCount(ItemStack item) {
        ItemEnchantmentsComponent ench = item.get(DataComponentTypes.ENCHANTMENTS);
        return (ench == null) ? 0 : ench.getSize();
    }

    private int getBookLevel(ItemStack book) {
        ItemEnchantmentsComponent ench = book.get(DataComponentTypes.STORED_ENCHANTMENTS);
        if (ench == null) {
            return 0;
        }
        int max = 0;
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : ench.getEnchantmentEntries()) {
            max = Math.max(max, entry.getIntValue());
        }
        return max;
    }

    private boolean isTargetItem(ItemStack stack) {
        return mode.get() == Mode.All || targetItems.get().contains(stack.getItem());
    }

    private void moveItem(AnvilScreenHandler handler, int from, int to) {
        mc.interactionManager.clickSlot(handler.syncId, from, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(handler.syncId, to, 0, SlotActionType.PICKUP, mc.player);
    }

    public enum Speed {
        Delay,
        Instant;
    }

    public enum Mode {
        All,
        Specific
    }
}
