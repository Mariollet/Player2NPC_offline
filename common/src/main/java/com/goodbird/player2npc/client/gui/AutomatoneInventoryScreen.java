package com.goodbird.player2npc.client.gui;

import com.goodbird.player2npc.menu.AutomatoneInventoryMenu;
import com.goodbird.player2npc.menu.AutomatoneInventoryLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class AutomatoneInventoryScreen extends AbstractContainerScreen<AutomatoneInventoryMenu> {
    private static final int NPC_SLOT_COUNT = 41;

    public AutomatoneInventoryScreen(AutomatoneInventoryMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = AutomatoneInventoryLayout.GUI_WIDTH;
        this.imageHeight = AutomatoneInventoryLayout.GUI_HEIGHT;
        this.titleLabelX = AutomatoneInventoryLayout.TITLE_X;
        this.titleLabelY = AutomatoneInventoryLayout.TITLE_Y;
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // Outer panel
        gfx.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xCC101010);
        drawBorder(gfx, x, y, this.imageWidth, this.imageHeight, 0xFF2A2A2A);

        // Section separators
        int npcBoxY0 = y + 18;
        int npcBoxY1 = y + 108;
        gfx.fill(x + 8, npcBoxY1, x + this.imageWidth - 8, npcBoxY1 + 1, 0xFF2A2A2A);
        gfx.fill(x + 52, npcBoxY0, x + 53, npcBoxY1 - 4, 0xFF2A2A2A);

        // Slot backplates (tinted per section)
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot slot = this.menu.slots.get(i);
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            int bg = i < NPC_SLOT_COUNT ? 0xFF1B1B1B : 0xFF161616;
            int border = 0xFF303030;

            gfx.fill(sx, sy, sx + 18, sy + 18, bg);
            drawBorder(gfx, sx, sy, 18, 18, border);
        }

        // Tiny equipment labels (H/C/L/B + Off)
        int labelColor = 0xFFB0B0B0;
        gfx.drawString(this.font, "H", x + AutomatoneInventoryLayout.NPC_EQUIP_X - 8,
                y + AutomatoneInventoryLayout.NPC_EQUIP_Y + 5, labelColor, false);
        gfx.drawString(this.font, "C", x + AutomatoneInventoryLayout.NPC_EQUIP_X - 8,
                y + AutomatoneInventoryLayout.NPC_EQUIP_Y + 23, labelColor, false);
        gfx.drawString(this.font, "L", x + AutomatoneInventoryLayout.NPC_EQUIP_X - 8,
                y + AutomatoneInventoryLayout.NPC_EQUIP_Y + 41, labelColor, false);
        gfx.drawString(this.font, "B", x + AutomatoneInventoryLayout.NPC_EQUIP_X - 8,
                y + AutomatoneInventoryLayout.NPC_EQUIP_Y + 59, labelColor, false);
        // gfx.drawString(this.font, "Off", x + AutomatoneInventoryLayout.NPC_OFFHAND_X + 20,
        //         y + AutomatoneInventoryLayout.NPC_OFFHAND_Y + 5, labelColor, false);
    }

    @Override
    protected void renderLabels(GuiGraphics gfx, int mouseX, int mouseY) {
        // Title (NPC name)
        gfx.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFEDEDED, false);

        // Section headers
        gfx.drawString(this.font, "Equipment", 10, 18, 0xFFBDBDBD, false);
        gfx.drawString(this.font, "NPC Inventory", 60, 18, 0xFFBDBDBD, false);
        gfx.drawString(this.font, "Your Inventory", 60, 112, 0xFFBDBDBD, false);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gfx, mouseX, mouseY, partialTick);
        super.render(gfx, mouseX, mouseY, partialTick);
        this.renderTooltip(gfx, mouseX, mouseY);
    }

    private static void drawBorder(GuiGraphics gfx, int x, int y, int w, int h, int color) {
        // top
        gfx.fill(x, y, x + w, y + 1, color);
        // bottom
        gfx.fill(x, y + h - 1, x + w, y + h, color);
        // left
        gfx.fill(x, y, x + 1, y + h, color);
        // right
        gfx.fill(x + w - 1, y, x + w, y + h, color);
    }
}
