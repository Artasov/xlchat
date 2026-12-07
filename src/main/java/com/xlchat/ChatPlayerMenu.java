package com.xlchat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.regex.Pattern;

@EventBusSubscriber(modid = Core.MODID, value = Dist.CLIENT)
public final class ChatPlayerMenu {
    private static final Pattern PLAYER_ACTION = Pattern.compile("/(?:xlmine-plugin:)?xlplayer ([A-Za-z0-9_]{3,16})");
    private static final int WIDTH = 126;
    private static final int MARGIN = 4;
    private static final int TITLE_HEIGHT = 20;
    private static final int ROW_HEIGHT = 17;
    private static final int FOOTER = 4;
    private static final List<Action> ALL_ACTIONS = List.of(Action.values());
    private static Popup popup;

    private ChatPlayerMenu() {}

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof ChatScreen chat)) return;
        double x = event.getMouseX();
        double y = event.getMouseY();
        boolean activate = event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT && !Screen.hasShiftDown();

        Popup visible = current(chat);
        if (visible != null && visible.contains(x, y)) {
            event.setCanceled(true);
            Action action = activate ? visible.actionAt(y) : null;
            if (action != null) {
                popup = null;
                action.execute(chat, visible.player());
            }
            return;
        }
        popup = null;
        if (!activate) return;

        var minecraft = Minecraft.getInstance();
        Style style = minecraft.gui.getChat().getClickedComponentStyleAt(x, y);
        ClickEvent click = style == null ? null : style.getClickEvent();
        if (click == null || click.getAction() != ClickEvent.Action.RUN_COMMAND) return;
        var match = PLAYER_ACTION.matcher(click.getValue());
        if (!match.matches()) return;

        String player = match.group(1);
        boolean self = minecraft.player != null && minecraft.player.getGameProfile().getName().equalsIgnoreCase(player);
        List<Action> actions = self ? List.of(Action.REACTIONS) : ALL_ACTIONS;
        int height = TITLE_HEIGHT + ROW_HEIGHT * actions.size() + FOOTER;
        int left = Math.clamp((int) x + MARGIN, MARGIN, Math.max(MARGIN, chat.width - WIDTH - MARGIN));
        int top = Math.clamp((int) y + MARGIN, MARGIN, Math.max(MARGIN, chat.height - height - 16));
        popup = new Popup(chat, player, actions, left, top, height);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        Popup visible = current(event.getScreen());
        if (visible == null) return;
        GuiGraphics graphics = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int left = visible.left();
        int top = visible.top();
        int right = left + WIDTH;
        int bottom = top + visible.height();

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        panel(graphics, left + 1, top + 2, right + 2, bottom + 3, 0x88000000);
        panel(graphics, left, top, right, bottom, 0xFF3B4354);
        panel(graphics, left + 1, top + 1, right - 1, bottom - 1, 0xFA161A24);
        graphics.drawString(font, font.plainSubstrByWidth(visible.player(), WIDTH - 16),
                left + 8, top + 7, 0xFFF1F3FA, false);
        graphics.fill(left + 6, top + TITLE_HEIGHT - 1, right - 6, top + TITLE_HEIGHT, 0xFF303747);

        boolean inside = visible.contains(event.getMouseX(), event.getMouseY());
        Action hovered = inside ? visible.actionAt(event.getMouseY()) : null;
        for (int index = 0; index < visible.actions().size(); index++) {
            Action action = visible.actions().get(index);
            int row = top + TITLE_HEIGHT + index * ROW_HEIGHT;
            if (action == hovered) {
                graphics.fill(left + 3, row + 1, right - 3, row + ROW_HEIGHT, 0xFF2E384B);
            }
            graphics.drawString(font, action.icon, left + 8, row + 5, action.color, false);
            graphics.drawString(font, action.title, left + 24, row + 5, 0xFFF1F3FA, false);
        }
        graphics.pose().popPose();
    }

    @SubscribeEvent
    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (current(event.getScreen()) == null) return;
        popup = null;
        if (event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (current(event.getScreen()) != null) popup = null;
    }

    @SubscribeEvent
    public static void onClosing(ScreenEvent.Closing event) {
        if (current(event.getScreen()) != null) popup = null;
    }

    private static Popup current(Screen screen) {
        if (popup != null && popup.screen() != screen) popup = null;
        return popup;
    }

    private static void panel(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left + 2, top, right - 2, bottom, color);
        graphics.fill(left, top + 2, left + 2, bottom - 2, color);
        graphics.fill(right - 2, top + 2, right, bottom - 2, color);
    }

    private record Popup(ChatScreen screen, String player, List<Action> actions, int left, int top, int height) {
        boolean contains(double x, double y) {
            return x >= left && x < left + WIDTH && y >= top && y < top + height;
        }

        Action actionAt(double mouseY) {
            double offset = mouseY - top - TITLE_HEIGHT;
            int row = (int) (offset / ROW_HEIGHT);
            return offset >= 0 && row < actions.size() ? actions.get(row) : null;
        }
    }

    private enum Action {
        DUEL("⚔", "Дуэль", 0xFFFFC875),
        REACTIONS("♥", "Реакции", 0xFFFFA9C7),
        MESSAGE("✉", "Написать", 0xFF9ADEFA);

        private final String icon;
        private final String title;
        private final int color;
        Action(String icon, String title, int color) {
            this.icon = icon;
            this.title = title;
            this.color = color;
        }

        void execute(ChatScreen screen, String player) {
            ClickEvent click = switch (this) {
                case DUEL -> new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/xl-minigames:duel menu " + player);
                case REACTIONS -> new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                        "/xlmine-plugin:xlplayer " + player + " reactions");
                case MESSAGE -> new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/msg " + player + " ");
            };
            screen.handleComponentClicked(Style.EMPTY.withClickEvent(click));
        }
    }
}
