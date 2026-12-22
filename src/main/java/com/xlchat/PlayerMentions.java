package com.xlchat;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayDeque;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class PlayerMentions {
    static final String NAME = "[A-Za-z0-9_]{1,16}";
    static final Pattern PLAYER_ACTION = Pattern.compile("/(?:xlmine-plugin:)?xlplayer (" + NAME + ")");
    private static final Pattern TOKEN = Pattern.compile("(?<![\\p{L}\\p{N}_])" + NAME + "(?![\\p{L}\\p{N}_])");
    private static final Pattern PRIVATE_MESSAGE = Pattern.compile("/(?:tell|msg|w) " + NAME + " *");

    private PlayerMentions() {}

    public static Component decorate(Component message) {
        var minecraft = Minecraft.getInstance();
        var connection = minecraft.getConnection();
        if (connection == null) return message;
        return decorate(message, name -> {
            var id = minecraft.getPlayerSocialManager().getDiscoveredUUID(name);
            var info = id.equals(Util.NIL_UUID) ? null : connection.getPlayerInfo(id);
            return (info != null && info.getProfile().getName().equals(name)) || PlayerPresence.recent(name) != null;
        });
    }

    static ClickEvent menu(String name) {
        return new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/xlplayer " + name);
    }

    // Match across component boundaries (e.g. gradient names), but only change the click
    // on the matching characters. Preserve hover, insertion, font and individual colors.
    static Component decorate(Component message, Predicate<String> known) {
        var matcher = TOKEN.matcher(message.getString());
        var spans = new ArrayDeque<Span>();
        while (matcher.find()) {
            String token = matcher.group();
            if (known.test(token)) spans.add(new Span(matcher.start(), matcher.end(), token));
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
                result.append(Component.literal(text.substring(from, to)).setStyle(link(style, span.name)));
                cursor = to;
                if (span.end > offset[0]) break;
                spans.removeFirst();
            }
            if (cursor < text.length()) result.append(Component.literal(text.substring(cursor)).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static Style link(Style style, String name) {
        var hover = style.getHoverEvent();
        var entity = hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_ENTITY);
        if (entity != null && entity.type != EntityType.PLAYER) return style;
        var click = style.getClickEvent();
        if (click != null) {
            boolean reply = click.getAction() == ClickEvent.Action.SUGGEST_COMMAND && PRIVATE_MESSAGE.matcher(click.getValue()).matches();
            boolean author = click.getAction() == ClickEvent.Action.RUN_COMMAND && PLAYER_ACTION.matcher(click.getValue()).matches();
            if (!reply && !author) return style;
        }
        return style.withClickEvent(menu(name));
    }

    private record Span(int start, int end, String name) {}
}
