package com.goodbird.player2npc.network;

import com.goodbird.player2npc.companion.CompanionManager;
import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class AutomatoneSpawnRequestPacket {
   private static final Logger LOGGER = LogManager.getLogger();
    private final String templateId;

    private AutomatoneSpawnRequestPacket(String templateId) {
        this.templateId = templateId;
    }

    public AutomatoneSpawnRequestPacket(FriendlyByteBuf buf) {
        this.templateId = buf.readUtf();
    }

    public static RegistryFriendlyByteBuf create(RegistryAccess access, String templateId) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
        new AutomatoneSpawnRequestPacket(templateId).write(buf);
        return buf;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.templateId == null ? "" : this.templateId);
    }

    public static void handle(FriendlyByteBuf var4, NetworkManager.PacketContext var5) {
        AutomatoneSpawnRequestPacket packet = new AutomatoneSpawnRequestPacket(var4);
        String playerName = var5.getPlayer() == null ? "<null>" : var5.getPlayer().getName().getString();
        LOGGER.info("[NET][C2S] SpawnRequest received templateId={} player={} thread={}", packet.templateId, playerName,
                Thread.currentThread().getName());

        if (packet.templateId != null && !packet.templateId.isEmpty()) {
            var5.queue(() -> {
                try {
                    LOGGER.info("[NET][C2S] SpawnRequest queued run templateId={} player={} thread={} level={} serverNull={}",
                            packet.templateId, playerName, Thread.currentThread().getName(),
                            var5.getPlayer() == null ? "<null>" : var5.getPlayer().level().dimension().location(),
                            (var5.getPlayer() == null || var5.getPlayer().getServer() == null));
                    CompanionManager.get((ServerPlayer) var5.getPlayer()).ensureCompanionExists(packet.templateId);
                    LOGGER.info("[NET][C2S] SpawnRequest done templateId={} player={}", packet.templateId, playerName);
                } catch (Exception e) {
                    LOGGER.error("[NET][C2S] SpawnRequest failed templateId={} player={}", packet.templateId, playerName,
                            e);
                }
            });
        } else {
            LOGGER.warn("[NET][C2S] SpawnRequest ignored (empty templateId) player={}", playerName);
        }
    }
}
