package com.goodbird.player2npc.mixins.impl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.player2.playerengine.player2api.manager.HeartbeatManager", remap = false)
public class DisablePlayerEngineHeartbeat {
    @Inject(method = "shouldHeartbeat", at = @At("HEAD"), cancellable = true)
    private static void player2npc_disableHeartbeat(String username, String clientId, CallbackInfoReturnable<Boolean> cir) {
        if (clientId == null) {
            return;
        }

        // Offline mode: prevent PlayerEngine from attempting any network auth/device flow.
        if ("player2npc".equals(clientId)) {
            cir.setReturnValue(false);
        }
    }
}
