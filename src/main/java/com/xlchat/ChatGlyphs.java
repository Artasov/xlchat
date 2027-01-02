package com.xlchat;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.SheetGlyphInfo;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EmptyGlyph;

import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.function.Function;

/** Only a glyph's first draw rasterizes it into a Minecraft atlas. */
final class ChatGlyphs implements GlyphProvider {
    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
    private static final float EM = 9.5f;
    private static final float BASE = 6.5f;
    private static final Font TEXT = new Font("Segoe UI Semibold", Font.PLAIN, 1).deriveFont(EM);
    private static final Font SYMBOLS = new Font("Segoe UI Symbol", Font.PLAIN, 1).deriveFont(EM);
    private static final Alphabet ALPHABET = new Alphabet();

    private final Font rasterFont;
    private final Font rasterSymbols;
    private final float scale;

    ChatGlyphs(float scale) {
        this.scale = scale;
        rasterFont = TEXT.deriveFont(EM * scale);
        rasterSymbols = SYMBOLS.deriveFont(EM * scale);
    }

    boolean contains(int code) {
        return code >= 0 && code < ALPHABET.widths.length && ALPHABET.widths[code] > 0;
    }

    @Override
    public IntSet getSupportedGlyphs() {
        return ALPHABET.codes;
    }

    @Override
    public GlyphInfo getGlyph(int code) {
        if (!contains(code)) return null;
        return new Letter((char) code, ALPHABET.widths[code], ALPHABET.symbols[code] ? rasterSymbols : rasterFont, scale);
    }

    // Measure in GUI units once. A scale change replaces only the pixel masks, never
    // the advances used for already wrapped messages, cursor positions or clickable runs.
    private static final class Alphabet {
        final IntSet codes = new IntOpenHashSet();
        final float[] widths = new float[0x2800];
        final boolean[] symbols = new boolean[widths.length];

        Alphabet() {
            add(0x20, 0x7e);
            add(0xa0, 0x24f);
            add(0x370, 0x52f);
            add(0x2000, 0x200a);
            add(0x2010, 0x2027);
            add(0x202f, 0x203b);
            add(0x20a0, 0x20bf);
            add(0x2116, 0x2116);
            add(0x2122, 0x2122);
            add(0x2190, 0x21ff);
            add(0x25a0, 0x27bf);
        }

        private void add(int first, int last) {
            for (int c = first; c <= last; c++) {
                Font font = TEXT.canDisplay(c) ? TEXT : SYMBOLS;
                if (font == SYMBOLS && !SYMBOLS.canDisplay(c)) continue;
                float width = font.createGlyphVector(CONTEXT, new char[]{(char) c}).getGlyphMetrics(0).getAdvanceX();
                if (width <= 0) continue;
                codes.add(c);
                widths[c] = width;
                symbols[c] = font == SYMBOLS;
            }
        }
    }

    private record Letter(char code, float advance, Font font, float scale) implements GlyphInfo {
        @Override public float getAdvance() { return advance; }
        @Override public float getBoldOffset() { return 0.22f; }
        @Override public float getShadowOffset() { return Math.max(0.48f, 1 / scale); }

        @Override
        public BakedGlyph bake(Function<SheetGlyphInfo, BakedGlyph> stitch) {
            GlyphVector vector = font.createGlyphVector(CONTEXT, new char[]{code});
            Rectangle bounds = vector.getPixelBounds(CONTEXT, 0, 0);
            if (bounds.isEmpty()) return EmptyGlyph.INSTANCE;
            bounds.grow(1, 1);
            return stitch.apply(new Mask(vector, bounds, scale));
        }
    }

    private record Mask(GlyphVector vector, Rectangle bounds, float scale) implements SheetGlyphInfo {
        @Override public int getPixelWidth() { return bounds.width; }
        @Override public int getPixelHeight() { return bounds.height; }
        @Override public float getOversample() { return scale; }
        @Override public float getLeft() { return bounds.x / scale; }
        @Override public float getTop() { return BASE + bounds.y / scale; }
        @Override public boolean isColored() { return true; }

        @Override
        public void upload(int xOffset, int yOffset) {
            var mask = new BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_BYTE_GRAY);
            var graphics = mask.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                graphics.setColor(Color.WHITE);
                graphics.drawGlyphVector(vector, -bounds.x, -bounds.y);
            } finally {
                graphics.dispose();
            }
            byte[] pixels = ((DataBufferByte) mask.getRaster().getDataBuffer()).getData();
            // Bake a soft, one-screen-pixel dark edge once. Minecraft tints the white
            // foreground as usual; no extra text passes or per-frame outlines are needed.
            try (var image = new NativeImage(bounds.width, bounds.height, false)) {
                for (int y = 0; y < bounds.height; y++) {
                    for (int x = 0; x < bounds.width; x++) {
                        int ink = pixels[y * bounds.width + x] & 255;
                        int near = 0;
                        for (int j = Math.max(0, y - 1); j <= Math.min(y + 1, bounds.height - 1); j++) {
                            for (int i = Math.max(0, x - 1); i <= Math.min(x + 1, bounds.width - 1); i++) {
                                near = Math.max(near, pixels[j * bounds.width + i] & 255);
                            }
                        }
                        int alpha = ink + Math.round(near * (255 - ink) * 0.48f / 255);
                        int white = alpha == 0 ? 0 : 255 * ink / alpha;
                        image.setPixelRGBA(x, y, alpha << 24 | white * 0x010101);
                    }
                }
                image.upload(0, xOffset, yOffset, false);
            }
        }
    }
}
