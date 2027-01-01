package dev.luminancy.deco;

import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class StorageMenu extends AbstractContainerMenu {
    final Furnishing piece;
    static final int INVENTORY_X = 12;
    final int divider;
    private final FurnitureEntity.Contents contents;
    private boolean closed;

    StorageMenu(int id, Inventory player, Furnishing piece) {
        this(id, player, new FurnitureEntity.Contents(piece, null));
    }

    StorageMenu(int id, Inventory player, FurnitureEntity.Contents contents) {
        super(LuminancyDeco.STORAGE.get(), id);
        this.contents = contents;
        piece = contents.piece;
        contents.startOpen(player.player);
        for (int i = 0; i < piece.slots(); i++) {
            int x = 84 + (i % piece.columns) * 18 - (piece.columns - 1) * 9;
            addSlot(new Slot(contents, i, x, 26 + (i / piece.columns) * 18) {
                @Override public boolean mayPlace(ItemStack stack) { return contents.canPlaceItem(getContainerSlot(), stack); }
                @Override public int getMaxStackSize(ItemStack stack) { return Math.min(piece.limit, stack.getMaxStackSize()); }
            });
        }
        divider = 32 + 18 * piece.rows;
        int playerY = divider + 18;
        for (int row = 0; row < 3; row++) for (int x = 0; x < 9; x++)
            addSlot(new Slot(player, 9 + row * 9 + x, INVENTORY_X + x * 18, playerY + row * 18));
        for (int x = 0; x < 9; x++) addSlot(new Slot(player, x, INVENTORY_X + x * 18, playerY + 58));
    }

    @Override public void removed(Player player) {
        if (closed) return;
        closed = true;
        contents.stopOpen(player);
        super.removed(player);
    }

    @Override public boolean stillValid(Player player) { return contents.stillValid(player); }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (stillValid(player)) super.clicked(slot, button, type, player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !stillValid(player)) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var source = slot.getItem();
        var before = source.copy();
        int count = piece.slots();
        if (index < count) {
            if (!moveItemStackTo(source, count, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            // Merge compatible stacks first. A stack of potions may fill several empty positions.
            for (var empty : new boolean[]{false, true}) {
                for (int i = 0; i < count && !source.isEmpty(); i++) {
                    var target = slots.get(i);
                    if (target.getItem().isEmpty() == empty) target.safeInsert(source);
                }
            }
        }
        if (source.getCount() == before.getCount()) return ItemStack.EMPTY;
        if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, source);
        return before;
    }
}
