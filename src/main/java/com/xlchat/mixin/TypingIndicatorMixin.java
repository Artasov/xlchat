package com.xlchat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.xlchat.ChatFonts;
import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.corosus.watut.PlayerStatusManagerClient", remap = false)
abstract class TypingIndicatorMixin {
    @ModifyExpressionValue(method = "onGuiRender", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;font:Lnet/minecraft/client/gui/Font;"))
    private Font xlchat$typingFont(Font original) {
        return ChatFonts.input();
    }
}
