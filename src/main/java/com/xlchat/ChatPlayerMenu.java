package com.xlchat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;

@EventBusSubscriber(modid = Core.MODID, value = Dist.CLIENT)
public final class ChatPlayerMenu {
    private static final int MIN_WIDTH = 100;
    private static final int MARGIN = 4;
    private static final int TITLE_HEIGHT = 24;
    private static final int ROW_HEIGHT = 16;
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
            Action action = activate ? visible.actionAt(x, y) : null;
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
        var match = PlayerMentions.PLAYER_ACTION.matcher(click.getValue());
        if (!match.matches()) return;

        String player = match.group(1);
        boolean self = minecraft.player != null && minecraft.player.getGameProfile().getName().equalsIgnoreCase(player);
        List<Action> actions = self ? List.of(Action.PROFILE, Action.REACTIONS) : ALL_ACTIONS;
        var info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(player);
        if (info == null) info = PlayerPresence.recent(player);
        int height = TITLE_HEIGHT + ROW_HEIGHT * actions.size() + FOOTER;
        double guiScale = minecraft.getWindow().getGuiScale();
        float scale = guiScale <= 2 ? 1f : (float) (Math.round(guiScale * 0.75) / guiScale);
        var menuFont = ChatFonts.menu(scale);
        int width = Math.max(MIN_WIDTH, menuFont.width(player) + 34);
        for (Action action : actions) width = Math.max(width, menuFont.width(action.title) + 36);
        scale = Math.min(scale, Math.min((chat.height - 14f - MARGIN * 2) / height, (chat.width - MARGIN * 2f) / width));
        int left = position((int) x, (int) Math.ceil(width * scale), chat.width, MARGIN);
        int top = position((int) y, (int) Math.ceil(height * scale), chat.height - 14, 6);
        popup = new Popup(chat, player, info == null ? null : info.getSkin(), actions, left, top, width, height, scale);
        event.setCanceled(true);
    }

    private static int position(int cursor, int size, int limit, int gap) {
        int max = Math.max(MARGIN, limit - size - MARGIN);
        int start = cursor + gap <= max ? cursor + gap : cursor - gap - size;
        return Math.clamp(start, MARGIN, max);
    }

    @SubscribeEvent
    public static void onTooltip(RenderTooltipEvent.Pre event) {
        if (current(Minecraft.getInstance().screen) != null) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        Popup visible = current(event.getScreen());
        if (visible == null) return;
        GuiGraphics graphics = event.getGuiGraphics();
        var font = ChatFonts.menu(visible.scale());
        int right = visible.width();
        int bottom = visible.height();
        float pixel = (float) (1 / (Minecraft.getInstance().getWindow().getGuiScale() * visible.scale()));

        graphics.pose().pushPose();
        graphics.pose().translate(visible.left(), visible.top(), 400);
        graphics.pose().scale(visible.scale(), visible.scale(), 1);
        MenuPanel.draw(graphics, -1, 1, right + 1, bottom + 2, 7, pixel, 0x55000000);
        MenuPanel.draw(graphics, 0, 0, right, bottom, 6, pixel, 0xFF515B72);
        MenuPanel.draw(graphics, pixel, pixel, right - pixel, bottom - pixel, 6 - pixel, pixel, 0xFF151A26);
        int divider = TITLE_HEIGHT - 3;
        MenuPanel.draw(graphics, 8, divider, right - 8, divider + pixel, pixel / 2, pixel, 0xFF384053);
        Action hovered = visible.actionAt(event.getMouseX(), event.getMouseY());
        if (hovered != null) {
            int row = TITLE_HEIGHT + visible.actions().indexOf(hovered) * ROW_HEIGHT;
            MenuPanel.draw(graphics, 4, row, right - 4, row + ROW_HEIGHT, 3, pixel, 0xFF303B51);
        }
        graphics.flush();
        if (visible.skin() != null) PlayerFaceRenderer.draw(graphics, visible.skin(), 8, 5, 12);
        graphics.drawString(font, visible.player(), visible.skin() == null ? 10 : 26, 7, 0xFFFFFFFF, false);
        for (int index = 0; index < visible.actions().size(); index++) {
            Action action = visible.actions().get(index);
            int row = TITLE_HEIGHT + index * ROW_HEIGHT;
            graphics.drawString(font, action.icon, 14 - font.width(action.icon) / 2, row + 4, action.color, false);
            graphics.drawString(font, action.title, 26, row + 4, action == hovered ? 0xFFFFFFFF : 0xFFD9DFEE, false);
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

    private record Popup(ChatScreen screen, String player, PlayerSkin skin, List<Action> actions,
                         int left, int top, int width, int height, float scale) {
        boolean contains(double x, double y) {
            return x >= left && x < left + width * scale && y >= top && y < top + height * scale;
        }

        Action actionAt(double mouseX, double mouseY) {
            double x = (mouseX - left) / scale;
            if (x < MARGIN || x >= width - MARGIN) return null;
            double offset = (mouseY - top) / scale - TITLE_HEIGHT;
            int row = (int) (offset / ROW_HEIGHT);
            return offset >= 0 && row < actions.size() ? actions.get(row) : null;
        }
    }

    private enum Action {
        PROFILE("☰", "xlchat.profile", 0xFFC9A9FF),
        DUEL("⚔", "xlchat.duel", 0xFFFFC875),
        REACTIONS("♥", "xlchat.reactions", 0xFFFFA9C7),
        FRIEND("+", "xlchat.friend", 0xFF84E8C0),
        TPA("→", "xlchat.tpa", 0xFFBCADEB),
        MESSAGE("✉", "xlchat.message", 0xFF9ADEFA),
        REPORT("!", "xlchat.report", 0xFFFF9797);

        private final String icon;
        private final Component title;
        private final int color;
        Action(String icon, String title, int color) {
            this.icon = icon;
            this.title = Component.translatable(title);
            this.color = color;
        }

        void execute(ChatScreen screen, String player) {
            ClickEvent click = switch (this) {
                case PROFILE -> new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/profile view " + player);
                case DUEL -> new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/xl-minigames:duel menu " + player);
                case REACTIONS -> new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                        "/xlmine-plugin:xlplayer " + player + " reactions");
                case TPA -> new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tpa " + player);
                case REPORT -> new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/xlmine-plugin:xlplayer " + player + " report");
                case MESSAGE -> new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/msg " + player + " ");
                case FRIEND -> new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/xl-minigames:friends add " + player);
            };
            screen.handleComponentClicked(Style.EMPTY.withClickEvent(click));
        }
    }
}
