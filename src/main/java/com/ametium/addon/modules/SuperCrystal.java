package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.entity.SortPriority;
import meteordevelopment.meteorclient.utils.entity.TargetUtils;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.player.Rotations;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.*;

public class SuperCrystal extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgTarget = settings.createGroup("Target");
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Set<EntityType<?>>> entities = sgTarget.add(new EntityTypeListSetting.Builder()
        .name("entities")
        .onlyAttackable()
        .defaultValue(EntityType.PLAYER, EntityType.WARDEN, EntityType.WITHER)
        .build());
    private final Setting<Double> placeRange = sgTarget.add(new DoubleSetting.Builder()
        .name("place-range")
        .defaultValue(7.0)
        .min(0.0)
        .max(7.0)
        .build());
    private final Setting<Double> breakRange = sgTarget.add(new DoubleSetting.Builder()
        .name("break-range")
        .defaultValue(7.0)
        .min(0.0)
        .max(7.0)
        .build());
    private final Setting<SortPriority> priority = sgTarget.add(new EnumSetting.Builder<SortPriority>()
        .name("priority")
        .defaultValue(SortPriority.LowestHealth)
        .build());
    private final Setting<Boolean> ignoreFriends = sgTarget.add(new BoolSetting.Builder()
        .name("ignore-friends")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> ignoreNamed = sgTarget.add(new BoolSetting.Builder()
        .name("ignore-named")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> ignoreTamed = sgTarget.add(new BoolSetting.Builder()
        .name("ignore-tamed")
        .defaultValue(false)
        .build());
    private final Setting<Double> minDamage = sgGeneral.add(new DoubleSetting.Builder()
        .name("min-damage")
        .defaultValue(6.0)
        .min(0.0)
        .max(36.0)
        .build());
    private final Setting<Double> maxSelfDamage = sgGeneral.add(new DoubleSetting.Builder()
        .name("max-self-damage")
        .defaultValue(12.0)
        .min(0.0)
        .max(36.0)
        .sliderMax(36.0)
        .build());
    private final Setting<Integer> placeDelay = sgGeneral.add(new IntSetting.Builder()
        .name("place-delay")
        .defaultValue(0)
        .min(0)
        .max(20)
        .build());
    private final Setting<Integer> breakDelay = sgGeneral.add(new IntSetting.Builder()
        .name("break-delay")
        .defaultValue(0)
        .min(0)
        .max(20)
        .build());
    private final Setting<AutoSwitch> autoSwitch = sgGeneral.add(new EnumSetting.Builder<AutoSwitch>()
        .name("auto-switch")
        .defaultValue(AutoSwitch.Silent)
        .build());
    private final Setting<Boolean> rotate = sgGeneral.add(new BoolSetting.Builder()
        .name("rotate")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> autoRefill = sgGeneral.add(new BoolSetting.Builder()
        .name("auto-refill")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> pauseOnEat = sgGeneral.add(new BoolSetting.Builder()
        .name("pause-on-eat")
        .defaultValue(true)
        .build());
    private final Setting<SwingMode> swingMode = sgRender.add(new EnumSetting.Builder<SwingMode>()
        .name("swing-mode")
        .defaultValue(SwingMode.Client)
        .build());
    private final Setting<Boolean> renderPlace = sgRender.add(new BoolSetting.Builder()
        .name("render-place")
        .defaultValue(true)
        .build());
    private final Setting<ShapeMode> placeRenderMode = sgRender.add(new EnumSetting.Builder<ShapeMode>()
        .name("place-render-mode")
        .defaultValue(ShapeMode.Sides)
        .visible(renderPlace::get)
        .build());
    private final Setting<SettingColor> placeFillColor = sgRender.add(new ColorSetting.Builder()
        .name("place-fill-color")
        .defaultValue(new SettingColor(90, 0, 150, 50))
        .visible(renderPlace::get)
        .build());
    private final Setting<SettingColor> placeOutlineColor = sgRender.add(new ColorSetting.Builder()
        .name("place-outline-color")
        .defaultValue(new SettingColor(90, 0, 150, 255))
        .visible(renderPlace::get)
        .build());

    private Entity target;
    private BlockPos bestBase;
    private final Map<BlockPos, Long> recentPlacements = new HashMap<>();
    private int lastCrystalSlot = -1;
    private int placeTickCounter;
    private int breakTickCounter;

    public SuperCrystal() {
        super(AmetiumAddon.Ametium, "SuperCrystal", "High-Speed AutoCrystal.");
    }

    public void onActivate() {
        target = null;
        bestBase = null;
        recentPlacements.clear();
        lastCrystalSlot = -1;
        placeTickCounter = 0;
        breakTickCounter = 0;
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (pauseOnEat.get() && mc.player.isUsingItem()) {
            target = null;
            bestBase = null;
            return;
        }
        recentPlacements.entrySet().removeIf(entry -> System.currentTimeMillis() - entry.getValue() > 40L);
        if (placeTickCounter > 0) {
            --placeTickCounter;
        }
        if (breakTickCounter > 0) {
            --breakTickCounter;
        }
        target = TargetUtils.get(e -> {
            if (!(e instanceof LivingEntity) || e == mc.player || !e.isAlive()) {
                return false;
            } else if (!entities.get().contains(e.getType())) {
                return false;
            } else {
                if (ignoreFriends.get() && e instanceof PlayerEntity p) {
                    if (Friends.get().isFriend(p)) {
                        return false;
                    }
                }
                if (ignoreNamed.get() && e.hasCustomName()) {
                    return false;
                } else {
                    if (ignoreTamed.get() && e instanceof TameableEntity t2) {
                        if (t2.isTamed()) {
                            return false;
                        }
                    }
                    return true;
                }
            }
        }, priority.get());
        if (target == null) {
            bestBase = null;
            return;
        }
        if (breakTickCounter <= 0) {
            tryBreakCrystalLoop();
        }
        if (placeTickCounter <= 0) {
            List<BlockPos> candidates = collectPlacePositions();
            if (!candidates.isEmpty()) {
                candidates.sort(Comparator.comparingDouble((BlockPos pos) -> score(pos.up())).reversed());
                BlockPos absoluteBest = candidates.getFirst();
                tryPlaceCrystalAt(bestBase = absoluteBest);
            } else {
                bestBase = null;
            }
        }
    }

    private double score(BlockPos crystalPos) {
        return calculateDamage(target, crystalPos) - calculateDamage(mc.player, crystalPos) * 0.1;
    }

    private List<BlockPos> collectPlacePositions() {
        List<BlockPos> result = new ArrayList<>();
        BlockPos feet = mc.player.getBlockPos();
        double rangeSq = placeRange.get() * placeRange.get();
        for (int rangeI = (int) Math.ceil(placeRange.get()), x = -rangeI; x <= rangeI; ++x) {
            for (int y = -rangeI; y <= rangeI; ++y) {
                for (int z = -rangeI; z <= rangeI; ++z) {
                    BlockPos base = feet.add(x, y, z);
                    if (isValidBase(base)) {
                        if (!recentPlacements.containsKey(base)) {
                            BlockPos up = base.up();
                            double distSq = mc.player.squaredDistanceTo(up.getX() + 0.5, up.getY() + 0.5, up.getZ() + 0.5);
                            if (distSq <= rangeSq) {
                                double targetDmg = calculateDamage(target, up);
                                double selfDmg = calculateDamage(mc.player, up);
                                if (targetDmg >= minDamage.get()) {
                                    if (selfDmg <= maxSelfDamage.get()) {
                                        result.add(base);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return result;
    }

    private boolean isValidBase(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) {
            return false;
        }
        BlockPos up = pos.up();
        if (!mc.world.getBlockState(up).isAir()) {
            return false;
        }
        BlockPos playerFeet = mc.player.getBlockPos();
        if (up.equals(playerFeet) || up.equals(playerFeet.up())) {
            return false;
        }
        Box crystalBox = new Box(up.getX(), up.getY(), up.getZ(), up.getX() + 1.0, up.getY() + 1.0, up.getZ() + 1.0);
        for (Entity e : mc.world.getEntities()) {
            if (e != mc.player) {
                if (!e.isAlive()) {
                    continue;
                }
                if (e instanceof EndCrystalEntity) {
                    continue;
                }
                if (e.getBoundingBox().intersects(crystalBox)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void tryPlaceCrystalAt(BlockPos base) {
        if (placeCrystal(base.up())) {
            recentPlacements.put(base, System.currentTimeMillis());
            placeTickCounter = placeDelay.get();
        }
    }

    private boolean placeCrystal(BlockPos pos) {
        BlockPos below = pos.down();
        BlockHitResult hit = new BlockHitResult(new Vec3d(below.getX() + 0.5, below.getY() + 1.0, below.getZ() + 0.5), Direction.UP, below, false);
        FindItemResult crystals = InvUtils.findInHotbar(s -> s.getItem() == Items.END_CRYSTAL);
        if (!crystals.found()) {
            if (autoRefill.get()) {
                FindItemResult inInv = InvUtils.find(s -> s.getItem() == Items.END_CRYSTAL);
                if (!inInv.found()) {
                    return false;
                }
                int targetSlot = (lastCrystalSlot != -1) ? lastCrystalSlot : mc.player.getInventory().getSelectedSlot();
                InvUtils.move().from(inInv.slot()).toHotbar(targetSlot);
            }
            return false;
        }
        lastCrystalSlot = crystals.slot();
        switch (autoSwitch.get().ordinal()) {
            case 1: {
                int prev = mc.player.getInventory().getSelectedSlot();
                mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(crystals.slot()));
                mc.getNetworkHandler().sendPacket(new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, hit, 0));
                doSwing(Hand.MAIN_HAND);
                mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(prev));
                return true;
            }
            case 0: {
                InvUtils.swap(crystals.slot(), false);
                mc.getNetworkHandler().sendPacket(new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, hit, 0));
                doSwing(Hand.MAIN_HAND);
                return true;
            }
            case 2: {
                if (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL) {
                    return false;
                }
                mc.getNetworkHandler().sendPacket(new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, hit, 0));
                doSwing(Hand.MAIN_HAND);
                return true;
            }
            default: {
                return false;
            }
        }
    }

    private void tryBreakCrystalLoop() {
        double rangeSq = breakRange.get() * breakRange.get();
        List<EndCrystalEntity> toAttack = new ArrayList<>();
        for (Entity e : mc.world.getEntities()) {
            if (e instanceof EndCrystalEntity crystal) {
                if (crystal.isRemoved()) {
                    continue;
                }
                if (mc.player.squaredDistanceTo(crystal) > rangeSq) {
                    continue;
                }
                BlockPos crystalPos = crystal.getBlockPos();
                double targetDmg = calculateDamage(target, crystalPos);
                double selfDmg = calculateDamage(mc.player, crystalPos);
                if (targetDmg < minDamage.get()) {
                    continue;
                }
                if (selfDmg > maxSelfDamage.get()) {
                    continue;
                }
                toAttack.add(crystal);
            }
        }
        for (EndCrystalEntity crystal2 : toAttack) {
            attackCrystal(crystal2);
        }
    }

    private void attackCrystal(EndCrystalEntity crystal) {
        if (rotate.get()) {
            Rotations.rotate(Rotations.getYaw(crystal), Rotations.getPitch(crystal));
        }
        mc.getNetworkHandler().sendPacket(PlayerInteractEntityC2SPacket.attack(crystal, mc.player.isSneaking()));
        doSwing(Hand.MAIN_HAND);
        crystal.discard();
        breakTickCounter = breakDelay.get();
    }

    private void doSwing(Hand hand) {
        switch (swingMode.get()) {
            case Packet: {
                mc.getNetworkHandler().sendPacket(new HandSwingC2SPacket(hand));
                break;
            }
            case Client: {
                mc.player.swingHand(hand);
                break;
            }
        }
    }

    private double calculateDamage(Entity target, BlockPos crystalPos) {
        Vec3d explosion = new Vec3d(crystalPos.getX() + 0.5, crystalPos.getY() + 0.5, crystalPos.getZ() + 0.5);
        double dist = Math.sqrt(Math.pow(target.getX() - explosion.x, 2.0) + Math.pow(target.getY() - explosion.y, 2.0) + Math.pow(target.getZ() - explosion.z, 2.0));
        double blastRadius = 12.0;
        if (dist > blastRadius) {
            return 0.0;
        }
        double impact = 1.0 - dist / blastRadius;
        double baseDmg = impact * impact * 7.0 * blastRadius;
        if (target instanceof LivingEntity living) {
            if (target instanceof PlayerEntity player) {
                float armor = player.getArmor();
                double toughness = player.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
                double armorReduction = Math.max(armor / 5.0, armor - baseDmg / (2.0 + toughness / 4.0));
                armorReduction = Math.min(20.0, armorReduction);
                baseDmg *= 1.0 - armorReduction / 25.0;
                int epf = 0;
                epf += getEpf(player.getEquippedStack(EquipmentSlot.HEAD), Enchantments.PROTECTION);
                epf += getEpf(player.getEquippedStack(EquipmentSlot.HEAD), Enchantments.BLAST_PROTECTION);
                epf += getEpf(player.getEquippedStack(EquipmentSlot.CHEST), Enchantments.PROTECTION);
                epf += getEpf(player.getEquippedStack(EquipmentSlot.CHEST), Enchantments.BLAST_PROTECTION);
                epf += getEpf(player.getEquippedStack(EquipmentSlot.LEGS), Enchantments.PROTECTION);
                epf += getEpf(player.getEquippedStack(EquipmentSlot.LEGS), Enchantments.BLAST_PROTECTION);
                epf += getEpf(player.getEquippedStack(EquipmentSlot.FEET), Enchantments.PROTECTION);
                epf += getEpf(player.getEquippedStack(EquipmentSlot.FEET), Enchantments.BLAST_PROTECTION);
                epf = Math.min(epf, 20);
                baseDmg *= 1.0 - epf * 0.04;
                StatusEffectInstance resistance = player.getStatusEffect(StatusEffects.RESISTANCE);
                if (resistance != null) {
                    baseDmg *= Math.max(0.0, 1.0 - (resistance.getAmplifier() + 1) * 0.2);
                }
            } else {
                double armorReduction2 = Math.min(20.0, living.getArmor() / 5.0);
                baseDmg *= 1.0 - armorReduction2 / 25.0;
            }
            return Math.max(0.0, baseDmg);
        }
        return Math.max(0.0, baseDmg);
    }

    private int getEpf(ItemStack stack, RegistryKey<Enchantment> key) {
        ItemEnchantmentsComponent enchantments = stack.getEnchantments();
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : enchantments.getEnchantmentEntries()) {
            RegistryEntry<Enchantment> enchantmentEntry = entry.getKey();
            if (enchantmentEntry.matchesKey(key)) {
                return Math.min(entry.getIntValue(), 4);
            }
        }
        return 0;
    }

    @EventHandler
    private void onRender3D(Render3DEvent e) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (renderPlace.get() && bestBase != null) {
            e.renderer.box(bestBase, placeFillColor.get(), placeOutlineColor.get(), placeRenderMode.get(), 0);
        }
    }

    public String getInfoString() {
        return (target != null) ? target.getName().getString() : null;
    }

    public enum AutoSwitch {
        Normal,
        Silent,
        Off
    }

    public enum SwingMode {
        Packet,
        Client,
        None
    }
}
