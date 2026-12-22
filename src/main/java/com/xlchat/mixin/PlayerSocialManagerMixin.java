package com.xlchat.mixin;

import com.xlchat.PlayerPresence;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(PlayerSocialManager.class)
abstract class PlayerSocialManagerMixin {
    // The next step in handlePlayerInfoRemove removes this profile from the connection.
    @Inject(method = "removePlayer", at = @At("HEAD"))
    private void xlchat$rememberPlayer(UUID id, CallbackInfo ci) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) PlayerPresence.remember(connection.getPlayerInfo(id));
    }
}
