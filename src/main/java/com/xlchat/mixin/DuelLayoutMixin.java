package com.xlchat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.xlchat.ChatDividers;
import com.xlchat.ChatFonts;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Size the two columns and their divider before core inserts fixed pixel spacers. */
@Pseudo
@Mixin(targets = "org.xlmine.core.minigames.DuelChatResultClient", remap = false)
abstract class DuelLayoutMixin {
    @ModifyExpressionValue(method = "onDuelResult", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;font:Lnet/minecraft/client/gui/Font;"))
    private static Font xlchat$measureDuel(Font original) {
        return ChatFonts.history();
    }

    @ModifyExpressionValue(method = "layout", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/MutableComponent;withStyle(Lnet/minecraft/ChatFormatting;)Lnet/minecraft/network/chat/MutableComponent;"))
    private static MutableComponent xlchat$duelDivider(MutableComponent divider) {
        return divider.withStyle(ChatDividers.STYLE);
    }
}
