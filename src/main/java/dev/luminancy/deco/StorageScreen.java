package dev.luminancy.deco;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class StorageScreen extends AbstractContainerScreen<StorageMenu> {
    StorageScreen(StorageMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageHeight = menu.playerY + 82;
        inventoryLabelY = menu.playerY - 11;
        titleLabelX = 8;
    }

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        renderBackground(g);
        super.render(g, x, y, partial);
        renderTooltip(g, x, y);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        g.drawString(font, font.plainSubstrByWidth(title.getString(), imageWidth - 16), 8, 6, 0x39283d, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x39283d, false);
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(leftPos, topPos, 0);
        int w = imageWidth, h = imageHeight;
        g.fill(0, 2, w, h-2, 0xff211429);
        g.fill(2, 0, w-2, h, 0xff211429);
        g.fill(1, 2, w-1, h-2, 0xff69455c);
        g.fill(2, 1, w-2, h-2, 0xfffff2de);
        g.fill(3, 3, w-3, h-3, 0xffd8c6bd);
        int edge = menu.playerY - 15;
        g.fill(7, 17, w-7, edge, 0xff432944);
        g.fill(8, 18, w-8, edge-1, 0xff6a4859);
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            int a = slot.x, b = slot.y;
            g.fill(a-1, b-1, a+17, b+17, i < menu.piece.slots() ? 0xffedb45e : 0xfffff4dd);
            g.fill(a-1, b-1, a+16, b+16, 0xff554252);
            g.fill(a, b, a+16, b+16, 0xff9e8b90);
        }
        pose.popPose();
    }
}
