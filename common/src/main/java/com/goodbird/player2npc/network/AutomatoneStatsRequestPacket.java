package com.goodbird.player2npc.network;

import com.goodbird.player2npc.Player2NPC;
import com.goodbird.player2npc.companion.AutomatoneEntity;
import com.goodbird.player2npc.companion.CompanionManager;
import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class AutomatoneStatsRequestPacket {
    private static final Logger LOGGER = LogManager.getLogger();

    private final String templateId;

    private AutomatoneStatsRequestPacket(String templateId) {
        this.templateId = templateId;
    }

    public AutomatoneStatsRequestPacket(FriendlyByteBuf buf) {
        this.templateId = buf.readUtf();
    }

    public static RegistryFriendlyByteBuf create(RegistryAccess access, String templateId) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
        new AutomatoneStatsRequestPacket(templateId).write(buf);
        return buf;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.templateId == null ? "" : this.templateId);
    }

    public static void handle(FriendlyByteBuf buf, NetworkManager.PacketContext ctx) {
        AutomatoneStatsRequestPacket packet = new AutomatoneStatsRequestPacket(buf);
        ctx.queue(() -> {
            if (!(ctx.getPlayer() instanceof ServerPlayer player)) {
                return;
            }
            if (packet.templateId == null || packet.templateId.isBlank()) {
                return;
            }

            AutomatoneEntity companion = CompanionManager.get(player).getActiveCompanion(packet.templateId).orElse(null);
            boolean spawned = companion != null && companion.isAlive();

            float hp = 0.0F;
            float maxHp = 0.0F;
            int armor = 0;
            int food = -1;
            float saturation = 0.0F;
            ResourceLocation dimension = player.level().dimension().location();
            double x = 0.0;
            double y = 0.0;
            double z = 0.0;

            if (spawned) {
                try {
                    hp = companion.getHealth();
                    maxHp = companion.getMaxHealth();
                    armor = companion.getArmorValue();
                    if (companion.hungerManager != null) {
                        food = companion.hungerManager.getFoodLevel();
                        saturation = companion.hungerManager.getSaturationLevel();
                    }
                    dimension = companion.level().dimension().location();
                    x = companion.getX();
                    y = companion.getY();
                    z = companion.getZ();
                } catch (Exception e) {
                    LOGGER.debug("[NET][C2S] StatsRequest: failed reading stats templateId={} player={}",
                            packet.templateId, player.getName().getString(), e);
                }
            }

            NetworkManager.sendToPlayer(player, Player2NPC.STATS_RESPONSE_PACKET_ID,
                    AutomatoneStatsResponsePacket.create(player.level().registryAccess(), packet.templateId, spawned, hp, maxHp,
                            armor, food, saturation, dimension, x, y, z));
        });
    }
}
