package com.ametium.addon.mixin;

import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Arrays;

@Mixin({PlayerMoveC2SPacket.class})
public class PlayerMoveC2SPacketMixin {

    @Inject(method = {"<init>(DDDFFZZZZ)V"}, at = {@At("RETURN")})
    private void onFullPacketInit(double x, double y, double z, float yaw, float pitch, boolean onGround, boolean horizontalCollision, boolean verticalCollision, boolean jumping, CallbackInfo ci) {
        try {
            Arrays.stream(PlayerMoveC2SPacket.class.getDeclaredFields()).filter(f -> f.getName().equals("x")).findFirst().ifPresent(f -> {
                try {
                    f.setAccessible(true);
                    f.setDouble(this, x);
                } catch (Exception ex2) {
                }
            });
        } catch (Exception ex) {
        }
    }
}
