package com.xlchat;

import dzwdz.chat_heads.ChatHeads;
import dzwdz.chat_heads.HeadData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@EventBusSubscriber(modid = Core.MODID, value = Dist.CLIENT)
public final class PlayerPresence {
    private static final Pattern STATUS = Pattern.compile("(" + PlayerMentions.NAME
            + ") (joined the game|left the game|присоединился к игре|покинул игру)");
    private static final Pattern NAME = Pattern.compile(PlayerMentions.NAME);
    private static final LinkedHashMap<String, PlayerInfo> departed = new LinkedHashMap<>();
    private static final Map<String, Integer> waiting = new LinkedHashMap<>();
    private static final int WAIT_TICKS = 20;

    private PlayerPresence() {}

    public static void remember(PlayerInfo player) {
        if (player == null) return;
        departed.putLast(player.getProfile().getName(), player);
        if (departed.size() > 64) departed.pollFirstEntry();
    }

    static PlayerInfo recent(String name) {
        return departed.get(name);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        waiting.clear();
        departed.clear();
    }

    public static boolean handle(Component message) {
        var mc = Minecraft.getInstance();
        var connection = mc.getConnection();
        if (connection == null) return false;
        Status status = parse(message);
        if (status == null) return false;

        String name = status.name;
        var player = connection.getPlayerInfo(name);
        if (status.joined) {
            departed.remove(name);
            waiting.remove(name);
            // Arclight can broadcast the join before the player list entry and TAB prefix.
            if (player == null || player.getTabListDisplayName() == null) {
                waiting.put(name, mc.gui.getGuiTicks() + WAIT_TICKS);
                setHead(null);
                return true;
            }
        } else {
            if (player == null) player = recent(name);
            if (waiting.remove(name) != null) show(name, true, player);
        }
        show(name, status.joined, player);
        return true;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (waiting.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var connection = mc.getConnection();
        if (connection == null) return;
        waiting.entrySet().removeIf(entry -> {
            var player = connection.getPlayerInfo(entry.getKey());
            if ((player == null || player.getTabListDisplayName() == null) && mc.gui.getGuiTicks() < entry.getValue()) return false;
            show(entry.getKey(), true, player != null ? player : recent(entry.getKey()));
            return true;
        });
    }

    static Status parse(Component message) {
        if (message.getContents() instanceof TranslatableContents translation && message.getSiblings().isEmpty()) {
            String key = translation.getKey();
            if (!key.equals("multiplayer.player.joined") && !key.equals("multiplayer.player.left")) return null;
            if (translation.getArgs().length != 1) return null;
            Object argument = translation.getArgs()[0];
            String name = argument instanceof Component c ? c.getString() : argument.toString();
            return NAME.matcher(name).matches() ? new Status(name, key.endsWith(".joined")) : null;
        }
        var match = STATUS.matcher(message.getString());
        if (!match.matches()) return null;
        return new Status(match.group(1), match.group(2).equals("joined the game") || match.group(2).equals("присоединился к игре"));
    }

    static Component prefix(PlayerInfo player) {
        if (player == null) return Component.empty();
        Component prefix = tabPrefix(player.getTabListDisplayName(), player.getProfile().getName());
        if (prefix.getString().isBlank() && player.getTeam() != null) return player.getTeam().getPlayerPrefix();
        return prefix;
    }

    private static void show(String name, boolean joined, PlayerInfo player) {
        var mc = Minecraft.getInstance();
        Component line = format(name, joined, prefix(player), mc.getLanguageManager().getSelected());
        setHead(player);
        mc.gui.getChat().addMessage(line, null, mc.isSingleplayer() ? GuiMessageTag.systemSinglePlayer() : GuiMessageTag.system());
    }

    static Component format(String name, boolean joined, Component prefix, String language) {
        var line = Component.empty();
        if (!prefix.getString().isBlank()) {
            line.append(prefix);
            if (!prefix.getString().endsWith(" ")) line.append(" ");
        }
        line.append(Component.literal(name).withStyle(ChatFormatting.WHITE).withStyle(s -> s.withClickEvent(PlayerMentions.menu(name))));
        // For other locales use Minecraft's own sentence, including its word order.
        String key = (language.equals("ru_ru") || language.equals("en_us") ? "xlchat." : "multiplayer.player.")
                + (joined ? "joined" : "left");
        return Component.translatable(key, line.withStyle(ChatFormatting.WHITE))
                .withStyle(joined ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    static Component tabPrefix(Component tab, String name) {
        if (tab == null) return Component.empty();
        int end = tab.getString().lastIndexOf(name);
        var prefix = Component.empty();
        if (end <= 0) return prefix;
        int[] remaining = {end};
        tab.visit((style, text) -> {
            int count = Math.min(text.length(), remaining[0]);
            prefix.append(Component.literal(text.substring(0, count)).setStyle(style.withClickEvent(null).withHoverEvent(null)));
            remaining[0] -= count;
            return remaining[0] == 0 ? Optional.of(true) : Optional.empty();
        }, Style.EMPTY);
        return prefix;
    }

    static void setHead(PlayerInfo player) {
        if (ModList.get().isLoaded("chat_heads")) Heads.set(player);
    }

    // Chat Heads normally guesses the sender from online profiles. For a leave
    // or a delayed join, pass the actual profile to its existing line renderer.
    private static final class Heads {
        static void set(PlayerInfo player) {
            ChatHeads.lastSenderData = !ChatHeads.serverDisabledChatHeads && ChatHeads.CONFIG.handleSystemMessages()
                    ? HeadData.of(player) : HeadData.EMPTY;
        }
    }

    record Status(String name, boolean joined) {}
}
