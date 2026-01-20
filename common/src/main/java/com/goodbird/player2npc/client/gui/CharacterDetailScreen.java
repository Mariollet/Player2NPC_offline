//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.goodbird.player2npc.client.gui;

import com.goodbird.player2npc.Player2NPC;
import com.goodbird.player2npc.client.util.SkinManager;
import com.goodbird.player2npc.companion.AutomatoneEntity;
import com.goodbird.player2npc.companion.CompanionManager;
import com.goodbird.player2npc.network.AutomatoneDespawnRequestPacket;
import com.goodbird.player2npc.network.AutomatoneControlRequestPacket;
import com.goodbird.player2npc.network.AutomatoneSpawnRequestPacket;
import com.goodbird.player2npc.network.AutomatoneStatsRequestPacket;
import com.goodbird.player2npc.template.NpcTemplate;
import com.goodbird.player2npc.client.util.ClientNpcStatsCache;
import java.util.Objects;
import java.util.function.Consumer;

import dev.architectury.networking.NetworkManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class CharacterDetailScreen extends Screen {
    private static final Logger LOGGER = LogManager.getLogger();
    private final Screen parent;
    private final NpcTemplate template;
    private int statsPollCooldownTicks = 0;

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int headSize;

    public CharacterDetailScreen(Screen parent, NpcTemplate template) {
        super(Component.nullToEmpty("Companion Details"));
        this.parent = parent;
        this.template = template;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    protected void init() {
        super.init();

        // Centered "card" panel to avoid overlap at small resolutions.
        int margin = 14;
        int pad = 14;
        this.panelW = Math.min(380, this.width - margin * 2);
        this.panelH = Math.min(260, this.height - margin * 2);
        this.panelX = (this.width - this.panelW) / 2;
        this.panelY = (this.height - this.panelH) / 2;

        int buttonH = 20;
        int gap = 8;
        int btnW = (this.panelW - pad * 3) / 2;
        int leftX = this.panelX + pad;
        int rightX = this.panelX + pad * 2 + btnW;
        int buttonsBottomY = this.panelY + this.panelH - pad;
        int row2Y = buttonsBottomY - buttonH;
        int row1Y = row2Y - gap - buttonH;
        int backY = row1Y - gap - buttonH;

        // Head size adapts to available vertical space above the buttons.
        int contentTop = this.panelY + pad + 18;
        int contentBottom = backY - gap;
        int contentH = Math.max(0, contentBottom - contentTop);
        this.headSize = Math.max(48, Math.min(96, contentH - 40));

        this.addRenderableWidget(Button.builder(Component.nullToEmpty("Summon"), (button) -> {
            LOGGER.info("[UI] Summon click templateId={} levelNull={} playerNull={}", this.template.id(),
                    (Minecraft.getInstance().level == null), (Minecraft.getInstance().player == null));

            if (this.trySendServerCommand("npc summon " + this.template.id())) {
                LOGGER.info("[UI] Summon via command ok templateId={}", this.template.id());
            } else {

            boolean ranIntegrated = this.tryRunOnIntegratedServer((serverPlayer) -> {
                LOGGER.info("[UI] Summon using integrated server direct call templateId={}", this.template.id());
                CompanionManager.get(serverPlayer).ensureCompanionExists(this.template.id());
            });
            LOGGER.info("[UI] Summon integratedFallback={}", ranIntegrated);

            if (!ranIntegrated) {
                LOGGER.info("[UI] Summon using C2S packet templateId={}", this.template.id());
                NetworkManager.sendToServer(Player2NPC.SPAWN_REQUEST_PACKET_ID, AutomatoneSpawnRequestPacket
                        .create(Minecraft.getInstance().level.registryAccess(), this.template.id()));
            }
            }
            if (this.minecraft != null) {
                this.minecraft.setScreen((Screen)null);
            }

        }).bounds(leftX, row2Y, btnW, buttonH).build());
        this.addRenderableWidget(Button.builder(Component.nullToEmpty("Despawn"), (button) -> {
            LOGGER.info("[UI] Despawn click templateId={} levelNull={} playerNull={}", this.template.id(),
                    (Minecraft.getInstance().level == null), (Minecraft.getInstance().player == null));

            if (this.trySendServerCommand("npc despawn " + this.template.id())) {
                LOGGER.info("[UI] Despawn via command ok templateId={}", this.template.id());
            } else {

            boolean ranIntegrated = this.tryRunOnIntegratedServer((serverPlayer) -> {
                LOGGER.info("[UI] Despawn using integrated server direct call templateId={}", this.template.id());
                // Despawn functionality removed - companions are now fully persistent entities
                // CompanionManager.get(serverPlayer).dismissCompanion(this.template.id());
            });
            LOGGER.info("[UI] Despawn integratedFallback={}", ranIntegrated);

            if (!ranIntegrated) {
                LOGGER.info("[UI] Despawn using C2S packet templateId={}", this.template.id());
                NetworkManager.sendToServer(Player2NPC.DESPAWN_REQUEST_PACKET_ID, AutomatoneDespawnRequestPacket
                        .create(Minecraft.getInstance().level.registryAccess(), this.template.id()));
            }
            }
            if (this.minecraft != null) {
                this.minecraft.setScreen((Screen)null);
            }

        }).bounds(leftX, row1Y, btnW, buttonH).build());

        // Actions offline (via packets -> server -> controller)
        this.addRenderableWidget(Button.builder(Component.nullToEmpty("Follow"),
            (button) -> this.sendNpcControl(AutomatoneControlRequestPacket.Control.FOLLOW, 0))
            .bounds(rightX, row1Y, btnW, buttonH).build());
        this.addRenderableWidget(Button.builder(Component.nullToEmpty("Wait"),
            (button) -> this.sendNpcControl(AutomatoneControlRequestPacket.Control.WAIT, 0))
            .bounds(rightX, row2Y, btnW, buttonH).build());

        this.addRenderableWidget(Button.builder(Component.nullToEmpty("Back"), (button) -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(this.parent);
            }

        }).bounds(leftX, backY, this.panelW - pad * 2, buttonH).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.minecraft == null || this.minecraft.level == null) {
            return;
        }

        if (this.statsPollCooldownTicks > 0) {
            this.statsPollCooldownTicks--;
            return;
        }

        this.statsPollCooldownTicks = 20;
        try {
            NetworkManager.sendToServer(Player2NPC.STATS_REQUEST_PACKET_ID,
                    AutomatoneStatsRequestPacket.create(this.minecraft.level.registryAccess(), this.template.id()));
        } catch (Exception e) {
            LOGGER.debug("[UI] stats request failed templateId={}", this.template.id(), e);
        }
    }

    private void sendNpcControl(AutomatoneControlRequestPacket.Control control, int idleRadius) {
        if (this.minecraft == null || this.minecraft.level == null || this.minecraft.player == null) {
            return;
        }

        // Priorité: commande serveur (fonctionne en solo et multi, et évite les soucis de packets/threads).
        String id = this.template.id();
        switch (control) {
            case FOLLOW -> {
                if (this.trySendServerCommand("npc follow " + id)) {
                    return;
                }
            }
            case WAIT -> {
                if (this.trySendServerCommand("npc wait " + id)) {
                    return;
                }
            }
            default -> {
            }
        }

        NetworkManager.sendToServer(Player2NPC.CONTROL_REQUEST_PACKET_ID,
                AutomatoneControlRequestPacket.create(this.minecraft.level.registryAccess(), this.template.id(), control,
                        this.minecraft.player.blockPosition(), idleRadius));
    }

    private boolean tryRunOnIntegratedServer(Consumer<ServerPlayer> action) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            LOGGER.info("[UI] Integrated server fallback unavailable: client.player is null");
            return false;
        }
        MinecraftServer server = client.getSingleplayerServer();
        if (server == null) {
            LOGGER.info("[UI] Integrated server fallback unavailable: singleplayerServer is null (multiplayer?)");
            return false;
        }

        server.execute(() -> {
            LOGGER.info("[UI] Integrated server fallback executing action (thread={})", Thread.currentThread().getName());
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(client.player.getUUID());
            if (serverPlayer == null) {
                LOGGER.warn("[UI] Integrated server player not found uuid={}", client.player.getUUID());
                return;
            }
            try {
                action.accept(serverPlayer);
            } catch (Exception e) {
                LOGGER.error("[UI] Integrated server action failed", e);
            }
        });
        return true;
    }

    private boolean trySendServerCommand(String command) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return false;
        }
        ClientPacketListener connection = client.player.connection;
        if (connection == null) {
            return false;
        }
        try {
            connection.sendCommand(command);
            return true;
        } catch (Exception e) {
            LOGGER.warn("[UI] sendCommand failed: {}", command, e);
            return false;
        }
    }

    private AutomatoneEntity findActiveCompanionClientSide() {
        if (this.minecraft == null || this.minecraft.level == null || this.minecraft.player == null) {
            return null;
        }

        AABB search = this.minecraft.player.getBoundingBox().inflate(128.0);
        AutomatoneEntity best = null;
        double bestDist = Double.MAX_VALUE;

        for (AutomatoneEntity entity : this.minecraft.level.getEntitiesOfClass(AutomatoneEntity.class, search)) {
            if (!entity.isAlive()) {
                continue;
            }
            if (!this.template.id().equals(entity.getTemplateId())) {
                continue;
            }
            double dist = entity.distanceToSqr(this.minecraft.player);
            if (dist < bestDist) {
                bestDist = dist;
                best = entity;
            }
        }
        return best;
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // Avoid the vanilla screen background blur (user requested no "flou").
        graphics.fill(0, 0, this.width, this.height, 0xB0000000);

        // Panel background + border.
        int bg = 0xB0101010;
        int border = 0xFF3A3A3A;
        graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, bg);
        graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + 1, border);
        graphics.fill(this.panelX, this.panelY + this.panelH - 1, this.panelX + this.panelW, this.panelY + this.panelH, border);
        graphics.fill(this.panelX, this.panelY, this.panelX + 1, this.panelY + this.panelH, border);
        graphics.fill(this.panelX + this.panelW - 1, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, border);

        int pad = 14;
        int titleY = this.panelY + pad;
        graphics.drawCenteredString(this.font, this.template.name(), this.width / 2, titleY, 0xFFFFFFFF);

        // Head + info.
        int headX = this.panelX + pad;
        int headY = this.panelY + pad + 18;
        ResourceLocation skinId = SkinManager.getSkinIdentifier(this.template);
        SkinManager.renderSkinHead(graphics, headX, headY, this.headSize, skinId);

        int infoX = headX + this.headSize + 12;
        int infoY = headY + 2;

        // Status + stats (prefer server snapshot for hunger/armor; fallback to client entity if needed)
        var snapshot = ClientNpcStatsCache.get(this.template.id());
        AutomatoneEntity companion = this.findActiveCompanionClientSide();
        boolean hasFresh = snapshot != null && snapshot.isFresh(5000L);
        boolean spawned = hasFresh ? snapshot.spawned() : (companion != null);

        graphics.drawString(this.font,
                "Status: " + (spawned ? "Spawned" : "Not spawned"),
                infoX, infoY, spawned ? 0xFF88FF88 : 0xFFAAAAAA, false);
        infoY += 12;

        if (spawned) {
            float hp = hasFresh ? snapshot.health() : (companion == null ? 0.0F : companion.getHealth());
            float maxHp = hasFresh ? snapshot.maxHealth() : (companion == null ? 0.0F : companion.getMaxHealth());
            int armor = hasFresh ? snapshot.armor() : (companion == null ? 0 : companion.getArmorValue());

            graphics.drawString(this.font, "HP: " + Mth.floor(hp) + "/" + Mth.floor(maxHp), infoX, infoY, 0xFFE0E0E0, false);
            infoY += 12;
            graphics.drawString(this.font, "Armor: " + armor, infoX, infoY, 0xFFE0E0E0, false);
            infoY += 12;

            if (hasFresh && snapshot.food() >= 0) {
                graphics.drawString(this.font,
                        "Hunger: " + snapshot.food() + " | Sat: " + Mth.floor(snapshot.saturation()),
                        infoX, infoY, 0xFFE0E0E0, false);
            } else {
                graphics.drawString(this.font, "Hunger: …", infoX, infoY, 0xFFAAAAAA, false);
            }
            infoY += 12;

            if (hasFresh && snapshot.dimension() != null && this.minecraft != null && this.minecraft.level != null && this.minecraft.player != null) {
                ResourceKey<Level> dim = this.minecraft.level.dimension();
                boolean sameDim = dim.location().equals(snapshot.dimension());
                if (sameDim) {
                    double dx = snapshot.x() - this.minecraft.player.getX();
                    double dy = snapshot.y() - this.minecraft.player.getY();
                    double dz = snapshot.z() - this.minecraft.player.getZ();
                    int distance = Mth.floor((float) Math.sqrt(dx * dx + dy * dy + dz * dz));
                    graphics.drawString(this.font, "Dist: " + distance + "m", infoX, infoY, 0xFFAAAAAA, false);
                } else {
                    graphics.drawString(this.font, "Dist: other dimension", infoX, infoY, 0xFFAAAAAA, false);
                }
            }
        }

        // Description under head, wrapped to panel width.
        int descX = this.panelX + pad;
        int descY = headY + this.headSize + 10;
        int descW = this.panelW - pad * 2;

        // Keep description above the button block.
        int buttonBlockTop = this.panelY + this.panelH - pad - 20 - 8 - 20 - 8 - 20;

        for (FormattedText line : this.font.getSplitter().splitLines(this.template.description(), descW, Style.EMPTY)) {
            if (descY > buttonBlockTop) {
                break;
            }
            graphics.drawString(this.font, line.getString(), descX, descY, 0xFFB0B0B0, false);
            Objects.requireNonNull(this.font);
            descY += 9 + 2;
        }

        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // IMPORTANT: Screen.render(...) always calls renderBackground(...).
        // The default implementation triggers the blurred world shader (GameRenderer.processBlurEffect).
        // We draw our own dim overlay in render(), so keep this empty.
    }
}
