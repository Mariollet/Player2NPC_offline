package com.goodbird.player2npc.menu;

import com.goodbird.player2npc.Player2NPC;
import dev.architectury.registry.menu.MenuRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;

public final class Player2NPCMenus {
    private Player2NPCMenus() {
    }

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Player2NPC.MOD_ID, Registries.MENU);

    public static final RegistrySupplier<MenuType<AutomatoneInventoryMenu>> AUTOMATONE_INVENTORY = MENUS.register(
            Player2NPC.id("automatone_inventory"),
            () -> MenuRegistry.ofExtended(AutomatoneInventoryMenu::new)
    );

    public static void init() {
        MENUS.register();
    }
}
