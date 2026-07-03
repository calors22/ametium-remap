package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.Systems;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Identifier;
import java.util.*;

public class InventorySync extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Mode> mode = sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("mode")
        .defaultValue(Mode.Instant)
        .build());
    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .defaultValue(2)
        .min(0)
        .visible(() -> mode.get() == Mode.Delay)
        .build());
    private final Setting<Integer> packetsPerTick = sgGeneral.add(new IntSetting.Builder()
        .name("packets-per-tick")
        .defaultValue(20)
        .min(1)
        .max(100)
        .sliderMax(40)
        .build());
    private final Setting<Boolean> dropExtraItems = sgGeneral.add(new BoolSetting.Builder()
        .name("drop-extra-items")
        .defaultValue(true)
        .build());

    private final Map<String, Map<Integer, Item>> kitProfiles = new HashMap<>();
    private final Map<String, Map<Integer, Integer>> kitCounts = new HashMap<>();
    private final Deque<Runnable> queue = new ArrayDeque<>();

    private int timer;

    public InventorySync() {
        super(AmetiumAddon.Ametium, "InventorySync", "Inventory Manager. Check your inventory.");
    }

    @EventHandler
    private void onTick(TickEvent.Post e) {
        if (mc.player == null || mc.player.currentScreenHandler == null || queue.isEmpty()) {
            return;
        }
        if (mode.get() == Mode.Instant) {
            for (int processed = 0; !queue.isEmpty() && processed < packetsPerTick.get(); ++processed) {
                queue.poll().run();
            }
        } else if (timer <= 0) {
            Runnable action = queue.poll();
            if (action != null) {
                action.run();
                timer = delay.get();
            }
        } else {
            --timer;
        }
    }

    public void executeSave(String name) {
        if (mc.player == null) {
            return;
        }
        Map<Integer, Item> layout = new HashMap<>();
        Map<Integer, Integer> counts = new HashMap<>();
        for (int i = 0; i < 36; ++i) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty()) {
                layout.put(i, stack.getItem());
                counts.put(i, stack.getCount());
            }
        }
        String key = name.toLowerCase();
        kitProfiles.put(key, layout);
        kitCounts.put(key, counts);
        Systems.save();
    }

    public void executeLoad(String name) {
        String key = name.toLowerCase();
        if (!kitProfiles.containsKey(key) || mc.player == null) {
            return;
        }
        Map<Integer, Item> layout = kitProfiles.get(key);
        Map<Integer, Integer> counts = kitCounts.get(key);
        queue.clear();
        timer = 0;
        Item item;
        if (dropExtraItems.get()) {
            Map<Item, Integer> maxAllowed = new HashMap<>();
            layout.forEach((slot, item2) -> maxAllowed.merge(item2, counts.getOrDefault(slot, 1), Integer::sum));
            Map<Item, Integer> tracker = new HashMap<>();
            for (int i = 0; i < 36; ++i) {
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (!stack.isEmpty()) {
                    item = stack.getItem();
                    int allowed = maxAllowed.getOrDefault(item, 0);
                    int alreadyHave = tracker.getOrDefault(item, 0);
                    int slotId = findSlotIdByIndex(i);
                    if (allowed == 0 || alreadyHave >= allowed) {
                        queue.add(() -> click(slotId, SlotActionType.THROW, 1));
                    } else {
                        tracker.merge(item, stack.getCount(), Integer::sum);
                    }
                }
            }
        }
        Set<Integer> usedSources = new HashSet<>();
        layout.forEach((invSlot, item3) -> {
            int targetCount = counts.getOrDefault(invSlot, 1);
            queue.add(() -> {
                if (mc.player != null && mc.player.currentScreenHandler != null) {
                    int targetId = findSlotIdByIndex(invSlot);
                    if (targetId != -1) {
                        ItemStack cur = mc.player.currentScreenHandler.getSlot(targetId).getStack();
                        if (cur.getItem() != item3 || cur.getCount() < targetCount) {
                            int sourceId = findBestSourceExcluding(item3, targetId, usedSources);
                            if (sourceId != -1) {
                                ItemStack src = mc.player.currentScreenHandler.getSlot(sourceId).getStack();
                                if (!src.isEmpty() && src.getItem() == item3) {
                                    usedSources.add(sourceId);
                                    click(sourceId, SlotActionType.PICKUP, 0);
                                    click(targetId, SlotActionType.PICKUP, 0);
                                    ItemStack inCursor = mc.player.currentScreenHandler.getCursorStack();
                                    if (!inCursor.isEmpty()) {
                                        click(sourceId, SlotActionType.PICKUP, 0);
                                    }
                                }
                            }
                        }
                    }
                }
            });
        });
    }

    private int findBestSourceExcluding(Item item, int excludeSlotId, Set<Integer> excludedSlots) {
        if (mc.player == null || mc.player.currentScreenHandler == null) {
            return -1;
        }
        int best = -1;
        int minDmg = Integer.MAX_VALUE;
        for (Slot s : mc.player.currentScreenHandler.slots) {
            ItemStack st = s.getStack();
            if (!st.isEmpty()) {
                if (st.getItem() != item) {
                    continue;
                }
                if (s.id == excludeSlotId) {
                    continue;
                }
                if (excludedSlots.contains(s.id)) {
                    continue;
                }
                if (!st.isDamageable()) {
                    return s.id;
                }
                if (st.getDamage() >= minDmg) {
                    continue;
                }
                minDmg = st.getDamage();
                best = s.id;
            }
        }
        return best;
    }

    public void executeSteal() {
        if (mc.player == null || mc.player.currentScreenHandler == null) {
            return;
        }
        for (Slot s : mc.player.currentScreenHandler.slots) {
            if (s.inventory != mc.player.getInventory() && !s.getStack().isEmpty()) {
                if (mode.get() == Mode.Instant) {
                    click(s.id, SlotActionType.QUICK_MOVE, 0);
                } else {
                    queue.add(() -> click(s.id, SlotActionType.QUICK_MOVE, 0));
                }
            }
        }
    }

    public void executeDump() {
        if (mc.player == null || mc.player.currentScreenHandler == null) {
            return;
        }
        for (Slot s : mc.player.currentScreenHandler.slots) {
            if (s.inventory == mc.player.getInventory() && !s.getStack().isEmpty()) {
                if (mode.get() == Mode.Instant) {
                    click(s.id, SlotActionType.QUICK_MOVE, 0);
                } else {
                    queue.add(() -> click(s.id, SlotActionType.QUICK_MOVE, 0));
                }
            }
        }
    }

    public void executeDropChest() {
        if (mc.player == null || mc.player.currentScreenHandler == null) {
            return;
        }
        for (Slot s : mc.player.currentScreenHandler.slots) {
            if (s.inventory != mc.player.getInventory() && !s.getStack().isEmpty()) {
                if (mode.get() == Mode.Instant) {
                    click(s.id, SlotActionType.THROW, 1);
                } else {
                    queue.add(() -> click(s.id, SlotActionType.THROW, 1));
                }
            }
        }
    }

    public void executeDropInventory() {
        if (mc.player == null || mc.player.currentScreenHandler == null) {
            return;
        }
        for (Slot s : mc.player.currentScreenHandler.slots) {
            if (s.inventory == mc.player.getInventory() && !s.getStack().isEmpty()) {
                if (mode.get() == Mode.Instant) {
                    click(s.id, SlotActionType.THROW, 1);
                } else {
                    queue.add(() -> click(s.id, SlotActionType.THROW, 1));
                }
            }
        }
    }

    public void executeDropAll() {
        if (mc.player == null || mc.player.currentScreenHandler == null) {
            return;
        }
        for (Slot s : mc.player.currentScreenHandler.slots) {
            if (!s.getStack().isEmpty()) {
                if (mode.get() == Mode.Instant) {
                    click(s.id, SlotActionType.THROW, 1);
                } else {
                    queue.add(() -> click(s.id, SlotActionType.THROW, 1));
                }
            }
        }
    }

    private int findSlotIdByIndex(int index) {
        if (mc.player == null || mc.player.currentScreenHandler == null) {
            return -1;
        }
        for (Slot s : mc.player.currentScreenHandler.slots) {
            if (s.inventory == mc.player.getInventory() && s.getIndex() == index) {
                return s.id;
            }
        }
        return -1;
    }

    private void click(int id, SlotActionType type, int data) {
        if (mc.interactionManager != null && mc.player != null && mc.player.currentScreenHandler != null) {
            mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, id, data, type, mc.player);
        }
    }

    public NbtCompound toTag() {
        NbtCompound tag = super.toTag();
        NbtCompound profiles = new NbtCompound();
        kitProfiles.forEach((name, layout) -> {
            NbtCompound kit = new NbtCompound();
            Map<Integer, Integer> counts = kitCounts.get(name);
            layout.forEach((slot, item) -> {
                NbtCompound itemData = new NbtCompound();
                itemData.putString("id", Registries.ITEM.getId(item).toString());
                itemData.putInt("count", (counts != null) ? counts.getOrDefault(slot, 1) : 1);
                kit.put(String.valueOf(slot), itemData);
            });
            profiles.put(name, kit);
        });
        tag.put("rekit", profiles);
        return tag;
    }

    public Module fromTag(NbtCompound tag) {
        super.fromTag(tag);
        if (tag.contains("rekit")) {
            kitProfiles.clear();
            kitCounts.clear();
            Optional<NbtCompound> profiles = tag.getCompound("rekit");
            if (profiles.isPresent()) {
                for (String name : profiles.get().getKeys()) {
                    Optional<NbtCompound> kit = profiles.get().getCompound(name);
                    if (kit.isPresent()) {
                        Map<Integer, Item> layout = new HashMap<>();
                        Map<Integer, Integer> counts = new HashMap<>();
                        for (String slotStr : kit.get().getKeys()) {
                            Optional<NbtCompound> itemData = kit.get().getCompound(slotStr);
                            if (itemData.isPresent()) {
                                try {
                                    int slot = Integer.parseInt(slotStr);
                                    String itemId = itemData.get().getString("id").orElse("minecraft:air");
                                    int count = itemData.get().getInt("count").orElse(1);
                                    layout.put(slot, Registries.ITEM.get(Identifier.of(itemId)));
                                    counts.put(slot, count);
                                } catch (Exception ex) {
                                }
                            }
                        }
                        kitProfiles.put(name.toLowerCase(), layout);
                        kitCounts.put(name.toLowerCase(), counts);
                    }
                }
            }
        }
        return this;
    }

    public enum Mode {
        Delay,
        Instant
    }
}
