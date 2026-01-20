//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.goodbird.player2npc.companion;

import com.goodbird.player2npc.Player2NPC;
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
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class CompanionManager {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final String TAG_COMPANIONS = "companions";
    private static final String TAG_DESPAWNED_COMPANIONS = "despawnedCompanions";
    private static final String TAG_COMPANION_STATES = "companionStates";
    // Periodic autosave (user request). Default: every 10s (200 ticks).
    private static final boolean ENABLE_STATE_AUTOSAVE = Boolean.parseBoolean(System.getProperty("player2npc.stateAutosave", "true"));
    private static final int STATE_AUTOSAVE_INTERVAL_TICKS = Integer.getInteger("player2npc.stateAutosaveIntervalTicks", 200);
    private final ServerPlayer _player;
    private final Map<String, UUID> _companionMap = new ConcurrentHashMap();
    // Companion state cache: position, mode, inventory snapshot (for auto-resummon in reset mode)
    private final Map<String, CompoundTag> _companionStateMap = new ConcurrentHashMap();
    private CompoundTag _legacyDespawnedData = null; // One-time migration from old system
    private List<String> _assignedTemplateIds = new ArrayList();
    private boolean _needsToSummon = false;
    private int _autosaveCountdownTicks = Math.max(20, STATE_AUTOSAVE_INTERVAL_TICKS);
    private static final Map<String, CompanionManager> cache = new HashMap<>();

    public CompanionManager(ServerPlayer player) {
        this._player = player;
    }

    public static CompanionManager get(ServerPlayer player){
        return cache.computeIfAbsent(player.getName().getString(), (name)-> {
            CompanionManager manager = new CompanionManager(player);
            try {
                manager.readFromNbt();
            } catch (Exception e) {
                LOGGER.error("[CompanionManager] Error reading NBT for player: {}", name, e);
            }
            return manager;
        });
    }

    public static void remove(ServerPlayer player){
        cache.remove(player.getName().getString());
    }

    public void summonAllCompanionsAsync() {
        this._needsToSummon = true;
        // Persisted behavior: only re-summon companions that were previously spawned by the player.
        // Companions are saved in the world by Minecraft automatically, we just need to verify they exist.
        Set<String> ids = new LinkedHashSet<>(this._companionMap.keySet());
        this._assignedTemplateIds = new ArrayList<>(ids);
    }

    private void summonCompanions() {
        // Migrate legacy despawned companions (one-time migration)
        if (this._legacyDespawnedData != null && !this._legacyDespawnedData.isEmpty()) {
            for(String key : this._legacyDespawnedData.getAllKeys()) {
                try {
                    CompoundTag companionData = this._legacyDespawnedData.getCompound(key);
                    AutomatoneEntity restoredCompanion = new AutomatoneEntity(Player2NPC.AUTOMATONE.get(), this._player.level());
                    restoredCompanion.readAdditionalSaveData(companionData);
                    if (companionData.contains("Pos", 9)) {
                        net.minecraft.nbt.ListTag posList = companionData.getList("Pos", 6);
                        if (posList.size() >= 3) {
                            double x = posList.getDouble(0);
                            double y = posList.getDouble(1);
                            double z = posList.getDouble(2);
                            float yaw = companionData.contains("Rotation", 9) ? 
                                    companionData.getList("Rotation", 5).getFloat(0) : this._player.getYRot();
                            float pitch = companionData.contains("Rotation", 9) ? 
                                    companionData.getList("Rotation", 5).getFloat(1) : 0.0F;
                            if (this._player.level().isInWorldBounds(BlockPos.containing(x, y, z))) {
                                restoredCompanion.moveTo(x, y, z, yaw, pitch);
                            } else {
                                BlockPos spawnPos = this._player.blockPosition().offset(
                                        this._player.getRandom().nextInt(3) - 1, 1, 
                                        this._player.getRandom().nextInt(3) - 1);
                                restoredCompanion.moveTo((double) spawnPos.getX() + 0.5, 
                                        (double) spawnPos.getY(), (double) spawnPos.getZ() + 0.5, 
                                        this._player.getYRot(), 0.0F);
                            }
                        }
                    }
                    this._player.serverLevel().addFreshEntity(restoredCompanion);
                    this._companionMap.put(key, restoredCompanion.getUUID());
                } catch (Exception e) {
                    LOGGER.warn("[CompanionManager] Failed to migrate legacy companion {}", key, e);
                }
            }
            this._legacyDespawnedData = null;
            writeToNbt();
        }
        
        if (!this._assignedTemplateIds.isEmpty()) {
            if (this._player == null || this._player.level() == null || this._player.getServer() == null) {
                return;
            }
            
            this._assignedTemplateIds.stream()
                    .filter((id) -> id != null && !id.isEmpty())
                    .forEach((id) -> {
                        try {
                            this.ensureCompanionExists(id);
                        } catch (Exception e) {
                            LOGGER.error("Failed to restore companion templateId={}", id, e);
                        }
                    });
            this._assignedTemplateIds.clear();
            writeToNbt();
        }
    }

    public void ensureCompanionExists(String templateId) {
        if (this._player.level() == null || this._player.getServer() == null ||
            !this._player.getServer().isRunning() || this._player.getServer().isStopped()) {
            return;
        }
        
        if (templateId == null || templateId.isEmpty()) {
            templateId = NpcTemplateRegistry.getOrDefault(null).id();
        }
        
        UUID companionUuid = this._companionMap.get(templateId);
        if (companionUuid != null) {
            ServerLevel world = this._player.serverLevel();
            Entity existingCompanion = world.getEntity(companionUuid);
            
            // If not found in current world, check other worlds
            if (existingCompanion == null && this._player.getServer() != null) {
                for (ServerLevel serverLevel : this._player.getServer().getAllLevels()) {
                    if (serverLevel == world) continue;
                    Entity entity = serverLevel.getEntity(companionUuid);
                    if (entity instanceof AutomatoneEntity automatone && automatone.isAlive()) {
                        existingCompanion = entity;
                        break;
                    }
                }
            }
            
            // If found, use the existing entity loaded by Minecraft
            if (existingCompanion instanceof AutomatoneEntity automatone && automatone.isAlive()) {
                this._companionMap.put(templateId, existingCompanion.getUUID());
                writeToNbt();
                return;
            }
        }
        
        // Entity doesn't exist - spawn a new one
        try {
            spawnCompanion(templateId);
        } catch (Exception e) {
            LOGGER.error("Failed to spawn companion templateId={} player={}", 
                    templateId, this._player.getName().getString(), e);
        }
        writeToNbt();
    }

    public AutomatoneEntity spawnCompanion(String templateId){
        if (templateId == null || templateId.isEmpty()) {
            templateId = NpcTemplateRegistry.getOrDefault(null).id();
        }

        // Prefer last known saved position in reset-on-load mode (or any time we have it),
        // so the player doesn't "lose" the companion location across reloads.
        CompoundTag state = this.getSavedState(templateId);
        if (state != null && state.contains("x") && state.contains("y") && state.contains("z")) {
            try {
                double x = state.getDouble("x");
                double y = state.getDouble("y");
                double z = state.getDouble("z");
                float yaw = state.contains("yaw") ? state.getFloat("yaw") : this._player.getYRot();
                float pitch = state.contains("pitch") ? state.getFloat("pitch") : 0.0F;
                String mode = state.contains("mode") ? state.getString("mode") : "";

                if (this._player.level().isInWorldBounds(BlockPos.containing(x, y, z))) {
                    AutomatoneEntity newCompanion = new AutomatoneEntity(this._player.level(), templateId, this._player);
                    newCompanion.moveTo(x, y, z, yaw, pitch);
                    // Restore inventory BEFORE adding to world so spawn packet has correct inventory
                    // The spawn packet now uses ItemStack.save() to ensure complete NBT format
                    this.restoreCompanionInventory(newCompanion, state);
                    ServerLevel world = this._player.serverLevel();
                    world.addFreshEntity(newCompanion);
                    this._companionMap.put(templateId, newCompanion.getUUID());
                    this.postSpawnInit(newCompanion, mode);
                    return newCompanion;
                }
            } catch (Exception e) {
                LOGGER.debug("spawnCompanion: failed to use saved state for templateId={}", templateId, e);
            }
        }

        BlockPos spawnPos = this._player.blockPosition().offset(this._player.getRandom().nextInt(3) - 1, 1, this._player.getRandom().nextInt(3) - 1);
        // Fallback: spawn near player; still try to restore saved inventory/mode if we have them.
        String mode = state != null && state.contains("mode") ? state.getString("mode") : "";
        AutomatoneEntity spawned = spawnCompanionAt(templateId, spawnPos, this._player.getYRot(), 0.0F, mode);
        // Restore inventory AFTER spawn to ensure proper synchronization
        if (state != null) {
            this.restoreCompanionInventory(spawned, state);
        }
        return spawned;
    }

    /**
     * Restores the companion's inventory from saved state.
     * Uses Minecraft 1.21.1 registry-aware ItemStack serialization for reliable persistence.
     */
    private void restoreCompanionInventory(AutomatoneEntity companion, CompoundTag state) {
        if (companion == null || state == null) {
            return;
        }
        try {
            ListTag inventoryList = null;
            if (state.contains("Inventory", 9)) {
                inventoryList = state.getList("Inventory", 10);
            } else if (state.contains("inv", 9)) {
                inventoryList = state.getList("inv", 10);
            }

            if (inventoryList != null && !inventoryList.isEmpty()) {
                HolderLookup.Provider provider = this._player.level().registryAccess();
                for (int i = 0; i < inventoryList.size(); i++) {
                    CompoundTag entry = inventoryList.getCompound(i);
                    int slot = (entry.getByte("Slot") & 255);
                    CompoundTag itemData = entry.copy();
                    itemData.remove("Slot");
                    ItemStack stack = ItemStack.parseOptional(provider, itemData);
                    if (slot >= 0 && slot < companion.inventory.getContainerSize() && stack != null && !stack.isEmpty()) {
                        companion.inventory.setItem(slot, stack);
                    }
                }
                // Mark inventory as changed to ensure synchronization with client
                companion.inventory.setChanged();
            }

            if (state.contains("SelectedItemSlot")) {
                companion.inventory.selectedSlot = state.getInt("SelectedItemSlot");
            }
        } catch (Exception e) {
            LOGGER.debug("[CompanionManager] Failed to restore inventory templateId={}", 
                    companion.getTemplateId(), e);
        }
    }
    
    public AutomatoneEntity spawnCompanionAt(String templateId, BlockPos pos, float yaw, float pitch){
        return spawnCompanionAt(templateId, pos, yaw, pitch, "");
    }

    public AutomatoneEntity spawnCompanionAt(String templateId, BlockPos pos, float yaw, float pitch, String mode){
        if (templateId == null || templateId.isEmpty()) {
            templateId = NpcTemplateRegistry.getOrDefault(null).id();
        }
        AutomatoneEntity newCompanion = new AutomatoneEntity(this._player.level(), templateId, this._player);
        newCompanion.moveTo((double) pos.getX() + 0.5, (double) pos.getY(), (double) pos.getZ() + 0.5, yaw, pitch);

        ServerLevel world = this._player.serverLevel();
        world.addFreshEntity(newCompanion);
        this._companionMap.put(templateId, newCompanion.getUUID());
        this.postSpawnInit(newCompanion, mode);
        return newCompanion;
    }

    private void postSpawnInit(AutomatoneEntity companion, String mode) {
        if (mode != null && !mode.isEmpty()) {
            this.restoreModeAfterSpawn(companion, mode);
        } else {
            this.autoFollowAfterSpawn(companion);
        }
    }

    private void autoFollowAfterSpawn(AutomatoneEntity companion) {
        if (companion == null || this._player == null) {
            return;
        }

        try {
            // On-demand controller creation (avoid doing work during reload world load path)
            if (!companion.ensureController(this._player)) {
                LOGGER.info("autoFollowAfterSpawn: Controller not ready yet (on-demand creation failed) templateId={} uuid={}",
                        companion.getTemplateId(), companion.getUUID());
                return;
            }
            companion.executeCommand("follow");
            LOGGER.info("autoFollowAfterSpawn ok templateId={} uuid={}", companion.getTemplateId(), companion.getUUID());
        } catch (Exception e) {
            LOGGER.warn("autoFollowAfterSpawn failed templateId={} uuid={}: {}", companion == null ? "<null>" : companion.getTemplateId(),
                    companion == null ? "<null>" : companion.getUUID(), e.toString());
        }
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
        // Summon companions if requested
        if (this._needsToSummon && !this._assignedTemplateIds.isEmpty()) {
            if (this._player != null && this._player.level() != null && 
                this._player.getServer() != null && this._player.isAlive() &&
                !this._player.level().isClientSide && this._player.getServer().isRunning() &&
                !this._player.getServer().isStopped()) {
                try {
                    this.summonCompanions();
                    this._needsToSummon = false;
                } catch (Exception e) {
                    LOGGER.error("Error summoning companions", e);
                    this._needsToSummon = false;
                }
            }
        }

        // Periodic autosave of companion states (position, mode, inventory)
        if (ENABLE_STATE_AUTOSAVE) {
            try {
                if (this._player != null && this._player.isAlive() &&
                    this._player.level() != null && !this._player.level().isClientSide &&
                    !this._companionMap.isEmpty()) {
                    if (this._autosaveCountdownTicks > 0) {
                        this._autosaveCountdownTicks--;
                    } else {
                        this._autosaveCountdownTicks = Math.max(20, STATE_AUTOSAVE_INTERVAL_TICKS);
                        this.saveCompanionStatesToNbtNow();
                    }
                }
            } catch (Exception e) {
                LOGGER.debug("[CompanionManager] Autosave failed player={}", 
                        this._player == null ? "<null>" : this._player.getName().getString(), e);
            }
        }
    }

    private void updateCompanionStatesFromWorld() {
        for (String templateId : this._companionMap.keySet()) {
            if (templateId == null || templateId.isEmpty()) {
                continue;
            }
            AutomatoneEntity companion = this.getActiveCompanion(templateId).orElse(null);
            if (companion == null) {
                continue;
            }

            final double x = companion.getX();
            final double y = companion.getY();
            final double z = companion.getZ();
            final float yaw = companion.getYRot();
            final float pitch = companion.getXRot();
            final String mode = companion.getPersistentMode();

            CompoundTag prev = this._companionStateMap.get(templateId);
            if (prev == null) {
                prev = new CompoundTag();
                this._companionStateMap.put(templateId, prev);
            }
            prev.putDouble("x", x);
            prev.putDouble("y", y);
            prev.putDouble("z", z);
            prev.putFloat("yaw", yaw);
            prev.putFloat("pitch", pitch);
            if (mode != null && !mode.isEmpty()) {
                prev.putString("mode", mode);
            } else {
                prev.remove("mode");
            }

            // Persist inventory snapshot using 1.21.1 registry-aware ItemStack.save().
            try {
                HolderLookup.Provider provider = this._player.level().registryAccess();
                ListTag inv = new ListTag();
                int size = companion.inventory.getContainerSize();
                for (int slot = 0; slot < size; slot++) {
                    ItemStack stack = companion.inventory.getItem(slot);
                    if (stack == null || stack.isEmpty()) {
                        continue;
                    }
                    CompoundTag entry = (CompoundTag) stack.save(provider);
                    entry.putByte("Slot", (byte) slot);
                    if (entry.contains("id")) {
                        inv.add(entry);
                    }
                }
                prev.put("Inventory", inv);
                prev.putInt("SelectedItemSlot", companion.inventory.selectedSlot);
            } catch (Exception e) {
                // Non-fatal: if inventory snapshot fails, we still keep position/mode.
                LOGGER.debug("[CompanionManager] Failed to snapshot inventory for templateId={}", templateId, e);
            }
        }
    }

    /**
     * Persists companion states (position, mode, inventory) to the player's persistent NBT.
     * Called on logout and periodically during gameplay.
     */
    public void saveCompanionStatesToNbtNow() {
        try {
            if (this._player == null || this._player.getServer() == null || this._player.level() == null || this._player.level().isClientSide) {
                return;
            }
            this.updateCompanionStatesFromWorld();
            this.writeToNbt();
        } catch (Exception e) {
            LOGGER.debug("[CompanionManager] Failed to save companionStates player={}", 
                    this._player == null ? "<null>" : this._player.getName().getString(), e);
        }
    }

    public void readFromNbt() {
        try {
            CompoundTag tag = ((IEntityPersistentData)_player).getPersistentData();
            if (tag.isEmpty()) {
                return;
            }
            
            this._companionMap.clear();
            this._companionStateMap.clear();
            
            // Load companion UUID mappings
            CompoundTag companionsTag = tag.getCompound(TAG_COMPANIONS);
            for(String key : companionsTag.getAllKeys()) {
                try {
                    UUID uuid = companionsTag.getUUID(key);
                    this._companionMap.put(key, uuid);
                } catch (Exception e) {
                    LOGGER.warn("[CompanionManager] Failed to read companion UUID key={}", key, e);
                }
            }

            // Legacy despawned companions (one-time migration)
            CompoundTag despawnedTag = tag.getCompound(TAG_DESPAWNED_COMPANIONS);
            if (!despawnedTag.isEmpty()) {
                this._legacyDespawnedData = despawnedTag.copy();
            }

            // Load companion states (position, mode, inventory)
            CompoundTag statesTag = tag.getCompound(TAG_COMPANION_STATES);
            if (!statesTag.isEmpty()) {
                for (String key : statesTag.getAllKeys()) {
                    try {
                        CompoundTag state = statesTag.getCompound(key);
                        if (!state.isEmpty()) {
                            this._companionStateMap.put(key, state.copy());
                        }
                    } catch (Exception e) {
                        LOGGER.debug("[CompanionManager] Failed to read companion state key={}", key, e);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.error("[CompanionManager] Error reading NBT player={}", 
                    this._player.getName().getString(), e);
        }
    }

    public void writeToNbt() {
        CompoundTag tag = ((IEntityPersistentData)_player).getPersistentData();
        CompoundTag companionsTag = new CompoundTag();
        this._companionMap.forEach(companionsTag::putUUID);
        tag.put(TAG_COMPANIONS, companionsTag);
        CompoundTag statesTag = new CompoundTag();
        this._companionStateMap.forEach(statesTag::put);
        tag.put(TAG_COMPANION_STATES, statesTag);
    }

    private CompoundTag getSavedState(String templateId) {
        if (templateId == null || templateId.isEmpty()) {
            return null;
        }
        CompoundTag state = this._companionStateMap.get(templateId);
        if (state == null || state.isEmpty()) {
            return null;
        }
        return state;
    }

    private void restoreModeAfterSpawn(AutomatoneEntity companion, String mode) {
        if (companion == null || mode == null || mode.isEmpty()) {
            return;
        }
        try {
            // Save mode for persistence even if controller isn't ready yet.
            companion.setPersistentMode(mode);

            if (!companion.ensureController(this._player)) {
                LOGGER.info("restoreModeAfterSpawn: controller not ready yet templateId={} uuid={} mode={}",
                        companion.getTemplateId(), companion.getUUID(), mode);
                return;
            }

            if ("follow".equalsIgnoreCase(mode)) {
                companion.executeCommand("follow");
            } else if ("wait".equalsIgnoreCase(mode) || "stop".equalsIgnoreCase(mode) || "idle".equalsIgnoreCase(mode)) {
                companion.controller.setOwner(this._player);
                companion.controller.cancelUserTask();
                companion.controller.stop();
            }
        } catch (Exception e) {
            LOGGER.debug("restoreModeAfterSpawn failed templateId={} uuid={} mode={}", companion.getTemplateId(), companion.getUUID(), mode, e);
        }
    }
}
