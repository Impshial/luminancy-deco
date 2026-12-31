package dev.luminancy.deco;

import dev.luminancy.client.Walnut;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class StorageScreen extends AbstractContainerScreen<StorageMenu> {
    StorageScreen(StorageMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = Walnut.WIDTH;
        imageHeight = menu.divider + 100;
    }

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        renderBackground(g);
        super.render(g, x, y, partial);
        renderTooltip(g, x, y);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        g.drawString(font, font.substrByWidth(title, imageWidth - 26).getString(), 13, 7, Walnut.GOLD);
        g.drawString(font, playerInventoryTitle, StorageMenu.INVENTORY_X, menu.divider + 6, Walnut.TEXT);
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(leftPos, topPos, 0);
        Walnut.panel(g, 0, 0, imageWidth, imageHeight);
        rule(g, 10, 17);
        rule(g, 5, menu.divider);
        int cx = imageWidth / 2, cy = menu.divider;
        for (int dy = -3; dy <= 3; dy++) {
            int r = 3 - Math.abs(dy);
            g.fill(cx-r, cy+dy, cx+r+1, cy+dy+1, 0xff160b07);
            if (r > 0) g.fill(cx-r+1, cy+dy, cx+r, cy+dy+1, dy <= 0 ? 0xffffc164 : 0xffc97422);
        }
        g.fill(cx-1, cy-1, cx+1, cy+1, 0xfffff2a1);
        for (var slot : menu.slots) Walnut.inset(g, slot.x-1, slot.y-1, 18, 18);
        pose.popPose();
    }

    // The parent's rule and divider ornaments are package-private.
    private void rule(GuiGraphics g, int x, int y) {
        g.fill(x, y, imageWidth-x, y+1, 0xffc17a32);
        g.fill(x, y+1, imageWidth-x, y+2, 0xff582b11);
    }
}
