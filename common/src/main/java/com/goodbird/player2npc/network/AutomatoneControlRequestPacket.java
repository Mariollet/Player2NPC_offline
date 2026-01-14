package com.goodbird.player2npc.network;

import com.goodbird.player2npc.companion.AutomatoneEntity;
import com.goodbird.player2npc.companion.CompanionManager;

import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class AutomatoneControlRequestPacket {
    public enum Control {
        IDLE,
        FOLLOW,
        WAIT,
        CANCEL_TASK;

        public static Control fromWire(String value) {
            if (value == null) {
                return null;
            }
            try {
                return Control.valueOf(value);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
    }

    private final String templateId;
    private final String control;
    private final BlockPos anchor;
    private final int radius;

    private AutomatoneControlRequestPacket(String templateId, String control, BlockPos anchor, int radius) {
        this.templateId = templateId;
        this.control = control;
        this.anchor = anchor;
        this.radius = radius;
    }

    public AutomatoneControlRequestPacket(FriendlyByteBuf buf) {
        this.templateId = buf.readUtf();
        this.control = buf.readUtf();
        this.anchor = buf.readBlockPos();
        this.radius = buf.readVarInt();
    }

    public static RegistryFriendlyByteBuf create(RegistryAccess access, String templateId, Control control, BlockPos anchor, int radius) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
        new AutomatoneControlRequestPacket(templateId, control == null ? "" : control.name(), anchor,
                radius).write(buf);
        return buf;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.templateId == null ? "" : this.templateId);
        buf.writeUtf(this.control == null ? "" : this.control);
        buf.writeBlockPos(this.anchor == null ? BlockPos.ZERO : this.anchor);
        buf.writeVarInt(this.radius);
    }

    public static void handle(FriendlyByteBuf buf, NetworkManager.PacketContext ctx) {
        AutomatoneControlRequestPacket packet = new AutomatoneControlRequestPacket(buf);
        ctx.queue(() -> {
            if (!(ctx.getPlayer() instanceof ServerPlayer player)) {
                return;
            }

            String templateId = packet.templateId;
            Control control = Control.fromWire(packet.control);
            BlockPos anchor = packet.anchor;
            int radius = packet.radius;

            if (templateId == null || templateId.isEmpty()) {
                player.sendSystemMessage(Component.literal("NPC control failed: empty templateId"));
                return;
            }
            if (control == null) {
                player.sendSystemMessage(Component.literal("NPC control failed: unknown control"));
                return;
            }

            AutomatoneEntity companion = CompanionManager.get(player).getActiveCompanion(templateId).orElse(null);
            if (companion == null) {
                player.sendSystemMessage(Component.literal(
                        "No active companion '" + templateId + "'. Use Summon first."));
                return;
            }

            if (companion.controller == null) {
                player.sendSystemMessage(Component.literal(
                        "Companion '" + templateId + "' has no controller."));
                return;
            }

            try {
                // Toujours resynchroniser l'owner avant d'exécuter une commande.
                companion.controller.setOwner(player);
                switch (control) {
                    case IDLE -> {
                        String idleCommand = null;
                        try {
                            idleCommand = companion.controller.getModSettings().getIdleCommand();
                        } catch (Exception ignored) {
                        }
                        if (idleCommand != null && !idleCommand.trim().isEmpty()) {
                            companion.controller.getCommandExecutor().executeWithPrefix(idleCommand.trim());
                        } else {
                            companion.controller.cancelUserTask();
                            companion.controller.stop();
                        }
                    }
                    case FOLLOW -> {
                        companion.controller.getCommandExecutor().executeWithPrefix("follow");
                    }
                    case WAIT -> {
                        companion.controller.cancelUserTask();
                        companion.controller.stop();
                    }
                    case CANCEL_TASK -> {
                        companion.controller.cancelUserTask();
                        companion.controller.stop();
                    }
                }
                player.sendSystemMessage(Component.literal("NPC '" + templateId + "': " + control.name()));
            } catch (Exception e) {
                player.sendSystemMessage(Component.literal(
                        "NPC control failed: " + e.getClass().getSimpleName() + ": " + e.getMessage()));
            }
        });
    }
}
