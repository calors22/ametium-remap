package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.mixininterface.IPlayerMoveC2SPacket;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.entity.SortPriority;
import meteordevelopment.meteorclient.utils.entity.TargetUtils;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.VehicleMoveC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import java.util.*;

public class InfiniteAnchor extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgDamage = settings.createGroup("Damage");
    private final SettingGroup sgAttack = settings.createGroup("Attack");
    private final SettingGroup sgTP = settings.createGroup("Teleport");
    private final SettingGroup sgSafety = settings.createGroup("Safety");
    private final SettingGroup sgTargets = settings.createGroup("Target");
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .defaultValue(200.0)
        .min(1.0)
        .sliderMax(200.0)
        .build());
    private final Setting<Boolean> pauseOnEat = sgGeneral.add(new BoolSetting.Builder()
        .name("Pause On Eat")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> autoRefill = sgGeneral.add(new BoolSetting.Builder()
        .name("Auto Refill")
        .defaultValue(true)
        .build());
    private final Setting<Integer> placeRange = sgGeneral.add(new IntSetting.Builder()
        .name("Place Range")
        .defaultValue(5)
        .min(2)
        .sliderMax(8)
        .build());
    private final Setting<Integer> freezeTicks = sgGeneral.add(new IntSetting.Builder()
        .name("Freeze Ticks")
        .defaultValue(1)
        .min(0)
        .sliderMax(100)
        .build());
    private final Setting<Double> minDamage = sgDamage.add(new DoubleSetting.Builder()
        .name("Min Damage")
        .defaultValue(14.0)
        .min(0.0)
        .sliderMax(36.0)
        .build());
    private final Setting<Double> maxSelfDamage = sgDamage.add(new DoubleSetting.Builder()
        .name("Max Self Damage")
        .defaultValue(16.0)
        .min(0.0)
        .sliderMax(36.0)
        .build());
    private final Setting<Boolean> safetyCheck = sgDamage.add(new BoolSetting.Builder()
        .name("Safety Check")
        .defaultValue(true)
        .build());
    private final Setting<Integer> attackDelay = sgAttack.add(new IntSetting.Builder()
        .name("Attack Delay")
        .defaultValue(5)
        .min(0)
        .sliderMax(40)
        .build());
    private final Setting<Mode> tpMode = sgTP.add(new EnumSetting.Builder<Mode>()
        .name("TP Mode")
        .defaultValue(Mode.Vanilla)
        .build());
    private final Setting<Boolean> goUp = sgTP.add(new BoolSetting.Builder()
        .name("VClip")
        .defaultValue(true)
        .build());
    private final Setting<Integer> vanillaPackets = sgTP.add(new IntSetting.Builder()
        .name("Vanilla Packets")
        .defaultValue(4)
        .visible(() -> tpMode.get() == Mode.Vanilla)
        .build());
    private final Setting<Integer> paperPackets = sgTP.add(new IntSetting.Builder()
        .name("Paper Packets")
        .defaultValue(5)
        .visible(() -> tpMode.get() == Mode.Paper)
        .build());
    private final Setting<Double> horizontalOffset = sgTP.add(new DoubleSetting.Builder()
        .name("Horizontal Offset")
        .defaultValue(0.0)
        .build());
    private final Setting<Double> yOffset = sgTP.add(new DoubleSetting.Builder()
        .name("Y Offset")
        .defaultValue(0.0)
        .build());
    private final Setting<Boolean> airPlace = sgTP.add(new BoolSetting.Builder()
        .name("Air Place")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> autoProtect = sgSafety.add(new BoolSetting.Builder()
        .name("Auto Protect")
        .defaultValue(true)
        .build());
    private final Setting<List<Block>> shieldBlocks = sgSafety.add(new BlockListSetting.Builder()
        .name("Shield Blocks")
        .defaultValue(List.of(Blocks.GLOWSTONE))
        .build());
    private final Setting<Set<EntityType<?>>> entities = sgTargets.add(new EntityTypeListSetting.Builder()
        .name("Entities")
        .defaultValue(new EntityType[]{EntityType.PLAYER})
        .build());
    private final Setting<SortPriority> priority = sgTargets.add(new EnumSetting.Builder<SortPriority>()
        .name("Priority")
        .defaultValue(SortPriority.LowestHealth)
        .build());
    private final Setting<Boolean> ignoreFriends = sgTargets.add(new BoolSetting.Builder()
        .name("Ignore Friends")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> ignoreNamed = sgTargets.add(new BoolSetting.Builder()
        .name("Ignore Named")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> ignoreTamed = sgTargets.add(new BoolSetting.Builder()
        .name("Ignore Tamed")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> renderPath = sgRender.add(new BoolSetting.Builder()
        .name("Render Path")
        .defaultValue(false)
        .build());
    private final Setting<SettingColor> pathColor = sgRender.add(new ColorSetting.Builder()
        .name("Path Color")
        .defaultValue(new SettingColor(90, 0, 150, 255))
        .build());
    private final Setting<Boolean> renderFreezePos = sgRender.add(new BoolSetting.Builder()
        .name("Show Frozen Position")
        .defaultValue(false)
        .build());
    private final Setting<SettingColor> freezeBoxColor = sgRender.add(new ColorSetting.Builder()
        .name("Freeze Box Color")
        .defaultValue(new SettingColor(90, 0, 150, 100))
        .visible(renderFreezePos::get)
        .build());
    private final Setting<SettingColor> freezeLineColor = sgRender.add(new ColorSetting.Builder()
        .name("Freeze Line Color")
        .defaultValue(new SettingColor(90, 0, 150, 255))
        .visible(renderFreezePos::get)
        .build());

    private final List<Vec3d> renderPathNodes = new ArrayList<>();
    private int freezeTimer;
    private boolean freezeActive;
    private double frozenX, frozenY, frozenZ;
    private Entity currentTarget;
    private int attackDelayTimer;
    private boolean attackOnCooldown;


    public InfiniteAnchor() {
        super(AmetiumAddon.Ametium, "InfiniteAnchor", "High-Reach AnchorAura.");
    }

    public void onDeactivate() {
        freezeActive = false;
        freezeTimer = 0;
        attackOnCooldown = false;
        attackDelayTimer = 0;
        renderPathNodes.clear();
        currentTarget = null;
    }

    @EventHandler
    private void onSendPacket(PacketEvent.Send event) {
        if (!freezeActive) {
            return;
        }
        if (event.packet instanceof PlayerMoveC2SPacket packet) {
            if (packet.changesLook() && !packet.changesPosition()) {
                return;
            }
            event.cancel();
        }
    }

    @EventHandler
    public void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (freezeActive) {
            mc.player.setPos(frozenX, frozenY, frozenZ);
            mc.player.setVelocity(0.0, 0.0, 0.0);
            if (--freezeTimer <= 0) {
                freezeActive = false;
            }
        }
        if (attackOnCooldown) {
            if (attackDelayTimer > 0) {
                --attackDelayTimer;
                return;
            }
            attackOnCooldown = false;
        }
        if (pauseOnEat.get() && mc.player.isUsingItem()) {
            return;
        }
        currentTarget = findTarget();
        if (currentTarget == null) {
            return;
        }
        FindItemResult anchor = InvUtils.find(Items.RESPAWN_ANCHOR);
        FindItemResult glowstone = InvUtils.find(Items.GLOWSTONE);
        FindItemResult shield = InvUtils.find(stack -> stack.getItem() instanceof BlockItem bitem && shieldBlocks.get().contains(bitem.getBlock()));
        int aSlot = getSlot(anchor, 6);
        int gSlot = getSlot(glowstone, 7);
        int sSlot = autoProtect.get() ? getSlot(shield, 8) : -1;
        if (aSlot == -1 || gSlot == -1) {
            return;
        }
        AttackPos info = findBestPos(currentTarget);
        if (info == null) {
            return;
        }
        executeTPAuraAttack(info, aSlot, gSlot, sSlot);
        if (attackDelay.get() > 0) {
            attackDelayTimer = attackDelay.get();
            attackOnCooldown = true;
        }
    }

    private void startFreeze(Vec3d pos) {
        frozenX = pos.x;
        frozenY = pos.y;
        frozenZ = pos.z;
        freezeTimer = freezeTicks.get();
        freezeActive = true;
    }

    private double calculateDamage(Entity target, BlockPos anchorPos) {
        Vec3d center = new Vec3d(anchorPos.getX() + 0.5, anchorPos.getY() + 0.5, anchorPos.getZ() + 0.5);
        double dx = target.getX() - center.x;
        double dy = target.getY() + target.getEyeHeight(target.getPose()) - center.y;
        double dz = target.getZ() - center.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist > 12.0) {
            return 0.0;
        }
        double dmg = 13.0 - dist;
        dmg = dmg * dmg / 2.0;
        if (target instanceof PlayerEntity p) {
            dmg *= 1.0 - Math.min(0.8, p.getArmor() * 0.04);
        }
        return Math.max(0.5, dmg);
    }

    private boolean passesDamageCheck(Entity target, BlockPos anchorPos) {
        double targetDmg = calculateDamage(target, anchorPos);
        double selfDmg = calculateDamage(mc.player, anchorPos);
        return targetDmg >= minDamage.get() && selfDmg <= maxSelfDamage.get() && (!safetyCheck.get() || mc.player.getHealth() + mc.player.getAbsorptionAmount() - selfDmg > 0.0);
    }

    private Entity findTarget() {
        return TargetUtils.get(e -> {
            if (e instanceof LivingEntity) {
                if (e != mc.player && e.isAlive()) {
                    if (!entities.get().contains(e.getType())) {
                        return false;
                    } else if (e.distanceTo(mc.player) > range.get()) {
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
                            if (ignoreTamed.get() && e instanceof TameableEntity t) {
                                if (t.isTamed()) {
                                    return false;
                                }
                            }
                            if (e instanceof PlayerEntity p2) {
                                if (!Friends.get().shouldAttack(p2)) {
                                    return false;
                                }
                            }
                            return true;
                        }
                    }
                }
            }
            return false;
        }, priority.get());
    }

    private AttackPos findBestPos(Entity target) {
        BlockPos tPos = target.getBlockPos();
        double half = (target.getBoundingBox().maxY - target.getBoundingBox().minY) / 2.0;
        Vec3d center = new Vec3d(target.getX(), target.getY() + half, target.getZ());
        List<AttackPos> list = new ArrayList<>();
        int r = placeRange.get();
        double rSq = r * r;
        for (int x = -r; x <= r; ++x) {
            for (int y = -r; y <= r; ++y) {
                for (int z = -r; z <= r; ++z) {
                    if (x * x + y * y + z * z <= rSq) {
                        BlockPos pos = tPos.add(x, y, z);
                        if (checkPlace(pos)) {
                            if (passesDamageCheck(target, pos)) {
                                Vec3d tpSpot = findSmartTpSpot(pos);
                                if (tpSpot != null) {
                                    double score = calculateScore(target, center, pos);
                                    list.add(new AttackPos(pos, tpSpot, score));
                                }
                            }
                        }
                    }
                }
            }
        }
        if (list.isEmpty()) {
            return null;
        }
        list.sort(Comparator.comparingDouble(a -> a.score));
        return list.getFirst();
    }

    private Vec3d findSmartTpSpot(BlockPos anchorPos) {
        BlockPos[] array = new BlockPos[]{anchorPos.up(2), anchorPos.north(2), anchorPos.south(2), anchorPos.east(2), anchorPos.west(2), anchorPos.up(1), anchorPos.north(1), anchorPos.south(1), anchorPos.east(1), anchorPos.west(1)};
        for (BlockPos p : array) {
            Vec3d v = new Vec3d(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            if (!invalid(v)) {
                return v;
            }
        }
        return null;
    }

    private double calculateScore(Entity target, Vec3d center, BlockPos anchorPos) {
        Vec3d a = new Vec3d(anchorPos.getX() + 0.5, anchorPos.getY() + 0.5, anchorPos.getZ() + 0.5);
        double score = a.squaredDistanceTo(center);
        if (!isExposed(target, anchorPos)) {
            score += 1000.0;
        }
        int open = 0;
        for (Direction d : Direction.values()) {
            if (mc.world.getBlockState(anchorPos.offset(d)).isReplaceable()) {
                ++open;
            }
        }
        score += (6 - open) * 2.0;
        double targetDmg = calculateDamage(target, anchorPos);
        score -= targetDmg * 10.0;
        return score;
    }

    private boolean isExposed(Entity target, BlockPos anchorPos) {
        Vec3d start = new Vec3d(target.getX(), target.getY() + target.getEyeHeight(target.getPose()), target.getZ());
        Vec3d end = new Vec3d(anchorPos.getX() + 0.5, anchorPos.getY() + 0.5, anchorPos.getZ() + 0.5);
        BlockHitResult result = mc.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, target));
        return result.getType() == HitResult.Type.MISS || result.getBlockPos().equals(anchorPos);
    }

    private boolean checkPlace(BlockPos pos) {
        if (!mc.world.isInBuildLimit(pos)) {
            return false;
        }
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isReplaceable()) {
            return false;
        }
        if (!mc.world.canPlace(Blocks.RESPAWN_ANCHOR.getDefaultState(), pos, ShapeContext.absent())) {
            return false;
        }
        if (!airPlace.get()) {
            boolean hasNeighbor = false;
            for (Direction d : Direction.values()) {
                if (!mc.world.getBlockState(pos.offset(d)).isReplaceable()) {
                    hasNeighbor = true;
                    break;
                }
            }
            if (!hasNeighbor) {
                return false;
            }
        }
        return true;
    }

    private BlockPos getShieldPos(BlockPos anchor, BlockPos player) {
        int dx = player.getX() - anchor.getX();
        int dz = player.getZ() - anchor.getZ();
        if (dx == 0 && dz == 0) {
            return anchor.up();
        }
        return anchor.add(Integer.compare(dx, 0), 0, Integer.compare(dz, 0));
    }

    private int getSlot(FindItemResult res, int pref) {
        if (res.isHotbar()) {
            return res.slot();
        }
        if (autoRefill.get() && res.found()) {
            InvUtils.move().from(res.slot()).toHotbar(pref);
            return pref;
        }
        return -1;
    }

    private Direction findBestSide(BlockPos p) {
        for (Direction d : Direction.values()) {
            if (mc.world.getBlockState(p.offset(d)).isReplaceable()) {
                return d;
            }
        }
        return Direction.UP;
    }

    private void executeTPAuraAttack(AttackPos info, int aSlot, int gSlot, int sSlot) {
        Entity baseEntity = mc.player.hasVehicle() ? mc.player.getVehicle() : mc.player;
        Vec3d startPos = new Vec3d(baseEntity.getX(), baseEntity.getY(), baseEntity.getZ());
        Vec3d targetStandPos = info.tpPos;
        if (invalid(targetStandPos)) {
            targetStandPos = findNearestPos(targetStandPos);
            if (targetStandPos == null) {
                return;
            }
        }
        Vec3d vClipStart = startPos;
        Vec3d vClipEnd = targetStandPos;
        boolean foundPath = false;
        if (hasClearPath(startPos, targetStandPos)) {
            foundPath = true;
        } else {
            double maxHeight = Math.max(startPos.y, targetStandPos.y);
            double y;
            for (double startSearchHeight = y = maxHeight + 1.0; y < startSearchHeight + 50.0; ++y) {
                Vec3d up1 = new Vec3d(startPos.x, y, startPos.z);
                Vec3d up2 = new Vec3d(targetStandPos.x, y, targetStandPos.z);
                if (!invalid(up1) && !invalid(up2) && hasClearPath(up1, up2)) {
                    vClipStart = up1;
                    vClipEnd = up2;
                    foundPath = true;
                    break;
                }
            }
        }
        if (!foundPath) {
            return;
        }
        renderPathNodes.clear();
        renderPathNodes.add(startPos);
        if (!vClipStart.equals(startPos)) {
            renderPathNodes.add(vClipStart);
        }
        if (!vClipEnd.equals(targetStandPos)) {
            renderPathNodes.add(vClipEnd);
        }
        renderPathNodes.add(targetStandPos);
        for (int spoof = (tpMode.get() == Mode.Vanilla) ? vanillaPackets.get() : paperPackets.get(), i = 0; i < spoof; ++i) {
            sendMove(baseEntity, startPos);
        }
        if (!vClipStart.equals(startPos)) {
            sendMove(baseEntity, vClipStart);
        }
        if (!vClipEnd.equals(targetStandPos)) {
            sendMove(baseEntity, vClipEnd);
        }
        sendMove(baseEntity, targetStandPos);
        BlockPos shieldPos = null;
        if (autoProtect.get() && sSlot != -1) {
            shieldPos = getShieldPos(info.pos, BlockPos.ofFloored(targetStandPos));
            if (shieldPos != null && !mc.world.getBlockState(shieldPos).isReplaceable()) {
                shieldPos = null;
            }
        }
        if (shieldPos != null) {
            InvUtils.swap(sSlot, true);
            placePacket(shieldPos);
        }
        InvUtils.swap(aSlot, true);
        placePacket(info.pos);
        InvUtils.swap(gSlot, true);
        Direction side = findBestSide(info.pos);
        interactPacket(info.pos, side);
        InvUtils.swap(aSlot, true);
        interactPacket(info.pos, side);
        InvUtils.swapBack();
        if (!vClipEnd.equals(targetStandPos)) {
            sendMove(baseEntity, vClipEnd);
        }
        if (!vClipStart.equals(startPos)) {
            sendMove(baseEntity, vClipStart);
        }
        sendMove(baseEntity, startPos);
        Vec3d finalOffset = getOffset(startPos);
        sendMove(baseEntity, finalOffset);
        baseEntity.setPosition(finalOffset.x, finalOffset.y, finalOffset.z);
        startFreeze(finalOffset);
    }

    private void sendMove(Entity entity, Vec3d pos) {
        if (mc.getNetworkHandler() == null) {
            return;
        }
        if (entity instanceof PlayerEntity) {
            PlayerMoveC2SPacket packet = new PlayerMoveC2SPacket.Full(pos.x, pos.y, pos.z, mc.player.getYaw(), mc.player.getPitch(), false, mc.player.horizontalCollision);
            ((IPlayerMoveC2SPacket) packet).meteor$setTag(1337);
            mc.player.networkHandler.sendPacket(packet);
        } else {
            mc.player.networkHandler.sendPacket(new VehicleMoveC2SPacket(pos, mc.player.getVehicle().getYaw(), mc.player.getVehicle().getPitch(), false));
        }
    }

    private boolean invalid(Vec3d pos) {
        if (mc.world == null) {
            return true;
        }
        BlockPos bp = BlockPos.ofFloored(pos);
        if (mc.world.getChunk(bp.getX() >> 4, bp.getZ() >> 4) == null) {
            return true;
        }
        Entity entity = mc.player.hasVehicle() ? mc.player.getVehicle() : mc.player;
        Vec3d entityPos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
        Box box = entity.getBoundingBox().offset(pos.subtract(entityPos));
        for (BlockPos b : BlockPos.iterate(BlockPos.ofFloored(box.minX, box.minY, box.minZ), BlockPos.ofFloored(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = mc.world.getBlockState(b);
            if (state.isOf(Blocks.LAVA)) {
                return true;
            }
            if (!state.getCollisionShape(mc.world, b).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private Vec3d findNearestPos(Vec3d desired) {
        for (int x = -2; x <= 2; ++x) {
            for (int y = -2; y <= 2; ++y) {
                for (int z = -2; z <= 2; ++z) {
                    Vec3d test = desired.add(x, y, z);
                    if (!invalid(test)) {
                        return test;
                    }
                }
            }
        }
        return null;
    }

    private Vec3d getOffset(Vec3d base) {
        double d = horizontalOffset.get();
        double dy = yOffset.get();
        Vec3d[] list = {base.add(d, dy, 0.0), base.add(-d, dy, 0.0), base.add(0.0, dy, d), base.add(0.0, dy, -d), base.add(d, dy, d), base.add(-d, dy, -d), base.add(-d, dy, d), base.add(d, dy, -d)};
        List<Vec3d> offsets = Arrays.asList(list);
        Collections.shuffle(offsets);
        for (Vec3d p : offsets) {
            if (!invalid(p)) {
                return p;
            }
        }
        return base.add(0.0, dy, 0.0);
    }

    private boolean hasClearPath(Vec3d start, Vec3d end) {
        double dist = start.distanceTo(end);
        for (int steps = (int) (dist * 2.5), i = 0; i <= steps; ++i) {
            Vec3d check = start.lerp(end, i / (double) steps);
            if (invalid(check)) {
                return false;
            }
        }
        return true;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (currentTarget != null) {
            event.renderer.box(currentTarget.getBoundingBox(), pathColor.get(), pathColor.get(), ShapeMode.Lines, 0);
        }
        if (renderPath.get() && !renderPathNodes.isEmpty()) {
            for (int i = 0; i < renderPathNodes.size() - 1; ++i) {
                Vec3d n1 = renderPathNodes.get(i);
                Vec3d n2 = renderPathNodes.get(i + 1);
                event.renderer.line(n1.x, n1.y + 1.0, n1.z, n2.x, n2.y + 1.0, n2.z, pathColor.get());
                event.renderer.box(new Box(n1.x - 0.2, n1.y, n1.z - 0.2, n1.x + 0.2, n1.y + 2.0, n1.z + 0.2), pathColor.get(), pathColor.get(), ShapeMode.Lines, 0);
            }
        }
        if (freezeActive && renderFreezePos.get()) {
            Box box = new Box(frozenX - 0.3, frozenY, frozenZ - 0.3, frozenX + 0.3, frozenY + 1.8, frozenZ + 0.3);
            event.renderer.box(box, freezeBoxColor.get(), freezeLineColor.get(), ShapeMode.Both, 0);
        }
    }

    private void placePacket(BlockPos p) {
        mc.getNetworkHandler().sendPacket(new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, new BlockHitResult(p.toCenterPos(), Direction.UP, p, false), 0));
        mc.getNetworkHandler().sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
    }

    private void interactPacket(BlockPos p, Direction d) {
        mc.getNetworkHandler().sendPacket(new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, new BlockHitResult(p.toCenterPos(), d, p, false), 0));
        mc.getNetworkHandler().sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
    }

    public enum Mode {
        Vanilla,
        Paper
    }

    private static class AttackPos {
        BlockPos pos;
        Vec3d tpPos;
        double score;

        public AttackPos(BlockPos p, Vec3d tp, double s) {
            this.pos = p;
            this.tpPos = tp;
            this.score = s;
        }
    }
}
