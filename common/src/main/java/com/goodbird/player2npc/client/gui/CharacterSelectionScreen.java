//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.goodbird.player2npc.client.gui;

import com.goodbird.player2npc.client.util.SkinManager;
import com.goodbird.player2npc.template.NpcTemplate;
import com.goodbird.player2npc.template.NpcTemplateRegistry;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class CharacterSelectionScreen extends Screen {
    private List<NpcTemplate> templates = List.of();
    private boolean isLoading = true;

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;

    private int scrollIndex = 0;

    public CharacterSelectionScreen() {
        super(Component.nullToEmpty("Select a Companion"));
    }

    protected void init() {
        super.init();
        this.isLoading = true;
        this.scrollIndex = 0;

        int margin = 14;
        this.panelW = Math.min(420, this.width - margin * 2);
        this.panelH = Math.min(300, this.height - margin * 2);
        this.panelX = (this.width - this.panelW) / 2;
        this.panelY = (this.height - this.panelH) / 2;

        this.templates = NpcTemplateRegistry.all();
        this.isLoading = false;
    }

    private void onTemplateClicked(NpcTemplate template) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new CharacterDetailScreen(this, template));
        }

    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, 0xB0000000);

        // Panel background (same visual style as CharacterDetailScreen)
        int bg = 0xCC101010;
        int border = 0xFF2A2A2A;
        graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, bg);
        drawBorder(graphics, this.panelX, this.panelY, this.panelW, this.panelH, border);

        int pad = 14;
        int titleY = this.panelY + pad;
        graphics.drawCenteredString(this.font, "Select a Companion", this.width / 2, titleY, 0xFFFFFFFF);

        if (this.isLoading) {
            graphics.drawCenteredString(this.font, "Loading...", this.width / 2, this.height / 2, 0xFFAAAAAA);
            return;
        }

        int listX = this.panelX + pad;
        int listY = titleY + 18;
        int listW = this.panelW - pad * 2;
        int footerH = 18;
        int listH = Math.max(0, this.panelH - pad - (listY - this.panelY) - footerH);

        // List box separators
        graphics.fill(listX, listY - 6, listX + listW, listY - 5, border);
        graphics.fill(listX, listY + listH, listX + listW, listY + listH + 1, border);

        int rowH = 36;
        int visibleRows = Math.max(1, listH / rowH);
        int maxScroll = Math.max(0, (this.templates == null ? 0 : this.templates.size()) - visibleRows);
        this.scrollIndex = Mth.clamp(this.scrollIndex, 0, maxScroll);

        boolean inList = mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listY + listH;

        for (int row = 0; row < visibleRows; row++) {
            int idx = this.scrollIndex + row;
            if (this.templates == null || idx >= this.templates.size()) {
                break;
            }
            NpcTemplate t = this.templates.get(idx);
            int y = listY + row * rowH;

            boolean hovered = inList && mouseY >= y && mouseY < y + rowH;
            int rowBg = hovered ? 0xFF1E1E1E : 0xFF161616;
            graphics.fill(listX, y, listX + listW, y + rowH - 2, rowBg);
            drawBorder(graphics, listX, y, listW, rowH - 2, 0xFF303030);

            int headSize = 24;
            int headX = listX + 8;
            int headY = y + 6;
            ResourceLocation skinId = SkinManager.getSkinIdentifier(t);
            SkinManager.renderSkinHead(graphics, headX, headY, headSize, skinId);

            int textX = headX + headSize + 10;
            graphics.drawString(this.font, Component.nullToEmpty(t.shortName()), textX, y + 8, 0xFFEDEDED, false);
            graphics.drawString(this.font, Component.nullToEmpty("#" + t.id()), textX, y + 20, 0xFF9A9A9A, false);
        }

        String hint = "Click a row to open details · Mouse wheel to scroll · Esc to close";
        graphics.drawCenteredString(this.font, hint, this.width / 2, this.panelY + this.panelH - pad, 0xFFB0B0B0);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int pad = 14;
        int titleY = this.panelY + pad;
        int listX = this.panelX + pad;
        int listY = titleY + 18;
        int listW = this.panelW - pad * 2;
        int footerH = 18;
        int listH = Math.max(0, this.panelH - pad - (listY - this.panelY) - footerH);

        if (mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listY + listH) {
            if (scrollY > 0) {
                this.scrollIndex--;
            } else if (scrollY < 0) {
                this.scrollIndex++;
            }
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || this.isLoading || this.templates == null || this.templates.isEmpty()) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        int pad = 14;
        int titleY = this.panelY + pad;
        int listX = this.panelX + pad;
        int listY = titleY + 18;
        int listW = this.panelW - pad * 2;
        int footerH = 18;
        int listH = Math.max(0, this.panelH - pad - (listY - this.panelY) - footerH);
        int rowH = 36;
        int visibleRows = Math.max(1, listH / rowH);

        if (mouseX < listX || mouseX >= listX + listW || mouseY < listY || mouseY >= listY + listH) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        int row = (int)((mouseY - listY) / rowH);
        if (row < 0 || row >= visibleRows) {
            return true;
        }

        int idx = this.scrollIndex + row;
        if (idx >= 0 && idx < this.templates.size()) {
            this.onTemplateClicked(this.templates.get(idx));
        }
        return true;
    }

    private static void drawBorder(GuiGraphics gfx, int x, int y, int w, int h, int color) {
        gfx.fill(x, y, x + w, y + 1, color);
        gfx.fill(x, y + h - 1, x + w, y + h, color);
        gfx.fill(x, y, x + 1, y + h, color);
        gfx.fill(x + w - 1, y, x + w, y + h, color);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
