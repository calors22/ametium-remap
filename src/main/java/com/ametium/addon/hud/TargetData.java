package com.ametium.addon.hud;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.hud.HudElement;
import meteordevelopment.meteorclient.systems.hud.HudElementInfo;
import meteordevelopment.meteorclient.systems.hud.HudRenderer;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;

public class TargetData extends HudElement {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgColors = settings.createGroup("Colors");

    private final Setting<Double> scale = sgGeneral.add(new DoubleSetting.Builder()
        .name("scale")
        .defaultValue(1.0)
        .min(0.5)
        .sliderMax(3.0)
        .build());
    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .defaultValue(15.0)
        .min(1.0)
        .sliderMax(100.0)
        .build());
    private final Setting<Integer> maxLines = sgGeneral.add(new IntSetting.Builder()
        .name("max-players")
        .defaultValue(5)
        .min(1)
        .sliderMax(20)
        .build());
    private final Setting<Boolean> ignoreBots = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-bots")
        .defaultValue(true)
        .build());
    private final Setting<SettingColor> titleColor = sgColors.add(new ColorSetting.Builder()
        .name("title-color")
        .defaultValue(new SettingColor(90, 0, 150))
        .build());
    private final Setting<SettingColor> xColor = sgColors.add(new ColorSetting.Builder()
        .name("x-color")
        .defaultValue(new SettingColor(0, 255, 0))
        .build());
    private final Setting<SettingColor> yColor = sgColors.add(new ColorSetting.Builder()
        .name("y-color")
        .defaultValue(new SettingColor(255, 0, 0))
        .build());
    private final Setting<SettingColor> zColor = sgColors.add(new ColorSetting.Builder()
        .name("z-color")
        .defaultValue(new SettingColor(0, 150, 255))
        .build());

    private final Color GREEN = new Color(0, 255, 0);
    private final Color RED = new Color(255, 0, 0);
    private final Color YELLOW = new Color(255, 255, 0);

    public static HudElementInfo<TargetData> INFO = new HudElementInfo<>(AmetiumAddon.HUD_GROUP, "Target Data", "Displays Player Data.", TargetData::new);

    public TargetData() {
        super(INFO);
    }

    public void render(HudRenderer renderer) {
        double s = scale.get();
        double h = (renderer.textHeight(true) + 2.0) * s;
        if (MeteorClient.mc.world == null || MeteorClient.mc.player == null) {
            box.setSize(renderer.textWidth("Ametium Player Data", true) * s, h);
            renderer.text("Ametium Player Data", x, y, titleColor.get(), true, s);
            return;
        }
        int playersDrawn = 0;
        double maxWidth = renderer.textWidth("Ametium Player Data", true) * s;
        renderer.text("Ametium Player Data", x, y, titleColor.get(), true, s);
        for (PlayerEntity player : MeteorClient.mc.world.getPlayers()) {
            if (playersDrawn >= maxLines.get()) {
                break;
            }
            if (player == MeteorClient.mc.player || !player.isAlive()) {
                continue;
            }
            if (player.isSpectator()) {
                continue;
            }
            if (player.distanceTo(MeteorClient.mc.player) > range.get()) {
                continue;
            }
            if (ignoreBots.get()) {
                PlayerListEntry entry = MeteorClient.mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
                if (entry == null) {
                    continue;
                }
            }
            ++playersDrawn;
            double curY = y + playersDrawn * h;
            double curX = x;
            String name = player.getGameProfile().getName();
            renderer.text(name, curX, curY, Color.WHITE, true, s);
            curX += renderer.textWidth(name, true) * s;
            int ping = getPing(player);
            Color pColor = (ping < 80) ? GREEN : ((ping < 160) ? YELLOW : RED);
            renderer.text("[" + ping + "ms] ", curX, curY, pColor, true, s);
            curX += renderer.textWidth("[" + ping + "ms] ", true) * s;
            float hp = player.getHealth() + player.getAbsorptionAmount();
            Color hColor = (hp > 15.0f) ? GREEN : ((hp > 7.0f) ? YELLOW : RED);
            renderer.text("[" + (int) hp + "hp] ", curX, curY, hColor, true, s);
            curX += renderer.textWidth("[" + (int) hp + "hp] ", true) * s;
            renderer.text("[", curX, curY, Color.WHITE, true, s);
            curX += renderer.textWidth("[", true) * s;
            renderer.text("X ", curX, curY, xColor.get(), true, s);
            curX += renderer.textWidth("X ", true) * s;
            renderer.text("" + (int) player.getX(), curX, curY, Color.WHITE, true, s);
            curX += renderer.textWidth("" + (int) player.getX(), true) * s;
            renderer.text("Y ", curX, curY, yColor.get(), true, s);
            curX += renderer.textWidth("Y ", true) * s;
            renderer.text("" + (int) player.getY(), curX, curY, Color.WHITE, true, s);
            curX += renderer.textWidth("" + (int) player.getY(), true) * s;
            renderer.text("Z ", curX, curY, zColor.get(), true, s);
            curX += renderer.textWidth("Z ", true) * s;
            renderer.text(String.valueOf((int) player.getZ()), curX, curY, Color.WHITE, true, s);
            curX += renderer.textWidth(String.valueOf((int) player.getZ()), true) * s;
            renderer.text("]", curX, curY, Color.WHITE, true, s);
            curX += renderer.textWidth("]", true) * s;
            if (curX - x <= maxWidth) {
                continue;
            }
            maxWidth = curX - x;
        }
        box.setSize(maxWidth, h * (playersDrawn + 1));
    }

    private int getPing(PlayerEntity player) {
        if (MeteorClient.mc.getNetworkHandler() == null) {
            return 0;
        }
        PlayerListEntry entry = MeteorClient.mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
        return (entry != null) ? entry.getLatency() : 0;
    }
}
