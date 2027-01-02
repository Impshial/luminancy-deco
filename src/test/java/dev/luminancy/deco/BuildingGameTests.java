package dev.luminancy.deco;

import static dev.luminancy.deco.Architecture.*;
import static dev.luminancy.deco.Architecture.Form.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.*;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public final class BuildingGameTests {
    private static final BlockPos CENTER = new BlockPos(1,1,1);

    private static Block block(Style style, Form form) {
        return ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath(ID, style.id(form)));
    }

    private static BlockPlaceContext click(ServerLevel level, Block block, BlockPos support, Direction side, double y) {
        Vec3 hit = Vec3.atBottomCenterOf(support).add(side.getStepX() * .5, y, side.getStepZ() * .5);
        return new BlockPlaceContext(level, FakePlayerFactory.getMinecraft(level), InteractionHand.MAIN_HAND,
                new ItemStack(block), new BlockHitResult(hit,side,support,false));
    }

    private static void drops(GameTestHelper h, BlockState state, BlockPos pos, int count) {
        var tool = new ItemStack(Items.IRON_PICKAXE);
        h.assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE) && state.requiresCorrectToolForDrops()
                && tool.isCorrectToolForDrops(state), "Pickaxe " + state);
        var loot = Block.getDrops(state,h.getLevel(),pos,null,null,tool);
        h.assertTrue(loot.size() == 1 && loot.get(0).is(state.getBlock().asItem())
                && loot.get(0).getCount() == count, "Wrong loot " + state + " " + loot);
    }

    @GameTest(template = "empty")
    public static void everyBlockPlacesAndDrops(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(CENTER);
        var player = FakePlayerFactory.getMinecraft(level);
        player.setYRot(180);
        h.assertTrue(ForgeRegistries.BLOCKS.getKeys().stream().filter(id -> id.getNamespace().equals(ID)).count() == 635,
                "Unexpected Deco block count");
        h.assertTrue(ForgeRegistries.ITEMS.getKeys().stream().filter(id -> id.getNamespace().equals(ID)).count() == 639,
                "Unexpected Deco item count");
        level.setBlockAndUpdate(p.north(), Blocks.STONE.defaultBlockState());
        for (Style style : STYLES) for (Form form : Form.values()) {
            var block = block(style,form);
            var id = ResourceLocation.fromNamespaceAndPath(ID,style.id(form));
            h.assertTrue(block.asItem() instanceof BlockItem item && item.getBlock() == block &&
                    id.equals(ForgeRegistries.ITEMS.getKey(item)), "Missing BlockItem " + id);
            var context = click(level, block, p.north(), Direction.SOUTH, .2);
            var result = ((BlockItem)block.asItem()).place(context);
            var state = level.getBlockState(p);
            h.assertTrue(result.consumesAction() && state.is(block), "Failed to place " + id);
            drops(h,state,p,1);
            level.removeBlock(p,false);
            if (state.hasProperty(WATERLOGGED)) {
                level.setBlockAndUpdate(p, Blocks.WATER.defaultBlockState());
                var wet = block.getStateForPlacement(click(level,block,p.north(),Direction.SOUTH,.2));
                h.assertTrue(wet != null && wet.getValue(WATERLOGGED) && wet.getFluidState().is(Fluids.WATER),
                        "Waterlogging " + id);
                level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void creativeOrderAndColumnDimensions(GameTestHelper h) {
        var level = h.getLevel();
        CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.fromNamespaceAndPath(ID, ID));
        var entries = List.copyOf(tab.getDisplayItems());
        h.assertTrue(entries.size() == 639 && entries.stream().map(ItemStack::getItem).distinct().count() == 639, "Creative entry count");
        int index = 0;
        for (var style : STYLES) {
            for (var form : Form.values())
                h.assertTrue(entries.get(index++).is(block(style,form).asItem()), "Tab order " + style.id(form));
            int y = 0;
            for (var form : List.of(PILLAR_BASE, PILLAR, PILLAR, PILLAR_CAPITAL)) {
                var p = h.absolutePos(new BlockPos(1, y++, 1));
                var state = block(style,form).defaultBlockState();
                level.setBlockAndUpdate(p,state);
                var collision = state.getCollisionShape(level,p);
                h.assertTrue(state.getShape(level,p) == collision, "Column collision " + form);
                for (int row = 0; row < 16; row++) {
                    int height = form == PILLAR_CAPITAL ? 15 - row : row;
                    double inset = form == PILLAR || height >= 8 ? 1 : height >= 4 ? .5 : 0;
                    double sample = (row + .5) / 16;
                    var slices = collision.toAabbs().stream().filter(a -> a.minY < sample && a.maxY > sample).toList();
                    for (var axis : List.of(Direction.Axis.X, Direction.Axis.Z)) {
                        double min = slices.stream().mapToDouble(a -> a.min(axis)).min().orElseThrow();
                        double max = slices.stream().mapToDouble(a -> a.max(axis)).max().orElseThrow();
                        h.assertTrue(min == inset / 16 && max == 1 - min, form + " row " + row);
                    }
                }
            }
        }
        for (var piece : Furnishing.values())
            h.assertTrue(entries.get(index++).is(LuminancyDeco.block(piece).asItem()), "Tab order " + piece);
        for (String name : List.of("tenebris_dye", "lysium_dye", "velslate_dye", "corslate_dye")) {
            var id = ResourceLocation.fromNamespaceAndPath(ID, name);
            var item = entries.get(index++).getItem();
            h.assertTrue(item.getClass() == Item.class && id.equals(ForgeRegistries.ITEMS.getKey(item))
                    && !ForgeRegistries.BLOCKS.containsKey(id) && !new ItemStack(item).is(net.minecraftforge.common.Tags.Items.DYES),
                    "Standalone dye " + name);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void survivalAndCreativeRemoval(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(CENTER);
        var player = FakePlayerFactory.getMinecraft(level);
        var previous = player.gameMode.getGameModeForPlayer();
        var held = player.getMainHandItem();
        try {
            for (var mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                player.gameMode.changeGameModeForPlayer(mode);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
                level.setBlockAndUpdate(p.north(), Blocks.STONE.defaultBlockState());
                for (var form : List.of(TRIM, SMALL_BRICK_SLAB, PILLAR_CAPITAL)) {
                    var block = block(STYLES.get(5), form);
                    var placed = block.getStateForPlacement(click(level,block,p.north(),Direction.SOUTH,.8));
                    if (form == SMALL_BRICK_SLAB) placed = placed.setValue(SLAB_TYPE,SlabType.DOUBLE);
                    level.setBlockAndUpdate(p,placed);
                    h.assertTrue(player.gameMode.destroyBlock(p) && level.isEmptyBlock(p), "Break " + form);
                    var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(.25));
                    if (mode == GameType.CREATIVE) h.assertTrue(drops.isEmpty(), "Creative drop " + form);
                    else h.assertTrue(drops.size() == 1 && drops.get(0).getItem().is(block.asItem())
                            && drops.get(0).getItem().getCount() == (form == SMALL_BRICK_SLAB ? 2 : 1),
                            "Survival drop " + form);
                    drops.forEach(ItemEntity::discard);
                }
            }
        } finally {
            player.gameMode.changeGameModeForPlayer(previous);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void slabStairAndWallStates(GameTestHelper h) {
        var l = h.getLevel();
        var p = h.absolutePos(CENTER);
        var player = FakePlayerFactory.getMinecraft(l);
        player.setYRot(180);
        for (var style : STYLES) for (var family : List.of(BLOCK, BRICKS, SMALL_BRICKS)) {
            Block slab = block(style, Form.values()[family.ordinal()+1]);
            Block stairs = block(style, Form.values()[family.ordinal()+2]);
            Block wall = block(style, Form.values()[family.ordinal()+3]);
            h.assertTrue(slab.defaultBlockState().is(BlockTags.SLABS) && stairs.defaultBlockState().is(BlockTags.STAIRS)
                    && wall.defaultBlockState().is(BlockTags.WALLS), "Shape tags " + style);
            l.setBlockAndUpdate(p.west(), Blocks.STONE.defaultBlockState());
            for (boolean top : new boolean[]{true,false}) {
                double y = top ? .75 : .25;
                var single = slab.getStateForPlacement(click(l,slab,p.west(),Direction.EAST,y));
                h.assertTrue(single.getValue(SLAB_TYPE) == (top ? SlabType.TOP : SlabType.BOTTOM), "Slab half");
                l.setBlockAndUpdate(p,single);
                var merged = slab.getStateForPlacement(click(l,slab,p,top ? Direction.DOWN : Direction.UP,.5));
                h.assertTrue(merged.getValue(SLAB_TYPE) == SlabType.DOUBLE, "Merging " + slab);
                drops(h,merged,p,2);
                l.removeBlock(p,false);
                var straight = stairs.getStateForPlacement(click(l,stairs,p.west(),Direction.EAST,y));
                h.assertTrue(straight.getValue(HALF) == (top ? Half.TOP : Half.BOTTOM)
                        && straight.getValue(STAIRS_SHAPE) == StairsShape.STRAIGHT, "Stair half");
                l.setBlockAndUpdate(p,straight);
                var cross = straight.setValue(HORIZONTAL_FACING,Direction.EAST);
                l.setBlockAndUpdate(p.north(),cross);
                h.assertTrue(l.getBlockState(p).getValue(STAIRS_SHAPE) == StairsShape.OUTER_RIGHT, "Outer corner");
                l.removeBlock(p.north(),false);
                l.setBlockAndUpdate(p.south(),cross);
                h.assertTrue(l.getBlockState(p).getValue(STAIRS_SHAPE) == StairsShape.INNER_RIGHT, "Inner corner");
                l.removeBlock(p.south(),false);
                l.removeBlock(p,false);
            }
            l.removeBlock(p.west(),false);
            l.setBlockAndUpdate(p,wall.defaultBlockState());
            h.assertTrue(l.getBlockState(p).getValue(WallBlock.UP), "Isolated post");
            l.setBlockAndUpdate(p.east(),Blocks.COBBLESTONE_WALL.defaultBlockState());
            l.setBlockAndUpdate(p.west(),wall.defaultBlockState());
            var run = l.getBlockState(p);
            h.assertTrue(!run.getValue(WallBlock.UP) && run.getValue(WallBlock.EAST_WALL) == WallSide.LOW
                    && run.getCollisionShape(l,p).max(Direction.Axis.Y) == 1.5, "Straight wall " + run);
            l.setBlockAndUpdate(p.above(),Blocks.STONE.defaultBlockState());
            h.assertTrue(l.getBlockState(p).getValue(WallBlock.EAST_WALL) == WallSide.TALL, "Tall wall");
            l.setBlockAndUpdate(p.above(),wall.defaultBlockState());
            h.assertTrue(l.getBlockState(p).getValue(WallBlock.UP), "Stacked post");
            l.removeBlock(p.above(),false);
            l.setBlockAndUpdate(p.north(),Blocks.STONE.defaultBlockState());
            h.assertTrue(l.getBlockState(p).getValue(WallBlock.UP)
                    && l.getBlockState(p).getValue(WallBlock.NORTH_WALL) == WallSide.LOW, "Wall junction");
            l.removeBlock(p.east(),false);
            h.assertTrue(l.getBlockState(p).getValue(WallBlock.UP)
                    && l.getBlockState(p).getValue(WallBlock.EAST_WALL) == WallSide.NONE, "Wall corner");
            l.removeBlock(p.north(),false);
            l.setBlockAndUpdate(p.east(),Blocks.OAK_FENCE_GATE.defaultBlockState());
            h.assertTrue(l.getBlockState(p).getValue(WallBlock.EAST_WALL) != WallSide.NONE, "Fence gate");
            for (BlockPos pos : List.of(p.east(),p.west(),p)) l.removeBlock(pos,false);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void trimFacesAndDrops(GameTestHelper h) {
        var l = h.getLevel();
        var support = h.absolutePos(CENTER);
        for (var style : STYLES) {
            var trim = block(style,TRIM);
            for (var side : Direction.Plane.HORIZONTAL) for (double y : new double[]{.25,.5,.75}) {
                var p = support.relative(side);
                l.setBlockAndUpdate(support,Blocks.STONE.defaultBlockState());
                for (var vertical : List.of(Direction.UP,Direction.DOWN)) {
                    var placed = trim.getStateForPlacement(click(l,trim,support,vertical,.5));
                    h.assertTrue(placed != null && placed.getValue(HALF) == (vertical == Direction.UP ? Half.BOTTOM : Half.TOP),
                            "Vertical trim " + vertical);
                    h.assertTrue(trim.getStateForPlacement(click(l,trim,p,vertical,.5)) != null, "Replaceable hit");
                }
                var state = trim.getStateForPlacement(click(l,trim,support,side,y));
                h.assertTrue(state != null && state.getValue(HORIZONTAL_FACING) == side
                        && state.getValue(HALF) == (y >= .5 ? Half.TOP : Half.BOTTOM), "Trim placement");
                l.setBlockAndUpdate(p,state);
                var shape = state.getShape(l,p);
                var axis = side.getAxis();
                boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                h.assertTrue(shape.min(axis) == (positive ? 0 : .75) && shape.max(axis) == (positive ? .25 : 1)
                        && shape.min(Direction.Axis.Y) == (y >= .5 ? .5 : 0)
                        && shape.max(Direction.Axis.Y) == (y >= .5 ? 1 : .5)
                        && shape == state.getCollisionShape(l,p), "Trim bounds " + state);
                h.assertTrue(state.rotate(Rotation.CLOCKWISE_90).getValue(HORIZONTAL_FACING) == side.getClockWise()
                        && state.mirror(Mirror.LEFT_RIGHT).getValue(HORIZONTAL_FACING) == Mirror.LEFT_RIGHT.mirror(side)
                        && state.mirror(Mirror.FRONT_BACK).getValue(HALF) == state.getValue(HALF), "Trim transform");
                l.removeBlock(support,false);
                h.assertTrue(l.getBlockState(p).is(trim), "Trim persisted");
                l.destroyBlock(p,true);
                var items = l.getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(.5));
                h.assertTrue(items.size() == 1 && items.get(0).getItem().is(trim.asItem())
                        && items.get(0).getItem().getCount() == 1, "Trim drops " + items);
                items.forEach(ItemEntity::discard);
            }
        }
        h.succeed();
    }
}
