package com.xlchat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ChatMessagesTest {
    private static final Set<String> PLAYERS = Set.of("Joker98134", "boldezhnik");

    private static List<Style> characters(Component message) {
        var styles = new ArrayList<Style>();
        message.visit((style, text) -> {
            for (int i = 0; i < text.length(); i++) styles.add(style);
            return Optional.empty();
        }, Style.EMPTY);
        return styles;
    }

    @Test
    void bothNamesAreLinkedEvenAcrossStyledRuns() {
        var input = Component.literal("Joker").withStyle(ChatFormatting.RED)
                .append(Component.literal("98134 был убит boldezhnik.").withStyle(ChatFormatting.BLUE));
        var result = PlayerMentions.decorate(input, PLAYERS::contains);
        assertEquals(input.getString(), result.getString());
        var styles = characters(result);
        assertEquals(ChatFormatting.RED.getColor(), styles.getFirst().getColor().getValue());
        assertEquals(ChatFormatting.BLUE.getColor(), styles.get(5).getColor().getValue());
        for (int i = 0; i < styles.size(); i++) {
            var expected = i < 10 ? PlayerMentions.menu("Joker98134")
                    : i >= input.getString().indexOf("boldezhnik") && i < styles.size() - 1 ? PlayerMentions.menu("boldezhnik") : null;
            assertEquals(expected, styles.get(i).getClickEvent(), "character " + i);
        }
    }

    @Test
    void noPartialNamesOrUnknownMobs() {
        var input = Component.literal("AJoker98134 Joker98134_2 болdezhnik Яboldezhnik Скелет-крушитель");
        assertSame(input, PlayerMentions.decorate(input, PLAYERS::contains));
    }

    @Test
    void linksAndExistingCommandsAreNotHijacked() {
        for (var click : List.of(new ClickEvent(ClickEvent.Action.OPEN_URL, "https://example.org"),
                new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/f accept Joker98134"),
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp Joker98134"))) {
            var input = Component.literal("Joker98134").withStyle(style -> style.withClickEvent(click));
            assertEquals(click, characters(PlayerMentions.decorate(input, PLAYERS::contains)).getFirst().getClickEvent());
        }
    }

    @Test
    void keepsShiftInsertionAndReplacesVanillaTell() {
        var input = Component.literal("Joker98134").withStyle(style -> style.withInsertion("Joker98134")
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tell Joker98134 ")));
        var style = characters(PlayerMentions.decorate(input, PLAYERS::contains)).getFirst();
        assertEquals("Joker98134", style.getInsertion());
        assertEquals(PlayerMentions.menu("Joker98134"), style.getClickEvent());
    }

    @Test
    void detectsOnlyWholeStatusMessages() {
        assertEquals(new PlayerPresence.Status("Joker98134", false), PlayerPresence.parse(Component.literal("Joker98134 left the game")));
        assertEquals(new PlayerPresence.Status("boldezhnik", true),
                PlayerPresence.parse(Component.translatable("multiplayer.player.joined", Component.literal("boldezhnik"))));
        assertNull(PlayerPresence.parse(Component.literal("Joker98134 left the game. Alive: 2.")));
        assertNull(PlayerPresence.parse(Component.literal("Joker98134: boldezhnik joined the game")));
    }

    @Test
    void prefixKeepsColorsButNotTabSuffixOrActions() {
        var tab = Component.literal("[M").withStyle(ChatFormatting.GOLD).append(Component.literal("od] Joker98134 +1").withStyle(ChatFormatting.RED));
        var prefix = PlayerPresence.tabPrefix(tab, "Joker98134");
        assertEquals("[Mod] ", prefix.getString());
        for (boolean joined : List.of(false, true)) {
            var line = PlayerPresence.format("Joker98134", joined, prefix);
            var styles = characters(line);
            assertEquals("[Mod] Joker98134 " + (joined ? "joined" : "left"), line.getString());
            assertEquals(ChatFormatting.GOLD.getColor(), styles.getFirst().getColor().getValue());
            assertEquals(ChatFormatting.RED.getColor(), styles.get(2).getColor().getValue());
            assertEquals(ChatFormatting.WHITE.getColor(), styles.get(6).getColor().getValue());
            assertEquals(PlayerMentions.menu("Joker98134"), styles.get(6).getClickEvent());
            assertNull(styles.getLast().getClickEvent());
            assertEquals((joined ? ChatFormatting.GREEN : ChatFormatting.RED).getColor(), styles.getLast().getColor().getValue());
        }
    }
}
