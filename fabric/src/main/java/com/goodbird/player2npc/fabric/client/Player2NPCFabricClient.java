package com.goodbird.player2npc.fabric.client;

import com.goodbird.player2npc.Player2NPCClient;
import com.goodbird.player2npc.client.gui.AutomatoneInventoryScreen;
import com.goodbird.player2npc.menu.Player2NPCMenus;
import dev.architectury.registry.menu.MenuRegistry;
import net.fabricmc.api.ClientModInitializer;

public final class Player2NPCFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Player2NPCClient.onInitializeClient();
        // Fabric-side menu screen registration.
        MenuRegistry.registerScreenFactory(Player2NPCMenus.AUTOMATONE_INVENTORY.get(), AutomatoneInventoryScreen::new);
    }
}
