package com.goodbird.player2npc.network;

import com.goodbird.player2npc.client.util.ClientNpcStatsCache;
import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public class AutomatoneStatsResponsePacket {
    private final String templateId;
    private final boolean spawned;
    private final float health;
    private final float maxHealth;
    private final int armor;
    private final int food;
    private final float saturation;
    private final ResourceLocation dimension;
    private final double x;
    private final double y;
    private final double z;

    private AutomatoneStatsResponsePacket(String templateId, boolean spawned, float health, float maxHealth, int armor, int food,
                                         float saturation, ResourceLocation dimension, double x, double y, double z) {
        this.templateId = templateId;
        this.spawned = spawned;
        this.health = health;
        this.maxHealth = maxHealth;
        this.armor = armor;
        this.food = food;
        this.saturation = saturation;
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public AutomatoneStatsResponsePacket(RegistryFriendlyByteBuf buf) {
        this.templateId = buf.readUtf();
        this.spawned = buf.readBoolean();
        this.health = buf.readFloat();
        this.maxHealth = buf.readFloat();
        this.armor = buf.readVarInt();
        this.food = buf.readVarInt();
        this.saturation = buf.readFloat();
        this.dimension = buf.readResourceLocation();
        this.x = buf.readDouble();
        this.y = buf.readDouble();
        this.z = buf.readDouble();
    }

    public static RegistryFriendlyByteBuf create(RegistryAccess access, String templateId, boolean spawned, float health, float maxHealth,
                                                int armor, int food, float saturation, ResourceLocation dimension,
                                                double x, double y, double z) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
        new AutomatoneStatsResponsePacket(templateId, spawned, health, maxHealth, armor, food, saturation, dimension, x, y, z).write(buf);
        return buf;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.templateId == null ? "" : this.templateId);
        buf.writeBoolean(this.spawned);
        buf.writeFloat(this.health);
        buf.writeFloat(this.maxHealth);
        buf.writeVarInt(this.armor);
        buf.writeVarInt(this.food);
        buf.writeFloat(this.saturation);
        buf.writeResourceLocation(this.dimension == null ? ResourceLocation.withDefaultNamespace("overworld") : this.dimension);
        buf.writeDouble(this.x);
        buf.writeDouble(this.y);
        buf.writeDouble(this.z);
    }

    @Environment(EnvType.CLIENT)
    public static void handle(RegistryFriendlyByteBuf buf, NetworkManager.PacketContext ctx) {
        AutomatoneStatsResponsePacket packet = new AutomatoneStatsResponsePacket(buf);
        ctx.queue(() -> {
            ClientNpcStatsCache.put(new ClientNpcStatsCache.StatsSnapshot(
                    packet.templateId,
                    packet.spawned,
                    packet.health,
                    packet.maxHealth,
                    packet.armor,
                    packet.food,
                    packet.saturation,
                    packet.dimension,
                    packet.x,
                    packet.y,
                    packet.z,
                    System.currentTimeMillis()
            ));
        });
    }
}
