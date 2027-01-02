package dev.luminancy.deco;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/** Independent acceptance list. Audit the actual release archive, including referenced resources. */
public final class Audit {
    private static final String NS = "luminancy_deco:";
    private static final String CLIENT = "assets/luminancy_deco/";
    private static final String DATA = "data/luminancy_deco/";
    private static final Set<String> FURNISHINGS = Set.of(("floating_candle tabletop_wand_display wall_wand_display "
            + "globe potion_wall_shelf soul_vessel_rack small_ingredient_jar medium_ingredient_jar large_ingredient_jar "
            + "empty_bench glass_wall_cabinet standing_apothecary display_pedestal candelabra stacked_tomes scales "
            + "crying_obsidian_obelisk luminite_obelisk alabastite_obelisk tenebris_obelisk lysium_obelisk "
            + "velslate_obelisk corslate_obelisk").split(" "));
    private static final Map<String, Set<String>> DYES = Map.of(
            "tenebris_dye", Set.of("luminancy:lumite_dust", "minecraft:purple_dye", "minecraft:gray_dye"),
            "lysium_dye", Set.of("luminancy:lumite_dust", "minecraft:purple_dye", "minecraft:white_dye"),
            "velslate_dye", Set.of("luminancy:lumite_dust", "minecraft:purple_dye", "minecraft:black_dye"),
            "corslate_dye", Set.of("luminancy:lumite_dust", "minecraft:green_dye", "minecraft:black_dye"));
    private static final List<String> STYLES = List.of("luminite", "alabastite", "tenebris", "lysium", "velslate", "corslate")
            .stream().flatMap(stone -> List.of("", "gilded_", "patinated_", "polished_", "gilded_polished_",
                    "patinated_polished_").stream().map(prefix -> prefix + stone)).toList();
    private static final String[] FORMS = ("block slab stairs wall bricks brick_slab brick_stairs brick_wall "
            + "small_bricks small_brick_slab small_brick_stairs small_brick_wall pillar pillar_base pillar_capital "
            + "trim square_tile").split(" ");
    private static ZipFile jar;
    private static final Set<String> paths = new HashSet<>();
    private static final Set<String> models = new HashSet<>(), sprites = new HashSet<>();

    public static void main(String[] args) throws IOException {
        try (var archive = new ZipFile(args[0])) {
            jar = archive;
            for (var entry : Collections.list(jar.entries())) {
                String name = entry.getName();
                check(paths.add(name), "Duplicate " + name);
                check(!name.endsWith(".jar") && !name.contains("GameTest") && !name.contains("structures/")
                        && !name.contains("references/") && !name.endsWith(".md"), name);
                if (name.endsWith(".class")) check(name.startsWith("dev/luminancy/deco/"), name);
            }
            String metadata = read("META-INF/mods.toml");
            check(metadata.contains("modId=\"luminancy\"\nmandatory=true\nversionRange=\"[0.14.0,)\"\nordering=\"AFTER\"\nside=\"BOTH\""),
                    "Parent metadata");
            var lang = json(CLIENT + "lang/en_us");
            var expected = new TreeSet<String>();
            for (String style : STYLES) for (String form : FORMS) {
                String id = style + "_" + form;
                expected.add(NS + id);
                String translation = lang.get("block.luminancy_deco." + id).getAsString();
                check(translation.toLowerCase(Locale.ROOT).replace(' ', '_').equals(id), translation);
                inspect(json(CLIENT + "blockstates/" + id));
                inspect(json(CLIENT + "models/item/" + id));
                var loot = json(DATA + "loot_tables/blocks/" + id);
                check(loot.toString().contains("\"name\":\"" + NS + id + "\""), "Loot " + id);
            }
            var picks = new TreeSet<>(expected);
            var axes = new TreeSet<String>();
            for (String id : FURNISHINGS) {
                var piece = Furnishing.valueOf(id.toUpperCase(Locale.ROOT));
                if (piece.tool().equals("pickaxe")) picks.add(NS + id);
                if (piece.tool().equals("axe")) axes.add(NS + id);
                check(lang.get("block.luminancy_deco." + id).getAsString().equals(piece.title), id);
                inspect(json(CLIENT + "blockstates/" + id));
                inspect(json(CLIENT + "models/item/" + id));
                check(json(DATA + "loot_tables/blocks/" + id).toString().contains("\"name\":\"" + NS + id + "\""), id);
            }
            model(NS + "block/globe_sphere");
            for (var f : Furnishing.values()) if (f.hasDoors()) {
                model(NS + "block/" + f.doorModel(true));
                model(NS + "block/" + f.doorModel(false));
            }
            int blocks = expected.size() + FURNISHINGS.size();
            int items = blocks + DYES.size();
            check(blocks == 635 && items == 639 && lang.size() == items + 1 && lang.has("itemGroup.luminancy_deco"), "Translations");
            for (String dye : DYES.keySet()) checkDye(dye, lang);
            for (var stone : Architecture.Stone.values())
                if (stone != Architecture.Stone.ALABASTITE) checkStone(stone);
            checkAccents();
            tags("blocks/mineable/pickaxe", picks);
            tags("blocks/mineable/axe", axes);
            for (String kind : List.of("stairs","slab","wall")) {
                var group = new TreeSet<String>();
                expected.stream().filter(x -> x.endsWith("_" + kind)).forEach(group::add);
                String plural = kind.equals("stairs") ? kind : kind + "s";
                for (String folder : List.of("items/", "blocks/")) tags(folder + plural, group);
            }
            count(CLIENT + "blockstates/", blocks);
            count(CLIENT + "models/item/", items);
            count(CLIENT + "models/block/", models.size());
            count(CLIENT + "textures/", sprites.size() + DYES.size());
            count(DATA + "loot_tables/", blocks);
            var crafting = new ArrayList<Route>();
            var furnishings = new ArrayList<Route>();
            var dyes = new ArrayList<Route>();
            var outputs = new HashSet<String>();
            int cutting = 0;
            for (String path : paths) {
                if (!path.startsWith(DATA + "recipes/") || !path.endsWith(".json")) continue;
                String id = path.substring((DATA + "recipes/").length(),path.length()-5);
                var advancement = json(DATA + "advancements/recipes/building_blocks/" + id);
                check(advancement.getAsJsonObject("rewards").getAsJsonArray("recipes").get(0).getAsString()
                        .equals(NS + id), "Unlock " + id);
                var criterion = advancement.getAsJsonObject("criteria").getAsJsonObject("ingredients");
                check(criterion.get("trigger").getAsString().equals("minecraft:inventory_changed"), id);
                var ingredients = criterion.getAsJsonObject("conditions").getAsJsonArray("items");
                var recipe = json(DATA + "recipes/" + id);
                var inputs = new HashSet<String>();
                if (DYES.containsKey(id)) {
                    var result = recipe.getAsJsonObject("result");
                    var parts = recipe.getAsJsonArray("ingredients");
                    check(recipe.get("type").getAsString().equals("minecraft:crafting_shapeless")
                            && parts.size() == 3 && result.get("item").getAsString().equals(NS + id)
                            && result.get("count").getAsInt() == 1, "Dye recipe " + id);
                    for (var part : parts) inputs.add(part.getAsJsonObject().get("item").getAsString());
                    check(inputs.equals(DYES.get(id)), "Dye inputs " + id);
                    check(ingredients.size() == 1 && ingredients.get(0).getAsJsonObject().getAsJsonArray("items")
                            .get(0).getAsString().equals("luminancy:lumite_dust"), "Dye unlock " + id);
                    dyes.add(new Route(inputs, NS + id));
                    continue;
                }
                if (FURNISHINGS.contains(id)) {
                    boolean candle = id.equals("floating_candle");
                    check(recipe.get("type").getAsString().equals(candle ? "minecraft:crafting_shapeless" : "minecraft:crafting_shaped"), id);
                    var output = recipe.getAsJsonObject("result");
                    check(output.get("item").getAsString().equals(NS + id) && outputs.add(NS + id), id);
                    check(output.get("count").getAsInt() == (id.equals("empty_bench") ? 2 : 1), id);
                    if (candle) for (var entry : recipe.getAsJsonArray("ingredients"))
                        inputs.add(entry.getAsJsonObject().get("item").getAsString());
                    else for (var entry : recipe.getAsJsonObject("key").entrySet())
                        inputs.add(entry.getValue().getAsJsonObject().get("item").getAsString());
                    check(ingredients.size() == 1 && inputs.contains(ingredients.get(0).getAsJsonObject()
                            .getAsJsonArray("items").get(0).getAsString()) && !inputs.contains(NS + id), id);
                    furnishings.add(new Route(inputs, NS + id));
                    continue;
                }
                String output = recipe.has("key") ? recipe.getAsJsonObject("result").get("item").getAsString()
                        : recipe.get("result").getAsString();
                check(expected.contains(output), "Unexpected recipe output " + output);
                if (recipe.get("type").getAsString().equals("minecraft:crafting_shaped")) {
                    recipe.getAsJsonObject("key").entrySet().forEach(e ->
                            inputs.add(e.getValue().getAsJsonObject().get("item").getAsString()));
                    String result = recipe.getAsJsonObject("result").get("item").getAsString();
                    check(expected.contains(result), "Unexpected crafting result " + result);
                    crafting.add(new Route(Set.copyOf(inputs), result));
                    // A pillar unlocks both end pieces. The matching full block is still required to craft them.
                    if (id.endsWith("_pillar_base") || id.endsWith("_pillar_capital")) {
                        String style = NS + id.substring(0, id.lastIndexOf("_pillar_"));
                        check(inputs.remove(style + "_block") && inputs.equals(Set.of(style + "_pillar")), id);
                    }
                } else {
                    check(recipe.get("type").getAsString().equals("minecraft:stonecutting"), id);
                    cutting++;
                    inputs.add(recipe.getAsJsonObject("ingredient").get("item").getAsString());
                }
                for (var ingredient : ingredients) {
                    var choices = ingredient.getAsJsonObject().getAsJsonArray("items");
                    check(choices.size() == 1 && inputs.remove(choices.get(0).getAsString()), id);
                }
                check(inputs.isEmpty(), "Missing unlock input " + id);
            }
            check(crafting.size() == 1008 && cutting == 792, "Architecture recipe counts");
            check(outputs.size() == 23 && furnishings.size() == 23 && dyes.size() == 4, "Furnishing and dye counts");
            count(DATA + "advancements/", 1827);
            count(DATA + "recipes/", 1827);
            crafting.addAll(dyes);
            crafting.addAll(furnishings);
            expected.addAll(outputs);
            DYES.keySet().forEach(id -> expected.add(NS + id));
            checkCraftingPaths(crafting, expected);
            System.out.printf("Verified %d items, %d block models, %d sprites and %d recipe unlocks in %s%n",
                    items, models.size(), sprites.size() + DYES.size(), crafting.size() + cutting, args[0]);
        }
    }

    private static void checkDye(String id, JsonObject lang) throws IOException {
        String name = Character.toUpperCase(id.charAt(0)) + id.substring(1, id.indexOf('_')) + " Dye";
        check(name.equals(lang.get("item.luminancy_deco." + id).getAsString()), id);
        var model = json(CLIENT + "models/item/" + id);
        check(model.get("parent").getAsString().equals("minecraft:item/generated")
                && model.getAsJsonObject("textures").get("layer0").getAsString().equals(NS + "item/" + id), id);
        String path = CLIENT + "textures/item/" + id + ".png";
        check(paths.contains(path), "Missing " + path);
        try (var data = jar.getInputStream(jar.getEntry(path))) {
            var icon = ImageIO.read(data);
            check(icon != null && icon.getWidth() == 16 && icon.getHeight() == 16
                    && icon.getColorModel().hasAlpha() && icon.getRGB(8,8) >>> 24 == 255, path);
            for (int x : new int[]{0,15}) for (int y : new int[]{0,15})
                check(icon.getRGB(x,y) >>> 24 == 0, "Opaque corner " + id);
        }
    }

    private record Route(Set<String> inputs, String result) {}

    private static void checkCraftingPaths(List<Route> crafting, Set<String> expected) {
        var available = new HashSet<String>();
        for (var item : ("stone calcite deepslate purple_dye gray_dye white_dye black_dye candle gold_ingot "
                + "gold_nugget dark_oak_planks dark_oak_slab stick glass_pane compass blue_dye green_dye book "
                + "chain crying_obsidian").split(" ")) available.add("minecraft:" + item);
        for (var item : ("lumite_dust oxidized_copper_ingot infused_glowstone_dust steel_ingot infused_lumite_shard "
                + "iron_gear polished_crying_obsidian").split(" ")) available.add("luminancy:" + item);
        expand(crafting, expected, available);
    }

    private static void expand(List<Route> crafting, Set<String> expected, Set<String> available) {
        boolean changed;
        do {
            changed = false;
            for (var route : crafting)
                if (available.containsAll(route.inputs())) changed |= available.add(route.result());
        } while (changed);
        var missing = new TreeSet<>(expected);
        missing.removeAll(available);
        check(missing.isEmpty(), "Unreachable without stonecutting " + missing);
    }

    private static java.awt.image.BufferedImage sprite(String id) throws IOException {
        String path = CLIENT + "textures/block/" + id + ".png";
        try (var data = jar.getInputStream(jar.getEntry(path))) {
            return ImageIO.read(data);
        }
    }

    private static void checkStone(Architecture.Stone material) throws IOException {
        var stone = Textures.source(material, Textures.Face.NATURAL);
        var bricks = Textures.source(material, Textures.Face.BRICKS);
        var polished = Textures.source(material, Textures.Face.POLISHED);
        var palette = new HashSet<Integer>();
        for (var source : List.of(stone, bricks, polished))
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) palette.add(source.getRGB(x,y));

        for (var style : List.of(material.id(), "polished_" + material.id())) {
            var base = style.startsWith("polished") ? polished : stone;
            for (var face : List.of("front", "side", "top")) {
                var block = sprite(style + "_block_" + face);
                var brick = sprite(style + "_bricks_" + face);
                var small = sprite(style + "_small_bricks_" + face);
                for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
                    int u = x/2, v = y/2;
                    check(block.getRGB(x,y) == base.getRGB(u,v), "Stone source " + style + " " + face);
                    boolean seam = v % 8 == 7 || u == (v < 8 ? 15 : 7);
                    if (base == stone || seam)
                        check(brick.getRGB(x,y) == bricks.getRGB(u,v), "Brick source " + style + " " + face);
                    if (v % 4 == 3 || u % 8 == (v/4 % 2 == 0 ? 7 : 3)) {
                        int mortar = small.getRGB(x,y);
                        check(mortar == bricks.getRGB(15,0) || mortar == bricks.getRGB(0,7), "Small brick mortar " + style);
                    }
                }
            }
            for (var path : sprites) {
                String prefix = NS + "block/";
                if (!path.startsWith(prefix + style + "_")) continue;
                var image = sprite(path.substring(prefix.length()));
                for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++)
                    check(palette.contains(image.getRGB(x,y)), "Unexpected stone color in " + path);
            }
        }
    }

    private static void checkAccents() throws IOException {
        for (String style : STYLES) {
            String plain = style.replaceFirst("^(patinated|gilded)_", "");
            if (style.equals(plain)) continue;
            for (String family : List.of("block", "bricks", "small_bricks")) {
                for (String face : List.of("front", "side", "half", "return")) {
                    String part = "_" + family + "_" + face;
                    var raw = sprite(plain + part);
                    var finished = sprite(style + part);
                    // Slabs and stairs share the half-height band. Sample the stud
                    // above and below the stripe, where a plain band leaves stone.
                    int center = face.equals("half") || face.equals("return") ? 24 : 16;
                    for (int x : new int[]{15, 16}) for (int y : new int[]{center - 3, center + 2})
                        check(raw.getRGB(x,y) != finished.getRGB(x,y), "Missing stud on " + style + part);
                }
            }
            for (String part : List.of("flutes", "step", "trim", "block_top", "bricks_top", "small_bricks_top",
                    "block_tread", "bricks_tread", "small_bricks_tread",
                    "block_riser", "bricks_riser", "small_bricks_riser")) {
                var raw = sprite(plain + "_" + part);
                var finished = sprite(style + "_" + part);
                for (int x = 0; x < 32; x++) for (int y = 0; y < 32; y++) {
                    boolean accent = switch (part) {
                        case "flutes" -> x == 2 || x == 29;
                        case "step" -> y == 16 || y == 23;
                        case "trim" -> y == 3 || y == 9;
                        default -> false;
                    };
                    check((raw.getRGB(x,y) != finished.getRGB(x,y)) == accent,
                            "Unexpected metal placement " + style + " " + part + " at " + x + "," + y);
                }
            }
        }
    }

    private static void inspect(JsonElement node) throws IOException {
        if (node.isJsonArray()) {
            for (var element : node.getAsJsonArray()) inspect(element);
        } else if (node.isJsonObject()) {
            for (var entry : node.getAsJsonObject().entrySet()) {
                if (entry.getKey().equals("model") || entry.getKey().equals("parent"))
                    model(entry.getValue().getAsString());
                else inspect(entry.getValue());
            }
        }
    }

    private static void model(String id) throws IOException {
        check(id.startsWith(NS + "block/"), id);
        if (!models.add(id)) return;
        var model = json(CLIENT + "models/" + id.substring(NS.length()));
        var textures = model.getAsJsonObject("textures");
        check(textures.has("particle"), id);
        for (var entry : textures.entrySet()) {
            String sprite = entry.getValue().getAsString();
            if (sprite.startsWith("#")) { check(textures.has(sprite.substring(1)), sprite); continue; }
            if (sprite.equals("minecraft:block/crying_obsidian") || sprite.startsWith("luminancy:block/pylon_")) continue;
            check(sprite.startsWith(NS + "block/"), sprite);
            if (sprites.add(sprite)) {
                String path = CLIENT + "textures/" + sprite.substring(NS.length()) + ".png";
                check(paths.contains(path), path);
                try (var data = jar.getInputStream(jar.getEntry(path))) {
                    var image = ImageIO.read(data);
                    check(image.getHeight() == 32 && image.getWidth() == 32, path);
                }
            }
        }
        if (id.endsWith("_obelisk")) {
            String name = id.substring((NS + "block/").length());
            String stone = name.equals("crying_obsidian_obelisk") ? "minecraft:block/crying_obsidian"
                    : NS + "block/" + name.replace("_obelisk", "_block_top");
            check(textures.get("stone").getAsString().equals(stone)
                    && textures.get("particle").getAsString().equals("#stone")
                    && json(CLIENT + "models/item/" + name).get("parent").getAsString().equals(id), "Obelisk " + name);
            check(model.get("loader").getAsString().equals("forge:obj")
                    && model.get("model").getAsString().equals(NS+"models/obelisk.obj")
                    && paths.contains(CLIENT+"models/obelisk.obj") && paths.contains(CLIENT+"models/obelisk.mtl"), id);
            return;
        }
        for (var box : model.getAsJsonArray("elements")) {
            for (var face : box.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                var data = face.getValue().getAsJsonObject();
                String texture = data.get("texture").getAsString();
                check(texture.startsWith("#") && textures.has(texture.substring(1)), id + " " + texture);
                for (var point : data.getAsJsonArray("uv"))
                    check(point.getAsDouble() >= 0 && point.getAsDouble() <= 16, id + " UV");
            }
        }
    }

    private static void tags(String tag, Set<String> expected) throws IOException {
        var found = new HashSet<String>();
        for (var value : json("data/minecraft/tags/" + tag).getAsJsonArray("values"))
            check(found.add(value.getAsString()), tag);
        check(found.equals(expected), tag);
    }

    private static void count(String prefix, int expected) {
        long count = paths.stream().filter(p -> p.startsWith(prefix) && !p.endsWith("/")).count();
        check(count == expected, prefix + " " + count + " expected " + expected);
    }

    private static String read(String name) throws IOException {
        check(paths.contains(name), "Missing " + name);
        try (var stream = jar.getInputStream(jar.getEntry(name))) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).replace("\r", "");
        }
    }

    private static JsonObject json(String path) throws IOException {
        return JsonParser.parseString(read(path + ".json")).getAsJsonObject();
    }

    private static void check(boolean valid, String name) {
        if (!valid) throw new IllegalStateException(name);
    }
}
