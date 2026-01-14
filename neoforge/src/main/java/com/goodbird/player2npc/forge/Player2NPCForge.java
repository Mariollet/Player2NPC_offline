package com.goodbird.player2npc.forge;

import com.goodbird.player2npc.Player2NPCClient;
import com.goodbird.player2npc.client.gui.AutomatoneInventoryScreen;
import com.goodbird.player2npc.menu.Player2NPCMenus;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;

import com.goodbird.player2npc.Player2NPC;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(Player2NPC.MOD_ID)
public final class Player2NPCForge {
    private static final Logger LOGGER = LogManager.getLogger();

    public Player2NPCForge(IEventBus modEventBus, ModContainer modContainer) {
        // Submit our event bus to let Architectury API register our content on the right time.
        //FMLJavaModLoadingContext.get().getModEventBus().addListener(this::setup);
        //FMLJavaModLoadingContext.get().getModEventBus().addListener(this::clientSetup);
        Player2NPC.onInitialize();
        if (Platform.getEnvironment() == Env.CLIENT) {
            Player2NPCClient.onInitializeClient();

            // NeoForge expects menu screens to be registered via its dedicated client event.
            // If this mapping isn't present, the client will warn: "Failed to create screen for menu type".
            modEventBus.addListener((RegisterMenuScreensEvent event) -> {
                event.register(Player2NPCMenus.AUTOMATONE_INVENTORY.get(), AutomatoneInventoryScreen::new);
                LOGGER.info("[ClientInit] Registered MenuScreen for {}", Player2NPC.id("automatone_inventory"));
            });
        }
    }

//    private void setup(final FMLCommonSetupEvent event) {
//
//    }

//    private void clientSetup(final FMLClientSetupEvent event) {
//
//    }
}
