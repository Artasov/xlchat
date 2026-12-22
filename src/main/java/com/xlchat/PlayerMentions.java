package com.xlchat;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayDeque;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

public final class PlayerMentions {
    static final String NAME = "[A-Za-z0-9_]{1,16}";
    static final Pattern PLAYER_ACTION = Pattern.compile("/(?:xlmine-plugin:)?xlplayer (" + NAME + ")");
    private static final Pattern TOKEN = Pattern.compile("(?<![\\p{L}\\p{N}_])" + NAME + "(?![\\p{L}\\p{N}_])");
    private static final Pattern PRIVATE_MESSAGE = Pattern.compile("/(?:tell|msg|w) " + NAME + " *");

    private PlayerMentions() {}

    static PlayerInfo find(String name) {
        var minecraft = Minecraft.getInstance();
        var connection = minecraft.getConnection();
        if (connection == null) return null;
        var id = minecraft.getPlayerSocialManager().getDiscoveredUUID(name);
        var info = id.equals(Util.NIL_UUID) ? null : connection.getPlayerInfo(id);
        return info != null && info.getProfile().getName().equals(name) ? info : PlayerPresence.recent(name);
    }

    public static Component decorate(Component message) {
        if (Minecraft.getInstance().getConnection() == null) return message;
        String key = message.getContents() instanceof TranslatableContents t ? t.getKey() : "";
        if (key.startsWith("xlchat.") || key.equals("multiplayer.player.joined") || key.equals("multiplayer.player.left")) {
            return message;
        }
        boolean death = key.startsWith("death.");
        // CMI chat, presence notices and custom minigame cards have their own sender layout.
        boolean formatted = !death && message.visit((style, text) -> {
            var click = style.getClickEvent();
            return click != null && PLAYER_ACTION.matcher(click.getValue()).matches() ? Optional.of(true) : Optional.empty();
        }, Style.EMPTY).isPresent();
        boolean heads = !formatted && InlineHeads.enabled();
        Component result = decorate(message, name -> {
            var player = find(name);
            if (player == null) return null;
            return formatted ? Component.empty() : PlayerPresence.prefix(player);
        }, heads, death);
        // Chat Heads otherwise adds a second copy of the first participant's face.
        if (heads && result != message && result.visit((style, text) ->
                InlineHeads.isSpace(style, text) ? Optional.of(true) : Optional.empty(), Style.EMPTY).isPresent()) {
            PlayerPresence.setHead(null);
        }
        return result;
    }

    static ClickEvent menu(String name) {
        return new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/xlplayer " + name);
    }

    // Match across component boundaries, including gradient names. A null prefix
    // means an unknown name, an empty one means a player without a rank.
    static Component decorate(Component message, Function<String, Component> prefix, boolean heads, boolean death) {
        String plain = message.getString();
        var matcher = TOKEN.matcher(plain);
        var spans = new ArrayDeque<Span>();
        while (matcher.find()) {
            String token = matcher.group();
            Component rank = prefix.apply(token);
            if (rank != null) spans.add(new Span(matcher.start(), matcher.end(), token, rank));
        }
        if (spans.isEmpty()) return message;

        var result = Component.empty();
        int[] offset = {0};
        message.visit((style, text) -> {
            int start = offset[0];
            offset[0] += text.length();
            int cursor = 0;
            while (!spans.isEmpty() && spans.getFirst().start < offset[0]) {
                Span span = spans.getFirst();
                int from = Math.max(0, span.start - start);
                int to = Math.min(text.length(), span.end - start);
                if (cursor < from) result.append(Component.literal(text.substring(cursor, from)).setStyle(style));
                Style linked = style;
                if (canLink(style)) {
                    linked = style.withClickEvent(menu(span.name));
                    if (start + from == span.start) {
                        if (heads) result.append(InlineHeads.space(span.name));
                        String rank = span.rank.getString();
                        if (!rank.isBlank() && !plain.substring(0, span.start).stripTrailing().endsWith(rank.strip())) {
                            result.append(InlineHeads.rank(span.rank));
                        }
                    }
                    if (death) linked = linked.withColor(ChatFormatting.WHITE);
                }
                result.append(Component.literal(text.substring(from, to)).setStyle(linked));
                cursor = to;
                if (span.end > offset[0]) break;
                spans.removeFirst();
            }
            if (cursor < text.length()) result.append(Component.literal(text.substring(cursor)).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static boolean canLink(Style style) {
        var hover = style.getHoverEvent();
        if (hover != null && hover.getAction() == HoverEvent.Action.SHOW_ITEM) return false;
        var entity = hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_ENTITY);
        if (entity != null && entity.type != EntityType.PLAYER) return false;
        var click = style.getClickEvent();
        return click == null
                || click.getAction() == ClickEvent.Action.SUGGEST_COMMAND && PRIVATE_MESSAGE.matcher(click.getValue()).matches()
                || click.getAction() == ClickEvent.Action.RUN_COMMAND && PLAYER_ACTION.matcher(click.getValue()).matches();
    }

    private record Span(int start, int end, String name, Component rank) {}
}
