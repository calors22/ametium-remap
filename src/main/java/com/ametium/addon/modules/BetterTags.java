package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.render.Render2DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.Renderer2D;
import meteordevelopment.meteorclient.renderer.text.TextRenderer;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.config.Config;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.entity.EntityUtils;
import meteordevelopment.meteorclient.utils.player.PlayerUtils;
import meteordevelopment.meteorclient.utils.render.NametagUtils;
import meteordevelopment.meteorclient.utils.render.RenderUtils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.option.Perspective;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.*;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.GameMode;
import org.joml.Vector3d;
import java.util.*;

public class BetterTags extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgPlayers = settings.createGroup("Players");
    private final SettingGroup sgItems = settings.createGroup("Items");
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Set<EntityType<?>>> entities = sgGeneral.add(new EntityTypeListSetting.Builder()
        .name("entities")
        .defaultValue(EntityType.PLAYER, EntityType.ITEM)
        .build());
    private final Setting<Double> scale = sgGeneral.add(new DoubleSetting.Builder()
        .name("scale")
        .defaultValue(1.0)
        .min(0.1)
        .max(100.0)
        .build());
    private final Setting<Boolean> ignoreSelf = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-self")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> ignoreFriends = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-friends")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> ignoreBots = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-bots")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> seeInvisible = sgGeneral.add(new BoolSetting.Builder()
        .name("see-invisible")
        .defaultValue(true)
        .build());
    public final Setting<Boolean> hideVanilla = sgGeneral.add(new BoolSetting.Builder()
        .name("hide-vanilla-nametags")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> culling = sgGeneral.add(new BoolSetting.Builder()
        .name("culling")
        .defaultValue(false)
        .build());
    private final Setting<Double> maxCullRange = sgGeneral.add(new DoubleSetting.Builder()
        .name("culling-range")
        .defaultValue(20.0)
        .min(0.0)
        .sliderMax(200.0)
        .visible(culling::get)
        .build());
    private final Setting<Integer> maxCullCount = sgGeneral.add(new IntSetting.Builder()
        .name("culling-count")
        .defaultValue(50)
        .min(1)
        .sliderRange(1, 100)
        .visible(culling::get)
        .build());
    private final Setting<Boolean> showHealth = sgPlayers.add(new BoolSetting.Builder()
        .name("show-health")
        .defaultValue(true)
        .build());
    private final Setting<HealthMode> healthMode = sgPlayers.add(new EnumSetting.Builder<HealthMode>()
        .name("health-mode")
        .defaultValue(HealthMode.Hearts)
        .visible(showHealth::get)
        .build());
    private final Setting<Boolean> displayGameMode = sgPlayers.add(new BoolSetting.Builder()
        .name("show-gamemode")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> displayDistance = sgPlayers.add(new BoolSetting.Builder()
        .name("show-distance")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> displayPing = sgPlayers.add(new BoolSetting.Builder()
        .name("show-ping")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> displayArmor = sgPlayers.add(new BoolSetting.Builder()
        .name("show-armor-durability")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> showItems = sgItems.add(new BoolSetting.Builder()
        .name("show-items")
        .defaultValue(true)
        .build());
    private final Setting<Double> itemSpacing = sgItems.add(new DoubleSetting.Builder()
        .name("item-spacing")
        .defaultValue(45.0)
        .range(0.0, 100.0)
        .sliderRange(1.0, 100.0)
        .visible(showItems::get)
        .build());
    private final Setting<Double> itemOffset = sgItems.add(new DoubleSetting.Builder()
        .name("item-vertical-offset")
        .defaultValue(65.0)
        .min(-100.0)
        .max(100.0)
        .sliderRange(-100.0, 100.0)
        .visible(showItems::get)
        .build());
    private final Setting<Boolean> ignoreEmpty = sgItems.add(new BoolSetting.Builder()
        .name("ignore-empty-slots")
        .defaultValue(true)
        .visible(showItems::get)
        .build());
    private final Setting<Boolean> displayEnchants = sgItems.add(new BoolSetting.Builder()
        .name("show-enchants")
        .defaultValue(false)
        .visible(showItems::get)
        .build());
    private final Setting<Integer> enchantLength = sgItems.add(new IntSetting.Builder()
        .name("enchant-name-length")
        .defaultValue(3)
        .range(0, 10)
        .visible(() -> showItems.get() && displayEnchants.get())
        .build());
    private final Setting<Double> enchantScale = sgItems.add(new DoubleSetting.Builder()
        .name("enchant-scale")
        .defaultValue(0.8)
        .min(0.0)
        .max(2.0)
        .visible(() -> showItems.get() && displayEnchants.get())
        .build());
    private final Setting<Double> enchantYOffset = sgItems.add(new DoubleSetting.Builder()
        .name("enchant-y-offset")
        .defaultValue(50.0)
        .min(-100.0)
        .max(100.0)
        .sliderRange(-100.0, 100.0)
        .visible(() -> showItems.get() && displayEnchants.get())
        .build());
    private final Setting<Double> enchantXOffset = sgItems.add(new DoubleSetting.Builder()
        .name("enchant-x-offset")
        .defaultValue(0.0)
        .min(-100.0)
        .max(100.0)
        .sliderRange(0.0, 100.0)
        .visible(() -> showItems.get() && displayEnchants.get())
        .build());
    private final Setting<Double> enchantSpacing = sgItems.add(new DoubleSetting.Builder()
        .name("enchant-line-spacing")
        .defaultValue(20.0)
        .min(0.0)
        .max(100.0)
        .sliderRange(0.0, 100.0)
        .visible(() -> showItems.get() && displayEnchants.get())
        .build());
    private final Setting<Double> enchantVerticalShift = sgItems.add(new DoubleSetting.Builder()
        .name("enchant-vertical-shift")
        .defaultValue(0.0)
        .min(-100.0)
        .max(100.0)
        .sliderRange(-100.0, 100.0)
        .visible(() -> showItems.get() && displayEnchants.get())
        .build());
    private final Setting<SettingColor> background = sgRender.add(new ColorSetting.Builder()
        .name("background-color")
        .defaultValue(new SettingColor(0, 0, 0, 75))
        .build());
    private final Setting<SettingColor> nameColor = sgRender.add(new ColorSetting.Builder()
        .name("name-color")
        .defaultValue(new SettingColor(255, 255, 255))
        .build());
    private final Setting<SettingColor> friendColor = sgRender.add(new ColorSetting.Builder()
        .name("friend-color")
        .defaultValue(new SettingColor(85, 255, 255))
        .build());
    private final Setting<SettingColor> selfColor = sgRender.add(new ColorSetting.Builder()
        .name("self-color")
        .defaultValue(new SettingColor(90, 0, 150))
        .build());
    private final Setting<SettingColor> healthColor = sgRender.add(new ColorSetting.Builder()
        .name("health-color")
        .defaultValue(new SettingColor(60, 255, 60))
        .visible(showHealth::get)
        .build());
    private final Setting<SettingColor> healthLowColor = sgRender.add(new ColorSetting.Builder()
        .name("health-low-color")
        .defaultValue(new SettingColor(255, 60, 60))
        .visible(showHealth::get)
        .build());
    private final Setting<SettingColor> armorColor = sgRender.add(new ColorSetting.Builder()
        .name("armor-color")
        .defaultValue(new SettingColor(255, 255, 255))
        .visible(displayArmor::get)
        .build());
    private final Setting<SettingColor> gamemodeColor = sgRender.add(new ColorSetting.Builder()
        .name("gamemode-color")
        .defaultValue(new SettingColor(200, 200, 200))
        .visible(displayGameMode::get)
        .build());
    private final Setting<SettingColor> distanceColor = sgRender.add(new ColorSetting.Builder()
        .name("distance-color")
        .defaultValue(new SettingColor(150, 150, 150))
        .visible(displayDistance::get)
        .build());
    private final Setting<SettingColor> enchantColor = sgRender.add(new ColorSetting.Builder()
        .name("enchant-color")
        .defaultValue(new SettingColor(200, 200, 200))
        .visible(() -> showItems.get() && displayEnchants.get())
        .build());

    //private Color WHITE = new Color(255, 255, 255);
    private final Color RED = new Color(255, 60, 60);
    private final Color GREEN = new Color(60, 255, 60);
    private final Color GOLD = new Color(255, 200, 60);

    private final Vector3d pos = new Vector3d();
    //private final double[] itemWidths = new double[6];
    private final List<Entity> entityList = new ArrayList<>();

    public BetterTags() {
        super(AmetiumAddon.Ametium, "BetterTags", "Better Nametags.");
    }

    public void onActivate() {
        if (hideVanilla.get() && mc.options != null) {
            mc.options.getEntityShadows().setValue(false);
        }
    }

    public void onDeactivate() {
        if (hideVanilla.get() && mc.options != null) {
            mc.options.getEntityShadows().setValue(true);
        }
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) {
            return;
        }
        entityList.clear();
        double camX = mc.player.getX();
        double camY = mc.player.getY();
        double camZ = mc.player.getZ();
        for (Entity entity : mc.world.getEntities()) {
            EntityType<?> type = entity.getType();
            if (!entities.get().contains(type)) {
                continue;
            }
            if (type == EntityType.PLAYER) {
                PlayerEntity player = (PlayerEntity) entity;
                if (ignoreSelf.get() && entity == mc.player) {
                    continue;
                }
                if (ignoreBots.get() && isBot(player)) {
                    continue;
                }
                if (ignoreFriends.get() && Friends.get().isFriend(player)) {
                    continue;
                }
                if (!(boolean) seeInvisible.get() && player.isInvisible()) {
                    continue;
                }
            }
            if (culling.get() && !PlayerUtils.isWithinCamera(entity, maxCullRange.get())) {
                continue;
            }
            entityList.add(entity);
        }
        entityList.sort(Comparator.comparingDouble(e -> {
            double dx = e.getX() - camX;
            double dy = e.getY() - camY;
            double dz = e.getZ() - camZ;
            return dx * dx + dy * dy + dz * dz;
        }));
    }

    @EventHandler
    private void onRender2D(Render2DEvent event) {
        if (mc.world == null || mc.player == null) {
            return;
        }
        int count = culling.get() ? Math.min(maxCullCount.get(), entityList.size()) : entityList.size();
        boolean shadow = Config.get().customFont.get();
        for (int i = count - 1; i > -1; --i) {
            Entity entity = entityList.get(i);
            if (entity != mc.player || mc.options.getPerspective() != Perspective.FIRST_PERSON) {
                Utils.set(pos, entity, event.tickDelta);
                pos.add(0.0, getHeight(entity), 0.0);
                EntityType<?> type = entity.getType();
                if (NametagUtils.to2D(pos, scale.get())) {
                    if (type == EntityType.PLAYER) {
                        renderPlayerTag(event, (PlayerEntity) entity, shadow);
                    } else if (type == EntityType.ITEM) {
                        renderItemTag(((ItemEntity) entity).getStack(), shadow);
                    } else if (type == EntityType.ITEM_FRAME || type == EntityType.GLOW_ITEM_FRAME) {
                        renderItemTag(((ItemFrameEntity) entity).getHeldItemStack(), shadow);
                    } else if (type == EntityType.TNT) {
                        renderTntTag(((TntEntity) entity).getFuse(), shadow);
                    } else if (type == EntityType.TNT_MINECART && ((TntMinecartEntity) entity).isPrimed()) {
                        renderTntTag(((TntMinecartEntity) entity).getFuseTicks(), shadow);
                    } else if (entity instanceof LivingEntity livingEntity) {
                        renderLivingTag(livingEntity, shadow);
                    } else {
                        renderGenericTag(entity, shadow);
                    }
                }
            }
        }
    }

    private double getHeight(Entity entity) {
        double height = entity.getEyeHeight(entity.getPose());
        if (entity.getType() == EntityType.ITEM || entity.getType() == EntityType.ITEM_FRAME || entity.getType() == EntityType.GLOW_ITEM_FRAME) {
            height += 0.2;
        } else {
            height += 0.5;
        }
        return height;
    }

    private void renderPlayerTag(Render2DEvent event, PlayerEntity player, boolean shadow) {
        TextRenderer text = TextRenderer.get();
        NametagUtils.begin(pos, event.drawContext);
        String name = player.getName().getString();
        Color nameCol = getNameColor(player);
        float hp = player.getHealth();
        float absorption = player.getAbsorptionAmount();
        int total = Math.round(hp + absorption);
        int max = Math.round(player.getMaxHealth() + absorption);
        int healthPercent = total * 100 / max;
        Color healthCol = (healthPercent < 30) ? healthLowColor.get() : healthColor.get();
        int armorDurability = getArmorDurability(player);
        int ping = EntityUtils.getPing(player);
        Color pingCol;
        if (ping <= 50) {
            pingCol = new Color(74, 222, 128);
        } else if (ping <= 90) {
            pingCol = new Color(34, 197, 94);
        } else if (ping <= 130) {
            pingCol = new Color(250, 204, 21);
        } else if (ping <= 150) {
            pingCol = new Color(248, 113, 113);
        } else {
            pingCol = new Color(220, 38, 38);
        }
        double dist = Math.round(PlayerUtils.distanceToCamera(player) * 10.0) / 10.0;
        List<TextComponent> components = new ArrayList<>();
        components.add(new TextComponent(name, nameCol));
        if (showHealth.get()) {
            if (healthMode.get() == HealthMode.Percentage) {
                components.add(new TextComponent(String.format(" %d%%", healthPercent), healthCol));
            } else {
                components.add(new TextComponent(String.format(" %d❤", total), healthCol));
            }
        }
        if (displayPing.get()) {
            components.add(new TextComponent(String.format(" [%dms]", ping), pingCol));
        }
        if (displayArmor.get() && armorDurability > 0) {
            components.add(new TextComponent(String.format(" [%d%%]", armorDurability), armorColor.get()));
        }
        if (displayDistance.get() && player != mc.player) {
            components.add(new TextComponent(String.format(" [%.1fm]", dist), distanceColor.get()));
        }
        if (displayGameMode.get()) {
            GameMode gm = EntityUtils.getGameMode(player);
            String s;
            if (gm != null) {
                s = switch (gm) {
                    case SURVIVAL -> "S";
                    case CREATIVE -> "C";
                    case ADVENTURE -> "A";
                    case SPECTATOR -> "Sp";
                };
            } else {
                s = "?";
            }
            String gmText = s;
            components.add(new TextComponent(" [" + gmText, gamemodeColor.get()));
        }
        double totalWidth = 0.0;
        for (TextComponent comp : components) {
            totalWidth += text.getWidth(comp.text, shadow);
        }
        double x = -totalWidth / 2.0;
        double y = -text.getHeight(shadow);
        double padding = 2.0;
        drawBg(x - padding, y - padding, totalWidth + padding * 2.0, text.getHeight(shadow) + padding * 2.0);
        text.beginBig();
        double currentX = x;
        for (TextComponent comp2 : components) {
            text.render(comp2.text, currentX, y, comp2.color, shadow);
            currentX += text.getWidth(comp2.text, shadow);
        }
        text.end();
        if (showItems.get()) {
            renderItems(event, player, y, shadow);
        }
        NametagUtils.end(event.drawContext);
    }

    private void renderItems(Render2DEvent event, PlayerEntity player, double nametagY, boolean shadow) {
        TextRenderer text = TextRenderer.get();
        ItemStack[] items = {player.getMainHandStack(), player.getEquippedStack(EquipmentSlot.HEAD), player.getEquippedStack(EquipmentSlot.CHEST), player.getEquippedStack(EquipmentSlot.LEGS), player.getEquippedStack(EquipmentSlot.FEET), player.getOffHandStack()};
        double[] widths = new double[6];
        boolean hasItems = false;
        for (int i = 0; i < 6; ++i) {
            ItemStack stack = items[i];
            if (stack.isEmpty()) {
                widths[i] = (ignoreEmpty.get() ? 0.0 : (32.0 + itemSpacing.get()));
            } else {
                hasItems = true;
                widths[i] = 32.0 + itemSpacing.get();
            }
        }
        if (!hasItems) {
            return;
        }
        double totalWidth = 0.0;
        for (double w : widths) {
            totalWidth += w;
        }
        double startX = -totalWidth / 2.0;
        double itemsY = nametagY - 32.0 - itemOffset.get();
        double currentX = startX;
        for (int j = 0; j < 6; ++j) {
            ItemStack stack2 = items[j];
            if (stack2.isEmpty()) {
                currentX += widths[j];
            } else {
                RenderUtils.drawItem(event.drawContext, stack2, (int) currentX, (int) itemsY, 4.5f, true);
                if (displayEnchants.get()) {
                    ItemEnchantmentsComponent enchants = EnchantmentHelper.getEnchantments(stack2);
                    List<RegistryEntry<Enchantment>> enchantList = new ArrayList<>(enchants.getEnchantments());
                    if (!enchantList.isEmpty()) {
                        text.begin(enchantScale.get().floatValue(), false, true);
                        enchantList.sort((a, b) -> {
                            String nameA = a.getKey().get().getValue().getPath();
                            String nameB = b.getKey().get().getValue().getPath();
                            return getEnchantPriority(nameB) - getEnchantPriority(nameA);
                        });
                        double enchStartY = itemsY - 8.0 + enchantYOffset.get() + enchantVerticalShift.get() - (enchantList.size() - 1) * enchantSpacing.get();
                        double enchY = 0.0;
                        for (RegistryEntry<Enchantment> e : enchantList) {
                            String enchantText = Utils.getEnchantSimpleName(e, enchantLength.get()) + " " + enchants.getLevel(e);
                            double enchX = currentX + widths[j] / 2.0 - text.getWidth(enchantText, shadow) / 2.0 + enchantXOffset.get();
                            text.render(enchantText, enchX, enchStartY + enchY, enchantColor.get(), shadow);
                            enchY += enchantSpacing.get();
                        }
                        text.end();
                    }
                }
                currentX += widths[j];
            }
        }
    }

    private void renderItemTag(ItemStack stack, boolean shadow) {
        if (stack.isEmpty()) {
            return;
        }
        TextRenderer text = TextRenderer.get();
        NametagUtils.begin(pos);
        String name = stack.getName().getString();
        double nameWidth = text.getWidth(name, shadow);
        double x = -nameWidth / 2.0;
        double y = -text.getHeight(shadow);
        double padding = 2.0;
        drawBg(x - padding, y - padding, nameWidth + padding * 2.0, text.getHeight(shadow) + padding * 2.0);
        text.beginBig();
        text.render(name, x, y, nameColor.get(), shadow);
        text.end();
        NametagUtils.end();
    }

    private void renderLivingTag(LivingEntity entity, boolean shadow) {
        TextRenderer text = TextRenderer.get();
        NametagUtils.begin(pos);
        String name = entity.getType().getName().getString();
        int health = Math.round(entity.getHealth());
        int maxHealth = Math.round(entity.getMaxHealth());
        int percent = health * 100 / maxHealth;
        Color healthCol = (percent < 30) ? RED : ((percent < 70) ? GOLD : GREEN);
        double width = text.getWidth(name + " " + percent, shadow);
        double x = -width / 2.0;
        double y = -text.getHeight(shadow);
        double padding = 2.0;
        drawBg(x - padding, y - padding, width + padding * 2.0, text.getHeight(shadow) + padding * 2.0);
        text.beginBig();
        text.render(name, x, y, nameColor.get(), shadow);
        text.render(" " + percent, x + text.getWidth(name, shadow), y, healthCol, shadow);
        text.end();
        NametagUtils.end();
    }

    private void renderGenericTag(Entity entity, boolean shadow) {
        TextRenderer text = TextRenderer.get();
        NametagUtils.begin(pos);
        String name = entity.getType().getName().getString();
        double width = text.getWidth(name, shadow);
        double x = -width / 2.0;
        double y = -text.getHeight(shadow);
        double padding = 2.0;
        drawBg(x - padding, y - padding, width + padding * 2.0, text.getHeight(shadow) + padding * 2.0);
        text.beginBig();
        text.render(name, x, y, nameColor.get(), shadow);
        text.end();
        NametagUtils.end();
    }

    private void renderTntTag(int fuseTicks, boolean shadow) {
        TextRenderer text = TextRenderer.get();
        NametagUtils.begin(pos);
        String fuseText = ticksToTime(fuseTicks);
        double width = text.getWidth(fuseText, shadow);
        double x = -width / 2.0;
        double y = -text.getHeight(shadow);
        double padding = 2.0;
        drawBg(x - padding, y - padding, width + padding * 2.0, text.getHeight(shadow) + padding * 2.0);
        text.beginBig();
        text.render(fuseText, x, y, RED, shadow);
        text.end();
        NametagUtils.end();
    }

    private void drawBg(double x, double y, double width, double height) {
        Renderer2D.COLOR.begin();
        Renderer2D.COLOR.quad(x, y, width, height, background.get());
        Renderer2D.COLOR.render();
    }

    private ItemStack getItem(PlayerEntity entity, int index) { // huh?
        return switch (index) {
            case 0 -> entity.getMainHandStack();
            case 1 -> entity.getEquippedStack(EquipmentSlot.HEAD);
            case 2 -> entity.getEquippedStack(EquipmentSlot.CHEST);
            case 3 -> entity.getEquippedStack(EquipmentSlot.LEGS);
            case 4 -> entity.getEquippedStack(EquipmentSlot.FEET);
            case 5 -> entity.getOffHandStack();
            default -> ItemStack.EMPTY;
        };
    }

    private boolean isBot(PlayerEntity player) {
        String name = player.getName().getString().toLowerCase();
        return name.contains("bot") || name.contains("fake") || name.contains("npc") || name.contains("[bot]") || EntityUtils.getGameMode(player) == null;
    }

    private Color getNameColor(PlayerEntity player) {
        if (Friends.get().isFriend(player)) {
            return friendColor.get();
        }
        if (player == mc.player) {
            return selfColor.get();
        }
        return nameColor.get();
    }

    private int getArmorDurability(PlayerEntity player) {
        int total = 0;
        int max = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack armor = player.getEquippedStack(slot);
            if (!armor.isEmpty() && armor.isDamageable()) {
                total += armor.getMaxDamage() - armor.getDamage();
                max += armor.getMaxDamage();
            }
        }
        return (max > 0) ? (total * 100 / max) : -1;
    }

    private int getEnchantPriority(String name) {
        return switch (name) {
            case "protection", "sharpness", "power" -> 10;
            case "unbreaking", "mending" -> 9;
            case "efficiency", "fortune", "looting" -> 8;
            case "blast_protection", "fire_protection",
                 "projectile_protection" -> 7;
            case "smite", "bane_of_arthropods" -> 6;
            case "thorns", "sweeping_edge" -> 5;
            default -> 0;
        };
    }

    private String ticksToTime(int ticks) {
        int seconds = ticks / 20;
        if (seconds > 3600) {
            return "" + seconds / 3600;
        }
        if (seconds > 60) {
            return "" + seconds / 60;
        }
        return seconds + "." + ticks % 20 / 2;
    }

    // ???
    public boolean getHideVanilla() {
        return false;
    }

    public enum HealthMode {
        Hearts,
        Percentage
        }

    public enum Position { // ?
        Above,
        OnTop;
    }

    private static class TextComponent {
        String text;
        Color color;

        TextComponent(String text, Color color) {
            this.text = text;
            this.color = color;
        }
    }
}
