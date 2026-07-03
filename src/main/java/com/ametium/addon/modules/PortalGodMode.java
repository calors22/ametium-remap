package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import java.lang.reflect.Constructor;
import java.util.Arrays;

/**
 * fuckin weird ngl
 */
public class PortalGodMode extends Module {

    private static double END_PLATFORM_X = 100.0;
    private static double END_PLATFORM_Y = 50.0;
    private static double END_PLATFORM_Z = 0.0;
    private boolean inPortal;
    private boolean inEnd;
    private Vec3d overworldPos;
    private int tickCounter;

    private Constructor<? extends PlayerMoveC2SPacket> fullConstructor;

    public PortalGodMode() {
        super(AmetiumAddon.Ametium, "PortalGodMode", "Inmortal when passing through an end portal. Incompatible with NoFall");
        initConstructor();
    }

    @Deprecated
    @SuppressWarnings("unchecked")
    private void initConstructor() {
        try {
            Class<?> fullClass = Arrays.stream(PlayerMoveC2SPacket.class.getDeclaredClasses())
                .filter(c -> c.getSimpleName().equals("Full"))
                .findFirst()
                .orElse(null);

            if (fullClass == null) return;

            for (Constructor<?> c : fullClass.getDeclaredConstructors()) {
                if (c.getParameterCount() == 6) {
                    c.setAccessible(true);
                    fullConstructor = (Constructor<? extends PlayerMoveC2SPacket>) c;
                    break;
                }
            }
        } catch (Exception ignored) {}
    }

    private PlayerMoveC2SPacket createFullPacket(double x, double y, double z, float yaw, float pitch, boolean onGround) {
        try {
            if (fullConstructor == null) return null;
            return fullConstructor.newInstance(x, y, z, yaw, pitch, onGround);
        } catch (Exception ignored) {
            return null;
        }
    }

    public void onActivate() {
        resetStates();
    }

    public void onDeactivate() {
        resetStates();
    }

    private void resetStates() {
        inPortal = false;
        inEnd = false;
        overworldPos = null;
        tickCounter = 0;
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        boolean touchingPortal = isTouchingPortal();
        if (touchingPortal && !inPortal) {
            inPortal = true;
            overworldPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
            tickCounter = 0;
        }
        if (inPortal) {
            ++tickCounter;
            if (mc.world.getRegistryKey().getValue().getPath().equals("the_end") && !inEnd) {
                inEnd = true;
                mc.player.setPosition(100.0, 50.0, 0.0);
            }
        }
        if (!touchingPortal && inPortal && !inEnd) {
            inPortal = false;
        }
    }

    @EventHandler
    private void onPacketReceive(PacketEvent.Receive event) {
        if (!isActive()) {
            return;
        }
        if (event.packet instanceof PlayerPositionLookS2CPacket && inPortal && !inEnd) {
            event.cancel();
            sendFakePosition();
        }
    }

    @EventHandler
    private void onPacketSend(PacketEvent.Send event) {
        if (!isActive()) {
            return;
        }
        if (inPortal && !inEnd && event.packet instanceof PlayerMoveC2SPacket) {
            event.cancel();
            sendFakePosition();
        }
    }

    private void sendFakePosition() {
        if (mc.getNetworkHandler() == null || overworldPos == null) {
            return;
        }
        PlayerMoveC2SPacket fakePacket = createFullPacket(overworldPos.x, overworldPos.y, overworldPos.z, mc.player.getYaw(), mc.player.getPitch(), true);
        if (fakePacket != null) {
            mc.player.networkHandler.sendPacket(fakePacket);
        }
    }

    private boolean isTouchingPortal() {
        if (mc.player == null || mc.world == null) {
            return false;
        }
        BlockPos pPos = mc.player.getBlockPos();
        for (int x = -1; x <= 1; ++x) {
            for (int y = -1; y <= 2; ++y) {
                for (int z = -1; z <= 1; ++z) {
                    if (mc.world.getBlockState(pPos.add(x, y, z)).getBlock().getTranslationKey().contains("portal")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
