package dev.luminancy.deco;

import static dev.luminancy.deco.Furnishing.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;
import static net.minecraft.world.level.block.state.properties.DoubleBlockHalf.*;

import java.util.EnumMap;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

@Mod.EventBusSubscriber(modid=Architecture.ID)
class FurnitureBlock extends HorizontalDirectionalBlock {
    final Furnishing piece;
    private final EnumMap<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    static Block create(Furnishing piece) {
        if (piece == STANDING_APOTHECARY) return new Apothecary();
        return piece.dynamic() ? new Interactive(piece) : new FurnitureBlock(piece);
    }

    private static Properties properties(Furnishing piece) {
        Block material = switch (piece) {
            case FLOATING_CANDLE -> Blocks.CANDLE;
            case GLASS_WALL_CABINET, EMPTY_BENCH, STANDING_APOTHECARY, POTION_WALL_SHELF,
                    TABLETOP_WAND_DISPLAY, WALL_WAND_DISPLAY, GLOBE -> Blocks.DARK_OAK_PLANKS;
            case SMALL_INGREDIENT_JAR, MEDIUM_INGREDIENT_JAR, LARGE_INGREDIENT_JAR, CRYSTAL_BALL -> Blocks.GLASS;
            case STACKED_TOMES -> Blocks.BOOKSHELF;
            case CANDELABRA, SCALES -> Blocks.GOLD_BLOCK;
            default -> Blocks.STONE_BRICKS;
        };
        return Properties.of().mapColor(material.defaultMapColor()).sound(material.defaultBlockState().getSoundType())
                .strength(piece == FLOATING_CANDLE ? .1f : material == Blocks.GLASS ? .4f : 1.5f)
                .noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s -> piece.light());
    }

    FurnitureBlock(Furnishing piece) {
        super(properties(piece));
        this.piece = piece;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH));
        VoxelShape shape = outline(piece);
        for (var face = Direction.SOUTH; !shapes.containsKey(face); face = face.getClockWise()) {
            shapes.put(face, shape);
            var rotated = new VoxelShape[]{Shapes.empty()};
            shape.forAllBoxes((a,b,c,d,e,f) -> rotated[0] = Shapes.or(rotated[0], Shapes.box(1-f,b,a,1-c,e,d)));
            shape = rotated[0];
        }
    }

    private static VoxelShape outline(Furnishing piece) {
        return switch (piece) {
            case FLOATING_CANDLE -> box(6.5,0,6.5,9.5,8,9.5);
            case TABLETOP_WAND_DISPLAY -> box(1,0,5,15,5,11);
            case WALL_WAND_DISPLAY -> box(1,5,0,15,11,4);
            case CRYSTAL_BALL -> Shapes.or(box(4,0,4,12,3,12),box(3,3,3,13,13,13));
            case GLOBE -> Shapes.or(box(4,0,4,12,3,12),box(2,3,2,14,16,14));
            case POTION_WALL_SHELF -> box(0,0,0,16,15,5);
            case GLASS_WALL_CABINET -> box(0,0,0,16,16,7);
            case STANDING_APOTHECARY -> box(0,0,3,16,16,13);
            case SMALL_INGREDIENT_JAR, MEDIUM_INGREDIENT_JAR, LARGE_INGREDIENT_JAR -> {
                int r = piece.jarWidth()/2;
                yield Shapes.or(box(8-r,0,8-r,8+r,2*r,8+r),box(9-r,2*r,9-r,7+r,2*r+2,7+r));
            }
            case EMPTY_BENCH -> Shapes.or(box(0,12,0,16,16,16), box(1,0,1,4,12,4),
                    box(12,0,1,15,12,4), box(1,0,12,4,12,15), box(12,0,12,15,12,15));
            case DISPLAY_PEDESTAL -> Shapes.or(box(0,0,0,16,2.5,16),box(4,2.5,4,12,10,12),
                    box(0,10,0,16,11.5,16),box(1,11.5,1,15,16,15));
            case CANDELABRA -> Shapes.or(box(5,0,5,11,2,11),box(7,2,7,9,14,9),box(1,6,6,15,12,10));
            case STACKED_TOMES -> box(2,0,3,14,7,13);
            case SCALES -> Shapes.or(box(5,0,5,11,12,11),box(0,3,5,16,11,11));
            default -> Shapes.or(box(2,0,2,14,3,14),box(4,3,4,12,11,12),box(5,11,5,11,16,11));
        };
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shapes.get(state.getValue(FACING));
    }
    @Override public BlockState rotate(BlockState s, Rotation rotation) {
        return s.setValue(FACING, rotation.rotate(s.getValue(FACING)));
    }
    @Override public BlockState mirror(BlockState s, Mirror mirror) {
        return s.setValue(FACING, mirror.mirror(s.getValue(FACING)));
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        if (piece.wall()) {
            facing = ctx.getClickedFace();
            if (facing.getAxis().isVertical() || ctx.replacingClickedOnBlock()) return null;
        }
        var state = defaultBlockState().setValue(FACING, facing);
        return state.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (piece == FLOATING_CANDLE) return true;
        Direction side = piece.wall() ? state.getValue(FACING) : Direction.UP;
        var support = pos.relative(side.getOpposite());
        var surface = level.getBlockState(support);
        if (piece.tabletop()) return surface.is(LuminancyDeco.block(EMPTY_BENCH));
        if (surface.getBlock() instanceof dev.luminancy.WorkshopBlock
                || surface.getBlock() instanceof dev.luminancy.VestmentsBench) return false;
        return surface.isFaceSturdy(level, support, side);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState other,
                                            LevelAccessor level, BlockPos pos, BlockPos neighbor) {
        return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    // Forge calls onItemUseFirst before Block.use, including the parent's wand modes.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void interceptHolder(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof FurnitureBlock block
                && block.piece.holder() && event.getUseBlock() != Event.Result.DENY) {
            event.setUseItem(Event.Result.DENY);
            event.setUseBlock(Event.Result.ALLOW);
        }
    }

    static boolean upper(BlockState state) {
        return state.hasProperty(DOUBLE_BLOCK_HALF) && state.getValue(DOUBLE_BLOCK_HALF) == UPPER;
    }

    private static class Interactive extends FurnitureBlock implements EntityBlock {
        Interactive(Furnishing piece) { super(piece); }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return upper(state) ? null : new FurnitureEntity(pos, state);
        }

        @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity player, ItemStack stack) {
            if (stack.hasCustomHoverName() && level.getBlockEntity(pos) instanceof FurnitureEntity entity)
                entity.setName(stack.getHoverName());
        }

        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                               InteractionHand hand, BlockHitResult hit) {
            var base = upper(state) ? pos.below() : pos;
            if (!(level.getBlockEntity(base) instanceof FurnitureEntity entity)) return InteractionResult.FAIL;
            if (piece.holder() && hand == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty()
                    && entity.items.isEmpty() && entity.accepts(player.getOffhandItem())) return InteractionResult.PASS;
            if (!level.isClientSide && player instanceof ServerPlayer sp && entity.accessible(sp)) {
                if (piece.storage()) NetworkHooks.openScreen(sp, entity, buf -> buf.writeEnum(piece));
                else if (piece == GLOBE) entity.spin();
                else entity.transfer(sp, hand);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
            if (!next.is(this) && !level.isClientSide && !level.restoringBlockSnapshots
                    && level.getBlockEntity(pos) instanceof FurnitureEntity entity)
                Containers.dropContents(level, pos, entity.items);
            super.onRemove(state, level, pos, next, moving);
        }
    }

    // Like a door, only the lower half has loot. It also owns the entire inventory.
    private static final class Apothecary extends Interactive {
        Apothecary() {
            super(STANDING_APOTHECARY);
            registerDefaultState(defaultBlockState().setValue(DOUBLE_BLOCK_HALF, LOWER));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(DOUBLE_BLOCK_HALF);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            var lower = super.getStateForPlacement(ctx);
            var above = ctx.getClickedPos().above();
            var level = ctx.getLevel();
            var player = ctx.getPlayer();
            if (lower == null || level.isOutsideBuildHeight(above) || !level.getWorldBorder().isWithinBounds(above)
                    || !level.getBlockState(above).canBeReplaced(ctx)
                    || !level.isUnobstructed(lower.setValue(DOUBLE_BLOCK_HALF, UPPER), above, CollisionContext.empty())
                    || player != null && (!level.mayInteract(player, above)
                    || !player.mayUseItemAt(above, Direction.UP, ctx.getItemInHand()))) return null;
            return lower;
        }
        @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity player, ItemStack stack) {
            level.setBlock(pos.above(), state.setValue(DOUBLE_BLOCK_HALF, UPPER), UPDATE_ALL);
            super.setPlacedBy(level, pos, state, player, stack);
        }
        @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            if (!upper(state)) return super.canSurvive(state, level, pos);
            var below = level.getBlockState(pos.below());
            return below.is(this) && !upper(below);
        }
        @Override public BlockState updateShape(BlockState state, Direction side, BlockState other,
                                                LevelAccessor level, BlockPos pos, BlockPos neighbor) {
            if (side == (upper(state) ? Direction.DOWN : Direction.UP))
                return other.is(this) && upper(other) != upper(state)
                        ? state.setValue(FACING, other.getValue(FACING)) : Blocks.AIR.defaultBlockState();
            return super.updateShape(state, side, other, level, pos, neighbor);
        }
        @Override public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            if (!level.isClientSide && player.isCreative() && upper(state) && level.getBlockState(pos.below()).is(this))
                level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
            super.playerWillDestroy(level, pos, state, player);
        }
    }
}
