package dev.luminancy.deco;

import static dev.luminancy.deco.Architecture.*;
import static dev.luminancy.deco.Architecture.Form.*;

import dev.luminancy.Luminancy;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.*;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public final class RecipeGameTests {
    private final ServerLevel level;
    private final RecipeManager recipes;
    private final Set<ResourceLocation> seen = new HashSet<>();
    private final List<CraftingRecipe> shaped;

    private RecipeGameTests(ServerLevel level) {
        this.level = level;
        recipes = level.getRecipeManager();
        shaped = recipes.getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(recipe -> recipe.getId().getNamespace().equals(ID)).toList();
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void allSurvivalRoutes(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        server.reloadResources(server.getPackRepository().getSelectedIds()).join();
        new RecipeGameTests(helper.getLevel()).verify();
        helper.succeed();
    }

    private void verify() {
        check(shaped.size() == 252, "Wrong crafting recipe count");
        check(recipes.getAllRecipesFor(RecipeType.STONECUTTING).stream()
                .filter(r -> r.getId().getNamespace().equals(ID)).count() == 264, "Wrong stonecutting count");
        for (Style style : STYLES) {
            var full = item(style, BLOCK);
            if (!style.polished()) {
                if (style.metal() == Metal.NONE) {
                    Item base = style.stone() == Stone.LUMINITE ? Items.STONE : Items.CALCITE;
                    ring(base, Luminancy.LUMITE_DUST.get(), full);
                }
                var polished = item(new Style(style.stone(), true, style.metal()), BLOCK);
                craft(full, null, polished, 4, "##", "##");
            }
            for (Form form : Form.values()) {
                Item output = item(style, form);
                if (style.metal() == Metal.NONE) {
                    ring(output, Items.GOLD_INGOT, item(new Style(style.stone(),style.polished(),Metal.GILDED), form));
                    ring(output, Luminancy.OXIDIZED_COPPER_INGOT.get(),
                            item(new Style(style.stone(),style.polished(),Metal.PATINATED), form));
                } else {
                    reject(grid(output, Items.GOLD_INGOT, 3,0,0,"###","#X#","###"));
                    reject(grid(output, Luminancy.OXIDIZED_COPPER_INGOT.get(),3,0,0,"###","#X#","###"));
                }
                int count = form == TRIM || form.kind == Kind.SLAB ? 2 : 1;
                if (form != BLOCK) cut(full, output, count);
                Item source = item(style, form.family());
                if (form.family() != form && source != full) cut(source, output, count);
                switch (form.kind) {
                    case SLAB -> craft(source, null, output, 6, "###");
                    case STAIRS -> craft(source, null, output, 4, "#  ", "## ", "###");
                    case WALL -> craft(source, null, output, 6, "###", "###");
                    default -> { }
                }
            }
        }
        for (var wrong : List.of(Items.COBBLESTONE, Items.DIORITE))
            reject(grid(wrong,Luminancy.LUMITE_DUST.get(),3,0,0,"###","#X#","###"));
        check(seen.size() == 516, "Missing or duplicate routes " + seen.size());
    }

    private static Item item(Style style, Form form) {
        var id = ResourceLocation.fromNamespaceAndPath(ID, style.id(form));
        return Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(id), id.toString());
    }

    private void cut(Item input, Item output, int count) {
        var inventory = new SimpleContainer(new ItemStack(input));
        var matches = recipes.getRecipesFor(RecipeType.STONECUTTING, inventory, level).stream()
                .filter(r -> r.getResultItem(level.registryAccess()).is(output)).toList();
        check(matches.size() == 1, "Stonecutting " + input + " -> " + output);
        var recipe = matches.get(0);
        check(recipe.assemble(inventory, level.registryAccess()).getCount() == count && seen.add(recipe.getId()),
                "Stonecutting yield " + recipe.getId());
        inventory.setItem(0, new ItemStack(Items.CUT_COPPER));
        check(!recipe.matches(inventory,level), "Wrong cutting input " + recipe.getId());
    }

    private void ring(Item piece, Item center, Item result) {
        craft(piece, center, result, 8, "###","#X#","###");
        var mixed = grid(piece, center, 3,0,0,"###","#X#","###");
        mixed.setItem(0, new ItemStack(piece == Items.STONE ? Items.CALCITE : Items.STONE));
        reject(mixed);
        if (piece instanceof BlockItem) {
            Item luminite = item(STYLES.get(0), BLOCK);
            mixed.setItem(0, new ItemStack(piece == luminite ? item(STYLES.get(6), BLOCK) : luminite));
            reject(mixed);
        }
        for (var wrong : List.of(Items.COPPER_INGOT, Items.COPPER_BLOCK, Items.CUT_COPPER,
                Items.OXIDIZED_CUT_COPPER, Items.OXIDIZED_COPPER, Items.GOLD_NUGGET, Items.IRON_NUGGET)) {
            reject(grid(piece, wrong, 3,0,0,"###","#X#","###"));
        }
    }

    private void craft(Item piece, Item center, Item output, int count, String... pattern) {
        var grid = grid(piece, center, 3,0,0,pattern);
        var matches = recipes.getRecipesFor(RecipeType.CRAFTING, grid, level);
        check(matches.size() == 1, "Conflicting or missing recipe " + output + " " + matches);
        var recipe = matches.get(0);
        var result = recipe.assemble(grid,level.registryAccess());
        check(result.is(output) && result.getCount() == count && seen.add(recipe.getId()), "Wrong result " + recipe.getId());
        check(recipe.getRemainingItems(grid).stream().allMatch(ItemStack::isEmpty), "Remainders " + recipe.getId());
        if (pattern.length == 2 && pattern[0].length() == 2) {
            check(recipe.matches(grid(piece,null,2,0,0,pattern), level), "Player grid");
            for (int x=0; x<2; x++) for (int y=0; y<2; y++)
                check(recipe.matches(grid(piece,null,3,x,y,pattern),level), "Offset polish");
        }
        if (pattern[0].equals("#  "))
            check(recipe.matches(grid(piece,null,3,0,0,"  #"," ##","###"),level), "Mirrored stairs");
        for (int slot=0; slot<9; slot++) if (grid.getItem(slot).isEmpty()) {
            grid.setItem(slot, new ItemStack(Items.STICK));
            reject(grid);
            break;
        }
    }

    private TransientCraftingContainer grid(Item piece, Item center, int size, int dx, int dy, String... pattern) {
        var grid = new TransientCraftingContainer(FakePlayerFactory.getMinecraft(level).inventoryMenu,size,size);
        for (int y=0; y<pattern.length; y++) for (int x=0; x<pattern[y].length(); x++) {
            char key = pattern[y].charAt(x);
            if (key != ' ') grid.setItem((dy+y)*size+dx+x, new ItemStack(key == '#' ? piece : center));
        }
        return grid;
    }

    private void reject(TransientCraftingContainer grid) {
        for (var recipe : shaped) if (recipe.matches(grid,level))
            throw new AssertionError("Invalid ingredients accepted by " + recipe.getId());
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
