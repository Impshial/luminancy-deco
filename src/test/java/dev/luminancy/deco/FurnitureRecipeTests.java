package dev.luminancy.deco;

import static dev.luminancy.deco.Furnishing.*;
import static dev.luminancy.deco.LuminancyDeco.block;

import dev.luminancy.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.*;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(Architecture.ID)
@PrefixGameTestTemplate(false)
public final class FurnitureRecipeTests {
    private static final String KEYS = "CGNPSTVQBDKHOFILRYWJMUZ1234";
    private static final String[] IDS = ("candle gold_ingot gold_nugget dark_oak_planks dark_oak_slab stick "
            + "glass_pane compass blue_dye green_dye book chain crying_obsidian luminancy:infused_glowstone_dust "
            + "luminancy:steel_ingot luminancy:infused_lumite_shard luminancy:iron_gear "
            + "luminancy:polished_crying_obsidian luminancy_deco:glass_wall_cabinet luminancy_deco:small_ingredient_jar "
            + "luminancy_deco:medium_ingredient_jar luminancy_deco:luminite_block luminancy_deco:alabastite_block "
            + "luminancy_deco:tenebris_block luminancy_deco:lysium_block luminancy_deco:velslate_block "
            + "luminancy_deco:corslate_block").split(" ");
    private static final Map<Furnishing,String> LAYOUTS = Map.ofEntries(
            Map.entry(FLOATING_CANDLE,"CF"), Map.entry(CANDELABRA,"CCC/GIG/.G."),
            Map.entry(EMPTY_BENCH,"SSS/P.P/P.P"), Map.entry(TABLETOP_WAND_DISPLAY,"N.N/T.T/.S."),
            Map.entry(WALL_WAND_DISPLAY,"N.N/T.T/.P."), Map.entry(POTION_WALL_SHELF,"SS/TT/SS"),
            Map.entry(SOUL_VESSEL_RACK,"SSS/N.N/SSS"),
            Map.entry(GLASS_WALL_CABINET,"PVP/PVP/PNP"), Map.entry(STANDING_APOTHECARY,"VWV/.W./PPP"),
            Map.entry(SMALL_INGREDIENT_JAR,".S./V.V/.V."), Map.entry(MEDIUM_INGREDIENT_JAR,"VJV/.V."),
            Map.entry(LARGE_INGREDIENT_JAR,"VMV/.V."),
            Map.entry(GLOBE,".R./BQD/GSG"), Map.entry(DISPLAY_PEDESTAL,".L./GYG/Y.Y"),
            Map.entry(STACKED_TOMES,"K/K/K"), Map.entry(SCALES,"GGG/H.H/.I."),
            Map.entry(CRYING_OBSIDIAN_OBELISK,"O/O/O"), Map.entry(LUMINITE_OBELISK,"U/U/U"),
            Map.entry(ALABASTITE_OBELISK,"Z/Z/Z"), Map.entry(TENEBRIS_OBELISK,"1/1/1"),
            Map.entry(LYSIUM_OBELISK,"2/2/2"), Map.entry(VELSLATE_OBELISK,"3/3/3"),
            Map.entry(CORSLATE_OBELISK,"4/4/4"));

    private static ItemStack input(char c) {
        return new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(IDS[KEYS.indexOf(c)]))));
    }

    @GameTest(template="empty", timeoutTicks=600)
    public static void furnishingRoutes(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var p = h.absolutePos(new BlockPos(1,1,1));
        var table = p.east();
        level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p, Industry.ARTISAN.get().defaultBlockState());
        level.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
        var bench = (ArtisanBench)level.getBlockEntity(p);
        for (var piece : Furnishing.values()) {
            var rows = LAYOUTS.get(piece).split("/");
            int w = rows[0].length();
            for (int y = 0; y <= 3-rows.length; y++) for (int x = 0; x <= 3-w; x++)
                for (boolean mirror : List.of(true,false)) {
                    var grid = new TransientCraftingContainer(player.inventoryMenu,3,3);
                    for (int row=0;row<rows.length;row++) for (int col=0;col<w;col++) {
                        char key = rows[row].charAt(mirror ? w-1-col : col);
                        if (key!='.') grid.setItem((y+row)*3+x+col, input(key));
                    }
                    valid(h,grid,piece);
                    if (x==0 && y==0 && !mirror) {
                        player.setPos(p.getCenter());
                        craft(h,player,bench.createMenu(1,player.getInventory(),player),grid,piece);
                        craft(h,player,new CraftingMenu(2,player.getInventory(),ContainerLevelAccess.create(level,table)),grid,piece);
                        invalidInputs(h,grid,piece);
                    }
                }
        }
        for (int size : List.of(2,3)) for (int a=0;a<size*size;a++) for (int b=0;b<size*size;b++) if (a!=b) {
            var grid = new TransientCraftingContainer(player.inventoryMenu,size,size);
            grid.setItem(a,input('C')); grid.setItem(b,input('F'));
            valid(h,grid,FLOATING_CANDLE);
        }
        player.getInventory().clearContent();
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=1200)
    public static void materialMenus(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var p = h.absolutePos(new BlockPos(1,1,1));
        var table = p.east();
        level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p, Industry.ARTISAN.get().defaultBlockState());
        level.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
        var bench = (ArtisanBench)level.getBlockEntity(p);
        player.setPos(p.getCenter());
        var pieces = EnumSet.allOf(Furnishing.class).stream().map(Furnishing::id).toList();
        int checked = 0;
        for (var recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            var id = recipe.getId();
            if (!id.getNamespace().equals(Architecture.ID) || pieces.contains(id.getPath())) continue;
            var grid = new TransientCraftingContainer(player.inventoryMenu,3,3);
            int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
            var inputs = recipe.getIngredients();
            for (int i=0;i<inputs.size();i++) {
                var input = inputs.get(i);
                if (!input.isEmpty()) grid.setItem(i/width*3+i%width, input.getItems()[0].copy());
            }
            var result = recipe.assemble(grid,level.registryAccess());
            craft(h,player,bench.createMenu(1,player.getInventory(),player),grid,result.getItem(),result.getCount());
            craft(h,player,new CraftingMenu(2,player.getInventory(),ContainerLevelAccess.create(level,table)),
                    grid,result.getItem(),result.getCount());
            checked++;
        }
        h.assertTrue(checked==1012,"Missing crafting menu routes " + checked);
        player.getInventory().clearContent();
        h.succeed();
    }

    private static void valid(GameTestHelper h, CraftingContainer grid, Furnishing piece) {
        var l = h.getLevel();
        var all = l.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, l);
        h.assertTrue(all.size()==1 && all.get(0).getId().equals(ResourceLocation.fromNamespaceAndPath(Architecture.ID,piece.id())),
                "Missing or conflicting " + piece + " " + all);
        var recipe = all.get(0);
        var out = recipe.assemble(grid,l.registryAccess());
        h.assertTrue(out.is(block(piece).asItem()) && out.getCount()==(piece==EMPTY_BENCH?2:1)
                && !out.hasTag() && recipe.getRemainingItems(grid).stream().allMatch(ItemStack::isEmpty), "Yield " + piece);
    }

    private static void craft(GameTestHelper h, ServerPlayer p, AbstractContainerMenu menu,
                              CraftingContainer grid, Furnishing piece) {
        craft(h,p,menu,grid,block(piece).asItem(),piece==EMPTY_BENCH ? 2 : 1);
    }

    static void craft(GameTestHelper h, ServerPlayer p, AbstractContainerMenu menu, CraftingContainer grid,
                      Item output, int count) {
        p.getInventory().clearContent();
        for (int i=0;i<9;i++) if (!grid.getItem(i).isEmpty())
            menu.getSlot(i+1).set(grid.getItem(i).copyWithCount(2));
        menu.broadcastChanges();
        if (menu instanceof ArtisanMenu artisan)
            h.assertTrue(artisan.recipe()==null && artisan.fluid()==0 && !menu.getSlot(10).hasItem(), "Wet bench or special " + output);
        h.assertTrue(menu.getSlot(0).getItem().is(output) && menu.getSlot(0).getItem().getCount()==count,
                "Preview " + output + " " + menu.getClass());
        menu.clicked(0,0,ClickType.QUICK_MOVE,p);
        h.assertTrue(p.getInventory().countItem(output)==2*count, "Two crafts " + output + " " + menu.getClass());
        for (int i=0;i<=9;i++) h.assertTrue(!menu.getSlot(i).hasItem(), "Unconsumed " + output);
    }

    private static void invalidInputs(GameTestHelper h, CraftingContainer grid, Furnishing piece) {
        for (int i=0;i<9;i++) {
            var original = grid.getItem(i);
            grid.setItem(i,new ItemStack(Items.AMETHYST_SHARD));
            reject(h,grid,piece);
            grid.setItem(i,original);
            if (original.isEmpty()) continue;
            if (original.is(input('J').getItem()) || original.is(input('M').getItem()) || original.is(input('W').getItem())) {
                var marked = original.copy().setHoverName(Component.literal("Named"));
                var data = marked.getOrCreateTagElement("BlockEntityTag");
                data.put("Items", new ListTag());
                grid.setItem(i,marked);
                valid(h,grid,piece);
                var list = new ListTag();
                list.add(new ItemStack(Items.DIAMOND,9).save(new CompoundTag()));
                data.put("Items",list);
                var saved = marked.copy();
                reject(h,grid,piece);
                h.assertTrue(ItemStack.matches(marked,saved),"Changed packed stack");
                data.putString("Items","broken");
                reject(h,grid,piece);
                marked.getOrCreateTag().putInt("BlockEntityTag",1);
                reject(h,grid,piece);
                grid.setItem(i,original);
            }
        }
        if (piece.obeliskStone != null) {
            for (var style : Architecture.STYLES) {
                var id = ResourceLocation.fromNamespaceAndPath(Architecture.ID, style.id(Architecture.Form.BLOCK));
                var other = ForgeRegistries.ITEMS.getValue(id);
                var column = new TransientCraftingContainer(FakePlayerFactory.getMinecraft(h.getLevel()).inventoryMenu,3,3);
                for (int i : new int[]{0,3,6}) column.setItem(i, new ItemStack(other));
                if (!column.getItem(0).is(grid.getItem(0).getItem())) {
                    reject(h,column,piece);
                    column.setItem(3,grid.getItem(3).copy());
                    h.assertTrue(h.getLevel().getRecipeManager().getRecipesFor(RecipeType.CRAFTING,column,h.getLevel()).isEmpty(),
                            "Mixed obelisk " + piece + " " + id);
                }
            }
        }
        for (var wrong : List.of(Items.BOOKSHELF, Items.WRITTEN_BOOK, Items.ENCHANTED_BOOK, Items.GLASS,
                Items.GLASS_PANE, Items.BLUE_CANDLE, Items.IRON_INGOT, input('U').getItem(), input('Z').getItem(),
                input('O').getItem(), input('Y').getItem(), ForgeRegistries.ITEMS.getValue(ResourceLocation.parse("luminancy_deco:gilded_luminite_block")))) {
            for (int i=0;i<9;i++) {
                var original = grid.getItem(i);
                if (original.isEmpty() || original.is(wrong)) continue;
                grid.setItem(i,new ItemStack(wrong));
                reject(h,grid,piece);
                grid.setItem(i,original);
            }
        }
    }

    private static void reject(GameTestHelper h, CraftingContainer grid, Furnishing piece) {
        var l = h.getLevel();
        var recipe = l.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(Architecture.ID,piece.id())).orElseThrow();
        h.assertTrue(!((CraftingRecipe)recipe).matches(grid,l),"Invalid input accepted " + piece);
    }
}
