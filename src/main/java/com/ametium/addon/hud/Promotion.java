package com.ametium.addon.hud;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.hud.HudElement;
import meteordevelopment.meteorclient.systems.hud.HudElementInfo;
import meteordevelopment.meteorclient.systems.hud.HudRenderer;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import net.minecraft.util.Identifier;

public class Promotion extends HudElement {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Boolean> showLogo = sgGeneral.add(new BoolSetting.Builder()
        .name("show-logo")
        .defaultValue(true)
        .build());
    private final Setting<Double> logoScale = sgGeneral.add(new DoubleSetting.Builder()
        .name("logo-scale")
        .defaultValue(2.5)
        .min(0.1)
        .sliderMax(5.0)
        .visible(showLogo::get)
        .build());
    private final Setting<Boolean> showText = sgGeneral.add(new BoolSetting.Builder()
        .name("show-text")
        .defaultValue(true)
        .build());
    private final Setting<String> text = sgGeneral.add(new StringSetting.Builder()
        .name("text")
        .defaultValue("Ametium.dev")
        .visible(showText::get)
        .build());
    private final Setting<Double> textScale = sgGeneral.add(new DoubleSetting.Builder()
        .name("text-scale")
        .defaultValue(1.0)
        .min(0.5)
        .sliderMax(3.0)
        .visible(showText::get)
        .build());
    private final Setting<SettingColor> textColor = sgGeneral.add(new ColorSetting.Builder()
        .name("text-color")
        .defaultValue(new SettingColor(90, 0, 150))
        .visible(showText::get)
        .build());
    private final Setting<Double> spacing = sgGeneral.add(new DoubleSetting.Builder()
        .name("spacing")
        .defaultValue(-20.0)
        .min(-20.0)
        .max(20.0)
        .sliderRange(-20.0, 20.0)
        .visible(() -> showLogo.get() && showText.get())
        .build());

    private static final Identifier LOGO_ID = Identifier.of("ametium-addon", "icon.png");
    public static final HudElementInfo<Promotion> INFO = new HudElementInfo<>(AmetiumAddon.HUD_GROUP, "Promotion", "Displays Ametium logo and text.", Promotion::new);

    public Promotion() {
        super(INFO);
    }

    public void render(HudRenderer renderer) {
        boolean logo = showLogo.get();
        boolean txt = showText.get();
        double logoSize = 64.0 * logoScale.get();
        String content = text.get();
        double ts = textScale.get();
        double textW = txt ? (renderer.textWidth(content, true) * ts) : 0.0;
        double textH = txt ? (renderer.textHeight(true) * ts) : 0.0;
        double gap = (logo && txt) ? spacing.get() : 0.0;
        double totalWidth = Math.max(logo ? logoSize : 0.0, textW);
        double totalHeight = (logo ? logoSize : 0.0) + gap + textH;
        box.setSize(totalWidth, totalHeight);
        double cursorY = y;

        if (logo) {
            double logoX = x + (totalWidth - logoSize) / 2.0;
            renderer.texture(Promotion.LOGO_ID, logoX, cursorY, logoSize, logoSize, Color.WHITE);
            cursorY += logoSize + gap;
        }
        if (txt) {
            double textX = x + (totalWidth - textW) / 2.0;
            renderer.text(content, textX, cursorY, textColor.get(), true, ts);
        }
    }
}
