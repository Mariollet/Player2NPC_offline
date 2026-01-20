//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.goodbird.player2npc;

import com.goodbird.player2npc.commands.NpcCommands;
import com.goodbird.player2npc.companion.AutomatoneEntity;
import com.goodbird.player2npc.companion.CompanionManager;
import com.goodbird.player2npc.mixins.IEntityPersistentData;
import com.goodbird.player2npc.template.NpcTemplateRegistry;
import com.goodbird.player2npc.network.AutomatoneControlRequestPacket;
import com.goodbird.player2npc.network.AutomatoneDespawnRequestPacket;
import com.goodbird.player2npc.network.AutomatoneSpawnRequestPacket;
import com.goodbird.player2npc.network.AutomatoneStatsRequestPacket;
import com.player2.playerengine.player2api.manager.HeartbeatManager;
import com.player2.playerengine.PlayerEngineController;
import com.goodbird.player2npc.menu.Player2NPCMenus;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import org.apache.logging.log4j.Level;
import dev.architectury.registry.level.entity.EntityAttributeRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Zombie;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.UUID;

public class Player2NPC {
    private static final Logger LOGGER = LogManager.getLogger();
    public static final String MOD_ID = "player2npc";
    private static long serverPostTickCounter = 0L;
    // PlayerEngineController.staticServerTick(server) only runs PlayerEngine conversation/TTS tick:
    // it calls ConversationManager.injectOnTick(server) (see bytecode). This can block the server thread
    // during/after reload (network/TTS/LLM pipeline). We disable it by default for a stable world.
    // Opt-in if needed for debugging:
    //   -Dplayer2npc.enablePlayerEngineStaticTick=true
    private static final boolean ENABLE_PLAYERENGINE_STATIC_TICK = Boolean.getBoolean("player2npc.enablePlayerEngineStaticTick");
    // Hard reset mode: delete all AutomatoneEntity on server start and clear companion mappings.
    // This is the "nuclear" stability option the user requested.
    private static final boolean RESET_NPCS_ON_LOAD = Boolean.parseBoolean(System.getProperty("player2npc.resetNpcsOnLoad", "true"));
    private static boolean didResetNpcsThisServer = false;
    // In reset mode, auto-resummon a fresh companion after each reload (user request).
    private static final boolean AUTO_RESUMMON_ON_RESET = Boolean.parseBoolean(System.getProperty("player2npc.autoResummonOnReset", "true"));
    // Default faster spawn after reload (~0.25s). Still retried if server/player isn't ready yet.
    private static final int AUTO_RESUMMON_DELAY_TICKS = Integer.getInteger("player2npc.autoResummonDelayTicks", 5);
    private static final String AUTO_RESUMMON_TEMPLATE_ID = System.getProperty("player2npc.autoResummonTemplateId", "");
    private static final Map<UUID, AutoResummonJob> autoResummonJobs = new ConcurrentHashMap<>();

    private static final class AutoResummonJob {
        public int ticksLeft;
        public int attempts;
        public final String templateId;

        private AutoResummonJob(int ticksLeft, String templateId) {
            this.ticksLeft = ticksLeft;
            this.templateId = templateId;
            this.attempts = 0;
        }
    }

    public static boolean isResetNpcsOnLoad() {
        return RESET_NPCS_ON_LOAD;
    }
    public static final ResourceLocation SPAWN_PACKET_ID = ResourceLocation.fromNamespaceAndPath("player2npc", "spawn_automatone");
    public static final ResourceLocation SPAWN_REQUEST_PACKET_ID = ResourceLocation.fromNamespaceAndPath("player2npc", "request_spawn_automatone");
    public static final ResourceLocation DESPAWN_REQUEST_PACKET_ID = ResourceLocation.fromNamespaceAndPath("player2npc", "request_despawn_automatone");
    public static final ResourceLocation CONTROL_REQUEST_PACKET_ID = ResourceLocation.fromNamespaceAndPath("player2npc", "request_control_automatone");
    public static final ResourceLocation STATS_REQUEST_PACKET_ID = ResourceLocation.fromNamespaceAndPath("player2npc", "request_stats_automatone");
    public static final ResourceLocation STATS_RESPONSE_PACKET_ID = ResourceLocation.fromNamespaceAndPath("player2npc", "stats_automatone");

    public Player2NPC() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("player2npc", path);
    }

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(MOD_ID, Registries.ENTITY_TYPE);
    public static RegistrySupplier<EntityType<AutomatoneEntity>> AUTOMATONE = ENTITY_TYPES.register(id("aicompanion"), () -> {
        LOGGER.info("REGISTER");
        EntityType<AutomatoneEntity> AUTOMATONE = EntityType.Builder.<AutomatoneEntity>of(AutomatoneEntity::new, MobCategory.CREATURE).sized(EntityType.PLAYER.getWidth(), EntityType.PLAYER.getHeight()).clientTrackingRange(64).updateInterval(1).build(id("aicompanion").toString());
        LOGGER.info("CREATE");
        return AUTOMATONE;
    });

    public static void onInitialize() {
        LOGGER.info("INIT");

        // PlayerEngine can emit extremely chatty DEBUG logs (pathfinding planning, etc.).
        // This can cause severe I/O stutter (TPS collapse) that looks like a "freeze" after reload.
        // We force PlayerEngine loggers to INFO by default. Opt-in to keep DEBUG via:
        //   -Dplayer2npc.keepPlayerEngineDebugLogs=true
        try {
            if (!Boolean.getBoolean("player2npc.keepPlayerEngineDebugLogs")) {
                Class<?> configurator = Class.forName("org.apache.logging.log4j.core.config.Configurator");
                // Configurator.setLevel(String loggerName, Level level)
                var setLevel = configurator.getMethod("setLevel", String.class, Level.class);
                setLevel.invoke(null, "PlayerEngine", Level.INFO);
                setLevel.invoke(null, "com.player2.playerengine", Level.INFO);
                LOGGER.info("[Player2NPC] Forced PlayerEngine log level to INFO (set -Dplayer2npc.keepPlayerEngineDebugLogs=true to keep DEBUG)");
            }
        } catch (Throwable t) {
            // Non-fatal: if log4j-core isn't available or API changes, we just skip.
            LOGGER.debug("[Player2NPC] Could not adjust PlayerEngine log level", t);
        }

        ENTITY_TYPES.register();
        Player2NPCMenus.init();
        EntityAttributeRegistry.register(AUTOMATONE, Zombie::createAttributes);
        LOGGER.info("Registering network receivers: spawnReq={}, despawnReq={}, ctrlReq={}, statsReq={}",
            SPAWN_REQUEST_PACKET_ID, DESPAWN_REQUEST_PACKET_ID, CONTROL_REQUEST_PACKET_ID, STATS_REQUEST_PACKET_ID);
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, SPAWN_REQUEST_PACKET_ID, AutomatoneSpawnRequestPacket::handle);
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, DESPAWN_REQUEST_PACKET_ID, AutomatoneDespawnRequestPacket::handle);
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, CONTROL_REQUEST_PACKET_ID, AutomatoneControlRequestPacket::handle);
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, STATS_REQUEST_PACKET_ID, AutomatoneStatsRequestPacket::handle);
        NpcCommands.register();
        PlayerEvent.PLAYER_JOIN.register((player) -> {
            LOGGER.info("[Player2NPC] PLAYER_JOIN event for player: {}", player.getName().getString());
            if (RESET_NPCS_ON_LOAD && player instanceof ServerPlayer sp) {
                // Clear companion mapping so old UUIDs don't get re-used after we delete NPC entities.
                try {
                    var tag = ((IEntityPersistentData) sp).getPersistentData();
                    tag.remove("companions");
                    tag.remove("despawnedCompanions");
                    // Keep "companionStates" (last known pos + mode) so reset-on-load auto-respawn can restore it.
                    LOGGER.info("[Player2NPC] RESET_NPCS_ON_LOAD: cleared companion persistent data for player {}", sp.getName().getString());
                } catch (Exception e) {
                    LOGGER.warn("[Player2NPC] RESET_NPCS_ON_LOAD: failed to clear companion persistent data", e);
                }
                // Drop cached manager so it reloads empty state.
                CompanionManager.remove(sp);
                // Auto-resummon a fresh companion after reload (delayed a bit for stability).
                if (AUTO_RESUMMON_ON_RESET) {
                    String templateId = AUTO_RESUMMON_TEMPLATE_ID;
                    if (templateId == null || templateId.isEmpty()) {
                        try {
                            templateId = NpcTemplateRegistry.getOrDefault(null).id();
                        } catch (Exception ignored) {
                            templateId = "budy";
                        }
                    }
                    autoResummonJobs.put(sp.getUUID(), new AutoResummonJob(AUTO_RESUMMON_DELAY_TICKS, templateId));
                    LOGGER.info("[Player2NPC] RESET_NPCS_ON_LOAD: scheduled auto-resummon templateId={} for player {} in {} ticks",
                            templateId, sp.getName().getString(), AUTO_RESUMMON_DELAY_TICKS);
                }
                return;
            }
            // NOTE: Companions are now loaded automatically by Minecraft from world save
            // We only need to restore companions that were despawned (in _despawnedCompanionData)
            // The restoration will happen in serverTick() once the world is fully loaded
            if (player instanceof ServerPlayer serverPlayer) {
                try {
                    // Just mark that we need to check for companions, but don't restore yet
                    // The serverTick() will handle restoration when the world is ready
                    CompanionManager.get(serverPlayer).summonAllCompanionsAsync();
                    LOGGER.info("[Player2NPC] Marked companions for restoration check for player: {}", serverPlayer.getName().getString());
                } catch (Exception e) {
                    LOGGER.error("[Player2NPC] Error in PLAYER_JOIN handler", e);
                }
            }
        });
        PlayerEvent.PLAYER_QUIT.register((player) -> {
            // Flush lightweight companionStates on logout (user preference: save on quit, not every X seconds).
            if (player instanceof ServerPlayer sp) {
                try {
                    CompanionManager.get(sp).saveCompanionStatesToNbtNow();
                } catch (Exception ignored) {
                }
                // Keep companions in-world on logout for persistence; just drop the cache.
                CompanionManager.remove(sp);
            } else {
                CompanionManager.remove(player);
            }
        });
        // Register staticServerTick with logging to verify it's being called and covers all controllers
        TickEvent.SERVER_POST.register((server) -> {
            serverPostTickCounter++;

            // One-time hard reset: delete all loaded AutomatoneEntity as soon as the server ticks.
            // This avoids any reload-time controller creation / ticking that can stall the server.
            if (RESET_NPCS_ON_LOAD && !didResetNpcsThisServer) {
                didResetNpcsThisServer = true;
                int removed = 0;
                try {
                    for (var level : server.getAllLevels()) {
                        var list = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(AutomatoneEntity.class), (a) -> true);
                        for (AutomatoneEntity a : list) {
                            try {
                                a.remove(net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                                removed++;
                            } catch (Exception ignored) {
                            }
                        }
                    }
                } catch (Exception e) {
                    LOGGER.warn("[Player2NPC] RESET_NPCS_ON_LOAD: error while removing AutomatoneEntity", e);
                }
                LOGGER.info("[Player2NPC] RESET_NPCS_ON_LOAD: removed {} AutomatoneEntity from loaded worlds", removed);
            }

            // Process auto-resummon jobs (reset mode).
            if (RESET_NPCS_ON_LOAD && AUTO_RESUMMON_ON_RESET && !autoResummonJobs.isEmpty()) {
                try {
                    var it = autoResummonJobs.entrySet().iterator();
                    while (it.hasNext()) {
                        var entry = it.next();
                        UUID playerId = entry.getKey();
                        AutoResummonJob job = entry.getValue();

                        if (job.ticksLeft > 0) {
                            job.ticksLeft--;
                            continue;
                        }

                        ServerPlayer target = null;
                        try {
                            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                                if (p != null && playerId.equals(p.getUUID())) {
                                    target = p;
                                    break;
                                }
                            }
                        } catch (Exception ignored) {
                        }

                        if (target == null) {
                            it.remove();
                            continue;
                        }

                        try {
                            CompanionManager.get(target).ensureCompanionExists(job.templateId);
                            LOGGER.info("[Player2NPC] RESET_NPCS_ON_LOAD: auto-resummon OK templateId={} player={}",
                                    job.templateId, target.getName().getString());
                            it.remove();
                        } catch (Exception e) {
                            job.attempts++;
                            if (job.attempts >= 10) {
                                LOGGER.warn("[Player2NPC] RESET_NPCS_ON_LOAD: auto-resummon FAILED templateId={} player={} (giving up)",
                                        job.templateId, target.getName().getString(), e);
                                it.remove();
                            } else {
                                job.ticksLeft = 20; // retry after ~1s
                                LOGGER.warn("[Player2NPC] RESET_NPCS_ON_LOAD: auto-resummon retry {}/10 in 20 ticks templateId={} player={}",
                                        job.attempts, job.templateId, target.getName().getString());
                            }
                        }
                    }
                } catch (Exception e) {
                    LOGGER.warn("[Player2NPC] RESET_NPCS_ON_LOAD: error processing auto-resummon jobs", e);
                }
            }

            try {
                if (ENABLE_PLAYERENGINE_STATIC_TICK) {
                    // IMPORTANT: Do NOT log every tick (can cause severe I/O stutter and make the world appear "frozen").
                    if ((serverPostTickCounter % 200L) == 0L) {
                        LOGGER.debug("[Player2NPC] PlayerEngine staticServerTick() enabled (conversation/TTS tick)");
                    }
                    PlayerEngineController.staticServerTick(server);
                } else {
                    // Keep a breadcrumb in logs (once) so it’s obvious why PlayerEngine static tick is not running.
                    if (serverPostTickCounter == 1L) {
                        LOGGER.info("[Player2NPC] PlayerEngine staticServerTick() is DISABLED for stability. Enable with -Dplayer2npc.enablePlayerEngineStaticTick=true");
                    }
                }
            } catch (Exception e) {
                LOGGER.error("[Player2NPC] Error in staticServerTick()", e);
            }

            // Tick AutomatoneEntity controllers explicitly so commands (follow/wait/...) actually run.
            // We do this in SERVER_POST (after the main world tick) because calling controller.serverTick()
            // inside entity.tick() has historically caused freezes during/after reload.
            try {
                // Throttle to reduce load and risk.
                if ((serverPostTickCounter % 2L) != 0L) {
                    return;
                }

                int ticked = 0;
                for (var level : server.getAllLevels()) {
                    // Iterate loaded AutomatoneEntity instances in the level
                    for (AutomatoneEntity automatone : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(AutomatoneEntity.class), (a) -> true)) {
                        if (!automatone.isAlive() || automatone.isRemoved()) {
                            continue;
                        }
                        if (automatone.controller == null || automatone.controller.getOwner() == null) {
                            continue;
                        }
                        if (automatone.controller.isPaused() || automatone.controller.isStopping) {
                            continue;
                        }
                        if (!level.hasChunkAt(automatone.blockPosition())) {
                            continue;
                        }
                        try {
                            // Prevent PlayerEngine from doing blocking HTTP heartbeats on the server thread.
                            // PlayerEngineController.serverTick() calls Player2APIService.trySendHeartbeat(), which can perform HTTP.
                            // We keep the heartbeat "recent" so HeartbeatManager.shouldHeartbeat() returns false.
                            try {
                                HeartbeatManager.storeHeartbeatTime(automatone.controller.getOwnerUsername(), AutomatoneEntity.PLAYER2_GAME_ID);
                            } catch (Exception ignored) {
                            }

                            // Only tick if PlayerEngine has an active chain (reduces load & risk of hangs).
                            try {
                                var runner = automatone.controller.getTaskRunner();
                                if (runner == null || (!runner.isActive() && runner.getCurrentTaskChain() == null)) {
                                    continue;
                                }
                            } catch (Exception ignored) {
                                // If we can't inspect, we still try ticking (best-effort)
                            }

                            automatone.controller.serverTick();
                            ticked++;
                        } catch (Exception e) {
                            LOGGER.warn("[Player2NPC] controller.serverTick() failed for automatone uuid={} templateId={}",
                                    automatone.getUUID(), automatone.getTemplateId(), e);
                        }
                    }
                }

                // Throttle controller tick logs too (but still useful to keep a heartbeat).
                if ((serverPostTickCounter % 200L) == 0L) {
                    LOGGER.debug("[Player2NPC] Ticked {} Automatone controllers (throttled)", ticked);
                }
            } catch (Exception e) {
                LOGGER.error("[Player2NPC] Error while ticking Automatone controllers", e);
            }
        });
        TickEvent.PLAYER_POST.register((player) -> {
            if (player instanceof ServerPlayer serverPlayer)
                CompanionManager.get(serverPlayer).serverTick();
        });
    }
}
