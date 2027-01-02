package com.xlchat;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphProvider;
import com.xlchat.mixin.FontAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Set;

/** Chat-local fonts. Keep Minecraft's text splitter, render batches and style/click handling. */
public final class ChatFonts {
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

    private static final class Surface {
        private final String key;
        private final Font font;
        private float scale;
        private Face face;

        Surface(String key, boolean filter) {
            this.key = key;
            this.font = new Font(this::resolve, filter);
        }

        Font at(double factor) {
            float next = (float) Math.clamp(Minecraft.getInstance().getWindow().getGuiScale() * factor, 1, 6);
            if (next != scale) {
                if (face != null) face.close();
                face = null;
                scale = next;
            }
            return font;
        }

        private FontSet resolve(ResourceLocation location) {
            if (!Style.DEFAULT_FONT.equals(location)) return vanilla(location);
            if (face == null) face = new Face(id(key), scale);
            return face;
        }
    }

    private static final class Face extends FontSet {
        private final ChatGlyphs glyphs;

        Face(ResourceLocation name, float scale) {
            super(Minecraft.getInstance().getTextureManager(), name);
            glyphs = new ChatGlyphs(scale);
            reload(List.of(new GlyphProvider.Conditional(glyphs, FontOption.Filter.ALWAYS_PASS)), Set.of());
        }

        // Resolve the fallback dynamically so F3+T, font options and server resource packs
        // cannot leave cached glyphs pointing at a closed vanilla atlas.
        @Override
        public GlyphInfo getGlyphInfo(int code, boolean filter) {
            return glyphs.contains(code) ? super.getGlyphInfo(code, filter)
                    : vanilla(Style.DEFAULT_FONT).getGlyphInfo(code, filter);
        }

        @Override
        public BakedGlyph getGlyph(int code) {
            return glyphs.contains(code) ? super.getGlyph(code) : vanilla(Style.DEFAULT_FONT).getGlyph(code);
        }
    }
}
