package dev.luminancy.deco;

import static dev.luminancy.deco.Architecture.*;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static dev.luminancy.deco.Architecture.Form.*;

/** Build-time resource writer. Nothing in this source set ships in the mod. */
public final class Generate {
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    static final String NS = ID + ":";
    static final String ASSETS = "assets/" + ID + "/";
    static final String DATA = "data/" + ID + "/";
    private static final String DUST = "luminancy:lumite_dust";
    private static final String COPPER = "luminancy:oxidized_copper_ingot";
    private static Path root;
    private static int crafting, cutting;
    private static final Set<String> paths = new HashSet<>();

    static Map<String, Object> obj(Object... fields) {
        var map = new LinkedHashMap<String, Object>();
        for (int i = 0; i < fields.length; i += 2) {
            String key = (String) fields[i];
            if (map.put(key, fields[i + 1]) != null) throw new IllegalStateException("Duplicate " + key);
        }
        return map;
    }

    static Path file(String path) throws IOException {
        if (!paths.add(path)) throw new IllegalStateException("Duplicate output " + path);
        Path result = root.resolve(path);
        Files.createDirectories(result.getParent());
        return result;
    }

    static void json(String path, Object data) throws IOException {
        Files.writeString(file(path + ".json"), JSON.toJson(data) + "\n");
    }

    public static void main(String[] args) throws IOException {
        root = Path.of(args[0]);
        var names = obj("itemGroup." + ID, "Luminancy Deco");
        var all = new ArrayList<String>();
        var tagged = new EnumMap<Kind, List<String>>(Kind.class);
        for (Style style : STYLES) {
            Textures.draw(style);
            Models.generate(style);
            for (Form form : Form.values()) {
                String id = style.id(form);
                all.add(NS + id);
                tagged.computeIfAbsent(form.kind, k -> new ArrayList<>()).add(NS + id);
                names.put("block." + ID + "." + id, style.title(form));
                loot(id, form.kind == Kind.SLAB);
                recipes(style, form);
            }
        }
        var tools = new LinkedHashMap<String, List<String>>();
        tools.put("pickaxe", new ArrayList<>(all));
        FurnitureArt.generate();
        for (var piece : Furnishing.values()) {
            names.put("block." + ID + "." + piece.id(), piece.title);
            if (!piece.tool().isEmpty()) tools.computeIfAbsent(piece.tool(), k -> new ArrayList<>()).add(NS + piece.id());
            FurnitureModels.generate(piece);
            loot(piece.id(), false);
        }
        for (var tool : tools.entrySet()) tag("blocks/mineable/" + tool.getKey(), tool.getValue());
        FurnitureRecipes.generate();
        for (Stone stone : DYED) {
            String id = stone.dyeId();
            names.put("item." + ID + "." + id, stone.title() + " Dye");
            json(ASSETS + "models/item/" + id, obj("parent", "minecraft:item/generated",
                    "textures", obj("layer0", NS + "item/" + id)));
        }
        dye(Stone.TENEBRIS, "purple", "gray");
        dye(Stone.LYSIUM, "purple", "white");
        dye(Stone.VELSLATE, "purple", "black");
        dye(Stone.CORSLATE, "green", "black");
        json(ASSETS + "lang/en_us", names);
        for (Kind kind : List.of(Kind.SLAB, Kind.STAIRS, Kind.WALL)) {
            String name = kind == Kind.STAIRS ? "stairs" : kind.name().toLowerCase(Locale.ROOT) + "s";
            for (String type : List.of("blocks", "items")) tag(type + "/" + name, tagged.get(kind));
        }
        if (all.size() != 612 || crafting != 1008 || cutting != 792 || Furnishing.values().length != 23
                || DYED.size() != 4 || names.size() != 640) throw new IllegalStateException("Catalog count");
        System.out.printf("Generated %d architecture blocks (%d crafting, %d cutting), %d furnishings and %d dyes%n",
                all.size(), crafting, cutting, Furnishing.values().length, DYED.size());
    }

    private static void dye(Stone stone, String color, String shade) throws IOException {
        String id = stone.dyeId();
        json(DATA + "recipes/" + id, obj("type", "minecraft:crafting_shapeless", "category", "misc",
                "ingredients", List.of(obj("item", DUST), obj("item", "minecraft:" + color + "_dye"),
                        obj("item", "minecraft:" + shade + "_dye")),
                "result", obj("item", NS + id, "count", 1)));
        unlock(id, DUST, null);
    }

    private static void tag(String name, List<String> ids) throws IOException {
        json("data/minecraft/tags/" + name, obj("replace", false, "values", ids));
    }

    private static void loot(String id, boolean slab) throws IOException {
        var entry = obj("type", "minecraft:item", "name", NS + id);
        if (id.equals(Furnishing.STACKED_TOMES.id())) {
            var single = obj("condition", "minecraft:block_state_property", "block", NS + id, "properties", obj("top", "0"));
            entry.put("functions", List.of(obj("function", "minecraft:set_count", "count", 2,
                    "conditions", List.of(obj("condition", "minecraft:inverted", "term", single))),
                    obj("function", "minecraft:explosion_decay")));
        }
        if (id.equals(Furnishing.STANDING_APOTHECARY.id())) {
            entry.put("conditions", List.of(obj("condition", "minecraft:block_state_property",
                    "block", NS + id, "properties", obj("half", "lower"))));
        }
        for (var piece : Furnishing.values()) if (id.equals(piece.id()) && piece.dynamic() && !piece.candle())
            entry.put("functions", List.of(obj("function", "minecraft:copy_name", "source", "block_entity")));
        var pool = obj("rolls", 1, "entries", List.of(entry));
        if (slab) {
            var twice = obj("condition", "minecraft:block_state_property", "block", NS + id,
                    "properties", obj("type", "double"));
            entry.put("functions", List.of(
                    obj("function", "minecraft:set_count", "count", 2, "conditions", List.of(twice)),
                    obj("function", "minecraft:explosion_decay")));
        } else if (!id.equals(Furnishing.STACKED_TOMES.id())) pool.put("conditions", List.of(obj("condition", "minecraft:survives_explosion")));
        json(DATA + "loot_tables/blocks/" + id, obj("type", "minecraft:block", "pools", List.of(pool)));
    }

    private static void recipes(Style style, Form form) throws IOException {
        String id = style.id(form);
        String full = NS + style.id(BLOCK);
        if (form == BLOCK && !style.polished()) {
            if (style.metal() == Metal.NONE) {
                switch (style.stone()) {
                    case LUMINITE -> ring(id, "stone", "minecraft:stone", DUST, id);
                    case ALABASTITE -> ring(id, "stone", "minecraft:calcite", DUST, id);
                    case TENEBRIS, LYSIUM -> ring(id, "stone", "minecraft:stone", NS + style.stone().dyeId(), id);
                    case VELSLATE, CORSLATE -> ring(id, "stone", "minecraft:deepslate", NS + style.stone().dyeId(), id);
                }
            }
            String polished = new Style(style.stone(), true, style.metal()).id(BLOCK);
            shape(polished + "_from_polishing", "polish", full, null, polished, 4, "##", "##");
        }
        if (style.metal() == Metal.NONE) {
            for (var metal : List.of(Metal.GILDED, Metal.PATINATED)) {
                String result = new Style(style.stone(), style.polished(), metal).id(form);
                ring(result + "_from_finishing", "finish_" + form.name().toLowerCase(Locale.ROOT),
                        NS + id, metal == Metal.GILDED ? "minecraft:gold_ingot" : COPPER, result);
            }
        }
        if (form == BLOCK) return;
        cut(full, id, form.cutCount());
        String family = NS + style.id(form.family());
        if (form.family() != form && form.family() != BLOCK) cut(family, id, form.cutCount());
        switch (form) {
            case SLAB, BRICK_SLAB, SMALL_BRICK_SLAB -> shape(id, "slabs", family, null, id, 6, "###");
            case STAIRS, BRICK_STAIRS, SMALL_BRICK_STAIRS -> shape(id, "stairs", family, null, id, 4, "#  ", "## ", "###");
            case WALL, BRICK_WALL, SMALL_BRICK_WALL -> shape(id, "walls", family, null, id, 6, "###", "###");
            case BRICKS -> shape(id, "bricks", full, null, id, 2, "##");
            case SMALL_BRICKS -> shape(id, "small_bricks", NS + style.id(BRICKS), null, id, 2, "##");
            case PILLAR -> shape(id, "pillars", full, null, id, 2, "#", "#");
            case PILLAR_BASE -> shape(id, "pillar_bases", NS + style.id(PILLAR), full, id, 2, "#", "X");
            case PILLAR_CAPITAL -> shape(id, "pillar_capitals", NS + style.id(PILLAR), full, id, 2, "X", "#");
            case TRIM -> shape(id, "trim", NS + style.id(SLAB), null, id, 2, "##");
            case SQUARE_TILE -> shape(id, "square_tiles", NS + style.id(SLAB), null, id, 2, "##", "##");
            default -> throw new IllegalStateException(id);
        }
    }

    private static void ring(String id, String group, String source, String center, String result) throws IOException {
        craft(id, group, source, center, result, 8, "###", "#X#", "###");
        unlock(id, source, center);
    }

    private static void shape(String id, String group, String source, String extra, String result, int count,
                              String... pattern) throws IOException {
        craft(id, group, source, extra, result, count, pattern);
        // The pillar alone reveals both end pieces, even before the player has another block.
        unlock(id, source, null);
    }

    private static void craft(String id, String group, String source, String extra, String result, int count,
                              String... pattern) throws IOException {
        var key = obj("#", obj("item", source));
        if (extra != null) key.put("X", obj("item", extra));
        json(DATA + "recipes/" + id, obj("type", "minecraft:crafting_shaped", "category", "building",
                "group", NS + group, "pattern", pattern, "key", key, "result", obj("item", NS + result, "count", count)));
        crafting++;
    }

    private static void cut(String source, String result, int count) throws IOException {
        String id = result + "_from_" + source.substring(NS.length()) + "_stonecutting";
        json(DATA + "recipes/" + id, obj("type", "minecraft:stonecutting", "ingredient", obj("item", source),
                "result", NS + result, "count", count));
        unlock(id, source, null);
        cutting++;
    }

    static void unlock(String id, String source, String center) throws IOException {
        var ingredients = new ArrayList<>();
        ingredients.add(obj("items", List.of(source)));
        if (center != null) ingredients.add(obj("items", List.of(center)));
        var inventory = obj("trigger", "minecraft:inventory_changed", "conditions", obj("items", ingredients));
        var known = obj("trigger", "minecraft:recipe_unlocked", "conditions", obj("recipe", NS + id));
        json(DATA + "advancements/recipes/building_blocks/" + id, obj("parent", "minecraft:recipes/root",
                "criteria", obj("ingredients", inventory, "known", known),
                "requirements", List.of(List.of("ingredients", "known")), "rewards", obj("recipes", List.of(NS + id))));
    }
}
