package dev.luminancy.deco;

import net.minecraft.core.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.*;

final class FloatingCandleItem extends BlockItem {
    FloatingCandleItem(Block block) { super(block, new Properties()); }

    static boolean gesture(Player player) {
        return player.isShiftKeyDown() && player.getOffhandItem().is(LuminancyDeco.block(Furnishing.FLOATING_CANDLE).asItem());
    }

    // Break exact ties in X, Y, Z order.
    static Direction direction(Vec3 look) {
        double x = Math.abs(look.x), y = Math.abs(look.y), z = Math.abs(look.z);
        if (x >= y && x >= z) return look.x < 0 ? Direction.WEST : Direction.EAST;
        if (y >= z) return look.y < 0 ? Direction.DOWN : Direction.UP;
        return look.z < 0 ? Direction.NORTH : Direction.SOUTH;
    }

    static BlockPos target(Player player) {
        Direction side = direction(player.getLookAngle());
        var eye = BlockPos.containing(player.getEyePosition());
        return switch (side) {
            case UP -> eye.atY(Mth.ceil(player.getBoundingBox().maxY));
            case DOWN -> eye.atY(Mth.floor(player.getBoundingBox().minY) - 1);
            default -> eye.relative(side);
        };
    }

    // Only the server's air-use handler constructs this context. ItemStack.useOn preserves
    // Forge's placement snapshots, protection events and cancellation rollback.
    private static final class Gesture extends UseOnContext {
        Gesture(Player player, BlockPos pos) {
            super(player, InteractionHand.OFF_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        }
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (hand != InteractionHand.OFF_HAND || !gesture(player)) return InteractionResultHolder.pass(stack);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        var pos = target(player);
        if (!player.isAlive() || player.isSpectator() || !player.mayBuild() || level.isOutsideBuildHeight(pos)
                || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, Direction.UP, stack) || !level.getFluidState(pos).isEmpty()
                || !level.getBlockState(pos).canBeReplaced() || level.getBlockEntity(pos) != null)
            return InteractionResultHolder.fail(stack);
        return new InteractionResultHolder<>(stack.useOn(new Gesture(player, pos)), stack);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (!(context instanceof Gesture)) return InteractionResult.PASS;
        var placement = new BlockPlaceContext(context);
        if (!placement.getClickedPos().equals(context.getClickedPos())) return InteractionResult.FAIL;
        return super.place(placement);
    }

    @Override public InteractionResult place(BlockPlaceContext context) { return InteractionResult.FAIL; }
}
