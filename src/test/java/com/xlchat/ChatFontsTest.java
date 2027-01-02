package com.xlchat;

import net.minecraft.ChatFormatting;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ChatFontsTest {
    private static List<Style> styles(FormattedText message) {
        var styles = new ArrayList<Style>();
        message.visit((style, text) -> {
            if (!text.isEmpty()) styles.add(style);
            return Optional.empty();
        }, Style.EMPTY);
        return styles;
    }

    @Test
    void namesKeepGradientInsertionAndClickWithoutChangingOriginalOrInlineHead() {
        Style linked = Style.EMPTY.withClickEvent(PlayerMentions.menu("Frost_42"))
                .withInsertion("Frost_42").withItalic(true);
        var original = Component.empty().append(InlineHeads.space("Frost_42"))
                .append(Component.literal("Frost").setStyle(linked.withColor(ChatFormatting.AQUA)))
                .append(Component.literal("_42").setStyle(linked.withColor(ChatFormatting.BLUE)))
                .append(Component.literal(" › ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal("сайт").withStyle(s -> s.withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, "https://example.org"))));
        var before = styles(original);
        var result = PlayerMentions.decorate(original, n -> Component.empty(), false, false);
        var after = styles(result);
        assertEquals(original.getString(), result.getString());
        assertEquals(before, styles(original));
        assertEquals(before, after);
    }

    @Test
    void duelLettersAndDividerUseScaledMasksWhileSpacersAndAvatarsStayInGame() {
        for (float scale : new float[]{1.26f, 2.52f, 4}) {
            var glyphs = new ChatGlyphs(scale);
            assertFalse(glyphs.contains(0xe100));
            assertFalse(glyphs.contains(0xe101));
            for (int code : "Победа=5".codePoints().toArray()) {
                var glyph = glyphs.getGlyph(code);
                assertNotNull(glyph);
                boolean[] baked = {false};
                glyph.bake(mask -> {
                    assertEquals(scale, mask.getOversample());
                    assertTrue(mask.isColored());
                    assertTrue(mask.getPixelWidth() > 2 && mask.getPixelHeight() > 2);
                    assertTrue(mask.getRight() > mask.getLeft());
                    assertTrue(mask.getBottom() > mask.getTop());
                    baked[0] = true;
                    return null;
                });
                assertTrue(baked[0]);
            }
        }
    }

    @Test
    void wrappingAndClicksUseTheSameNameWidthsAtAllScales() {
        var click = PlayerMentions.menu("Mira");
        var name = Component.literal("Mira").withStyle(s -> s.withClickEvent(click));
        var line = Component.empty().append("Привет ").append(name).append(" идём вместе");
        for (float scale : new float[]{1, 1.26f, 2.5211267f, 4}) {
            var glyphs = new ChatGlyphs(scale);
            var splitter = new StringSplitter((code, style) ->
                    glyphs.getGlyph(code).getAdvance(style.isBold()));
            int start = (int) Math.ceil(splitter.stringWidth("Привет "));
            int end = (int) Math.ceil(splitter.stringWidth("Привет ") + splitter.stringWidth(name));
            assertNull(splitter.componentStyleAtWidth(line, start - 1).getClickEvent());
            assertEquals(click, splitter.componentStyleAtWidth(line, start).getClickEvent());
            assertEquals(click, splitter.componentStyleAtWidth(line, end - 1).getClickEvent());
            assertNull(splitter.componentStyleAtWidth(line, end).getClickEvent());
            var lines = splitter.splitLines(line, end, Style.EMPTY);
            assertEquals("Привет Mira", lines.getFirst().getString());
            assertEquals(click, splitter.componentStyleAtWidth(lines.getFirst(), start).getClickEvent());
        }
    }

    @Test
    void widthsAreIndependentOfRasterScaleAndMissingSymbolsFallBack() {
        var base = new ChatGlyphs(1f);
        var scaled = new ChatGlyphs(2.5211267f);
        for (int code : "Ждём ещё №42, Frost_42! «ёж» — +250 € ♥ ⚔ → ★".codePoints().toArray()) {
            assertTrue(base.contains(code), "missing code " + code);
            for (boolean bold : List.of(false, true)) {
                assertEquals(base.getGlyph(code).getAdvance(bold), scaled.getGlyph(code).getAdvance(bold));
            }
        }
        assertTrue(base.getGlyph('Ш').getAdvance() > base.getGlyph('i').getAdvance());
        for (int code : new int[]{0, '\n', 0xe101, 0xf011, 0x1F600, '漢'}) {
            assertFalse(scaled.contains(code));
            assertNull(scaled.getGlyph(code));
        }
    }
}
