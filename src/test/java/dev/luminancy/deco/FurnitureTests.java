package dev.luminancy.deco;

import static dev.luminancy.deco.Furnishing.*;
import static dev.luminancy.deco.LuminancyDeco.block;
import static net.minecraft.world.InteractionHand.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

import dev.luminancy.*;
import java.util.List;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.*;

@GameTestHolder(Architecture.ID)
@PrefixGameTestTemplate(false)
public final class FurnitureTests {
    private static BlockPlaceContext click(ServerPlayer player, Furnishing piece, BlockPos support, Direction side) {
        var hit = new BlockHitResult(support.getCenter().relative(side,.5), side, support, false);
        return new BlockPlaceContext(player.level(), player, MAIN_HAND, new ItemStack(block(piece)), hit);
    }

    private static FurnitureEntity entity(ServerLevel level, BlockPos pos) {
        return (FurnitureEntity)level.getBlockEntity(pos);
    }

    @GameTest(template="empty")
    public static void furnishings(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var pos = h.absolutePos(new BlockPos(1,1,1));
        player.setPos(pos.south(2).getCenter());
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, block(EMPTY_BENCH).defaultBlockState());
        h.assertTrue(level.getBlockEntity(pos)==null && level.getBlockState(pos).isFaceSturdy(level,pos,Direction.UP), "Bench");
        for (var piece : Furnishing.values()) {
            var b = block(piece);
            h.assertTrue(b.asItem() instanceof BlockItem i && i.getBlock()==b, "Block item " + piece);
            var state = b.defaultBlockState();
            var loot = Block.getDrops(state,level,pos,null,null,new ItemStack(Items.DIAMOND_PICKAXE));
            h.assertTrue(loot.size()==1 && loot.get(0).is(b.asItem()) && loot.get(0).getCount()==1, "Loot " + piece);
            if (piece.tabletop()) {
                var ctx = click(player,piece,pos,Direction.UP);
                h.assertTrue(((BlockItem)b.asItem()).place(ctx).consumesAction() && level.getBlockState(pos.above()).is(b),
                        "Tabletop placement " + piece);
                h.assertTrue((level.getBlockEntity(pos.above())!=null)==piece.dynamic(),"Entity " + piece);
                if (piece==CANDELABRA) h.assertTrue(level.getBlockState(pos.above()).getLightEmission(level,pos.above())==15,"Light");
                level.removeBlock(pos.above(),false);
                for (var support : List.of(Industry.ARTISAN.get(), VestmentsBench.BLOCK.get())) {
                    level.setBlockAndUpdate(pos,support.defaultBlockState());
                    h.assertTrue(!state.canSurvive(level,pos.above()), "Wrong bench " + piece);
                }
                level.setBlockAndUpdate(pos,block(EMPTY_BENCH).defaultBlockState());
            }
        }
        level.removeBlock(pos,false);
        for (var piece : Furnishing.values()) {
            for (var side : Direction.values()) {
                var support = pos.relative(side.getOpposite());
                level.setBlockAndUpdate(support,Blocks.STONE.defaultBlockState());
                var state = block(piece).getStateForPlacement(click(player,piece,support,side));
                if (piece==STANDING_APOTHECARY && side==Direction.DOWN) {
                    h.assertTrue(state==null,"Apothecary needs two free cells");
                } else {
                    h.assertTrue(state!=null,"Placement " + piece + " " + side);
                    if (piece.wall() && side.getAxis().isHorizontal())
                        h.assertTrue(state.getValue(HORIZONTAL_FACING)==side,"Wall " + side);
                }
                level.removeBlock(support,false);
            }
            for (var old : List.of(Industry.ARTISAN.get(), VestmentsBench.BLOCK.get())) {
                level.setBlockAndUpdate(pos.below(),old.defaultBlockState());
                h.assertTrue(block(piece).getStateForPlacement(click(player,piece,pos.below(),Direction.UP))==null,
                        "Placed on Luminancy workstation " + piece);
            }
            level.removeBlock(pos.below(),false);
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void tomePiles(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var pos = h.absolutePos(new BlockPos(1,1,1));
        player.setPos(pos.south(2).getCenter());
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var book = block(STACKED_TOMES);
        var item = (BlockItem)book.asItem();
        var variants = new java.util.HashSet<Integer>();
        for (int i=0; i<32; i++) {
            var ctx = click(player,STACKED_TOMES,pos.below(),Direction.UP);
            h.assertTrue(item.place(ctx).consumesAction(),"First pile");
            var single = level.getBlockState(pos);
            int layout = single.getValue(FurnitureBlock.Tomes.BOTTOM);
            variants.add(layout);
            h.assertTrue(single.getShape(level,pos).max(Direction.Axis.Y)==.5,"Half height");
            h.assertTrue(item.place(click(player,STACKED_TOMES,pos,Direction.UP)).consumesAction(),"Second pile");
            var pair = level.getBlockState(pos);
            h.assertTrue(pair.getValue(FurnitureBlock.Tomes.BOTTOM)==layout && pair.getValue(FurnitureBlock.Tomes.TOP)>0
                    && pair.getShape(level,pos).max(Direction.Axis.Y)==1,"Two independent piles");
            var drops = Block.getDrops(pair,level,pos,null);
            h.assertTrue(drops.size()==1 && drops.get(0).is(item) && drops.get(0).getCount()==2,"Both piles returned");
            h.assertTrue(item.place(click(player,STACKED_TOMES,pos,Direction.UP)).consumesAction()
                    && level.getBlockState(pos.above()).is(book),"Third pile");
            level.removeBlock(pos.above(),false);
            level.removeBlock(pos,false);
        }
        h.assertTrue(variants.size()>1,"Repeated placement should vary");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void suspendCandles(GameTestHelper h) {
        var level = h.getLevel();
        var p = FakePlayerFactory.getMinecraft(level);
        var prev = p.gameMode.getGameModeForPlayer();
        var feet = h.absolutePos(new BlockPos(1,1,1));
        var candle = block(FLOATING_CANDLE);
        try {
            p.setPos(Vec3.atBottomCenterOf(feet));
            p.setItemInHand(MAIN_HAND, new ItemStack(Items.STONE,16));
            p.setShiftKeyDown(true);
            p.setItemInHand(OFF_HAND, new ItemStack(Items.RED_CANDLE));
            h.assertTrue(!FloatingCandleItem.gesture(p),"Dyed candle");
            p.setItemInHand(OFF_HAND, new ItemStack(Items.CANDLE));
            h.assertTrue(!FloatingCandleItem.gesture(p),"Ordinary candle");
            p.setItemInHand(OFF_HAND,new ItemStack(candle,32));
            p.setShiftKeyDown(false);
            h.assertTrue(!FloatingCandleItem.gesture(p),"Shift required");
            p.setShiftKeyDown(true);
            for (var mode : List.of(GameType.SURVIVAL,GameType.CREATIVE)) {
                p.gameMode.changeGameModeForPlayer(mode);
                for (Direction side : Direction.values()) {
                    p.setXRot(side==Direction.UP?-90:side==Direction.DOWN?90:0);
                    p.setYRot(side.getAxis().isHorizontal()?side.toYRot():0);
                    var target = side==Direction.DOWN ? feet.below() : feet.above().relative(side);
                    var stack = p.getOffhandItem();
                    int before = stack.getCount();
                    h.assertTrue(FloatingCandleItem.target(p).equals(target),"Look " + side);
                    level.setBlockAndUpdate(target,Blocks.STONE.defaultBlockState());
                    stack.use(level,p,OFF_HAND);
                    h.assertTrue(level.getBlockState(target).is(Blocks.STONE) && stack.getCount()==before,"Obstruction");
                    level.removeBlock(target,false);
                    stack.use(level,p,OFF_HAND);
                    stack.use(level,p,OFF_HAND);
                    h.assertTrue(level.getBlockState(target).is(candle) && level.getBlockState(target).getLightEmission(level,target)==3,
                            "Placement " + side);
                    h.assertTrue(stack.getCount()==before-(mode==GameType.CREATIVE?0:1)
                            && p.getMainHandItem().getCount()==16,"Candle consumption " + mode);
                    level.removeBlock(target,false);
                }
            }
        } finally {
            p.setShiftKeyDown(false); p.setXRot(0);
            p.getInventory().clearContent();
            p.gameMode.changeGameModeForPlayer(prev);
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void holdersAndSpin(GameTestHelper h) {
        var level = h.getLevel();
        var p = FakePlayerFactory.getMinecraft(level);
        var pos = h.absolutePos(new BlockPos(1,1,1));
        p.setPos(pos.south(2).getCenter());
        level.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos,block(EMPTY_BENCH).defaultBlockState());
        var target = pos.above();
        level.setBlockAndUpdate(target.north(),Blocks.STONE.defaultBlockState());
        for (var piece : List.of(WALL_WAND_DISPLAY,TABLETOP_WAND_DISPLAY,DISPLAY_PEDESTAL)) {
            level.setBlockAndUpdate(target,block(piece).defaultBlockState());
            var be = entity(level,target);
            if (piece.wand()) {
                p.setItemInHand(MAIN_HAND,new ItemStack(Items.STICK));
                be.transfer(p,MAIN_HAND);
                h.assertTrue(be.items.isEmpty(),"Rejected stick");
            }
            for (var rank : Rank.values()) {
                var stack = piece.wand() ? rank.apply(new ItemStack(Luminancy.LUMINANCE_WAND.get())) : new ItemStack(Items.STONE,64);
                stack.setHoverName(Component.literal("Test"));
                if (piece.wand()) {
                    stack.getOrCreateTagElement("luminancy:parts").putString("Part2","runic_handle");
                    stack.getOrCreateTag().putInt("LuminaThirds",90);
                    stack.getOrCreateTag().putBoolean("CustomData",true);
                }
                var expected = stack.copyWithCount(1);
                p.setItemInHand(MAIN_HAND,stack);
                var hit = new BlockHitResult(target.getCenter(),Direction.SOUTH,target,false);
                p.gameMode.useItemOn(p,level,stack,MAIN_HAND,hit);
                h.assertTrue(stack.getCount()==(piece.wand()?0:63),"Deposit " + piece);
                be.load(be.saveWithoutMetadata());
                h.assertTrue(ItemStack.matches(be.items.getItem(0),expected),"Saved stack " + piece);
                p.setItemInHand(MAIN_HAND,new ItemStack(Items.DIAMOND));
                be.transfer(p,MAIN_HAND);
                p.setItemInHand(MAIN_HAND,ItemStack.EMPTY);
                p.setPos(pos.south(12).getCenter());
                be.transfer(p,MAIN_HAND);
                h.assertTrue(ItemStack.matches(be.items.getItem(0),expected),"Unauthorized removal");
                p.setPos(pos.south(2).getCenter());
                be.transfer(p,MAIN_HAND);
                h.assertTrue(be.items.isEmpty() && ItemStack.matches(p.getMainHandItem(),expected),"Retrieval");
            }
            level.removeBlock(target,false);
        }
        level.setBlockAndUpdate(target,block(GLOBE).defaultBlockState());
        var globe = entity(level,target);
        long t = level.getGameTime();
        h.assertTrue(globe.rotation(t+1000)==0,"Globe must start still");
        globe.spin();
        var saved = globe.saveWithoutMetadata();
        saved.putLong("SpinStart",t-15);
        globe.load(saved);
        double angle = globe.rotation(t);
        globe.spin();
        h.assertTrue(angle==globe.rotation(t) && globe.rotation(t+90)==globe.rotation(t+1000),"Globe retrigger and stop");
        var observer = new FurnitureEntity(target,globe.getBlockState());
        observer.load(globe.getUpdateTag());
        h.assertTrue(observer.rotation(t+42)==globe.rotation(t+42),"Late observer");
        p.getInventory().clearContent();
        h.succeed();
    }

    @GameTest(template="empty")
    public static void storageLimits(GameTestHelper h) {
        var l = h.getLevel();
        var p = FakePlayerFactory.getMinecraft(l);
        var pos = h.absolutePos(new BlockPos(1,1,1));
        p.setPos(pos.south(2).getCenter());
        l.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(pos,block(EMPTY_BENCH).defaultBlockState());
        for (var jar : List.of(SMALL_INGREDIENT_JAR, MEDIUM_INGREDIENT_JAR, LARGE_INGREDIENT_JAR)) {
            l.setBlockAndUpdate(pos.above(),block(jar).defaultBlockState());
            var be = entity(l,pos.above());
            var menu = new StorageMenu(1,p.getInventory(),be.items);
            for (var item : List.of(Items.STONE, Items.ENDER_PEARL, Items.IRON_PICKAXE)) {
                int limit = Math.min(item.getMaxStackSize(),jar.limit);
                p.getInventory().clearContent();
                var stack = new ItemStack(item,item.getMaxStackSize()).setHoverName(Component.literal("First"));
                p.getInventory().setItem(9,stack);
                menu.quickMoveStack(p,1);
                h.assertTrue(be.items.getItem(0).getCount()==limit && stack.getCount()==item.getMaxStackSize()-limit,"Quick move " + jar);
                menu.setCarried(new ItemStack(item));
                menu.clicked(0,0,ClickType.PICKUP,p);
                h.assertTrue(be.items.getItem(0).hasCustomHoverName() && menu.getCarried().getCount()==1,"Metadata");
                menu.setCarried(ItemStack.EMPTY);
                menu.quickMoveStack(p,0);
                h.assertTrue(be.items.isEmpty() && p.getInventory().countItem(item)==item.getMaxStackSize(),"Return " + jar);
            }
            for (var mode : List.of(ClickType.PICKUP, ClickType.SWAP, ClickType.QUICK_CRAFT)) {
                p.getInventory().clearContent();
                var stack = new ItemStack(Items.DIRT,64);
                if (mode==ClickType.SWAP) p.getInventory().setItem(0,stack);
                else menu.setCarried(stack);
                if (mode==ClickType.QUICK_CRAFT) {
                    menu.clicked(-999,0,mode,p); menu.clicked(0,1,mode,p); menu.clicked(-999,2,mode,p);
                } else menu.clicked(0,0,mode,p);
                var rest = mode==ClickType.SWAP ? p.getInventory().getItem(0) : menu.getCarried();
                h.assertTrue(be.items.getItem(0).getCount()==jar.limit && rest.getCount()==64-jar.limit,"Limit " + mode + jar);
                be.items.clearContent(); menu.setCarried(ItemStack.EMPTY);
            }
            p.getInventory().clearContent();
            be.items.setItem(0,new ItemStack(Items.STONE,jar.limit-1));
            menu.setCarried(new ItemStack(Items.STONE,2));
            menu.clicked(0,0,ClickType.PICKUP,p);
            h.assertTrue(be.items.getItem(0).getCount()==jar.limit && menu.getCarried().getCount()==1,"Merge remainder");
            be.items.clearContent();
            l.removeBlock(pos.above(),false);
            h.assertTrue(!menu.stillValid(p),"Stale menu");
        }
        l.setBlockAndUpdate(pos.above().north(),Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(pos.above(),block(POTION_WALL_SHELF).defaultBlockState());
        var shelf = entity(l,pos.above());
        var menu = new StorageMenu(2,p.getInventory(),shelf.items);
        for (var item : List.of(Items.GLASS_BOTTLE,Items.MILK_BUCKET,Items.HONEY_BOTTLE)) {
            p.getInventory().setItem(9,new ItemStack(item));
            h.assertTrue(menu.quickMoveStack(p,6).isEmpty() && shelf.items.isEmpty(),"Rejected " + item);
        }
        for (var item : List.of(Items.POTION,Items.SPLASH_POTION,Items.LINGERING_POTION)) {
            p.getInventory().setItem(9,new ItemStack(item,7));
            menu.quickMoveStack(p,6);
            for (int i=0;i<6;i++) h.assertTrue(shelf.items.getItem(i).getCount()==1,"Potion count");
            h.assertTrue(p.getInventory().getItem(9).getCount()==1,"Potion remainder");
            shelf.items.clearContent();
        }
        p.getInventory().clearContent();
        h.succeed();
    }

    @GameTest(template="empty")
    public static void apothecaryHalves(GameTestHelper h) {
        var l = h.getLevel();
        var p = FakePlayerFactory.getMinecraft(l);
        var pos = h.absolutePos(new BlockPos(1,1,1));
        p.setPos(pos.south(2).getCenter());
        var b = block(STANDING_APOTHECARY);
        l.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(pos.above(),Blocks.STONE.defaultBlockState());
        h.assertTrue(b.getStateForPlacement(click(p,STANDING_APOTHECARY,pos.below(),Direction.UP))==null,"Blocked upper");
        l.removeBlock(pos.above(),false);
        for (var breakAt : List.of(pos,pos.above())) {
            var ctx = click(p,STANDING_APOTHECARY,pos.below(),Direction.UP);
            h.assertTrue(((BlockItem)b.asItem()).place(ctx).consumesAction(),"Tall placement");
            var be = entity(l,pos);
            h.assertTrue(be!=null && l.getBlockEntity(pos.above())==null && l.getBlockState(pos.above()).is(b),"One owner");
            be.items.setItem(0,new ItemStack(Items.DIAMOND,4));
            be.items.setItem(5,new ItemStack(Items.GOLD_INGOT));
            be.items.setItem(9,new ItemStack(Items.EMERALD,7));
            var saved = be.saveWithoutMetadata();
            be.items.clearContent();
            be.load(saved);
            h.assertTrue(be.items.getItem(1).isEmpty() && be.items.getItem(5).is(Items.GOLD_INGOT),"Slot order");
            var first = new StorageMenu(1,p.getInventory(),be.items);
            var second = new StorageMenu(2,p.getInventory(),be.items);
            first.clicked(5,0,ClickType.PICKUP,p);
            h.assertTrue(second.getSlot(5).getItem().isEmpty(),"Shared inventory");
            first.clicked(5,0,ClickType.PICKUP,p);
            p.gameMode.destroyBlock(breakAt);
            h.assertTrue(l.isEmptyBlock(pos) && l.isEmptyBlock(pos.above()) && !first.stillValid(p),"Cleanup " + breakAt);
            var drops = l.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(1.1));
            for (var item : List.of(b.asItem(),Items.DIAMOND,Items.GOLD_INGOT,Items.EMERALD)) {
                int total = drops.stream().map(ItemEntity::getItem).filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();
                h.assertTrue(total==(item==Items.DIAMOND?4:item==Items.EMERALD?7:1),"Drops " + item + " " + total + " at " + breakAt);
            }
            drops.forEach(ItemEntity::discard);
        }
        h.succeed();
    }
}
