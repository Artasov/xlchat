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
    // At 4x GUI and 63% chat this is about 0.8 screen pixels per letter.
    private static final float TRACKING = 0.32f;
    private static final float EDGE_OPACITY = 0.60f;
    private static final Font TEXT = new Font("Segoe UI", Font.BOLD, 1).deriveFont(EM);
    private static final Font HEAVY = new Font("Segoe UI Black", Font.PLAIN, 1).deriveFont(EM);
    private static final Font SYMBOLS = new Font("Segoe UI Symbol", Font.PLAIN, 1).deriveFont(EM);
    // A single baseline for every weight. Use a flat capital, excluding accents,
    // descenders and the underscore in names, to center text against the avatar.
    private static final float HISTORY_BASE = ChatFonts.LINE_CENTER
            - (float) TEXT.createGlyphVector(CONTEXT, "H").getVisualBounds().getCenterY();
    private static final Alphabet ALPHABET = new Alphabet();

    private final Font rasterFont;
    private final Font rasterSymbols;
    private final float scale;
    private final float baseline;
    private final boolean heavy;

    ChatGlyphs(float scale) {
        this(scale, false);
    }

    ChatGlyphs(float scale, boolean heavy) {
        this(scale, heavy, true);
    }

    ChatGlyphs(float scale, boolean heavy, boolean history) {
        this.scale = scale;
        this.heavy = heavy;
        this.baseline = history ? HISTORY_BASE : 6.5f;
        rasterFont = (heavy ? HEAVY : TEXT).deriveFont(EM * scale);
        rasterSymbols = SYMBOLS.deriveFont(EM * scale);
    }

    static boolean contains(int code) {
        return code >= 0 && code < ALPHABET.widths.length && ALPHABET.widths[code] > 0;
    }

    static boolean hasHeavy(int code) {
        return contains(code) && ALPHABET.heavyWidths[code] > 0;
    }

    @Override
    public IntSet getSupportedGlyphs() {
        return ALPHABET.codes;
    }

    @Override
    public GlyphInfo getGlyph(int code) {
        if (!contains(code)) return null;
        boolean distinct = hasHeavy(code);
        float width = heavy && distinct ? ALPHABET.heavyWidths[code] : ALPHABET.widths[code];
        float emphasized = distinct ? ALPHABET.heavyWidths[code] : width + 0.22f;
        return new Letter((char) code, width, emphasized, ALPHABET.symbols[code] ? rasterSymbols : rasterFont, scale, baseline);
    }

    // Measure in GUI units once. A scale change replaces only the pixel masks, never
    // the advances used for already wrapped messages, cursor positions or clickable runs.
    private static final class Alphabet {
        final IntSet codes = new IntOpenHashSet();
        final float[] widths = new float[0x2800];
        final float[] heavyWidths = new float[widths.length];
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
                char[] chars = {(char) c};
                float width = font.createGlyphVector(CONTEXT, chars).getGlyphMetrics(0).getAdvanceX();
                if (width <= 0) continue;
                codes.add(c);
                boolean space = Character.isSpaceChar(c);
                widths[c] = width + (space ? 0 : TRACKING);
                if (!space && font == TEXT && HEAVY.canDisplay(c)) {
                    heavyWidths[c] = HEAVY.createGlyphVector(CONTEXT, chars).getGlyphMetrics(0).getAdvanceX() + TRACKING;
                }
                symbols[c] = font == SYMBOLS;
            }
        }
    }

    private record Letter(char code, float advance, float emphasized, Font font, float scale, float baseline) implements GlyphInfo {
        @Override public float getAdvance() { return advance; }
        @Override public float getAdvance(boolean bold) { return bold ? emphasized : advance; }
        @Override public float getBoldOffset() { return 0.22f; }

        @Override
        public BakedGlyph bake(Function<SheetGlyphInfo, BakedGlyph> stitch) {
            GlyphVector vector = font.createGlyphVector(CONTEXT, new char[]{code});
            Rectangle bounds = vector.getPixelBounds(CONTEXT, 0, 0);
            if (bounds.isEmpty()) return EmptyGlyph.INSTANCE;
            bounds.grow(1, 1);
            return stitch.apply(new Mask(vector, bounds, scale, baseline));
        }
    }

    // A centered one-pixel edge. Diagonal neighbours are farther away, so give
    // them less weight to keep rounded letters from acquiring square corners.
    static int outlinedPixel(byte[] pixels, int width, int x, int y) {
        int ink = pixels[y * width + x] & 255;
        if (ink == 255) return 0xFFFFFFFF;
        int height = pixels.length / width;
        float near = 0;
        for (int j = Math.max(0, y - 1); j <= Math.min(y + 1, height - 1); j++) {
            for (int i = Math.max(0, x - 1); i <= Math.min(x + 1, width - 1); i++) {
                float weight = i == x || j == y ? 1f : 0.7071f;
                near = Math.max(near, (pixels[j * width + i] & 255) * weight);
            }
        }
        int alpha = ink + Math.round(near * (255 - ink) * EDGE_OPACITY / 255);
        int white = alpha == 0 ? 0 : 255 * ink / alpha;
        return alpha << 24 | white * 0x010101;
    }

    private record Mask(GlyphVector vector, Rectangle bounds, float scale, float baseline) implements SheetGlyphInfo {
        @Override public int getPixelWidth() { return bounds.width; }
        @Override public int getPixelHeight() { return bounds.height; }
        @Override public float getOversample() { return scale; }
        @Override public float getLeft() { return bounds.x / scale; }
        @Override public float getTop() { return baseline + bounds.y / scale; }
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
                        image.setPixelRGBA(x, y, outlinedPixel(pixels, bounds.width, x, y));
                    }
                }
                image.upload(0, xOffset, yOffset, false);
            }
        }
    }
}
