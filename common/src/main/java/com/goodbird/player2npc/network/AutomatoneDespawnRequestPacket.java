//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.goodbird.player2npc.network;

import com.goodbird.player2npc.companion.CompanionManager;
import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public class AutomatoneDespawnRequestPacket {
    private final String templateId;

    private AutomatoneDespawnRequestPacket(String templateId) {
        this.templateId = templateId;
    }

    public AutomatoneDespawnRequestPacket(FriendlyByteBuf buf) {
        this.templateId = buf.readUtf();
    }

    public static RegistryFriendlyByteBuf create(RegistryAccess access, String templateId) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
        (new AutomatoneDespawnRequestPacket(templateId)).write(buf);
        return buf;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.templateId == null ? "" : this.templateId);
    }

    public static void handle(FriendlyByteBuf var4, NetworkManager.PacketContext var5) {
        // Despawn functionality removed - companions are now fully persistent entities in the world
        // They cannot be despawned, only killed or removed from the world like any other entity
        AutomatoneDespawnRequestPacket packet = new AutomatoneDespawnRequestPacket(var4);
        // Do nothing - despawn is no longer supported
    }
}
