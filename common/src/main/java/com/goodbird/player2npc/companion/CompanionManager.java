//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.goodbird.player2npc.companion;

import com.goodbird.player2npc.mixins.IEntityPersistentData;
import com.goodbird.player2npc.template.NpcTemplateRegistry;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class CompanionManager {
    private static final Logger LOGGER = LogManager.getLogger();
    private final ServerPlayer _player;
    private final Map<String, UUID> _companionMap = new ConcurrentHashMap();
    private final Map<String, CompoundTag> _despawnedCompanionData = new ConcurrentHashMap();
    private List<String> _assignedTemplateIds = new ArrayList();
    private boolean _needsToSummon = false;
    private static final Map<String, CompanionManager> cache = new HashMap<>();

    public CompanionManager(ServerPlayer player) {
        this._player = player;
    }

    public static CompanionManager get(ServerPlayer player){
        return cache.computeIfAbsent(player.getName().getString(), (name)-> {
            CompanionManager manager = new CompanionManager(player);
            manager.readFromNbt();
            return manager;
        });
    }

    public static void remove(ServerPlayer player){
        cache.remove(player.getName().getString());
    }

    public void summonAllCompanionsAsync() {
        this._needsToSummon = true;
        // Persisted behavior: only re-summon companions that were previously spawned by the player.
        // (Not "all templates".)
        Set<String> ids = new LinkedHashSet<>();
        ids.addAll(this._companionMap.keySet());
        ids.addAll(this._despawnedCompanionData.keySet());
        this._assignedTemplateIds = new ArrayList<>(ids);
    }

    private void summonCompanions() {
        if (!this._assignedTemplateIds.isEmpty()) {
            List<String> assignedNames = this._assignedTemplateIds;
            List<String> toDismiss = new ArrayList();
            this._companionMap.forEach((name, uuid) -> {
                if (!assignedNames.contains(name)) {
                    toDismiss.add(name);
                }

            });
            toDismiss.forEach(this::dismissCompanion);
            this._assignedTemplateIds.stream().filter((id) -> id != null && !id.isEmpty()).forEach((id) -> {
                LOGGER.info("summonCompanions for templateId={}", id);
                this.ensureCompanionExists(id);
            });
            this._assignedTemplateIds.clear();
            writeToNbt();
        }
    }

    public void ensureCompanionExists(String templateId) {
        LOGGER.info("ensureCompanionExists for templateId={}", templateId);
        if (this._player.level() != null && this._player.getServer() != null) {
            LOGGER.info("ensureCompanionExists NOTNULL");
            if (templateId == null || templateId.isEmpty()) {
                templateId = NpcTemplateRegistry.getOrDefault(null).id();
            }
            UUID companionUuid = (UUID)this._companionMap.get(templateId);
            ServerLevel world = this._player.serverLevel();
            LOGGER.info("ensureCompanionExists player={} dim={} templateId={} existingUuid={} despawnedData={}",
                    this._player.getName().getString(), world.dimension().location(), templateId, companionUuid,
                    this._despawnedCompanionData.containsKey(templateId));
            if (this._despawnedCompanionData.containsKey(templateId)) {
                LOGGER.info("ensureCompanionExists DESPAWNED");
                try {
                    CompoundTag savedState = (CompoundTag) this._despawnedCompanionData.remove(templateId);
                    AutomatoneEntity restoredCompanion = new AutomatoneEntity(this._player.level(), templateId, this._player);
                    restoredCompanion.readAdditionalSaveData(savedState);
                    BlockPos spawnPos = this._player.blockPosition().offset(this._player.getRandom().nextInt(3) - 1, 1, this._player.getRandom().nextInt(3) - 1);
                    restoredCompanion.moveTo((double) spawnPos.getX() + (double) 0.5F, (double) spawnPos.getY(), (double) spawnPos.getZ() + (double) 0.5F, this._player.getYRot(), 0.0F);
                    world.addFreshEntity(restoredCompanion);
                    this._companionMap.put(templateId, restoredCompanion.getUUID());
                    this.autoFollowAfterSpawn(restoredCompanion);
                    LOGGER.info("Restored companion templateId={} uuid={} existsInWorld={} pos={}", templateId,
                            restoredCompanion.getUUID(), (world.getEntity(restoredCompanion.getUUID()) != null),
                            restoredCompanion.blockPosition());
                }catch (Exception e){
                    LOGGER.error("Failed to restore companion templateId={} player={}", templateId,
                            this._player.getName().getString(), e);
                }
                writeToNbt();
            } else {
                Entity existingCompanion = companionUuid != null ? world.getEntity(companionUuid) : null;
                BlockPos spawnPos = this._player.blockPosition().offset(this._player.getRandom().nextInt(3) - 1, 1, this._player.getRandom().nextInt(3) - 1);
                if (existingCompanion instanceof AutomatoneEntity && existingCompanion.isAlive()) {
                    LOGGER.info("ensureCompanionExists TP");
                    existingCompanion.moveTo((double)spawnPos.getX() + (double)0.5F, (double)spawnPos.getY(), (double)spawnPos.getZ() + (double)0.5F);
                    LOGGER.info("Teleported existing companion templateId={} uuid={} pos={}", templateId,
                            existingCompanion.getUUID(), existingCompanion.blockPosition());
                } else {
                    LOGGER.info("ensureCompanionExists SPAWN");
                    try {
                        spawnCompanion(templateId);
                        LOGGER.info("Summoned new companion templateId={} for player {}", templateId,
                                this._player.getName().getString());
                    }catch (Exception e){
                        LOGGER.error("Failed to spawn new companion templateId={} player={}", templateId,
                                this._player.getName().getString(), e);
                    }
                    writeToNbt();
                }
            }

        }
    }

    public void spawnCompanion(String templateId){
        BlockPos spawnPos = this._player.blockPosition().offset(this._player.getRandom().nextInt(3) - 1, 1, this._player.getRandom().nextInt(3) - 1);
        if (templateId == null || templateId.isEmpty()) {
            templateId = NpcTemplateRegistry.getOrDefault(null).id();
        }
        AutomatoneEntity newCompanion = new AutomatoneEntity(this._player.level(), templateId, this._player);
        newCompanion.moveTo((double) spawnPos.getX() + (double) 0.5F, (double) spawnPos.getY(), (double) spawnPos.getZ() + (double) 0.5F, this._player.getYRot(), 0.0F);

        ServerLevel world = this._player.serverLevel();
        world.addFreshEntity(newCompanion);
        this._companionMap.put(templateId, newCompanion.getUUID());
        this.autoFollowAfterSpawn(newCompanion);
        LOGGER.info("spawnCompanion templateId={} uuid={} existsInWorld={} pos={} dim={}", templateId,
                newCompanion.getUUID(), (world.getEntity(newCompanion.getUUID()) != null), newCompanion.blockPosition(),
                world.dimension().location());
    }

    private void autoFollowAfterSpawn(AutomatoneEntity companion) {
        if (companion == null || this._player == null) {
            return;
        }

        try {
            if (companion.controller == null) {
                LOGGER.info("autoFollowAfterSpawn skipped: controller=null templateId={} uuid={}",
                        companion.getTemplateId(), companion.getUUID());
                return;
            }

            companion.controller.setOwner(this._player);
            companion.controller.getCommandExecutor().executeWithPrefix("follow");
            LOGGER.info("autoFollowAfterSpawn ok templateId={} uuid={}", companion.getTemplateId(), companion.getUUID());
        } catch (Exception e) {
            LOGGER.warn("autoFollowAfterSpawn failed templateId={} uuid={}: {}", companion == null ? "<null>" : companion.getTemplateId(),
                    companion == null ? "<null>" : companion.getUUID(), e.toString());
        }
    }

    public void dismissCompanion(String characterName) {
        UUID companionUuid = (UUID)this._companionMap.remove(characterName);
        if (companionUuid != null && this._player.getServer() != null) {
            for(ServerLevel world : this._player.getServer().getAllLevels()) {
                Entity companion = world.getEntity(companionUuid);
                if (companion instanceof AutomatoneEntity) {
                    AutomatoneEntity automatone = (AutomatoneEntity)companion;
                    CompoundTag savedState = new CompoundTag();
                    automatone.addAdditionalSaveData(savedState);
                    this._despawnedCompanionData.put(characterName, savedState);
                    companion.discard();
                    System.out.println("Dismissed companion: " + characterName + " for player " + this._player.getName().getString());
                    writeToNbt();
                    return;
                }
            }

        }

    }

    public void dismissAllCompanions() {
        List<String> names = new ArrayList(this._companionMap.keySet());
        names.forEach(this::dismissCompanion);
        this._companionMap.clear();
    }

    public List<AutomatoneEntity> getActiveCompanions() {
        List<AutomatoneEntity> companions = new ArrayList();
        if (this._player.getServer() == null) {
            return companions;
        } else {
            for(UUID uuid : this._companionMap.values()) {
                for(ServerLevel world : this._player.getServer().getAllLevels()) {
                    Entity entity = world.getEntity(uuid);
                    if (entity instanceof AutomatoneEntity) {
                        AutomatoneEntity companion = (AutomatoneEntity)entity;
                        if (companion.isAlive()) {
                            companions.add(companion);
                            break;
                        }
                    }
                }
            }

            return companions;
        }
    }

    public Optional<AutomatoneEntity> getActiveCompanion(String templateId) {
        if (templateId == null || templateId.isEmpty()) {
            return Optional.empty();
        }

        UUID uuid = this._companionMap.get(templateId);
        if (uuid == null || this._player.getServer() == null) {
            return Optional.empty();
        }

        for (ServerLevel world : this._player.getServer().getAllLevels()) {
            Entity entity = world.getEntity(uuid);
            if (entity instanceof AutomatoneEntity companion && companion.isAlive()) {
                return Optional.of(companion);
            }
        }
        return Optional.empty();
    }

    public void serverTick() {
        if (this._needsToSummon && !this._assignedTemplateIds.isEmpty()) {
            this.summonCompanions();
            this._needsToSummon = false;
        }

    }

    public void readFromNbt() {
        CompoundTag tag = ((IEntityPersistentData)_player).getPersistentData();
        if(tag.isEmpty()) return;
        this._companionMap.clear();
        this._despawnedCompanionData.clear();
        CompoundTag companionsTag = tag.getCompound("companions");

        for(String key : companionsTag.getAllKeys()) {
            this._companionMap.put(key, companionsTag.getUUID(key));
        }

        CompoundTag despawnedTag = tag.getCompound("despawnedCompanions");

        for(String key : despawnedTag.getAllKeys()) {
            this._despawnedCompanionData.put(key, despawnedTag.getCompound(key));
        }

    }

    public void writeToNbt() {
        CompoundTag tag = ((IEntityPersistentData)_player).getPersistentData();
        CompoundTag companionsTag = new CompoundTag();
        this._companionMap.forEach(companionsTag::putUUID);
        tag.put("companions", companionsTag);
        CompoundTag despawnedTag = new CompoundTag();
        this._despawnedCompanionData.forEach(despawnedTag::put);
        tag.put("despawnedCompanions", despawnedTag);
    }
}
