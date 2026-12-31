package dev.luminancy.deco;

import dev.luminancy.Luminancy;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** One owner per interactive piece, never a second inventory in a block or its upper half. */
final class FurnitureEntity extends BlockEntity implements MenuProvider, Nameable {
    final Furnishing piece;
    final Contents items;
    private Component name;
    private long spinStart = -1;
    private double angle;
    static final int DURATION = 90;

    FurnitureEntity(BlockPos pos, BlockState state) {
        super(LuminancyDeco.FURNITURE.get(), pos, state);
        piece = ((FurnitureBlock)state.getBlock()).piece;
        items = new Contents(piece, this);
    }

    boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && (!piece.wand() || stack.is(Luminancy.LUMINANCE_WAND.get()));
    }

    boolean accessible(Player player) {
        if (level == null || isRemoved() || player.level() != level || !player.isAlive() || player.isSpectator()
                || !player.mayBuild() || !level.hasChunkAt(worldPosition) || level.getBlockEntity(worldPosition) != this
                || !level.getBlockState(worldPosition).is(LuminancyDeco.block(piece))
                || player.distanceToSqr(worldPosition.getCenter()) > 64 || !level.mayInteract(player, worldPosition))
            return false;
        if (piece != Furnishing.STANDING_APOTHECARY) return true;
        var top = level.getBlockState(worldPosition.above());
        return top.is(getBlockState().getBlock()) && FurnitureBlock.upper(top) && level.mayInteract(player, worldPosition.above());
    }

    void transfer(Player player, InteractionHand hand) {
        if (!piece.holder() || !accessible(player) || level.isClientSide) return;
        var held = player.getItemInHand(hand);
        if (items.isEmpty()) {
            if (!accepts(held)) return;
            items.setItem(0, player.isCreative() ? held.copyWithCount(1) : held.split(1));
        } else if (held.isEmpty()) {
            // Returning directly to the clicked empty hand works even with every other slot full.
            player.setItemInHand(hand, items.removeItem(0, 1));
        }
    }

    double rotation(double time) {
        if (spinStart < 0) return angle;
        double remaining = 1 - Math.max(0, Math.min(1, (time - spinStart) / DURATION));
        return (angle + 990 * (1 - remaining * remaining * remaining)) % 360;
    }

    void spin() {
        angle = rotation(level.getGameTime());
        spinStart = level.getGameTime();
        sync();
    }

    private void sync() {
        if (level == null || level.isClientSide || isRemoved()) return;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (name != null) tag.putString("CustomName", Component.Serializer.toJson(name));
        if (piece == Furnishing.GLOBE) {
            tag.putLong("SpinStart", spinStart);
            tag.putDouble("Angle", angle);
        } else ContainerHelper.saveAllItems(tag, items.stacks);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        name = tag.contains("CustomName") ? Component.Serializer.fromJson(tag.getString("CustomName")) : null;
        spinStart = tag.contains("SpinStart") ? tag.getLong("SpinStart") : -1;
        angle = tag.getDouble("Angle");
        items.stacks.clear();
        ContainerHelper.loadAllItems(tag, items.stacks);
    }

    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).expandTowards(0, piece == Furnishing.STANDING_APOTHECARY
                || piece == Furnishing.DISPLAY_PEDESTAL ? 1 : 0, 0);
    }

    void setName(Component name) { this.name = name; sync(); }
    @Override public Component getCustomName() { return name; }
    @Override public Component getName() { return name != null ? name : getBlockState().getBlock().getName(); }
    @Override public Component getDisplayName() { return getName(); }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return piece.storage() && accessible(player) ? new StorageMenu(id, inv, items) : null;
    }

    // Deliberately internal. The block entity exposes neither a hopper container nor an item capability.
    static final class Contents implements Container {
        final Furnishing piece;
        private final FurnitureEntity owner;
        private final NonNullList<ItemStack> stacks;

        Contents(Furnishing piece, FurnitureEntity owner) {
            this.piece = piece;
            this.owner = owner;
            stacks = NonNullList.withSize(piece.slots(), ItemStack.EMPTY);
        }

        @Override public int getContainerSize() { return stacks.size(); }
        @Override public int getMaxStackSize() { return piece.limit; }
        @Override public boolean isEmpty() { return stacks.stream().allMatch(ItemStack::isEmpty); }
        @Override public ItemStack getItem(int slot) { return stacks.get(slot); }
        @Override public boolean stillValid(Player player) { return owner == null || owner.accessible(player); }
        @Override public void setChanged() { if (owner != null) owner.sync(); }

        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            if (piece == Furnishing.POTION_WALL_SHELF) return stack.getItem() instanceof PotionItem;
            if (piece.wand()) return stack.is(Luminancy.LUMINANCE_WAND.get());
            return piece.columns != 1 || getItem(slot).isEmpty() || ItemStack.isSameItemSameTags(stack, getItem(slot));
        }

        @Override public void setItem(int slot, ItemStack stack) {
            // A client mirror can receive a replacement after another viewer emptied and refilled a jar.
            if (owner != null && !stack.isEmpty() && (!canPlaceItem(slot, stack)
                    || stack.getCount() > Math.min(stack.getMaxStackSize(), piece.limit))) return;
            stacks.set(slot, stack);
            setChanged();
        }
        @Override public ItemStack removeItem(int slot, int count) {
            var result = ContainerHelper.removeItem(stacks, slot, count);
            if (!result.isEmpty()) setChanged();
            return result;
        }
        @Override public ItemStack removeItemNoUpdate(int slot) { return ContainerHelper.takeItem(stacks, slot); }
        @Override public void clearContent() { stacks.clear(); setChanged(); }
    }
}
