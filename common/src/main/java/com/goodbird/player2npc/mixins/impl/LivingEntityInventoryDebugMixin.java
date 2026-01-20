package com.goodbird.player2npc.mixins.impl;

import com.goodbird.player2npc.companion.AutomatoneEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import net.minecraft.core.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ensures defensive copying of ItemStack objects when setting items in AutomatoneEntity inventory.
 * 
 * PlayerEngine's LivingEntityInventory stores ItemStack references directly. Many container transfer 
 * paths mutate the same ItemStack instance after calling setItem, which could silently corrupt the 
 * NPC inventory. This mixin forces a defensive copy specifically for AutomatoneEntity instances.
 */
@Mixin(targets = "com.player2.playerengine.automaton.api.entity.LivingEntityInventory", remap = false)
public class LivingEntityInventoryDebugMixin {
    private static final Logger LOGGER = LogManager.getLogger("Player2NPC/InvDebug");

    @Shadow public LivingEntity player;

    /**
     * Forces a defensive copy of ItemStack when setting items in AutomatoneEntity inventory
     * to prevent external mutations from corrupting the inventory state.
     */
    @Redirect(method = "setItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;"), require = 0)
    private Object player2npc_defensiveCopySet(NonNullList<ItemStack> list, int index, Object stackObj) {
        ItemStack stack = (ItemStack) stackObj;
        if (this.player instanceof AutomatoneEntity) {
            if (stack != null && !stack.isEmpty()) {
                stack = stack.copy(); // Defensive copy for NPCs
            }
        }
        return list.set(index, stack);
    }

    @Inject(method = "setChanged", at = @At("HEAD"), require = 0)
    private void player2npc_onSetChanged(CallbackInfo ci) {
        // No-op: intentionally quiet to avoid log spam.
    }
}

