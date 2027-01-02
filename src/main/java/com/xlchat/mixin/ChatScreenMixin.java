package com.xlchat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.xlchat.ChatFonts;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatScreen.class)
abstract class ChatScreenMixin {
    // EditBox and CommandSuggestions need identical metrics for the cursor and completion suffix.
    @ModifyExpressionValue(method = "init", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;fontFilterFishy:Lnet/minecraft/client/gui/Font;"))
    private Font xlchat$inputFont(Font original) {
        return ChatFonts.input();
    }

    @ModifyExpressionValue(method = "init", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/screens/ChatScreen;font:Lnet/minecraft/client/gui/Font;"))
    private Font xlchat$suggestionFont(Font original) {
        return ChatFonts.input();
    }
}
