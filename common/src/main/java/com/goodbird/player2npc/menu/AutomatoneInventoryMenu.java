package com.goodbird.player2npc.menu;

import com.goodbird.player2npc.companion.AutomatoneEntity;
import com.goodbird.player2npc.companion.CompanionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

public final class AutomatoneInventoryMenu extends AbstractContainerMenu {
    private final AutomatoneEntity npc;
    private final Container npcInv;

    private static final int NPC_SLOT_COUNT = 41;

    // Client ctor (read entity id)
    public AutomatoneInventoryMenu(int syncId, Inventory playerInv, FriendlyByteBuf buf) {
        this(syncId, playerInv, (AutomatoneEntity) playerInv.player.level().getEntity(buf.readVarInt()));
    }

    // Server ctor
    public AutomatoneInventoryMenu(int syncId, Inventory playerInv, AutomatoneEntity npc) {
        super(Player2NPCMenus.AUTOMATONE_INVENTORY.get(), syncId);
        if (npc == null) {
            throw new IllegalStateException("AutomatoneInventoryMenu: npc is null");
        }

        this.npc = npc;
        // IMPORTANT: wrap the underlying LivingEntityInventory so we copy ItemStacks on setItem().
        // Otherwise, menu transfer code can pass a mutable stack reference that later gets emptied,
        // causing the NPC inventory to "lose" items immediately (even though setItem was called).
        this.npcInv = new CopyOnSetContainer(npc.getLivingInventory());

        // Expect player-like layout: 0..35 inventory, 36..39 armor, 40 offhand.
        checkContainerSize(this.npcInv, NPC_SLOT_COUNT);
        this.npcInv.startOpen(playerInv.player);

        // NPC armor slots (helmet, chest, legs, boots)
        addArmorSlot(39, AutomatoneInventoryLayout.NPC_EQUIP_X, AutomatoneInventoryLayout.NPC_EQUIP_Y, EquipmentSlot.HEAD);
        addArmorSlot(38, AutomatoneInventoryLayout.NPC_EQUIP_X, AutomatoneInventoryLayout.NPC_EQUIP_Y + 18, EquipmentSlot.CHEST);
        addArmorSlot(37, AutomatoneInventoryLayout.NPC_EQUIP_X, AutomatoneInventoryLayout.NPC_EQUIP_Y + 36, EquipmentSlot.LEGS);
        addArmorSlot(36, AutomatoneInventoryLayout.NPC_EQUIP_X, AutomatoneInventoryLayout.NPC_EQUIP_Y + 54, EquipmentSlot.FEET);

        // NPC offhand
        this.addSlot(new Slot(this.npcInv, 40, AutomatoneInventoryLayout.NPC_OFFHAND_X, AutomatoneInventoryLayout.NPC_OFFHAND_Y));

        // NPC main inventory (9..35)
        int slotIndex = 9;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(this.npcInv, slotIndex++,
                        AutomatoneInventoryLayout.NPC_INV_X + col * 18,
                        AutomatoneInventoryLayout.NPC_INV_Y + row * 18));
            }
        }

        // NPC hotbar (0..8)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(this.npcInv, col,
                    AutomatoneInventoryLayout.NPC_INV_X + col * 18,
                    AutomatoneInventoryLayout.NPC_HOTBAR_Y));
        }

        // Player inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, 9 + col + row * 9,
                        AutomatoneInventoryLayout.PLAYER_INV_X + col * 18,
                        AutomatoneInventoryLayout.PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col,
                    AutomatoneInventoryLayout.PLAYER_INV_X + col * 18,
                    AutomatoneInventoryLayout.PLAYER_HOTBAR_Y));
        }
    }

    private void addArmorSlot(int invIndex, int x, int y, EquipmentSlot slot) {
        this.addSlot(new Slot(this.npcInv, invIndex, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (!(stack.getItem() instanceof ArmorItem armor)) {
                    return false;
                }
                return armor.getEquipmentSlot() == slot;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
    }

    @Override
    public boolean stillValid(Player player) {
        return this.npc.isAlive() && player.distanceToSqr(this.npc) < 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack empty = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return empty;
        }

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        int npcStart = 0;
        int npcEnd = NPC_SLOT_COUNT; // fixed by checkContainerSize
        int playerStart = npcEnd;
        int playerEnd = this.slots.size();

        if (index < npcEnd) {
            // NPC -> player
            if (!this.moveItemStackTo(stack, playerStart, playerEnd, true)) {
                return empty;
            }
        } else {
            // Player -> NPC
            // Prefer equipping armor on shift-click when possible.
            if (stack.getItem() instanceof ArmorItem armorItem) {
                EquipmentSlot equipmentSlot = armorItem.getEquipmentSlot();
                int targetSlotIndex = switch (equipmentSlot) {
                    case HEAD -> 0;
                    case CHEST -> 1;
                    case LEGS -> 2;
                    case FEET -> 3;
                    default -> -1;
                };
                if (targetSlotIndex >= 0 && !this.slots.get(targetSlotIndex).hasItem()) {
                    if (!this.moveItemStackTo(stack, targetSlotIndex, targetSlotIndex + 1, false)
                            && !this.moveItemStackTo(stack, 5, npcEnd, false)) {
                        return empty;
                    }
                } else if (!this.moveItemStackTo(stack, 5, npcEnd, false)) {
                    return empty;
                }
            } else {
                // Skip armor/offhand slots by default.
                if (!this.moveItemStackTo(stack, 5, npcEnd, false)) {
                    return empty;
                }
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.npcInv.stopOpen(player);
        // If the player moved items, snapshot inventory now (cheap, event-driven) so reset-on-load reload keeps items.
        if (player instanceof ServerPlayer sp) {
            try {
                CompanionManager.get(sp).saveCompanionStatesToNbtNow();
            } catch (Exception ignored) {
            }
        }
    }

    private static final class CopyOnSetContainer implements Container {
        private final Container delegate;

        private CopyOnSetContainer(Container delegate) {
            this.delegate = delegate;
        }

        @Override
        public int getContainerSize() {
            return delegate.getContainerSize();
        }

        @Override
        public boolean isEmpty() {
            return delegate.isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return delegate.getItem(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            return delegate.removeItem(slot, amount);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return delegate.removeItemNoUpdate(slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (stack == null) {
                delegate.setItem(slot, ItemStack.EMPTY);
                return;
            }
            // Critical: copy to avoid sharing mutable stack references with menu transfer code.
            delegate.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
        }

        @Override
        public void setChanged() {
            delegate.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return delegate.stillValid(player);
        }

        @Override
        public void clearContent() {
            delegate.clearContent();
        }

        @Override
        public void startOpen(Player player) {
            delegate.startOpen(player);
        }

        @Override
        public void stopOpen(Player player) {
            delegate.stopOpen(player);
        }
    }
}
