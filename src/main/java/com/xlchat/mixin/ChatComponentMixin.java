package com.xlchat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.xlchat.ChatFonts;
import com.xlchat.InlineHeads;
import com.xlchat.PlayerMentions;
import com.xlchat.PlayerPresence;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    @ModifyExpressionValue(method = {"render", "addMessageToDisplayQueue", "getClickedComponentStyleAt", "getTagIconLeft"},
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;font:Lnet/minecraft/client/gui/Font;"),
            require = 5)
    private Font xlchat$historyFont(Font original) {
        return ChatFonts.history();
    }

    @ModifyReturnValue(method = "getLineHeight", at = @At("RETURN"))
    private int xlchat$leading(int height) {
        // Leave room for accents and descenders. Scrolling and click tests use this same value.
        return height + 2;
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Ljava/lang/Math;round(D)J"))
    private long xlchat$centerLine(long offset) {
        return offset - 1;
    }

    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), cancellable = true)
    private void xlchat$presence(Component message, CallbackInfo ci) {
        if (PlayerPresence.handle(message)) ci.cancel();
    }

    // Decorate the displayed copy only. Keep the original signature, tag and chat log.
    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At("HEAD"), argsOnly = true)
    private Component xlchat$mentions(Component message) {
        return PlayerMentions.decorate(message);
    }

    @ModifyArg(method = "addMessageToDisplayQueue", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/GuiMessage$Line;<init>(ILnet/minecraft/util/FormattedCharSequence;Lnet/minecraft/client/GuiMessageTag;Z)V"))
    private FormattedCharSequence xlchat$layoutHeads(FormattedCharSequence text) {
        return InlineHeads.layout(text);
    }

    @ModifyArg(method = "render", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)I",
            ordinal = 0))
    private FormattedCharSequence xlchat$renderHeads(Font font, FormattedCharSequence text, int x, int y, int color,
                                                    @Local(argsOnly = true) GuiGraphics graphics) {
        if (text instanceof InlineHeads heads) heads.render(graphics, x, y, color);
        return text;
    }
}
