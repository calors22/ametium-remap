package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.player.Rotations;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

public class SuperPearl extends Module {
    private boolean cancelNextVelocity = false;

    public SuperPearl() {
        super(AmetiumAddon.Ametium, "SuperPearl", "Phase inside walls with pearls.");
    }

    public void onActivate() {
        cancelNextVelocity = false;
    }

    @EventHandler(priority = 200)
    private void onRender(Render3DEvent event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (!InvUtils.findInHotbar(Items.ENDER_PEARL).found() && !InvUtils.find(Items.ENDER_PEARL).found()) {
            return;
        }
        Hand hand = getHand();
        boolean switched = hand != null;
        if (!switched) {
            InvUtils.swap(InvUtils.findInHotbar(Items.ENDER_PEARL).found() ? InvUtils.findInHotbar(Items.ENDER_PEARL).slot() : InvUtils.find(Items.ENDER_PEARL).slot(), true);
            switched = true;
        }
        if (!switched) {
            return;
        }
        float yaw = getYaw();
        float pitch = 85.0f;
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch, mc.player.isOnGround(), mc.player.horizontalCollision));
        mc.player.networkHandler.sendPacket(new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, 0, yaw, pitch));
        cancelNextVelocity = true;
        if (hand == null) {
            InvUtils.swapBack();
        }
        toggle();
    }

    @EventHandler
    private void onPacketReceive(PacketEvent.Receive event) {
        if (mc.player == null) {
            return;
        }
        if (!(event.packet instanceof EntityVelocityUpdateS2CPacket packet)) {
            return;
        }
        if (packet.getEntityId() != mc.player.getId()) {
            return;
        }
        if (!cancelNextVelocity) {
            return;
        }
        event.cancel();
        cancelNextVelocity = false;
    }

    private float getYaw() {
        return Math.round(Rotations.getYaw(new Vec3d(Math.floor(mc.player.getX()) + 0.5, 0.0, Math.floor(mc.player.getZ()) + 0.5))) + 180L;
    }

    private Hand getHand() {
        if (mc.player.getMainHandStack().getItem() == Items.ENDER_PEARL) {
            return Hand.MAIN_HAND;
        }
        if (mc.player.getOffHandStack().getItem() == Items.ENDER_PEARL) {
            return Hand.OFF_HAND;
        }
        return null;
    }
}
