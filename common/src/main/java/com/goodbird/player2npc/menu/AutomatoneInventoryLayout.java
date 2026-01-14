package com.goodbird.player2npc.menu;

/**
 * Shared layout constants for the Automatone (NPC) inventory container.
 *
 * <p>These values are used by both the menu (server/common) and the screen (client)
 * to keep slot coordinates and the background aligned.</p>
 */
public final class AutomatoneInventoryLayout {
    private AutomatoneInventoryLayout() {
    }

    public static final int GUI_WIDTH = 230;
    public static final int GUI_HEIGHT = 214;

    public static final int TITLE_X = 10;
    public static final int TITLE_Y = 8;

    // NPC equipment (armor + offhand)
    public static final int NPC_EQUIP_X = 10;
    public static final int NPC_EQUIP_Y = 26;
    public static final int NPC_OFFHAND_X = 34;
    public static final int NPC_OFFHAND_Y = 80;

    // NPC inventory (3 rows + hotbar)
    public static final int NPC_INV_X = 60;
    public static final int NPC_INV_Y = 26;
    public static final int NPC_HOTBAR_Y = 84;

    // Player inventory (3 rows + hotbar)
    public static final int PLAYER_INV_X = 60;
    public static final int PLAYER_INV_Y = 120;
    public static final int PLAYER_HOTBAR_Y = 178;
}
