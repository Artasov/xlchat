package com.xlchat;

import net.minecraft.ChatFormatting;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringDecomposer;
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
    void edgeIsTranslucentCenteredAndLimitedToOneScreenPixel() {
        byte[] mask = new byte[25];
        mask[12] = (byte) 255;
        for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 5; x++) {
                int dx = Math.abs(x - 2);
                int dy = Math.abs(y - 2);
                int pixel = ChatGlyphs.outlinedPixel(mask, 5, x, y);
                if (dx == 0 && dy == 0) assertEquals(0xFFFFFFFF, pixel);
                else if (dx > 1 || dy > 1) assertEquals(0, pixel);
                else if (dx == dy) assertEquals(108 << 24, pixel);
                else assertEquals(153 << 24, pixel);
            }
        }
    }

    @Test
    void antialiasingPreservesForegroundCoverageWithTranslucentEdge() {
        byte[] mask = {(byte) 255, 0};
        for (int coverage = 0; coverage <= 255; coverage++) {
            mask[1] = (byte) coverage;
            int pixel = ChatGlyphs.outlinedPixel(mask, 2, 1, 0);
            int alpha = pixel >>> 24;
            assertEquals(coverage, alpha * (pixel & 255) / 255f, 1f);
            assertEquals(coverage + (255 - coverage) * 0.60f, alpha, 0.51f);
        }
    }

    @Test
    void historyCapitalsShareTheRowCenterWithoutMovingInputOrChangingWidths() {
        for (float scale : new float[]{1.26f, 2, 2.5211267f, 3, 4, 6}) {
            for (boolean bold : List.of(false, true)) {
                var history = new ChatGlyphs(scale, bold, true);
                var input = new ChatGlyphs(scale, bold, false);
                for (int c : "HН".codePoints().toArray()) {
                    assertEquals(input.getGlyph(c).getAdvance(), history.getGlyph(c).getAdvance());
                    history.getGlyph(c).bake(mask -> {
                        float center = (mask.getTop() + mask.getBottom()) / 2;
                        assertEquals(ChatFonts.LINE_CENTER, center, 0.6f / scale);
                        input.getGlyph(c).bake(other -> {
                            assertEquals(6.5f, other.getBottom() - 1 / scale, 0.001f);
                            assertEquals(other.getPixelHeight(), mask.getPixelHeight());
                            assertEquals(other.getPixelWidth(), mask.getPixelWidth());
                            return null;
                        });
                        return null;
                    });
                }
            }
        }
    }

    @Test
    void dividersKeepTheWidthsUsedForFinanceAndDuelLayoutAtEveryScale() {
        var bars = new ChatDividers();
        assertNull(bars.getGlyph('П'));
        assertNull(bars.getGlyph(' '));
        assertEquals(ChatDividers.FONT, ChatDividers.STYLE.getFont());
        assertFalse(ChatDividers.STYLE.isStrikethrough());
        var line = bars.getGlyph(0xA0);
        var pair = bars.getGlyph('=');
        for (float scale : new float[]{1, 1.26f, 2.52f, 4, 6}) {
            var text = new ChatGlyphs(scale);
            assertEquals((float) Math.ceil(text.getGlyph('=').getAdvance()), pair.getAdvance());
            for (boolean bold : List.of(false, true)) {
                assertEquals(text.getGlyph(0xA0).getAdvance(bold), line.getAdvance(bold));
            }
        }
        line.bake(mask -> {
            assertEquals(ChatFonts.LINE_CENTER, (mask.getBottom() + mask.getTop()) / 2);
            assertEquals(0f, mask.getLeft());
            assertEquals(line.getAdvance(), mask.getRight());
            assertEquals(2f, mask.getBottom() - mask.getTop());
            return null;
        });
        pair.bake(mask -> {
            assertEquals(ChatFonts.LINE_CENTER, (mask.getBottom() + mask.getTop()) / 2);
            assertTrue(mask.getLeft() > 0);
            assertEquals(pair.getAdvance() - mask.getLeft(), mask.getRight());
            assertEquals(5, mask.getPixelHeight());
            return null;
        });
    }

    @Test
    void duelLettersAndTypedEqualsUseScaledMasksWhileSpacersAndAvatarsStayInGame() {
        for (float scale : new float[]{1.26f, 2.52f, 4}) {
            var glyphs = new ChatGlyphs(scale);
            assertFalse(ChatGlyphs.contains(0xe100));
            assertFalse(ChatGlyphs.contains(0xe101));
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
        var name = Component.literal("Mira").withStyle(s -> s.withClickEvent(click).withBold(true));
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
            assertTrue(ChatGlyphs.contains(code), "missing code " + code);
            for (boolean bold : List.of(false, true)) {
                assertEquals(base.getGlyph(code).getAdvance(bold), scaled.getGlyph(code).getAdvance(bold));
            }
        }
        assertTrue(base.getGlyph('Ш').getAdvance() > base.getGlyph('i').getAdvance());
        for (int code : new int[]{0, '\n', 0xe101, 0xf011, 0x1F600, '漢'}) {
            assertFalse(ChatGlyphs.contains(code));
            assertNull(scaled.getGlyph(code));
        }
    }

    @Test
    void heavierFaceMatchesLayoutAndPreservesLinkColorItalicAndOriginalStyle() {
        Style name = Style.EMPTY.withBold(true).withItalic(true).withColor(0xA5FFDB)
                .withClickEvent(PlayerMentions.menu("Frost_42")).withInsertion("Frost_42");
        var normal = new ChatGlyphs(2.52f);
        var heavy = new ChatGlyphs(2.52f, true);
        var drawn = new ArrayList<Style>();
        var render = new ChatFonts.Weights((i, style, code) -> {
            drawn.add(style);
            assertEquals(normal.getGlyph(code).getAdvance(true), heavy.getGlyph(code).getAdvance(false));
            return true;
        });
        StringDecomposer.iterateFormatted("Ёжик_Frost42", name, render);
        assertEquals(12, drawn.size());
        assertTrue(name.isBold());
        assertEquals(Style.DEFAULT_FONT, name.getFont());
        var expected = name.withFont(ChatFonts.HEAVY).withBold(false);
        assertTrue(drawn.stream().allMatch(expected::equals));
        assertSame(drawn.getFirst(), drawn.getLast());
        assertNotEquals(normal.getGlyph('М').getAdvance(), normal.getGlyph('М').getAdvance(true));
    }

    @Test
    void legacyBoldResetAndSpecialGlyphsDoNotLeakWeight() {
        var styles = new ArrayList<Style>();
        var render = new ChatFonts.Weights((index, style, code) -> styles.add(style));
        StringDecomposer.iterateFormatted("а§lб§rв", Style.EMPTY, render);
        assertEquals(Style.DEFAULT_FONT, styles.getFirst().getFont());
        assertEquals(ChatFonts.HEAVY, styles.get(1).getFont());
        assertEquals(Style.EMPTY, styles.get(2));
        var custom = Style.EMPTY.withBold(true).withFont(ResourceLocation.fromNamespaceAndPath("xlchat", "head"));
        render.accept(0, custom, 'A');
        assertSame(custom, styles.getLast());
        var bold = Style.EMPTY.withBold(true);
        for (int code : new int[]{0xA0, 0xE100, 0xF011, 0x1F600, '漢'}) {
            render.accept(0, bold, code);
            assertSame(bold, styles.getLast());
        }
    }
}
