package com.xlchat;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphProvider;
import com.xlchat.mixin.FontAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Set;

/** Chat-local fonts. Keep Minecraft's text splitter, render batches and style/click handling. */
public final class ChatFonts {
    // History lines start nine units above their bottom and are eleven units tall.
    public static final float LINE_CENTER = 9f - 11f / 2;
    static final ResourceLocation HEAVY = id("heavy");
    private static final Surface HISTORY = new Surface("history", false);
    private static final Surface INPUT = new Surface("input", true);
    private static final Surface MENU = new Surface("menu", false);

    private ChatFonts() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Core.MODID, path);
    }

    public static Font history() {
        var mc = Minecraft.getInstance();
        // Some mods enqueue a notification on a worker. Creating a font atlas requires GL.
        return mc.isSameThread() ? HISTORY.at(mc.gui.getChat().getScale()) : mc.font;
    }

    public static Font input() {
        return INPUT.at(1);
    }

    static Font menu(double scale) {
        return MENU.at(scale);
    }

    private static FontSet vanilla(ResourceLocation id) {
        return ((FontAccess) Minecraft.getInstance().font).xlchat$fontSet(id);
    }

    // Select the heavier face only on the way to the drawing sink. Click/hover data,
    // custom icon fonts and the original bold styles in chat history stay untouched.
    static final class Weights implements FormattedCharSink {
        private final FormattedCharSink output;
        private Style previous;
        private Style heavy;

        Weights(FormattedCharSink output) {
            this.output = output;
        }

        @Override
        public boolean accept(int index, Style style, int code) {
            if (style.isBold() && Style.DEFAULT_FONT.equals(style.getFont()) && ChatGlyphs.hasHeavy(code)) {
                if (style != previous) {
                    previous = style;
                    heavy = style.withFont(HEAVY).withBold(false);
                }
                style = heavy;
            }
            return output.accept(index, style, code);
        }
    }

    private static final class Surface {
        private final String key;
        private final Font font;
        private float scale;
        private Face face;
        private Face heavy;
        private FontSet dividers;

        Surface(String key, boolean filter) {
            this.key = key;
            this.font = new Font(this::resolve, filter) {
                // The atlas already has a translucent edge. Skip the offset shadow pass,
                // but keep Font's extra unit in the return value for EditBox's cursor.
                @Override
                public int drawInBatch(FormattedCharSequence text, float x, float y, int color, boolean shadow,
                                       Matrix4f pose, MultiBufferSource buffers, DisplayMode mode, int background, int light) {
                    return super.drawInBatch(sink -> text.accept(new Weights(sink)), x, y, color, false, pose,
                            buffers, mode, background, light) + (shadow ? 1 : 0);
                }

                @Override
                public int drawInBatch(String text, float x, float y, int color, boolean shadow, Matrix4f pose,
                                       MultiBufferSource buffers, DisplayMode mode, int background, int light, boolean bidi) {
                    if (text.indexOf('§') < 0) {
                        return super.drawInBatch(text, x, y, color, false, pose, buffers, mode, background, light, bidi)
                                + (shadow ? 1 : 0);
                    }
                    String ordered = bidi ? bidirectionalShaping(text) : text;
                    return drawInBatch(sink -> StringDecomposer.iterateFormatted(ordered, Style.EMPTY, sink),
                            x, y, color, shadow, pose, buffers, mode, background, light);
                }
            };
        }

        Font at(double factor) {
            float next = (float) Math.clamp(Minecraft.getInstance().getWindow().getGuiScale() * factor, 1, 6);
            if (next != scale) {
                if (face != null) face.close();
                if (heavy != null) heavy.close();
                face = heavy = null;
                scale = next;
            }
            return font;
        }

        private FontSet resolve(ResourceLocation location) {
            if (ChatDividers.FONT.equals(location)) {
                if (dividers == null) {
                    dividers = new FontSet(Minecraft.getInstance().getTextureManager(), id(key + "/dividers"));
                    dividers.reload(List.of(new GlyphProvider.Conditional(new ChatDividers(), FontOption.Filter.ALWAYS_PASS)), Set.of());
                }
                return dividers;
            }
            if (HEAVY.equals(location)) {
                if (heavy == null) heavy = new Face(id(key + "/heavy"), new ChatGlyphs(scale, true, this == HISTORY));
                return heavy;
            }
            if (!Style.DEFAULT_FONT.equals(location)) return vanilla(location);
            if (face == null) face = new Face(id(key), new ChatGlyphs(scale, false, this == HISTORY));
            return face;
        }
    }

    private static final class Face extends FontSet {
        Face(ResourceLocation name, ChatGlyphs glyphs) {
            super(Minecraft.getInstance().getTextureManager(), name);
            reload(List.of(new GlyphProvider.Conditional(glyphs, FontOption.Filter.ALWAYS_PASS)), Set.of());
        }

        // Resolve the fallback dynamically so F3+T, font options and server resource packs
        // cannot leave cached glyphs pointing at a closed vanilla atlas.
        @Override
        public GlyphInfo getGlyphInfo(int code, boolean filter) {
            return ChatGlyphs.contains(code) ? super.getGlyphInfo(code, filter)
                    : vanilla(Style.DEFAULT_FONT).getGlyphInfo(code, filter);
        }

        @Override
        public BakedGlyph getGlyph(int code) {
            return ChatGlyphs.contains(code) ? super.getGlyph(code) : vanilla(Style.DEFAULT_FONT).getGlyph(code);
        }
    }
}
