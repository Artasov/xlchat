package com.xlchat;

import dzwdz.chat_heads.ChatHeads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Reserve real glyph widths so wrapping, hover and click positions include every face. */
public final class InlineHeads implements FormattedCharSequence {
    private static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath(Core.MODID, "head");
    private final FormattedCharSequence text;
    private final List<Face> faces;

    private InlineHeads(FormattedCharSequence text, List<Face> faces) {
        this.text = text;
        this.faces = faces;
    }

    static boolean enabled() {
        return ModList.get().isLoaded("chat_heads") && !ChatHeads.serverDisabledChatHeads
                && ChatHeads.CONFIG.handleSystemMessages();
    }

    static Component space(String name) {
        return Component.literal("\u00a0").withStyle(s -> s.withFont(FONT).withBold(false)
                .withClickEvent(PlayerMentions.menu(name)));
    }

    static boolean isSpace(Style style, String text) {
        return FONT.equals(style.getFont()) && text.equals("\u00a0");
    }

    // The vanilla line splitter can break on every ordinary space, even between
    // a rank and its name. Use the same four-pixel advance without a break point.
    static Component rank(Component prefix) {
        var result = Component.empty();
        var gap = Component.literal("\u202f").withStyle(s -> s.withFont(FONT));
        var parts = result.getSiblings();
        prefix.visit((style, text) -> {
            int start = 0;
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) != ' ') continue;
                if (i > start) result.append(Component.literal(text.substring(start, i)).setStyle(style));
                if (!parts.isEmpty() && parts.getLast() != gap) result.append(gap);
                start = i + 1;
            }
            if (start < text.length()) result.append(Component.literal(text.substring(start)).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        if (!parts.isEmpty() && parts.getLast() != gap) result.append(gap);
        return result;
    }

    // Resolve each offset once, after Minecraft has wrapped and reordered the line.
    public static FormattedCharSequence layout(FormattedCharSequence text) {
        var positions = new ArrayList<Face>(0);
        int[] index = {0};
        text.accept((unused, style, code) -> {
            int position = index[0]++;
            if (code != '\u00a0' || !FONT.equals(style.getFont()) || style.getClickEvent() == null) return true;
            var match = PlayerMentions.PLAYER_ACTION.matcher(style.getClickEvent().getValue());
            if (!match.matches()) return true;
            var player = PlayerMentions.find(match.group(1));
            if (player != null) {
                int[] remaining = {position};
                FormattedCharSequence before = sink -> text.accept((i, s, c) -> remaining[0]-- > 0 && sink.accept(i, s, c));
                positions.add(new Face(Minecraft.getInstance().font.width(before), player));
            }
            return true;
        });
        return positions.isEmpty() ? text : new InlineHeads(text, positions);
    }

    @Override
    public boolean accept(FormattedCharSink sink) {
        return text.accept(sink);
    }

    public void render(GuiGraphics graphics, int x, int y, int color) {
        if (!enabled()) return;
        for (var face : faces) {
            ChatHeads.renderChatHead(graphics, x + face.offset + 1, y, face.player, (color >>> 24) / 255f);
        }
    }

    private record Face(int offset, PlayerInfo player) {}
}
