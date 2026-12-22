package com.xlchat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ChatMessagesTest {
    private static final Set<String> PLAYERS = Set.of("Joker98134", "boldezhnik");

    private static Component links(Component input) {
        return PlayerMentions.decorate(input, name -> PLAYERS.contains(name) ? Component.empty() : null, false, false);
    }

    private static Component ranked(Component input) {
        return PlayerMentions.decorate(input, name -> switch (name) {
            case "Joker98134" -> Component.literal("[Mod]").withStyle(ChatFormatting.GOLD);
            case "boldezhnik" -> Component.literal("[VIP] ").withStyle(ChatFormatting.AQUA);
            default -> null;
        }, true, true);
    }

    @Test
    void bothParticipantsGetOneFaceAndTheirOwnRank() {
        var line = ranked(Component.literal("Joker98134 был убит boldezhnik"));
        assertEquals("\u00a0[Mod]\u202fJoker98134 был убит \u00a0[VIP]\u202fboldezhnik", line.getString());
        var styles = characters(line);
        for (String player : PLAYERS) {
            int name = line.getString().indexOf(player);
            int head = line.getString().lastIndexOf('\u00a0', name);
            assertEquals(PlayerMentions.menu(player), styles.get(head).getClickEvent());
            assertEquals(PlayerMentions.menu(player), styles.get(name).getClickEvent());
            assertEquals(ChatFormatting.WHITE.getColor(), styles.get(name).getColor().getValue());
        }
    }

    @Test
    void mobDoesNotAcquireARankAndExistingRankIsNotRepeated() {
        assertEquals("\u00a0[VIP]\u202fboldezhnik был убит Скелет-крушитель",
                ranked(Component.literal("boldezhnik был убит Скелет-крушитель")).getString());
        assertEquals("[Mod] \u00a0Joker98134 погиб", ranked(Component.literal("[Mod] Joker98134 погиб")).getString());
    }

    @Test
    void rankKeepsItsGradientAndWrapsWithName() {
        var rank = Component.literal(" [G").withStyle(ChatFormatting.GREEN)
                .append(Component.literal("old VIP] ").withStyle(ChatFormatting.GOLD));
        var result = InlineHeads.rank(rank);
        assertEquals("[Gold\u202fVIP]\u202f", result.getString());
        assertEquals(ChatFormatting.GREEN.getColor(), characters(result).get(1).getColor().getValue());
        assertEquals(ChatFormatting.GOLD.getColor(), characters(result).get(2).getColor().getValue());
    }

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
        var result = links(input);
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
        assertSame(input, links(input));
    }

    @Test
    void linksAndExistingCommandsAreNotHijacked() {
        for (var click : List.of(new ClickEvent(ClickEvent.Action.OPEN_URL, "https://example.org"),
                new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/f accept Joker98134"),
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp Joker98134"))) {
            var input = Component.literal("Joker98134").withStyle(style -> style.withClickEvent(click));
            assertEquals(click, characters(links(input)).getFirst().getClickEvent());
        }
    }

    @Test
    void keepsShiftInsertionAndReplacesVanillaTell() {
        var input = Component.literal("Joker98134").withStyle(style -> style.withInsertion("Joker98134")
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tell Joker98134 ")));
        var style = characters(links(input)).getFirst();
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
            var line = PlayerPresence.format("Joker98134", joined, prefix, "ru_ru");
            var translation = assertInstanceOf(TranslatableContents.class, line.getContents());
            assertEquals(joined ? "xlchat.joined" : "xlchat.left", translation.getKey());
            var player = (Component) translation.getArgs()[0];
            var styles = characters(player);
            assertEquals("[Mod] Joker98134", player.getString());
            assertEquals(ChatFormatting.GOLD.getColor(), styles.getFirst().getColor().getValue());
            assertEquals(ChatFormatting.RED.getColor(), styles.get(2).getColor().getValue());
            assertEquals(ChatFormatting.WHITE.getColor(), styles.get(6).getColor().getValue());
            assertEquals(PlayerMentions.menu("Joker98134"), styles.get(6).getClickEvent());
            assertNull(line.getStyle().getClickEvent());
            assertEquals((joined ? ChatFormatting.GREEN : ChatFormatting.RED).getColor(), line.getStyle().getColor().getValue());
            var other = PlayerPresence.format("Joker98134", joined, prefix, "de_de");
            assertEquals(joined ? "multiplayer.player.joined" : "multiplayer.player.left",
                    ((TranslatableContents) other.getContents()).getKey());
        }
    }
}
