package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;
import java.util.List;
import java.util.Random;

public class Spammer extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgBypassMode = settings.createGroup("Bypass Mode");

    private final Setting<List<String>> messages = sgGeneral.add(new StringListSetting.Builder()
        .name("messages")
        .defaultValue(List.of("Hola! Estoy usando Ametium Addon!"))
        .build());
    private final Setting<Boolean> random = sgGeneral.add(new BoolSetting.Builder()
        .name("random")
        .defaultValue(false)
        .build());
    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .defaultValue(20)
        .min(0)
        .max(500)
        .sliderMax(200)
        .build());
    private final Setting<Boolean> bypass = sgGeneral.add(new BoolSetting.Builder()
        .name("bypass")
        .defaultValue(false)
        .build());
    private final Setting<Integer> bypassAmount = sgGeneral.add(new IntSetting.Builder()
        .name("bypass-amount")
        .defaultValue(1)
        .min(1)
        .max(50)
        .sliderRange(1, 50)
        .visible(bypass::get)
        .build());
    private final Setting<Boolean> bypassStart = sgBypassMode.add(new BoolSetting.Builder()
        .name("bypass-start")
        .defaultValue(false)
        .visible(bypass::get)
        .build());
    private final Setting<Boolean> bypassEnd = sgBypassMode.add(new BoolSetting.Builder()
        .name("bypass-end")
        .defaultValue(true)
        .visible(bypass::get)
        .build());
    private final Setting<Boolean> bypassNumbers = sgBypassMode.add(new BoolSetting.Builder()
        .name("numbers")
        .defaultValue(true)
        .visible(bypass::get)
        .build());
    private final Setting<Boolean> bypassLetters = sgBypassMode.add(new BoolSetting.Builder()
        .name("letters")
        .defaultValue(true)
        .visible(bypass::get)
        .build());
    private final Setting<Boolean> bypassSymbols = sgBypassMode.add(new BoolSetting.Builder()
        .name("symbols")
        .defaultValue(false)
        .visible(bypass::get)
        .build());
    private final Setting<Boolean> bypassUppercase = sgBypassMode.add(new BoolSetting.Builder()
        .name("uppercase")
        .defaultValue(false)
        .visible(() -> bypass.get() && bypassLetters.get())
        .build());

    private int messageIndex;
    private int timer;
    private final Random randomGenerator = new Random();

    public Spammer() {
        super(AmetiumAddon.Ametium, "Spammer", "Promote Ametium Addon");
    }

    public void onActivate() {
        timer = 0;
        messageIndex = 0;
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (messages.get().isEmpty()) {
            return;
        }
        if (timer <= 0) {
            int i;
            if (random.get()) {
                i = randomGenerator.nextInt(messages.get().size());
            } else {
                if (messageIndex >= messages.get().size()) {
                    messageIndex = 0;
                }
                i = messageIndex++;
            }
            String text = (messages.get()).get(i);
            if (bypass.get()) {
                text = applyBypass(text);
            }
            ChatUtils.sendPlayerMsg(text);
            timer = delay.get();
        } else {
            --timer;
        }
    }

    private String applyBypass(String message) {
        String randomChars = generateRandomChars(bypassAmount.get());
        StringBuilder finalMessage = new StringBuilder();
        if (bypassStart.get()) {
            finalMessage.append(randomChars).append(" ");
        }
        finalMessage.append(message);
        if (bypassEnd.get()) {
            finalMessage.append(" ").append(randomChars);
        }
        return finalMessage.toString();
    }

    private String generateRandomChars(int count) {
        StringBuilder chars = new StringBuilder();
        String numbers = "0123456789";
        String letters = "abcdefghijklmnopqrstuvwxyz";
        String symbols = "!@#$%^&*()_+-=[]{}|;:,.<>?";
        String characters = "";
        if (bypassNumbers.get()) {
            characters += numbers;
        }
        if (bypassLetters.get()) {
            characters += letters;
        }
        if (bypassSymbols.get()) {
            characters += symbols;
        }
        if (characters.isEmpty()) {
            characters = numbers;
        }
        for (int i = 0; i < count; ++i) {
            int index = randomGenerator.nextInt(characters.length());
            char c = characters.charAt(index);
            if (bypassUppercase.get() && bypassLetters.get() && letters.indexOf(c) >= 0) {
                c = Character.toUpperCase(c);
            }
            chars.append(c);
        }
        return chars.toString();
    }

    public String getInfoString() {
        if (delay.get() == 0) {
            return "No Delay";
        }
        if (bypass.get()) {
            StringBuilder info = new StringBuilder(delay.get() + " ticks | ");
            if (bypassStart.get() && bypassEnd.get()) {
                info.append("Start+End");
            } else if (bypassStart.get()) {
                info.append("Start");
            } else if (bypassEnd.get()) {
                info.append("End");
            } else {
                info.append("Message only");
            }
            return info.toString();
        }
        return delay.get() + " ticks";
    }
}
