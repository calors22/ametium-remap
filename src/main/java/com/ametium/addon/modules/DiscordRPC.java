package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.discordipc.DiscordIPC;
import meteordevelopment.discordipc.RichPresence;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.gui.utils.StarscriptTextBoxRenderer;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.settings.StringListSetting;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.misc.MeteorStarscript;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.starscript.Script;
import java.util.ArrayList;
import java.util.List;

public class DiscordRPC extends Module {
    private final SettingGroup sgLine1 = settings.createGroup("Line 1");
    private final SettingGroup sgLine2 = settings.createGroup("Line 2");

    private final Setting<List<String>> line1Strings = sgLine1.add(new StringListSetting.Builder()
        .name("messages")
        .defaultValue(List.of("https://discord.gg/4Wbk2x7qXn"))
        .onChanged(strings -> recompileLine1())
        .renderer(StarscriptTextBoxRenderer.class)
        .build());
    private final Setting<Integer> line1UpdateDelay = sgLine1.add(new IntSetting.Builder()
        .name("update-delay")
        .defaultValue(20)
        .min(0)
        .sliderRange(0, 200)
        .build());
    private final Setting<List<String>> line2Strings = sgLine2.add(new StringListSetting.Builder()
        .name("messages")
        .defaultValue(List.of("https://ametium.dev"))
        .onChanged(strings -> recompileLine2())
        .renderer(StarscriptTextBoxRenderer.class)
        .build());
    private final Setting<Integer> line2UpdateDelay = sgLine2.add(new IntSetting.Builder()
        .name("update-delay")
        .defaultValue(20)
        .min(0)
        .sliderRange(0, 200)
        .build());

    private static final RichPresence rpc = new RichPresence();
    private int line1Ticks;
    private int line2Ticks;
    private int line1I;
    private int line2I;
    private boolean forceUpdate;
    private final List<Script> line1Scripts = new ArrayList<>();
    private final List<Script> line2Scripts = new ArrayList<>();

    public DiscordRPC() {
        super(AmetiumAddon.Ametium, "DiscordRPC", "Discord Presence for Ametium.");
        runInMainMenu = true;
    }

    public void onActivate() {
        DiscordIPC.start(1517827233052360834L, null);
        DiscordRPC.rpc.setStart(System.currentTimeMillis() / 1000L);
        DiscordRPC.rpc.setLargeImage("logo", "Ametium.dev");
        recompileLine1();
        recompileLine2();
        line1Ticks = 0;
        line2Ticks = 0;
        line1I = 0;
        line2I = 0;
    }

    public void onDeactivate() {
        DiscordIPC.stop();
    }

    private void recompile(List<String> messages, List<Script> scripts) {
        scripts.clear();
        for (String message : messages) {
            Script script = MeteorStarscript.compile(message);
            if (script != null) {
                scripts.add(script);
            }
        }
        forceUpdate = true;
    }

    private void recompileLine1() {
        recompile(line1Strings.get(), line1Scripts);
    }

    private void recompileLine2() {
        recompile(line2Strings.get(), line2Scripts);
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        boolean update = false;
        if (line1Ticks >= line1UpdateDelay.get() || forceUpdate) {
            if (!line1Scripts.isEmpty()) {
                if (line1I >= line1Scripts.size()) {
                    line1I = 0;
                }
                String message = MeteorStarscript.run(line1Scripts.get(line1I++));
                if (message != null) {
                    DiscordRPC.rpc.setDetails(message);
                }
            }
            update = true;
            line1Ticks = 0;
        } else {
            ++line1Ticks;
        }
        if (line2Ticks >= line2UpdateDelay.get() || forceUpdate) {
            if (!line2Scripts.isEmpty()) {
                if (line2I >= line2Scripts.size()) {
                    line2I = 0;
                }
                String message = MeteorStarscript.run(line2Scripts.get(line2I++));
                if (message != null) {
                    DiscordRPC.rpc.setState(message);
                }
            }
            update = true;
            line2Ticks = 0;
        } else {
            ++line2Ticks;
        }
        if (update) {
            DiscordIPC.setActivity(DiscordRPC.rpc);
            forceUpdate = false;
        }
    }
}
