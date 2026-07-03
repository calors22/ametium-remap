package com.ametium.addon.mixin;

import com.ametium.addon.modules.InventorySync;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.ingame.ShulkerBoxScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin({HandledScreen.class})
public abstract class ContainerButtonsMixin {

    @Unique
    private List<ButtonWidget> ametiumButtons = new ArrayList<>();

    @Inject(method = {"init"}, at = {@At("TAIL")})
    protected void onInit(CallbackInfo info) {
        ametiumButtons.clear();
        InventorySync inv = Modules.get().get(InventorySync.class);

        if (inv == null || !inv.isActive()) {
            return;
        }
        Object s = this;
        boolean isC = s instanceof GenericContainerScreen || s instanceof ShulkerBoxScreen;
        boolean isI = s instanceof InventoryScreen;

        if (!isC && !isI) {
            return;
        }

        ScreenAccessor acc = (ScreenAccessor) this;
        int x = 5;
        int y = 5;
        int w = 70;
        int h = 18;
        addButton(acc, ButtonWidget.builder(Text.literal("Save"), b -> inv.executeSave("default")).dimensions(x, y, w, h).build());
        addButton(acc, ButtonWidget.builder(Text.literal("Rekit"), b -> inv.executeLoad("default")).dimensions(x, y + 20, w, h).build());
        if (isC) {
            addButton(acc, ButtonWidget.builder(Text.literal("Steal"), b -> inv.executeSteal()).dimensions(x, y + 40, w, h).build());
            addButton(acc, ButtonWidget.builder(Text.literal("Dump"), b -> inv.executeDump()).dimensions(x, y + 60, w, h).build());
            addButton(acc, ButtonWidget.builder(Text.literal("Drop Box"), b -> inv.executeDropChest()).dimensions(x, y + 80, w, h).build());
            addButton(acc, ButtonWidget.builder(Text.literal("Drop Inv"), b -> inv.executeDropInventory()).dimensions(x, y + 100, w, h).build());
            addButton(acc, ButtonWidget.builder(Text.literal("Drop All"), b -> inv.executeDropAll()).dimensions(x, y + 120, w, h).build());
        }
        if (isI) {
            addButton(acc, ButtonWidget.builder(Text.literal("Drop All"), b -> inv.executeDropAll()).dimensions(x, y + 40, w, h).build());
        }
    }

    @Unique
    private void addButton(ScreenAccessor acc, ButtonWidget b) {
        ametiumButtons.add(b);
        acc.invokeAddDrawableChild(b);
    }

    @Inject(method = {"render"}, at = {@At("HEAD")})
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        InventorySync inv = Modules.get().get(InventorySync.class);
        boolean active = inv != null && inv.isActive();
        for (ButtonWidget b : ametiumButtons) {
            b.visible = active;
        }
    }
}
