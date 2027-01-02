package com.xlchat.mixin;

import com.xlchat.ChatFonts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Core draws an 8-unit square without the extra shadow row used by Chat Heads. */
@Pseudo
@Mixin(targets = "org.xlmine.core.minigames.DuelChatAvatarRenderer", remap = false)
abstract class DuelAvatarMixin {
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private static float xlchat$centerAvatar(float y) {
        return y + ChatFonts.LINE_CENTER - 4f;
    }
}
