package com.xlchat;

import com.xlchat.ChatPlayerMenu.Action;
import net.minecraft.network.chat.ClickEvent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChatPlayerMenuTest {
    @Test
    void onlyAnExplicitTradeSelectionUsesTheTradeCommand() {
        assertEquals(List.of(Action.PROFILE, Action.REACTIONS), ChatPlayerMenu.actions(true));
        var actions = ChatPlayerMenu.actions(false);
        assertTrue(actions.contains(Action.TRADE));
        for (var action : actions) {
            var click = action.click("Joker98134");
            assertEquals(action == Action.TRADE, click.getValue().equals("/trade Joker98134"));
            assertEquals(action == Action.MESSAGE ? ClickEvent.Action.SUGGEST_COMMAND : ClickEvent.Action.RUN_COMMAND,
                    click.getAction());
        }
        assertEquals("/msg Joker98134 ", Action.MESSAGE.click("Joker98134").getValue());
        assertEquals("/xlmine-plugin:xlplayer Joker98134 reactions", Action.REACTIONS.click("Joker98134").getValue());
    }

    @Test
    void hitTargetsFollowTheScaledPopupAndIgnoreMargins() {
        var actions = ChatPlayerMenu.actions(false);
        for (float scale : new float[]{1, .75f, .5f}) {
            int left = 130, top = 68, width = 100, height = 24 + 16 * actions.size() + 4;
            var popup = new ChatPlayerMenu.Popup(null, "Joker98134", null, actions, left, top, width, height, scale);
            double x = left + width * scale / 2;
            assertFalse(popup.contains(left - 1, top));
            assertFalse(popup.contains(x, top + height * scale));
            assertNull(popup.actionAt(x, top + 23 * scale));
            assertNull(popup.actionAt(x, top + (height - 2) * scale));
            for (int i = 0; i < actions.size(); i++) {
                double y = top + (32 + i * 16) * scale;
                assertTrue(popup.contains(x, y));
                assertNull(popup.actionAt(left + 3 * scale, y));
                assertNull(popup.actionAt(left + (width - 4) * scale, y));
                assertEquals(actions.get(i), popup.actionAt(x, y));
            }
        }
    }
}
