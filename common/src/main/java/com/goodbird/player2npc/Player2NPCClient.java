//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.goodbird.player2npc;

import com.goodbird.player2npc.client.gui.AutomatoneInventoryScreen;
import com.goodbird.player2npc.client.gui.CharacterSelectionScreen;
import com.goodbird.player2npc.client.render.RenderAutomaton;
import com.goodbird.player2npc.client.util.ClientPersistence;
import com.goodbird.player2npc.network.AutomatonSpawnPacket;
import com.goodbird.player2npc.network.AutomatoneStatsResponsePacket;
import com.mojang.blaze3d.platform.InputConstants.Type;

import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import dev.architectury.registry.client.level.entity.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class Player2NPCClient {
    private static final Logger LOGGER = LogManager.getLogger();
    private static KeyMapping openCharacterScreenKeybind;

    public Player2NPCClient() {
    }

    public static void onInitializeClient() {
        EntityRendererRegistry.register(Player2NPC.AUTOMATONE, RenderAutomaton::new);

        LOGGER.info("[ClientInit] Registering S2C receiver spawnPacketId={}", Player2NPC.SPAWN_PACKET_ID);
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, Player2NPC.SPAWN_PACKET_ID,
                AutomatonSpawnPacket::handle);
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, Player2NPC.STATS_RESPONSE_PACKET_ID,
            AutomatoneStatsResponsePacket::handle);
        // https://www.glfw.org/docs/3.3/group__keys.html
        // 72 => H
        openCharacterScreenKeybind = new KeyMapping("key.player2npc.open_character_screen", Type.KEYSYM, 72,
                "category.player2npc.keys");
        KeyMappingRegistry.register(openCharacterScreenKeybind);
        ClientPlayerEvent.CLIENT_PLAYER_JOIN.register((player) -> {
            if (!ClientPersistence.isHintShown()) {
                player.sendSystemMessage(
                        Component.literal("Welcome to Player2NPC!"));
                player.sendSystemMessage(
                        Component.literal(
                    "To spawn a companion, press H."));
                player.sendSystemMessage(Component.literal(
                    "Offline commands: /npc list, /npc summon <id>, /npc wait <id>, /npc pe ..."));
                ClientPersistence.saveHintShown(true);
            }

        });
        ClientTickEvent.CLIENT_POST.register((client) -> {
            if (openCharacterScreenKeybind.consumeClick() && client.level != null) {
                LOGGER.info("[UI] Open menu key pressed. levelDim={} player={}", client.level.dimension().location(),
                        client.player == null ? "<null>" : client.player.getName().getString());
                client.setScreen(new CharacterSelectionScreen());
            }
        });
    }
}
