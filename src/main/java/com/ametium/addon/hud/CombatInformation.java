package com.ametium.addon.hud;

import com.ametium.addon.AmetiumAddon;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.hud.HudElement;
import meteordevelopment.meteorclient.systems.hud.HudElementInfo;
import meteordevelopment.meteorclient.systems.hud.HudRenderer;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.sound.SoundEvents;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

public class CombatInformation extends HudElement {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgFilter = settings.createGroup("Filter");
    private final SettingGroup sgDisplay = settings.createGroup("Display");
    private final SettingGroup sgColors = settings.createGroup("Colors");
    private final SettingGroup sgSound = settings.createGroup("Sound");

    private final Setting<Double> scale = sgGeneral.add(new DoubleSetting.Builder()
        .name("scale")
        .defaultValue(1.0)
        .min(0.5)
        .build());
    private final Setting<Integer> maxLogs = sgGeneral.add(new IntSetting.Builder()
        .name("max-logs")
        .defaultValue(8)
        .min(1)
        .build());
    private final Setting<Integer> logLifetime = sgGeneral.add(new IntSetting.Builder()
        .name("log-lifetime")
        .defaultValue(10)
        .min(0)
        .sliderMax(60)
        .build());
    private final Setting<Boolean> alignRight = sgDisplay.add(new BoolSetting.Builder()
        .name("align-right")
        .defaultValue(false)
        .build());
    private final Setting<Boolean> showPing = sgDisplay.add(new BoolSetting.Builder()
        .name("show-ping")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> showHp = sgDisplay.add(new BoolSetting.Builder()
        .name("show-hp")
        .defaultValue(true)
        .build());
    private final Setting<Boolean> showHpBar = sgDisplay.add(new BoolSetting.Builder()
        .name("show-hp-bar")
        .defaultValue(true)
        .visible(showHp::get)
        .build());
    private final Setting<Boolean> showHits = sgDisplay.add(new BoolSetting.Builder()
        .name("show-hits")
        .defaultValue(true)
        .build());
    private final Setting<Double> maxRange = sgFilter.add(new DoubleSetting.Builder()
        .name("max-range")
        .defaultValue(0.0)
        .min(0.0)
        .sliderMax(200.0)
        .build());
    private final Setting<Boolean> onlyInvolvingMe = sgFilter.add(new BoolSetting.Builder()
        .name("only-involving-me")
        .defaultValue(false)
        .build());
    private final Setting<SettingColor> titleCol = sgColors.add(new ColorSetting.Builder()
        .name("title-color")
        .defaultValue(new SettingColor(90, 0, 150))
        .build());
    private final Setting<SettingColor> totemCol = sgColors.add(new ColorSetting.Builder()
        .name("totem-pop-color")
        .defaultValue(new SettingColor(255, 200, 0))
        .build());
    private final Setting<SettingColor> killCol = sgColors.add(new ColorSetting.Builder()
        .name("kill-color")
        .defaultValue(new SettingColor(255, 70, 70))
        .build());
    private final Setting<SettingColor> nameCol = sgColors.add(new ColorSetting.Builder()
        .name("name-color")
        .defaultValue(new SettingColor(255, 255, 255))
        .build());
    private final Setting<SettingColor> selfCol = sgColors.add(new ColorSetting.Builder()
        .name("self-highlight-color")
        .defaultValue(new SettingColor(90, 180, 255))
        .build());
    private final Setting<Boolean> totemSound = sgSound.add(new BoolSetting.Builder()
        .name("totem-pop-sound")
        .defaultValue(true)
        .build());
    private final Setting<Double> soundRange = sgSound.add(new DoubleSetting.Builder()
        .name("sound-range")
        .defaultValue(30.0)
        .min(0.0)
        .sliderMax(200.0)
        .visible(totemSound::get)
        .build());

    private final List<LogEntry> logs = new CopyOnWriteArrayList<>();
    private final Map<String, Integer> hitCounts = new HashMap<>();
    public static HudElementInfo<CombatInformation> INFO = new HudElementInfo<>(AmetiumAddon.HUD_GROUP, "combat-information", "Logs totem pops and kills.", CombatInformation::new);;

    public CombatInformation() {
        super(INFO);
        MeteorClient.EVENT_BUS.subscribe(this);
    }

    @EventHandler
    private void onPacketReceive(PacketEvent.Receive event) {
        if (MeteorClient.mc.world == null || MeteorClient.mc.player == null) {
            return;
        }

        if (event.packet instanceof EntityDamageS2CPacket p) {
            Entity target = MeteorClient.mc.world.getEntityById(p.entityId());
            Entity attacker = MeteorClient.mc.world.getEntityById(p.sourceCauseId());
            if (!(target instanceof PlayerEntity victim)) {
                return;
            }
            if (attacker == null) {
                return;
            }
            if (!passesFilter(attacker, victim)) {
                return;
            }
            String s;
            if (attacker instanceof PlayerEntity ap) {
                s = ap.getName().getString();
            } else {
                s = attacker.getType().getName().getString();
            }
            String attackerName = s;
            String key = attackerName + "->" + victim.getName().getString();
            hitCounts.merge(key, 1, Integer::sum);
        }
        if (event.packet instanceof EntityStatusS2CPacket p2) {
            Entity e = p2.getEntity(MeteorClient.mc.world);
            if (!(e instanceof PlayerEntity player)) {
                return;
            }
            if (!passesFilter(player, player)) {
                return;
            }
            int ping = getPing(player);
            float hp = player.getHealth();
            double dist = MeteorClient.mc.player.distanceTo(player);
            if (p2.getStatus() == 35) {
                addLog(player.getName().getString(), "popped a totem", totemCol.get(), ping, hp, player);
                if (totemSound.get() && dist <= soundRange.get()) {
                    MeteorClient.mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ITEM_TOTEM_USE, 1.0f));
                }
            } else if (p2.getStatus() == 3) {
                addLog(player.getName().getString(), "was killed", killCol.get(), ping, hp, player);
            }
        }
    }

    private boolean passesFilter(Entity attacker, Entity victim) {
        if (MeteorClient.mc.player == null) {
            return false;
        }
        if (onlyInvolvingMe.get()) {
            boolean involvesMe = attacker == MeteorClient.mc.player || victim == MeteorClient.mc.player;
            if (!involvesMe) {
                return false;
            }
        }
        if (maxRange.get() > 0.0) {
            double dist = MeteorClient.mc.player.distanceTo(victim);
            if (dist > maxRange.get()) {
                return false;
            }
        }
        return true;
    }

    private int getPing(PlayerEntity player) {
        if (MeteorClient.mc.getNetworkHandler() == null) {
            return 0;
        }
        PlayerListEntry entry = MeteorClient.mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
        return (entry != null) ? entry.getLatency() : 0;
    }

    private Color pingColor(int ping) {
        if (ping <= 60) {
            return new Color(0, 255, 0);
        }
        if (ping <= 120) {
            return new Color(255, 255, 0);
        }
        return new Color(255, 0, 0);
    }

    private Color hpColor(float hp) {
        if (hp >= 14.0f) {
            return new Color(0, 255, 0);
        }
        if (hp >= 6.0f) {
            return new Color(255, 255, 0);
        }
        return new Color(255, 0, 0);
    }

    private void addLog(String victim, String action, Color baseColor, int ping, float hp, PlayerEntity involved) {
        int count = 1;
        for (LogEntry e : logs) {
            if (e.victim.equals(victim) && e.action.equals(action)) {
                count = e.count + 1;
                logs.remove(e);
                break;
            }
        }
        Color pingCol = pingColor(ping);
        Color hpCol = hpColor(hp);
        boolean involvesMe = MeteorClient.mc.player != null && involved == MeteorClient.mc.player;
        int hits = 0;
        for (Map.Entry<String, Integer> entry : hitCounts.entrySet()) {
            if (entry.getKey().endsWith("->" + victim)) {
                hits += entry.getValue();
            }
        }
        hitCounts.keySet().removeIf(k -> k.endsWith("->" + victim));
        String text = victim + " " + action + " [" + ping + "ms] [" + (int) hp + "hp]";
        logs.addFirst(new LogEntry(victim, action, baseColor, pingCol, hpCol, count, hp, involvesMe, hits, System.currentTimeMillis(), text));
        if (logs.size() > maxLogs.get()) {
            logs.removeLast();
        }
    }

    public void render(HudRenderer renderer) {
        if (logLifetime.get() > 0) {
            long now = System.currentTimeMillis();
            logs.removeIf(e -> now - e.timestamp > logLifetime.get() * 1000L);
        }
        double s = scale.get();
        double h = (renderer.textHeight(true) + 2.0) * s;
        box.setSize(260.0 * s, (logs.size() + 1.5) * h);
        double currY = y + 2.0 * s;
        boolean right = alignRight.get();
        if (right) {
            String title = "Ametium Combat Logs";
            double w = renderer.textWidth(title, true) * s;
            renderer.text(title, box.x - 2.0 * s - w, currY, titleCol.get(), true, s);
        } else {
            renderer.text("Ametium Combat Logs", x + 2.0 * s, currY, titleCol.get(), true, s);
        }
        currY += h;
        for (LogEntry e : new ArrayList<>(logs)) {
            Color nameColor = e.involvesMe ? selfCol.get() : ((Color) nameCol.get());
            List<TextPart> parts = new ArrayList<>();
            parts.add(new TextPart(e.victim, nameColor));
            parts.add(new TextPart(e.action, e.baseColor));
            if (showHits.get() && e.hits > 0) {
                parts.add(new TextPart("(" + e.hits + " hits) ", nameCol.get()));
            }
            if (showPing.get()) {
                parts.add(new TextPart("[" + getPingText(e) + "ms] ", e.pingColor));
            }
            if (showHp.get()) {
                parts.add(new TextPart("[" + getHpText(e) + "hp]", e.hpColor));
            }
            if (right) {
                drawRightAligned(renderer, parts, currY, s);
            } else {
                drawLeftAligned(renderer, parts, x + 2.0 * s, currY, s);
            }
            if (showHp.get() && showHpBar.get()) {
                drawHpBar(renderer, e.hp, currY + h - 2.0 * s, s, right);
            }
            currY += h;
        }
    }

    private void drawLeftAligned(HudRenderer r, List<TextPart> parts, double startX, double y, double s) {
        double x = startX;
        for (TextPart p : parts) {
            r.text(p.text, x, y, p.color, true, s);
            x += r.textWidth(p.text, true) * s;
        }
    }

    private void drawRightAligned(HudRenderer r, List<TextPart> parts, double y, double s) {
        double totalWidth = 0.0;
        for (TextPart p : parts) {
            totalWidth += r.textWidth(p.text, true) * s;
        }
        double x = box.x - 2.0 * s - totalWidth;
        for (TextPart p2 : parts) {
            r.text(p2.text, x, y, p2.color, true, s);
            x += r.textWidth(p2.text, true) * s;
        }
    }

    private void drawHpBar(HudRenderer r, float hp, double y, double s, boolean right) {
        double barWidth = 40.0 * s;
        double barHeight = 2.0 * s;
        double pct = Math.max(0.0, Math.min(1.0, hp / 20.0));
        double x = right ? (box.x - 2.0 * s - barWidth) : (this.x + 2.0 * s);
        r.quad(x, y, x + barWidth, y + barHeight, new Color(40, 40, 40, 150));
        r.quad(x, y, x + barWidth * pct, y + barHeight, hpColor(hp));
    }

    private String getPingText(LogEntry e) {
        return e.text.split("\\[")[1].split("ms")[0];
    }

    private String getHpText(LogEntry e) {
        return e.text.split("\\[")[2].split("hp")[0];
    }

    record TextPart(String text, Color color) {
    }

    record LogEntry(String victim, String action, Color baseColor, Color pingColor, Color hpColor, int count, float hp,
                    boolean involvesMe, int hits, long timestamp, String text) {
    }
}
