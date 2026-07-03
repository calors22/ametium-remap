package com.ametium.addon.mixin;

import com.ametium.addon.modules.BetterTags;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({EntityRenderer.class})
public abstract class EntityRendererMixin<T extends Entity> {

    @Inject(method = {"hasLabel"}, at = {@At("HEAD")}, cancellable = true)
    private void onHasLabel(T entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        BetterTags betterTags = Modules.get().get(BetterTags.class);
        if (betterTags != null && betterTags.getHideVanilla()) {
            cir.setReturnValue(false);
        }
    }
}
