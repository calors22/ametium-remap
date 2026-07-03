package com.ametium.addon.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({SplashOverlay.class})
public class SplashOverlayMixin {

    @Inject(method = {"render"}, at = {@At("HEAD")})
    private void fillBackground(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        context.fill(0, 0, context.getScaledWindowWidth(), context.getScaledWindowHeight(), -10878826);
    }
}
