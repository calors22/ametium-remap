package com.ametium.addon;

import com.ametium.addon.hud.CombatInformation;
import com.ametium.addon.hud.Promotion;
import com.ametium.addon.hud.TargetData;
import com.ametium.addon.modules.*;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.hud.Hud;
import meteordevelopment.meteorclient.systems.hud.HudGroup;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AmetiumAddon extends MeteorAddon {

    public static final Logger LOG = LoggerFactory.getLogger(AmetiumAddon.class);
    public static final Category Ametium = new Category("Ametium", new ItemStack(Items.AMETHYST_SHARD));
    public static final HudGroup HUD_GROUP = new HudGroup("Ametium");

    public void onInitialize() {
        AmetiumAddon.LOG.info("Initializing AssWare");
        //AmetiumAddon.LOG.info("Initializing Ametium Addon");

        Hud.get().register(CombatInformation.INFO);
        Hud.get().register(Promotion.INFO);
        Hud.get().register(TargetData.INFO);

        Modules.get().add(new AimAssist());
        Modules.get().add(new AutoMace());
        Modules.get().add(new PlayerTP());
        Modules.get().add(new PortalGodMode());
        Modules.get().add(new SilentHand());
        Modules.get().add(new SuperAnchor());
        Modules.get().add(new SuperCrystal());
        Modules.get().add(new AutoMine());
        Modules.get().add(new SurroundPlus());
        Modules.get().add(new SuperTotem());
        Modules.get().add(new TriggerBot());
        Modules.get().add(new DiscordRPC());
        Modules.get().add(new InventorySync());
        Modules.get().add(new NoBadEffects());
        Modules.get().add(new Spammer());
        Modules.get().add(new BetterTags());
        Modules.get().add(new FrameDupe());
        Modules.get().add(new AutoCraft());
        Modules.get().add(new AutoGrind());
        Modules.get().add(new ChatCleaner());
        Modules.get().add(new AutoEnchant());
        Modules.get().add(new AnchorMacro());
        Modules.get().add(new CrystalMacro());
        Modules.get().add(new InfiniteAnchor());
        Modules.get().add(new SuperPearl());
        Modules.get().add(new SuperAura());
        Modules.get().add(new AntiPoP());
    }

    public void onRegisterCategories() {
        Modules.registerCategory(AmetiumAddon.Ametium);
    }

    public String getPackage() {
        return "com.ametium.addon";
    }
}
