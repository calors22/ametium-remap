package com.ametium.addon.modules;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.settings.StringListSetting;
import meteordevelopment.meteorclient.systems.modules.Module;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

public class ChatCleaner extends Module {
    private final SettingGroup sgIgnore = settings.createGroup("Ignore");
    private final SettingGroup sgFilter = settings.createGroup("Filter");
    private final SettingGroup sgMisc = settings.createGroup("Misc");

    private final Setting<Boolean> ignoreDeaths = sgIgnore.add(new BoolSetting.Builder()
        .name("ignore-deaths")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> ignoreJoinLeave = sgIgnore.add(new BoolSetting.Builder()
        .name("ignore-join-leave")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> ignoreAdvancements = sgIgnore.add(new BoolSetting.Builder()
        .name("ignore-advancements")
        .defaultValue(false)
        .build());
    private final Setting<List<String>> blockedWords = sgFilter.add(new StringListSetting.Builder()
        .name("blocked-words")
        .defaultValue(new String[0])
        .build());
    private final Setting<Boolean> logIgnored = sgMisc.add(new BoolSetting.Builder()
        .name("log-ignored")
        .defaultValue(false)
        .build());

    private final List<Pattern> deathPatterns = Arrays.asList(
        Pattern.compile(".*\\bwas? slain by\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bdrowned\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bfell from a high place\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bburned to death\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bwas? shot by\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bhit the ground too hard\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bstarved to death\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bwas? blown up by\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bwas? killed by\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bdied\\b.*", Pattern.CASE_INSENSITIVE));
    private final List<Pattern> joinLeavePatterns = Arrays.asList(
        Pattern.compile(".*\\bjoined the game\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bleft the game\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bhas? joined\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bhas? left\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bdisconnected\\b.*", Pattern.CASE_INSENSITIVE));
    private final List<Pattern> advancementPatterns = Arrays.asList(
        Pattern.compile(".*\\bhas? made the advancement\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bhas? reached the goal\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\bhas? completed the challenge\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\badvancement\\b.*", Pattern.CASE_INSENSITIVE));

    public ChatCleaner() {
        super(AmetiumAddon.Ametium, "ChatCleaner", "Filter selected messages and blocked words.");
    }

    public boolean shouldHideMessage(String rawMessage) {
        if (rawMessage == null || rawMessage.isEmpty()) {
            return false;
        }
        String lowerMessage = rawMessage.toLowerCase();
        if (ignoreDeaths.get()) {
            for (Pattern pattern : deathPatterns) {
                if (pattern.matcher(lowerMessage).matches()) {
                    if (logIgnored.get()) {
                        System.out.println("[ChatManager] Death blocked: " + rawMessage);
                    }
                    return true;
                }
            }
        }
        if (ignoreJoinLeave.get()) {
            for (Pattern pattern : joinLeavePatterns) {
                if (pattern.matcher(lowerMessage).matches()) {
                    if (logIgnored.get()) {
                        System.out.println("[ChatManager] Join/Leave blocked: " + rawMessage);
                    }
                    return true;
                }
            }
        }
        if (ignoreAdvancements.get()) {
            for (Pattern pattern : advancementPatterns) {
                if (pattern.matcher(lowerMessage).matches()) {
                    if (logIgnored.get()) {
                        System.out.println("[ChatManager] Advancement blocked: " + rawMessage);
                    }
                    return true;
                }
            }
        }
        if (!blockedWords.get().isEmpty()) {
            for (String word : blockedWords.get()) {
                if (!word.isEmpty() && lowerMessage.contains(word.toLowerCase())) {
                    if (logIgnored.get()) {
                        System.out.println("[ChatManager] Blocked word '" + word + "' in: " + rawMessage);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    public void addBlockedWord(String word) {
        List<String> list = new ArrayList<>(blockedWords.get());
        if (!list.contains(word)) {
            list.add(word);
            blockedWords.set(list);
        }
    }

    public void removeBlockedWord(String word) {
        List<String> list = new ArrayList<>(blockedWords.get());
        if (list.remove(word)) {
            blockedWords.set(list);
        }
    }

    public List<String> getBlockedWords() {
        return blockedWords.get();
    }

    public String getInfoString() {
        return "Blk: " + blockedWords.get().size();
    }
}
