package dev.luminancy.deco;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HALF;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class TrimBlock extends ProfileBlock {
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][2];
    static {
        for (Half half : Half.values()) {
            var boxes = Architecture.trim(half == Half.TOP);
            var face = Direction.NORTH;
            for (int i = 0; i < 4; i++) {
                SHAPES[face.get2DDataValue()][half.ordinal()] = outline(boxes);
                boxes = boxes.stream().map(Architecture.Box::turn).toList();
                face = face.getClockWise();
            }
        }
    }

    TrimBlock(Properties properties) {
        super(properties, Architecture.trim(true));
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(HALF, Half.TOP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_FACING, HALF);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(HORIZONTAL_FACING).get2DDataValue()][state.getValue(HALF).ordinal()];
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = context.getClickedFace();
        var pos = context.getClickedPos();
        Direction facing = side.getAxis().isHorizontal() ? side : context.getHorizontalDirection().getOpposite();
        if (FurnitureBlock.workstation(context.getLevel().getBlockState(pos.below()))
                || FurnitureBlock.workstation(context.getLevel().getBlockState(pos.relative(facing.getOpposite())))) return null;
        boolean upper = side == Direction.DOWN || (side != Direction.UP && context.getClickLocation().y - pos.getY() >= .5);
        return super.getStateForPlacement(context).setValue(HORIZONTAL_FACING, facing)
                .setValue(HALF, upper ? Half.TOP : Half.BOTTOM);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(HORIZONTAL_FACING, mirror.mirror(state.getValue(HORIZONTAL_FACING)));
    }
}
