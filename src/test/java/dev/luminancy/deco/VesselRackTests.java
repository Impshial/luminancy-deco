package dev.luminancy.deco;

import static dev.luminancy.deco.Furnishing.SOUL_VESSEL_RACK;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.inventory.ClickType.*;

import dev.luminancy.Luminancy;
import dev.luminancy.SoulVessel;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.*;

@GameTestHolder(Architecture.ID)
@PrefixGameTestTemplate(false)
public final class VesselRackTests {
    @GameTest(template="empty")
    public static void rackMenu(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var pos = h.absolutePos(new BlockPos(1,1,1));
        player.setPos(pos.south(2).getCenter());
        level.setBlockAndUpdate(pos,LuminancyDeco.block(SOUL_VESSEL_RACK).defaultBlockState());
        var rack = (FurnitureEntity)level.getBlockEntity(pos);
        h.assertTrue(level.getBlockState(pos).getShape(level,pos).max(Direction.Axis.Y) == 1,
                "Binder Rack reaches the top of the block");
        var items = rack.items;
        var inv = player.getInventory();
        h.assertTrue(rack.getDisplayName().getString().equals("Binder Rack"), "Binder Rack menu title");
        inv.clearContent();
        var menu = new StorageMenu(1,inv,items);
        var other = new StorageMenu(2,inv,items);
        var vessel = Luminancy.SOUL_VESSEL.get();
        h.assertTrue(items.getContainerSize()==6 && items.getMaxStackSize()==1
                && !rack.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent(),"Six single slots with no automation");
        try {
            for (var item : new Item[]{Items.POTION,Items.STONE,vessel}) {
                boolean allowed = item == vessel;
                int size = allowed ? 16 : 1;
                inv.setItem(9,new ItemStack(item,size));
                menu.clicked(6,0,QUICK_MOVE,player);
                h.assertTrue(inv.getItem(9).getCount()==(allowed?10:1),"Quick move remainder");
                for (int i=0;i<6;i++) h.assertTrue(items.getItem(i).getCount()==(allowed?1:0),"Quick move slot "+i);
                items.clearContent();
                menu.setCarried(new ItemStack(item,size));
                menu.clicked(1,0,PICKUP,player);
                h.assertTrue(other.getSlot(1).getItem().getCount()==(allowed?1:0)
                        && menu.getCarried().getCount()==(allowed?15:1),"Single click and second viewer");
                items.clearContent();
                menu.setCarried(new ItemStack(item,size));
                menu.clicked(-999,0,QUICK_CRAFT,player);
                for (int i=0;i<6;i++) menu.clicked(i,1,QUICK_CRAFT,player);
                menu.clicked(-999,2,QUICK_CRAFT,player);
                h.assertTrue(menu.getCarried().getCount()==(allowed?10:1),"Drag remainder");
                for (int i=0;i<6;i++) h.assertTrue(items.getItem(i).getCount()==(allowed?1:0),"Drag slot "+i);
                menu.setCarried(ItemStack.EMPTY);
            }
            for (int i=0;i<36;i++) inv.setItem(i,new ItemStack(Items.STONE,64));
            h.assertTrue(menu.quickMoveStack(player,2).isEmpty() && items.getItem(2).is(vessel),"Full inventory");
            inv.setItem(3,ItemStack.EMPTY);
            menu.clicked(2,0,QUICK_MOVE,player);
            h.assertTrue(inv.getItem(3).is(vessel) && other.getSlot(2).getItem().isEmpty(),"Remove without shifting slots");
            var observer = new FurnitureEntity(pos,rack.getBlockState());
            observer.load(rack.getUpdateTag());
            for (int i=0;i<6;i++) h.assertTrue(observer.items.getItem(i).isEmpty()==(i==2),"Late viewer slot "+i);
        } finally {
            inv.clearContent();
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void occupiedVessel(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var pos = h.absolutePos(new BlockPos(1,1,1));
        var state = LuminancyDeco.block(SOUL_VESSEL_RACK).defaultBlockState();
        var previous = player.gameMode.getGameModeForPlayer();
        player.setPos(pos.south(2).getCenter());
        player.getInventory().clearContent();
        level.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos,state);
        var rack = (FurnitureEntity)level.getBlockEntity(pos);
        var vessel = Luminancy.SOUL_VESSEL.get();
        var hit = new BlockHitResult(pos.getCenter(),Direction.SOUTH,pos,false);
        try {
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            var mob = EntityType.PIG.create(level);
            mob.moveTo(pos.south(),0,0);
            mob.setCustomName(Component.literal("Rack test"));
            mob.setHealth(4);
            h.assertTrue(level.addFreshEntity(mob),"Spawn test pig");
            player.setItemInHand(MAIN_HAND,new ItemStack(vessel).setHoverName(Component.literal("First vessel")));
            MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player,MAIN_HAND,mob));
            var full = player.getMainHandItem().copy();
            h.assertTrue(SoulVessel.isOccupied(full) && mob.isRemoved(),"Capture via Luminancy");
            player.setShiftKeyDown(true);
            for (int i=0;i<6;i++) rack.items.setItem(i,new ItemStack(vessel));
            player.gameMode.useItemOn(player,level,player.getMainHandItem(),MAIN_HAND,hit);
            h.assertTrue(ItemStack.matches(full,player.getMainHandItem()) && level.getEntity(mob.getUUID())==null,
                    "Full rack must not release a creature");
            rack.items.removeItem(3,1);
            player.gameMode.useItemOn(player,level,player.getMainHandItem(),MAIN_HAND,hit);
            player.setShiftKeyDown(false);
            h.assertTrue(player.getMainHandItem().isEmpty() && ItemStack.matches(full,rack.items.getItem(3)),"Deposit");
            var saved = rack.saveWithoutMetadata();
            rack.items.clearContent();
            rack.load(saved);
            h.assertTrue(ItemStack.matches(full,rack.items.getItem(3)),"Serialized occupied stack");
            var menu = new StorageMenu(3,player.getInventory(),rack.items);
            menu.clicked(3,0,QUICK_MOVE,player);
            h.assertTrue(ItemStack.matches(full,player.getInventory().getItem(8)),"Retrieved identity");
            menu.clicked(6+27+8,0,QUICK_MOVE,player);
            h.assertTrue(ItemStack.matches(full,rack.items.getItem(3)) && player.getInventory().isEmpty(),"Return vessel");
            h.assertTrue(player.gameMode.destroyBlock(pos),"Break rack");
            var drops = level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(1));
            h.assertTrue(drops.size()==7 && drops.stream().allMatch(d->d.getItem().getCount()==1)
                    && drops.stream().filter(d->d.getItem().is(vessel)).count()==6
                    && drops.stream().anyMatch(d->d.getItem().is(state.getBlock().asItem()) && !d.getItem().hasTag()),
                    "One empty rack and six separate Binders");
            var recovered = drops.stream().map(ItemEntity::getItem).filter(SoulVessel::isOccupied).toList();
            h.assertTrue(recovered.size()==1 && ItemStack.matches(full,recovered.get(0)) && level.getEntity(mob.getUUID())==null,
                    "One intact occupied vessel");
            player.setItemInHand(MAIN_HAND,recovered.get(0));
            drops.forEach(ItemEntity::discard);
            var floor = new BlockHitResult(pos.getCenter().add(0,-.5,0),Direction.UP,pos.below(),false);
            player.gameMode.useItemOn(player,level,player.getMainHandItem(),MAIN_HAND,floor);
            var restored = (Mob)level.getEntity(mob.getUUID());
            h.assertTrue(restored!=null && restored.getHealth()==4 && restored.getName().getString().equals("Rack test")
                    && !SoulVessel.isOccupied(player.getMainHandItem()),"Release after retrieval");
            restored.discard();
        } finally {
            player.setShiftKeyDown(false);
            player.getInventory().clearContent();
            player.gameMode.changeGameModeForPlayer(previous);
        }
        h.succeed();
    }
}
