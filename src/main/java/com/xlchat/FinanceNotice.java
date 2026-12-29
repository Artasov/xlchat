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
        while (message.getContents().equals(Component.empty().getContents()) && message.getSiblings().size() == 1)
            message = message.getSiblings().getFirst();
        if (!(message.getContents() instanceof TranslatableContents text)
                || !"xlmine.finance.notice".equals(text.getKey()) || text.getArgs().length != 2
                || !(text.getArgs()[0] instanceof Component title) || !(text.getArgs()[1] instanceof Component body)
                || !message.getSiblings().isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        var chat = mc.gui.getChat();
        // Chat tags can reserve a few pixels at the end of each line.
        int limit = (int) (chat.getWidth() / chat.getScale()) - 12;
        Font font = mc.font;
        int heading = font.width(title);
        if (limit <= heading) return;
        int width = Math.max(heading, font.split(body, limit).stream().mapToInt(font::width).max().orElse(0));
        int side = (width - heading) / 2;
        event.setMessage(Component.empty().append(rule(font, side)).append(title)
                .append(rule(font, width - heading - side)).append("\n").append(body)
                .append("\n").append(rule(font, width)));
    }

    // Nonbreaking spaces keep the ends of the struck line intact during vanilla word wrapping.
    private static Component rule(Font font, int pixels) {
        int step = Math.max(1, font.width("\u00a0"));
        return Component.literal("\u00a0".repeat((pixels + step / 2) / step))
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.STRIKETHROUGH);
    }
}
