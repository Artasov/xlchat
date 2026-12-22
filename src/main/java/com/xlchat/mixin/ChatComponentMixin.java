package com.xlchat.mixin;

import com.xlchat.PlayerMentions;
import com.xlchat.PlayerPresence;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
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
}
