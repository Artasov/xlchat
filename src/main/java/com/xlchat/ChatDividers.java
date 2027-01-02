package com.xlchat;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.SheetGlyphInfo;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/** Only the finance and duel frames opt in. Ordinary spaces and '=' stay in the text font. */
public final class ChatDividers implements GlyphProvider {
    static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath(Core.MODID, "dividers");
    public static final Style STYLE = Style.EMPTY.withFont(FONT).withColor(ChatFormatting.DARK_GRAY);
    private static final int SPACE = 0xA0;
    private static final IntSet CODES = IntSet.of(SPACE, '=');

    // Keep the exact advances used to size the two layouts. The tiny textures stretch
    // in GUI units, so these two glyphs work at every scale without rebuilding them.
    private final Bar continuous;
    private final Bar doubleBar;

    ChatDividers() {
        var text = new ChatGlyphs(1);
        continuous = new Bar(text.getGlyph(SPACE), false);
        doubleBar = new Bar(text.getGlyph('='), true);
    }

    @Override public IntSet getSupportedGlyphs() { return CODES; }
    @Override public GlyphInfo getGlyph(int code) {
        return code == SPACE ? continuous : code == '=' ? doubleBar : null;
    }

    private record Bar(GlyphInfo metrics, boolean split) implements GlyphInfo, SheetGlyphInfo {
        // DuelChatResultClient counts separators using Font.width("="), rounded up per glyph.
        @Override public float getAdvance() { return split ? (float) Math.ceil(metrics.getAdvance()) : metrics.getAdvance(); }
        @Override public float getBoldOffset() { return metrics.getBoldOffset(); }
        @Override public BakedGlyph bake(Function<SheetGlyphInfo, BakedGlyph> stitch) { return stitch.apply(this); }

        @Override public int getPixelWidth() { return 1; }
        @Override public int getPixelHeight() { return split ? 5 : 2; }
        @Override public float getOversample() { return 1; }
        @Override public float getLeft() { return split ? 0.75f : 0; }
        @Override public float getRight() { return getAdvance() - getLeft(); }
        @Override public float getTop() { return ChatFonts.LINE_CENTER - (split ? 1.875f : 1f); }
        @Override public float getBottom() { return ChatFonts.LINE_CENTER + (split ? 1.875f : 1f); }
        @Override public boolean isColored() { return true; }

        @Override
        public void upload(int x, int y) {
            // The two opaque bands reproduce the old grey face and darker lower edge
            // in a single draw. Only the gap between the two bars of '=' is clear.
            try (var image = new NativeImage(1, getPixelHeight(), false)) {
                for (int row = 0; row < getPixelHeight(); row++) {
                    image.setPixelRGBA(0, row, row == 2 ? 0 : row % 3 == 0 ? 0xFFFFFFFF : 0xFF404040);
                }
                image.upload(0, x, y, false);
            }
        }
    }
}
