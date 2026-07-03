package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import com.ametium.addon.mixin.PlayerMoveC2SPacketAccessor;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.movement.NoFall;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

public class AntiPoP extends Module {

    public AntiPoP() {
        super(AmetiumAddon.Ametium, "AntiPoP", "Better NoFall");
    }

    public void onActivate() {
        NoFall noFall = Modules.get().get(NoFall.class);
        if (noFall != null && noFall.isActive()) {
            noFall.toggle();
        }
    }

    @EventHandler
    private void onSendPacket(PacketEvent.Send event) {
        if (event.packet instanceof PlayerMoveC2SPacket packet) {
            try {
                ((PlayerMoveC2SPacketAccessor) packet).setOnGround(false);
            } catch (Exception e) {
                error("Error modifying packet: " + e.getMessage());
            }
        }
    }
}
