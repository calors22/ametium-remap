package com.ametium.addon.mixin;

import com.ametium.addon.modules.ChatCleaner;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPlayNetworkHandler.class})
public class ChatInterceptor {

    @Inject(method = {"onGameMessage"}, at = {@At("HEAD")}, cancellable = true)
    private void onGameMessage(GameMessageS2CPacket packet, CallbackInfo ci) {
        ChatCleaner chatFilter = Modules.get().get(ChatCleaner.class);
        if (chatFilter != null && chatFilter.isActive()) {
            Text message = packet.content();
            String rawMessage = message.getString();
            if (chatFilter.shouldHideMessage(rawMessage)) {
                ci.cancel();
            }
        }
    }
}
