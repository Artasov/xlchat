package com.xlchat;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

/** The server supplies a readable fallback. Only the client knows the current chat width and font. */
final class FinanceNotice {
    private FinanceNotice() {}

    static void format(ClientChatReceivedEvent.System event) {
        Component message = event.getMessage();
        while (message.getSiblings().size() == 1 && message.getContents().equals(Component.empty().getContents()))
            message = message.getSiblings().getFirst();
        if (!(message.getContents() instanceof TranslatableContents text)
                || !"xlmine.finance.notice".equals(text.getKey()) || text.getArgs().length != 2
                || !(text.getArgs()[0] instanceof Component title) || !(text.getArgs()[1] instanceof Component body)
                || !message.getSiblings().isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        var chat = mc.gui.getChat();
        // Chat tags can reserve a few pixels at the end of each line.
        int limit = (int) (chat.getWidth() / chat.getScale()) - 12;
        Font font = ChatFonts.history();
        var splitter = font.getSplitter();
        double heading = splitter.stringWidth(title);
        if (limit <= heading) return;
        // Include head spacers and translated ranks added later to the displayed copy.
        double width = Math.max(heading, font.split(PlayerMentions.decorate(body), limit).stream()
                .mapToDouble(splitter::stringWidth).max().orElse(0));
        double side = (width - heading) / 2;
        var left = rule(font, side);
        event.setMessage(Component.empty().append(left).append(title)
                .append(rule(font, width - heading - splitter.stringWidth(left))).append("\n").append(body)
                .append("\n").append(rule(font, width)));
    }

    // Nonbreaking spaces keep the ends of the struck line intact during vanilla word wrapping.
    private static Component rule(Font font, double pixels) {
        if (pixels <= 0) return Component.empty();
        var splitter = font.getSplitter();
        double step = Math.max(1, splitter.stringWidth("\u00a0"));
        double extra = splitter.stringWidth(Component.literal("\u00a0").withStyle(ChatFormatting.BOLD)) - step;
        int count = (int) (pixels / step);
        // Use the actual advance of bold spaces to absorb the few pixels left at the end.
        int bold = extra > 0 ? (int) Math.min(count, Math.round((pixels - count * step) / extra)) : 0;
        var line = Component.literal("\u00a0".repeat(count - bold))
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.STRIKETHROUGH);
        if (bold > 0) line.append(Component.literal("\u00a0".repeat(bold)).withStyle(ChatFormatting.BOLD));
        return line;
    }
}
