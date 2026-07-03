package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.game.OpenScreenEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class AutoCraft extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Item> targetItem = sgGeneral.add(new ItemSetting.Builder()
        .name("target-item")
        .defaultValue(Items.CRAFTING_TABLE)
        .build());
    private final Setting<Integer> maxCrafts = sgGeneral.add(new IntSetting.Builder()
        .name("max-crafts")
        .defaultValue(64)
        .min(0)
        .max(640)
        .build());
    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .defaultValue(1)
        .min(0)
        .max(5)
        .build());
    private final Setting<Boolean> autoClose = sgGeneral.add(new BoolSetting.Builder()
        .name("auto-close")
        .defaultValue(true)
        .build());

    private boolean isCrafting;
    private int craftCount;
    private int tickCounter;
    private final Item[] currentPattern = new Item[9];
    private boolean waitingForCraft;
    private Item currentTarget;
    private final Map<Item, Item[]> recipes = new HashMap<>();

    public AutoCraft() {
        super(AmetiumAddon.Ametium, "AutoCraft", "Automatically crafts any craftable item");

        initAllRecipes();
    }

    private void initAllRecipes() {
        recipes.put(Items.OAK_PLANKS, new Item[]{Items.OAK_LOG, null, null, null, null, null, null, null, null});
        recipes.put(Items.SPRUCE_PLANKS, new Item[]{Items.SPRUCE_LOG, null, null, null, null, null, null, null, null});
        recipes.put(Items.BIRCH_PLANKS, new Item[]{Items.BIRCH_LOG, null, null, null, null, null, null, null, null});
        recipes.put(Items.JUNGLE_PLANKS, new Item[]{Items.JUNGLE_LOG, null, null, null, null, null, null, null, null});
        recipes.put(Items.ACACIA_PLANKS, new Item[]{Items.ACACIA_LOG, null, null, null, null, null, null, null, null});
        recipes.put(Items.DARK_OAK_PLANKS, new Item[]{Items.DARK_OAK_LOG, null, null, null, null, null, null, null, null});
        recipes.put(Items.MANGROVE_PLANKS, new Item[]{Items.MANGROVE_LOG, null, null, null, null, null, null, null, null});
        recipes.put(Items.CHERRY_PLANKS, new Item[]{Items.CHERRY_LOG, null, null, null, null, null, null, null, null});
        recipes.put(Items.BAMBOO_PLANKS, new Item[]{Items.BAMBOO_BLOCK, null, null, null, null, null, null, null, null});
        recipes.put(Items.STICK, new Item[]{Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null});
        recipes.put(Items.OAK_PRESSURE_PLATE, new Item[]{Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null, null, null, null});
        recipes.put(Items.STONE_PRESSURE_PLATE, new Item[]{Items.STONE, Items.STONE, null, null, null, null, null, null, null});
        recipes.put(Items.CRAFTING_TABLE, new Item[]{Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null});
        recipes.put(Items.WOODEN_PICKAXE, new Item[]{Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.WOODEN_AXE, new Item[]{Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.WOODEN_SWORD, new Item[]{Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.WOODEN_SHOVEL, new Item[]{Items.OAK_PLANKS, null, null, Items.STICK, null, null, null, Items.STICK, null});
        recipes.put(Items.STONE_PICKAXE, new Item[]{Items.COBBLESTONE, Items.COBBLESTONE, Items.COBBLESTONE, null, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.STONE_AXE, new Item[]{Items.COBBLESTONE, Items.COBBLESTONE, null, Items.COBBLESTONE, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.STONE_SWORD, new Item[]{Items.COBBLESTONE, Items.COBBLESTONE, null, Items.COBBLESTONE, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.STONE_SHOVEL, new Item[]{Items.COBBLESTONE, null, null, Items.STICK, null, null, null, Items.STICK, null});
        recipes.put(Items.IRON_PICKAXE, new Item[]{Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, null, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.IRON_AXE, new Item[]{Items.IRON_INGOT, Items.IRON_INGOT, null, Items.IRON_INGOT, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.IRON_SWORD, new Item[]{Items.IRON_INGOT, Items.IRON_INGOT, null, Items.IRON_INGOT, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.IRON_SHOVEL, new Item[]{Items.IRON_INGOT, null, null, Items.STICK, null, null, null, Items.STICK, null});
        recipes.put(Items.DIAMOND_PICKAXE, new Item[]{Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, null, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.DIAMOND_AXE, new Item[]{Items.DIAMOND, Items.DIAMOND, null, Items.DIAMOND, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.DIAMOND_SWORD, new Item[]{Items.DIAMOND, Items.DIAMOND, null, Items.DIAMOND, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.DIAMOND_SHOVEL, new Item[]{Items.DIAMOND, null, null, Items.STICK, null, null, null, Items.STICK, null});
        recipes.put(Items.GOLDEN_PICKAXE, new Item[]{Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, null, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.GOLDEN_AXE, new Item[]{Items.GOLD_INGOT, Items.GOLD_INGOT, null, Items.GOLD_INGOT, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.GOLDEN_SWORD, new Item[]{Items.GOLD_INGOT, Items.GOLD_INGOT, null, Items.GOLD_INGOT, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.NETHERITE_PICKAXE, new Item[]{Items.NETHERITE_INGOT, Items.NETHERITE_INGOT, Items.NETHERITE_INGOT, null, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.NETHERITE_AXE, new Item[]{Items.NETHERITE_INGOT, Items.NETHERITE_INGOT, null, Items.NETHERITE_INGOT, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.NETHERITE_SWORD, new Item[]{Items.NETHERITE_INGOT, Items.NETHERITE_INGOT, null, Items.NETHERITE_INGOT, Items.STICK, null, null, Items.STICK, null});
        recipes.put(Items.IRON_HELMET, new Item[]{Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, null, Items.IRON_INGOT, null, null, null});
        recipes.put(Items.DIAMOND_HELMET, new Item[]{Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, null, Items.DIAMOND, null, null, null});
        recipes.put(Items.GOLDEN_HELMET, new Item[]{Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, null, Items.GOLD_INGOT, null, null, null});
        recipes.put(Items.IRON_CHESTPLATE, new Item[]{Items.IRON_INGOT, null, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT});
        recipes.put(Items.DIAMOND_CHESTPLATE, new Item[]{Items.DIAMOND, null, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND});
        recipes.put(Items.IRON_LEGGINGS, new Item[]{Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, null, Items.IRON_INGOT, Items.IRON_INGOT, null, Items.IRON_INGOT});
        recipes.put(Items.DIAMOND_LEGGINGS, new Item[]{Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, null, Items.DIAMOND, Items.DIAMOND, null, Items.DIAMOND});
        recipes.put(Items.IRON_BOOTS, new Item[]{Items.IRON_INGOT, null, Items.IRON_INGOT, Items.IRON_INGOT, null, Items.IRON_INGOT, null, null, null});
        recipes.put(Items.DIAMOND_BOOTS, new Item[]{Items.DIAMOND, null, Items.DIAMOND, Items.DIAMOND, null, Items.DIAMOND, null, null, null});
        recipes.put(Items.GOLDEN_BOOTS, new Item[]{Items.GOLD_INGOT, null, Items.GOLD_INGOT, Items.GOLD_INGOT, null, Items.GOLD_INGOT, null, null, null});
        recipes.put(Items.GOLDEN_LEGGINGS, new Item[]{Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, null, Items.GOLD_INGOT, Items.GOLD_INGOT, null, Items.GOLD_INGOT});
        recipes.put(Items.GOLDEN_CHESTPLATE, new Item[]{Items.GOLD_INGOT, null, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT});
        recipes.put(Items.DIAMOND_BLOCK, new Item[]{Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND});
        recipes.put(Items.IRON_BLOCK, new Item[]{Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT});
        recipes.put(Items.GOLD_BLOCK, new Item[]{Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT});
        recipes.put(Items.COAL_BLOCK, new Item[]{Items.COAL, Items.COAL, Items.COAL, Items.COAL, Items.COAL, Items.COAL, Items.COAL, Items.COAL, Items.COAL});
        recipes.put(Items.CHEST, new Item[]{Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS});
        recipes.put(Items.BARREL, new Item[]{Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS});
        recipes.put(Items.FURNACE, new Item[]{Items.COBBLESTONE, Items.COBBLESTONE, Items.COBBLESTONE, Items.COBBLESTONE, null, Items.COBBLESTONE, Items.COBBLESTONE, Items.COBBLESTONE, Items.COBBLESTONE});
        recipes.put(Items.TORCH, new Item[]{Items.STICK, Items.COAL, null, null, null, null, null, null, null});
        recipes.put(Items.LANTERN, new Item[]{Items.IRON_NUGGET, Items.IRON_NUGGET, Items.IRON_NUGGET, Items.IRON_NUGGET, Items.TORCH, Items.IRON_NUGGET, Items.IRON_NUGGET, Items.IRON_NUGGET, Items.IRON_NUGGET});
        recipes.put(Items.REDSTONE_TORCH, new Item[]{Items.STICK, Items.REDSTONE, null, null, null, null, null, null, null});
        recipes.put(Items.REPEATER, new Item[]{Items.REDSTONE_TORCH, Items.REDSTONE_TORCH, Items.REDSTONE_TORCH, Items.STONE, Items.REDSTONE, Items.STONE, null, null, null});
        recipes.put(Items.COMPARATOR, new Item[]{Items.STONE, Items.STONE, Items.STONE, Items.REDSTONE_TORCH, Items.QUARTZ, Items.REDSTONE_TORCH, null, null, null});
        recipes.put(Items.BREAD, new Item[]{Items.WHEAT, Items.WHEAT, Items.WHEAT, null, null, null, null, null, null});
        recipes.put(Items.SUGAR, new Item[]{Items.SUGAR_CANE, null, null, null, null, null, null, null, null});
        recipes.put(Items.CAKE, new Item[]{Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT});
        recipes.put(Items.FIREWORK_ROCKET, new Item[]{Items.PAPER, Items.GUNPOWDER, null, null, null, null, null, null, null});
        recipes.put(Items.FIREWORK_STAR, new Item[]{Items.GUNPOWDER, null, null, null, null, null, null, null, null});
        recipes.put(Items.GLASS_PANE, new Item[]{Items.GLASS, Items.GLASS, Items.GLASS, Items.GLASS, Items.GLASS, Items.GLASS, null, null, null});
        recipes.put(Items.GLASS_BOTTLE, new Item[]{Items.GLASS, null, null, null, null, null, null, null, null});
        recipes.put(Items.RAIL, new Item[]{Items.IRON_INGOT, null, Items.IRON_INGOT, Items.STICK, Items.IRON_INGOT, Items.STICK, null, null, null});
        recipes.put(Items.MINECART, new Item[]{Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, null, null, null});
        recipes.put(Items.LADDER, new Item[]{Items.STICK, Items.STICK, Items.STICK, Items.STICK, Items.STICK, Items.STICK, Items.STICK, null, null});
        recipes.put(Items.OAK_DOOR, new Item[]{Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null});
        recipes.put(Items.OAK_FENCE, new Item[]{Items.STICK, Items.OAK_PLANKS, Items.STICK, Items.STICK, Items.OAK_PLANKS, Items.STICK, null, null, null});
        recipes.put(Items.OAK_FENCE_GATE, new Item[]{Items.STICK, Items.OAK_PLANKS, Items.STICK, Items.STICK, Items.OAK_PLANKS, Items.STICK, null, null, null});
        recipes.put(Items.OAK_SLAB, new Item[]{Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null, null, null});
        recipes.put(Items.OAK_STAIRS, new Item[]{Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS});
        recipes.put(Items.PAINTING, new Item[]{Items.STICK, Items.STICK, Items.STICK, Items.STICK, Items.WHITE_WOOL, Items.STICK, Items.STICK, Items.STICK, Items.STICK});
        recipes.put(Items.ITEM_FRAME, new Item[]{Items.STICK, Items.STICK, Items.STICK, Items.STICK, Items.LEATHER, Items.STICK, Items.STICK, Items.STICK, Items.STICK});
        recipes.put(Items.LEVER, new Item[]{Items.STICK, Items.COBBLESTONE, null, null, null, null, null, null, null});
        recipes.put(Items.STONE_BUTTON, new Item[]{Items.STONE, null, null, null, null, null, null, null, null});
        recipes.put(Items.OAK_BUTTON, new Item[]{Items.OAK_PLANKS, null, null, null, null, null, null, null, null});
        recipes.put(Items.PAPER, new Item[]{Items.SUGAR_CANE, Items.SUGAR_CANE, Items.SUGAR_CANE, null, null, null, null, null, null});
        recipes.put(Items.BOOK, new Item[]{Items.PAPER, Items.PAPER, Items.PAPER, Items.LEATHER, null, null, null, null, null});
    }

    private boolean canCraftOne() {
        if (currentTarget == null || currentPattern == null) {
            return false;
        }
        Map<Item, Integer> needed = new HashMap<>();
        for (int i = 0; i < 9; ++i) {
            Item neededItem = currentPattern[i];
            if (neededItem != null) {
                needed.put(neededItem, needed.getOrDefault(neededItem, 0) + 1);
            }
        }
        for (Map.Entry<Item, Integer> entry : needed.entrySet()) {
            int available = countItem(entry.getKey());
            if (available < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    private int countItem(Item item) {
        if (mc.player == null) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < 36; ++i) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getItem() == item) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public void onActivate() {
        reset();
    }

    public void onDeactivate() {
        isCrafting = false;
    }

    private void reset() {
        isCrafting = false;
        craftCount = 0;
        tickCounter = 0;
        waitingForCraft = false;
        currentTarget = null;
        Arrays.fill(currentPattern, null);
    }

    @EventHandler
    private void onOpenScreen(OpenScreenEvent event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (event.screen instanceof CraftingScreen) {
            currentTarget = targetItem.get();
            Item[] pattern = recipes.get(currentTarget);
            if (pattern != null) {
                System.arraycopy(pattern, 0, currentPattern, 0, 9);
                if (!canCraftOne()) {
                    if (autoClose.get()) {
                        mc.player.closeHandledScreen();
                    }
                    return;
                }
                isCrafting = true;
                craftCount = 0;
                waitingForCraft = false;
            }
        }
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (!isCrafting || mc.player == null) {
            return;
        }
        if (!(mc.player.currentScreenHandler instanceof CraftingScreenHandler handler)) {
            isCrafting = false;
            return;
        }
        if (tickCounter > 0) {
            --tickCounter;
            return;
        }
        if (maxCrafts.get() > 0 && craftCount >= maxCrafts.get()) {
            finish();
            return;
        }
        if (!handler.getSlot(0).getStack().isEmpty()) {
            takeResult(handler);
            return;
        }
        if (waitingForCraft) {
            return;
        }
        if (!canCraftOne()) {
            finish();
            return;
        }
        placeAllMaterialsAtOnce(handler);
    }

    private void placeAllMaterialsAtOnce(CraftingScreenHandler handler) {
        if (currentPattern == null) {
            return;
        }
        for (int slot = 1; slot <= 9; ++slot) {
            Item needed = currentPattern[slot - 1];
            if (needed == null && !handler.getSlot(slot).getStack().isEmpty()) {
                mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
            }
        }
        for (int slot = 1; slot <= 9; ++slot) {
            Item needed = currentPattern[slot - 1];
            if (needed != null) {
                ItemStack current = handler.getSlot(slot).getStack();
                if (current.isEmpty() || current.getItem() != needed) {
                    int sourceSlot = findItemInInventory(handler, needed);
                    if (sourceSlot != -1) {
                        mc.interactionManager.clickSlot(handler.syncId, sourceSlot, 0, SlotActionType.PICKUP, mc.player);
                        mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.PICKUP, mc.player);
                    }
                }
            }
        }
        waitingForCraft = true;
        tickCounter = delay.get();
    }

    private int findItemInInventory(CraftingScreenHandler handler, Item item) {
        for (int i = 10; i < 46; ++i) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!stack.isEmpty() && stack.getItem() == item) {
                return i;
            }
        }
        return -1;
    }

    private void takeResult(CraftingScreenHandler handler) {
        mc.interactionManager.clickSlot(handler.syncId, 0, 0, SlotActionType.QUICK_MOVE, mc.player);
        ++craftCount;
        waitingForCraft = false;
        tickCounter = delay.get();
    }

    private void finish() {
        if (autoClose.get()) {
            mc.player.closeHandledScreen();
        }
        isCrafting = false;
        waitingForCraft = false;
        craftCount = 0;
    }

    public String getInfoString() {
        if (isCrafting && currentTarget != null) {
            return currentTarget.getName().getString() + ": " + craftCount;
        }
        return "Idle";
    }
}
