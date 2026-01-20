//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.goodbird.player2npc.companion;

import com.goodbird.player2npc.Player2NPC;
import com.goodbird.player2npc.menu.AutomatoneInventoryMenu;
import com.goodbird.player2npc.network.AutomatonSpawnPacket;
import com.goodbird.player2npc.playerengine.PlayerEngineCompat;
import com.player2.playerengine.PlayerEngineController;
import com.player2.playerengine.automaton.api.IBaritone;
import com.player2.playerengine.automaton.api.entity.IAutomatone;
import com.player2.playerengine.automaton.api.entity.IHungerManagerProvider;
import com.player2.playerengine.automaton.api.entity.IInteractionManagerProvider;
import com.player2.playerengine.automaton.api.entity.IInventoryProvider;
import com.player2.playerengine.automaton.api.entity.LivingEntityHungerManager;
import com.player2.playerengine.automaton.api.entity.LivingEntityInteractionManager;
import com.player2.playerengine.automaton.api.entity.LivingEntityInventory;
import com.goodbird.player2npc.template.DefaultNpcTemplates;
import com.goodbird.player2npc.template.NpcTemplate;
import com.goodbird.player2npc.template.NpcTemplateRegistry;
import dev.architectury.registry.menu.ExtendedMenuProvider;
import dev.architectury.registry.menu.MenuRegistry;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot.Type;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.BlockPos;
import java.util.UUID;

public class AutomatoneEntity extends LivingEntity implements IAutomatone, IInventoryProvider, IInteractionManagerProvider, IHungerManagerProvider {
    private static final Logger LOGGER = LogManager.getLogger();
    public LivingEntityInteractionManager manager;
    public LivingEntityInventory inventory;
    public LivingEntityHungerManager hungerManager;
    public PlayerEngineController controller;
    public String templateId;
    public ResourceLocation textureLocation;
    protected Vec3 lastVelocity;
    public static final String PLAYER2_GAME_ID = "player2npc";
    // Track last executed command for persistence
    String lastCommand = null; // Package-private for CompanionManager access
    UUID ownerUUID = null; // Package-private for CompanionManager access
    // Track ticks since owner was restored - delay command restoration to ensure player is fully loaded
    private int ticksSinceOwnerRestored = -1;
    // In "reset on load" mode, we want to delete NPCs loaded from disk and keep only NPCs spawned this session.
    private boolean spawnedThisSession = false;

    public AutomatoneEntity(EntityType<? extends AutomatoneEntity> type, Level world) {
        super(type, world);
        this.init();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
    }

    public void init() {
        LOGGER.info("[AutomatoneEntity] init() START for entity id={} uuid={} templateId={} isClientSide={} thread={}", 
                this.getId(), this.getUUID(), this.templateId, this.level().isClientSide, Thread.currentThread().getName());
        // this.setMaxUpStep(0.6F);
        this.setSpeed(0.4F);
        this.manager = new LivingEntityInteractionManager(this);
        this.inventory = new LivingEntityInventory(this);
        this.hungerManager = new LivingEntityHungerManager();

        // Utiliser PlayerEngine pour les actions (follow/wait/cancel) : pas de pathfinding custom ici.
        // DO NOT create controller in init() during world loading - it will be created in tick() instead
        // This avoids blocking the world loading process
        LOGGER.info("[AutomatoneEntity] init() END - controller will be created in tick() if needed");
    }

    public AutomatoneEntity(Level world, String templateId, Player owner) {
        super(Player2NPC.AUTOMATONE.get(), world);
        this.setTemplateId(templateId);
        this.init();
        this.spawnedThisSession = true;
        // Store owner UUID for later restoration - controller will be created in tick()
        if (owner != null) {
            this.ownerUUID = owner.getUUID();
        }
        // DO NOT create controller here - it will be created in tick() when server is ready
        // This prevents blocking during world loading
    }

    public LivingEntityInventory getLivingInventory() {
        return this.inventory;
    }

    public LivingEntityInteractionManager getInteractionManager() {
        return this.manager;
    }

    public LivingEntityHungerManager getHungerManager() {
        return this.hungerManager;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.CONSUME;
        }
        if (!this.isAlive()) {
            return InteractionResult.CONSUME;
        }

        MenuRegistry.openExtendedMenu(serverPlayer, new ExtendedMenuProvider() {
            @Override
            public void saveExtraData(FriendlyByteBuf buf) {
                buf.writeVarInt(AutomatoneEntity.this.getId());
            }

            @Override
            public Component getDisplayName() {
                return AutomatoneEntity.this.getDisplayName();
            }

            @Override
            public AbstractContainerMenu createMenu(int syncId, Inventory inv, Player p) {
                return new AutomatoneInventoryMenu(syncId, inv, AutomatoneEntity.this);
            }
        });

        return InteractionResult.CONSUME;
    }

    public void readAdditionalSaveData(CompoundTag tag) {
        LOGGER.info("[AutomatoneEntity] readAdditionalSaveData START for entity id={} uuid={} isClientSide={} thread={}", 
                this.getId(), this.getUUID(), this.level().isClientSide, Thread.currentThread().getName());
        try {
            LOGGER.info("[AutomatoneEntity] readAdditionalSaveData: About to call super.readAdditionalSaveData()");
            super.readAdditionalSaveData(tag);
            LOGGER.info("[AutomatoneEntity] readAdditionalSaveData: super.readAdditionalSaveData() completed");

            // This entity is being loaded from disk.
            // If reset-on-load mode is enabled, it will be discarded on the next server tick.
            this.spawnedThisSession = false;
            
            // CRITICAL: Load templateId and OwnerUUID - these are essential for linking NPC to player
            // Without these, the NPC won't be recognized by CompanionManager after reload
            if (tag.contains("templateId")) {
                String templateId = tag.getString("templateId");
                this.setTemplateId(templateId);
                LOGGER.debug("[AutomatoneEntity] readAdditionalSaveData: Loaded templateId={}", templateId);
            }

            // Load owner UUID (critical for player-NPC linking)
            if (tag.contains("OwnerUUID")) {
                try {
                    this.ownerUUID = tag.getUUID("OwnerUUID");
                    LOGGER.debug("[AutomatoneEntity] readAdditionalSaveData: Loaded ownerUUID={}", this.ownerUUID);
                } catch (Exception e) {
                    LOGGER.warn("[AutomatoneEntity] Failed to load owner UUID", e);
                    this.ownerUUID = null;
                }
            }
            
            // Load inventory directly - this is the standard Minecraft way
            // If inventory.readNbt() blocks, it's a PlayerEngine bug that should be fixed
            if (tag.contains("Inventory", 9)) { // 9 = TAG_List
                LOGGER.info("[AutomatoneEntity] readAdditionalSaveData: Loading inventory directly");
                try {
                    ListTag inventoryList = tag.getList("Inventory", 10); // 10 = TAG_Compound
                    LOGGER.info("[AutomatoneEntity] readAdditionalSaveData: Found {} inventory slots in NBT", inventoryList.size());
                    
                    // Filter out invalid slots (missing id field) before loading
                    ListTag validList = new ListTag();
                    for (int i = 0; i < inventoryList.size(); i++) {
                        CompoundTag slotTag = inventoryList.getCompound(i);
                        if (slotTag.contains("id")) {
                            validList.add(slotTag);
                        } else {
                            LOGGER.warn("[AutomatoneEntity] Skipping invalid inventory slot (missing id): {}", slotTag);
                        }
                    }
                    
                    // Load the filtered inventory
                    if (validList.size() > 0) {
                        this.inventory.readNbt(level().registryAccess(), validList);
                        LOGGER.info("[AutomatoneEntity] readAdditionalSaveData: Loaded {} inventory slots", validList.size());
                    } else {
                        LOGGER.info("[AutomatoneEntity] readAdditionalSaveData: No valid inventory slots to load");
                    }
                } catch (Exception e) {
                    LOGGER.error("[AutomatoneEntity] Failed to load inventory - inventory will be empty", e);
                    // Continue with empty inventory rather than blocking
                }
            } else {
                LOGGER.info("[AutomatoneEntity] readAdditionalSaveData: No inventory data in NBT");
            }

            if (tag.contains("SelectedItemSlot")) {
                this.inventory.selectedSlot = tag.getInt("SelectedItemSlot");
            }
            
            // DISABLED: LastCommand removed - task restoration causes blocking during world reload
            // The NPC will not automatically restore its previous task on reload
            // if (tag.contains("LastCommand")) {
            //     this.lastCommand = tag.getString("LastCommand");
            // }
            
            LOGGER.info("[AutomatoneEntity] readAdditionalSaveData: Loaded templateId and OwnerUUID, inventory deferred to tick()");

            // DO NOT create controller in readAdditionalSaveData() during world loading
            // This can block the world loading process. Controller will be created in tick() instead.
            // All necessary data (templateId, ownerUUID, lastCommand) is already loaded from NBT above.
            // The tick() method will handle controller creation and restoration once the server is ready.
            LOGGER.info("[AutomatoneEntity] readAdditionalSaveData END - controller will be created in tick()");
            
            // CRITICAL: Do not access IBaritone.KEY.get(this) here - it can trigger PlayerEngine initialization
            // which may block during world loading. This is deferred to tick() when server is ready.
        } catch (Exception e) {
            LOGGER.error("[AutomatoneEntity] Exception in readAdditionalSaveData", e);
            throw e; // Re-throw to see full stack trace
        }
    }

    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        
        // CRITICAL: Save templateId and OwnerUUID - these are essential for linking NPC to player
        // Without these, the NPC won't be recognized by CompanionManager after reload
        tag.putString("templateId", this.templateId == null || this.templateId.isEmpty()
                ? DefaultNpcTemplates.defaultCompanion().id()
                : this.templateId);

        // Save owner UUID (critical for player-NPC linking)
        if (this.controller != null && this.controller.getOwner() != null) {
            tag.putUUID("OwnerUUID", this.controller.getOwner().getUUID());
        } else if (this.ownerUUID != null) {
            tag.putUUID("OwnerUUID", this.ownerUUID);
        }
        
        // Save inventory - filter out empty slots to avoid format issues
        // Inventory is saved and will be loaded in a deferred manner to avoid blocking
        ListTag inventoryList = new ListTag();
        ListTag fullInventory = this.inventory.writeNbt(level().registryAccess(), new ListTag());
        for (int i = 0; i < fullInventory.size(); i++) {
            CompoundTag slotTag = fullInventory.getCompound(i);
            // Only save slots with items (have id field)
            if (slotTag.contains("id")) {
                inventoryList.add(slotTag);
            }
        }
        tag.put("Inventory", inventoryList);
        tag.putInt("SelectedItemSlot", this.inventory.selectedSlot);
        
        // DISABLED: LastCommand removed - task restoration causes blocking during world reload
        // The NPC will not automatically restore its previous task on reload
        // tag.putString("LastCommand", this.lastCommand);

        // Position, rotation, and dimension are already saved by super.addAdditionalSaveData()
        // via Entity.saveWithoutId() which includes Pos, Rotation, Dimension, etc.
    }

    public void tick() {
        // In reset-on-load mode, discard NPCs that were loaded from disk (non-responsive "ghosts" after reload).
        if (!this.level().isClientSide && Player2NPC.isResetNpcsOnLoad() && !this.spawnedThisSession) {
            try {
                this.remove(Entity.RemovalReason.DISCARDED);
            } catch (Exception ignored) {
            }
            return;
        }
        // CRITICAL: Check if server is ready before doing ANY operations
        // This prevents blocking during world loading
        boolean serverReady = true;
        if (!this.level().isClientSide) {
            if (this.level() instanceof ServerLevel serverLevel) {
                try {
                    serverReady = serverLevel.getServer() != null && 
                                  serverLevel.getServer().isRunning() && 
                                  !serverLevel.getServer().isStopped();
                } catch (Exception e) {
                    // Server not ready, skip all operations
                    serverReady = false;
                }
            } else {
                serverReady = false;
            }
        }
        
        // Update manager and inventory if server is ready (or client-side)
        // These methods are essential for NPC functionality and should be called once server is ready
        // We only skip them during initial world loading to avoid blocking
        boolean canUpdatePlayerEngine = false;
        if (this.level().isClientSide) {
            canUpdatePlayerEngine = true;
        } else if (serverReady) {
            // Server is ready - safe to call PlayerEngine methods
            // Don't wait for players to connect - these methods need to run for the NPC to function
            canUpdatePlayerEngine = true;
        }
        
        if (canUpdatePlayerEngine) {
            this.lastVelocity = this.getDeltaMovement();
            try {
                this.manager.update();
            } catch (Exception e) {
                LOGGER.warn("[AutomatoneEntity] tick: manager.update() failed", e);
            }
            try {
                this.inventory.updateItems();
            } catch (Exception e) {
                LOGGER.warn("[AutomatoneEntity] tick: inventory.updateItems() failed", e);
            }
            ++this.attackStrengthTicker;
        } else {
            // Log why we're not updating (for debugging)
            LOGGER.debug("[AutomatoneEntity] tick: Not calling manager.update()/inventory.updateItems() - canUpdatePlayerEngine=false, serverReady={}, isClientSide={}", 
                    serverReady, this.level().isClientSide);
        }
        
        if (!this.level().isClientSide) {
            // Only perform server-side operations if server is ready
            if (serverReady) {
            // DO NOT auto-create the PlayerEngine controller during world load / idle ticks.
            // Creating the controller here can still stall the server during/after reload.
            // The controller will be created on-demand (e.g. when a command is executed).
            
            // Try to restore owner if not set yet (retry mechanism for world loading)
            // CRITICAL: Only try to restore owner if server is fully ready and player has joined
            // This prevents blocking during world loading when players aren't loaded yet
            if (this.controller != null && this.ownerUUID != null && this.controller.getOwner() == null) {
                if (this.level() instanceof ServerLevel serverLevel) {
                    try {
                        // Additional check: ensure server is fully running and not just starting
                        // Note: Allow owner restoration even if no players are connected yet (singleplayer world reload)
                        // The owner might not be loaded immediately, but we should keep trying
                        if (serverLevel.getServer() != null && 
                            serverLevel.getServer().isRunning() && 
                            !serverLevel.getServer().isStopped()) {
                            
                            // Try to find owner in all levels
                            Player owner = null;
                            for (ServerLevel level : serverLevel.getServer().getAllLevels()) {
                                Entity ownerEntity = level.getEntity(this.ownerUUID);
                                if (ownerEntity instanceof Player player) {
                                    owner = player;
                                    break;
                                }
                            }
                            
                            if (owner != null) {
                                this.controller.setOwner(owner);
                                LOGGER.info("[AutomatoneEntity] Restored owner in tick: {}", owner.getName().getString());
                                this.ownerUUID = null; // Clear to stop retrying
                                
                                // Owner restored successfully
                                this.ticksSinceOwnerRestored = 0; // Start counting ticks for potential future use
                                LOGGER.info("[AutomatoneEntity] Restored owner: {}", owner.getName().getString());
                            } else {
                                LOGGER.debug("[AutomatoneEntity] tick: Owner not found yet (UUID={}), will retry later", this.ownerUUID);
                            }
                        } else {
                            LOGGER.debug("[AutomatoneEntity] tick: Server not ready for owner restoration yet (running={}, stopped={}, server={})", 
                                    serverLevel.getServer() != null && serverLevel.getServer().isRunning(),
                                    serverLevel.getServer() != null && serverLevel.getServer().isStopped(),
                                    serverLevel.getServer() != null);
                        }
                    } catch (Exception e) {
                        LOGGER.debug("[AutomatoneEntity] tick: Exception while restoring owner: {}", e.getMessage());
                    }
                }
            }
            
            // Increment tick counter if owner was recently restored
            // DISABLED: Command restoration removed - it causes blocking during world reload
            // The NPC will not automatically restore its previous task on reload
            // Users can manually issue commands after reload if needed
            if (this.controller != null && this.ticksSinceOwnerRestored >= 0) {
                this.ticksSinceOwnerRestored++;
                
                // DISABLED: Do not restore command - this causes blocking during world reload
                // The restoration of saved tasks (like "follow") can block the server thread
                // if (this.lastCommand != null && !this.lastCommand.isEmpty()) {
                //     if (this.ticksSinceOwnerRestored >= 5) {
                //         try {
                //             if (this.controller.getOwner() != null && this.controller.getOwner().isAlive()) {
                //                 String commandToRestore = this.lastCommand;
                //                 this.lastCommand = null;
                //                 this.controller.getCommandExecutor().executeWithPrefix(commandToRestore);
                //                 LOGGER.info("[AutomatoneEntity] Restored command after delay: {}", commandToRestore);
                //             } else {
                //                 this.lastCommand = null;
                //             }
                //         } catch (Exception e) {
                //             LOGGER.warn("[AutomatoneEntity] Failed to restore command after delay: {}", this.lastCommand, e);
                //             this.lastCommand = null;
                //         }
                //     }
                // }
                
                // After 10 ticks, reset counter
                if (this.ticksSinceOwnerRestored >= 10) {
                    this.ticksSinceOwnerRestored = -1; // Reset counter
                }
            }
            
            // SOLUTION PÉRENNE: Ne JAMAIS appeler controller.serverTick() directement
            // 
            // Problème identifié après plusieurs tentatives :
            // - controller.serverTick() bloque même après tous les délais et vérifications
            // - Les vérifications de délai/chunk/server ne suffisent pas
            // - Le problème vient probablement de PlayerEngine lui-même qui bloque sur certaines opérations
            //
            // Solution : Laisser staticServerTick() gérer TOUT le ticking des controllers
            // PlayerEngineController.staticServerTick() est appelé via l'événement TickEvent.SERVER_POST
            // et devrait ticker automatiquement tous les controllers enregistrés, y compris ceux créés dynamiquement
            //
            // Si staticServerTick() ne tick pas les controllers créés dynamiquement, c'est un bug de PlayerEngine
            // mais appeler serverTick() directement cause des blocages, donc on ne le fait plus
            //
            // Le controller sera tické par staticServerTick() une fois qu'il est créé et enregistré
            // Pas besoin d'appeler serverTick() manuellement ici
            } // End of serverReady check
        }

        // Always call super.tick() - this is essential for entity functionality
        super.tick();
        this.updateSwingTime();
        this.hungerManager.update(this);
    }


    public void aiStep() {
        if (this.isInWater() && this.isShiftKeyDown() && this.isAffectedByFluids()) {
            this.goDownInWater();
        }

        super.aiStep();
        this.yHeadRot = this.getYRot();
        this.pickupItems();
    }

    public void pickupItems() {
        if (!this.level().isClientSide && this.isAlive() && !this.dead
                && this.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            Vec3i vec3i = new Vec3i(3, 3, 3);

            for (ItemEntity itemEntity : this.level().getEntitiesOfClass(ItemEntity.class, this.getBoundingBox()
                    .inflate((double) vec3i.getX(), (double) vec3i.getY(), (double) vec3i.getZ()))) {
                if (!itemEntity.isRemoved() && !itemEntity.getItem().isEmpty() && !itemEntity.hasPickUpDelay()) {
                    ItemStack itemStack = itemEntity.getItem();
                    int i = itemStack.getCount();
                    if (this.getLivingInventory().insertStack(itemStack)) {
                        this.take(itemEntity, i);
                        if (itemStack.isEmpty()) {
                            itemEntity.discard();
                            itemStack.setCount(i);
                        }
                    }
                }
            }
        }

    }

    public boolean doHurtTarget(Entity entity) {
        float f = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        DamageSource damageSource = this.damageSources().mobAttack(this);
        Level l = this.level();
        if (l instanceof ServerLevel serverLevel) {
            f = EnchantmentHelper.modifyDamage(serverLevel, this.getWeaponItem(), entity, damageSource, f);
        }

        boolean bl = entity.hurt(damageSource, f);
        if (bl) {
            float g = this.getKnockback(entity, damageSource);
            if (g > 0.0F && entity instanceof LivingEntity) {
                LivingEntity livingEntity = (LivingEntity) entity;
                livingEntity.knockback((double) (g * 0.5F), (double) Mth.sin(this.getYRot() * ((float) Math.PI / 180F)),
                        (double) (-Mth.cos(this.getYRot() * ((float) Math.PI / 180F))));
                this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, (double) 1.0F, 0.6));
            }

            Level var7 = this.level();
            if (var7 instanceof ServerLevel) {
                ServerLevel serverLevel2 = (ServerLevel) var7;
                EnchantmentHelper.doPostAttackEffects(serverLevel2, entity, damageSource);
            }

            this.setLastHurtMob(entity);
        }

        return bl;
    }

    public void knockback(double strength, double x, double z) {
        if (this.hurtMarked) {
            super.knockback(strength, x, z);
        }

    }

    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    public Iterable<ItemStack> getArmorSlots() {
        return this.getLivingInventory().armor;
    }

    public ItemStack getItemBySlot(EquipmentSlot slot) {
        if (slot == EquipmentSlot.MAINHAND) {
            return this.inventory.getMainHandStack();
        } else if (slot == EquipmentSlot.OFFHAND) {
            return (ItemStack) this.inventory.offHand.get(0);
        } else {
            return slot.getType() == Type.HUMANOID_ARMOR ? (ItemStack) this.inventory.armor.get(slot.getIndex())
                    : ItemStack.EMPTY;
        }
    }

    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        if (slot == EquipmentSlot.MAINHAND) {
            this.inventory.setItem(this.inventory.selectedSlot, stack);
        } else if (slot == EquipmentSlot.OFFHAND) {
            this.inventory.offHand.set(0, stack);
        } else if (slot.getType() == Type.HUMANOID_ARMOR) {
            this.inventory.armor.set(slot.getIndex(), stack);
        }

    }

    public String getTemplateId() {
        return this.templateId;
    }

    public void setTemplateId(String templateId) {
        if (templateId == null || templateId.isEmpty()) {
            templateId = DefaultNpcTemplates.defaultCompanion().id();
        }
        this.templateId = templateId;
    }

    /**
     * Create the controller if it doesn't exist and the server is ready.
     * This can be called from tick().
     * Returns true if controller was created or already exists, false otherwise.
     */
    private boolean createControllerIfNeeded() {
        // Don't create on client side
        if (this.level().isClientSide) {
            return false;
        }
        
        // Controller already exists
        if (this.controller != null) {
            return true;
        }
        
        // Need templateId to create controller
        if (this.templateId == null || this.templateId.isEmpty()) {
            return false;
        }
        
        // Check server is ready
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        
        if (serverLevel.getServer() == null || 
            !serverLevel.getServer().isRunning() || 
            serverLevel.getServer().isStopped()) {
            return false;
        }
        
        try {
            LOGGER.info("[AutomatoneEntity] createControllerIfNeeded: Creating controller for templateId={}", this.templateId);
            NpcTemplate template = NpcTemplateRegistry.getOrDefault(this.templateId);
            this.controller = PlayerEngineCompat.createController((IBaritone) IBaritone.KEY.get(this), template, PLAYER2_GAME_ID);
            try {
                this.controller.setChatClefEnabled(false);
            } catch (Exception ignored) {
                // Ignore if this method doesn't exist
            }
            LOGGER.info("[AutomatoneEntity] createControllerIfNeeded: Created controller for templateId={}", this.templateId);
            return true;
        } catch (Exception e) {
            LOGGER.warn("[AutomatoneEntity] createControllerIfNeeded: Failed to create controller for templateId={}", this.templateId, e);
            return false;
        }
    }

    /**
     * Ensure we have a PlayerEngine controller and an owner set.
     * This is intentionally "on-demand" to avoid blocking the server during reload/entity deserialization.
     */
    public boolean ensureController(ServerPlayer owner) {
        if (this.level().isClientSide) {
            return false;
        }
        if (owner == null) {
            return false;
        }
        if (!this.isAlive() || this.isRemoved()) {
            return false;
        }
        try {
            if (this.controller == null) {
                this.createControllerIfNeeded();
            }
            if (this.controller == null) {
                return false;
            }
            if (this.controller.getOwner() == null) {
                this.controller.setOwner(owner);
            }
            return true;
        } catch (Exception e) {
            LOGGER.warn("[AutomatoneEntity] ensureController failed uuid={} templateId={}", this.getUUID(), this.templateId, e);
            return false;
        }
    }

    /**
     * Execute a command and save it for persistence.
     * This should be used instead of directly calling controller.getCommandExecutor().executeWithPrefix()
     */
    public void executeCommand(String command) {
        if (this.controller == null) {
            LOGGER.warn("[AutomatoneEntity] executeCommand: Controller is null, cannot execute command: {}", command);
            return;
        }
        if (command == null || command.isEmpty()) {
            LOGGER.warn("[AutomatoneEntity] executeCommand: Command is null or empty");
            return;
        }
        try {
            this.lastCommand = command;
            this.controller.getCommandExecutor().executeWithPrefix(command);
            LOGGER.info("[AutomatoneEntity] Executed and saved command: {} (controller owner: {})", 
                    command, this.controller.getOwner() != null ? this.controller.getOwner().getName().getString() : "null");
        } catch (Exception e) {
            LOGGER.error("[AutomatoneEntity] Failed to execute command: {}", command, e);
        }
    }

    /**
     * Lightweight persistence hook used by CompanionManager to remember follow/wait across reset-on-load respawns.
     * Intentionally does NOT execute any PlayerEngine logic.
     */
    public String getPersistentMode() {
        if (this.lastCommand == null) {
            return "";
        }
        // Only persist very simple "mode" commands to avoid unexpected behaviors.
        return switch (this.lastCommand) {
            case "follow", "wait", "stop", "idle" -> this.lastCommand;
            default -> "";
        };
    }

    /**
     * Lightweight persistence hook used by commands/manager to remember follow/wait across reset-on-load respawns.
     * Intentionally does NOT execute any PlayerEngine logic.
     */
    public void setPersistentMode(String mode) {
        if (mode == null || mode.isEmpty()) {
            return;
        }
        if ("follow".equalsIgnoreCase(mode) || "wait".equalsIgnoreCase(mode) || "stop".equalsIgnoreCase(mode) || "idle".equalsIgnoreCase(mode)) {
            this.lastCommand = mode.toLowerCase();
        }
    }

    public Vec3 lerpVelocity(float delta) {
        return this.lastVelocity.lerp(this.getDeltaMovement(), (double) delta);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
        return AutomatonSpawnPacket.create(level().registryAccess(), this);
    }

    public Component getDisplayName() {
        NpcTemplate template = NpcTemplateRegistry.getOrDefault(this.templateId);
        return template == null ? super.getDisplayName() : Component.literal(template.shortName());
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel serverLevel, DamageSource damageSource) {
        super.dropAllDeathLoot(serverLevel, damageSource);
        inventory.dropAll();
    }

    @Override
    public void die(DamageSource damageSource) {
        super.die(damageSource);
        if (!level().isClientSide()) {
            if (controller != null && controller.getOwner() != null) {
                NpcTemplate template = NpcTemplateRegistry.getOrDefault(this.templateId);
                String name = template == null ? (templateId == null ? "companion" : templateId) : template.shortName();
                controller.getOwner().sendSystemMessage(Component.literal("Your companion " + name + " died!"));
                controller.getOwner().sendSystemMessage(Component.literal("It was respawned near you!"));
            }
            if (controller != null && controller.getOwner() instanceof ServerPlayer serverOwner) {
                CompanionManager.get(serverOwner).spawnCompanion(this.templateId);
            }
        }
    }
}
