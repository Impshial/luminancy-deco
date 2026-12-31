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
        json(ASSETS + "lang/en_us", names);
        tag("blocks/mineable/pickaxe", all);
        for (Kind kind : List.of(Kind.SLAB, Kind.STAIRS, Kind.WALL)) {
            String name = kind == Kind.STAIRS ? "stairs" : kind.name().toLowerCase(Locale.ROOT) + "s";
            for (String type : List.of("blocks", "items")) tag(type + "/" + name, tagged.get(kind));
        }
        if (all.size() != 204 || crafting != 252 || cutting != 264) throw new IllegalStateException("Catalog count");
        System.out.printf("Generated %d blocks, %d crafting and %d stonecutting recipes%n", all.size(), crafting, cutting);
    }

    private static void tag(String name, List<String> ids) throws IOException {
        json("data/minecraft/tags/" + name, obj("replace", false, "values", ids));
    }

    private static void loot(String id, boolean slab) throws IOException {
        var entry = obj("type", "minecraft:item", "name", NS + id);
        var pool = obj("rolls", 1, "entries", List.of(entry));
        if (slab) {
            var twice = obj("condition", "minecraft:block_state_property", "block", NS + id,
                    "properties", obj("type", "double"));
            entry.put("functions", List.of(
                    obj("function", "minecraft:set_count", "count", 2, "conditions", List.of(twice)),
                    obj("function", "minecraft:explosion_decay")));
        } else pool.put("conditions", List.of(obj("condition", "minecraft:survives_explosion")));
        json(DATA + "loot_tables/blocks/" + id, obj("type", "minecraft:block", "pools", List.of(pool)));
    }

    private static void recipes(Style style, Form form) throws IOException {
        String id = style.id(form);
        String full = NS + style.id(BLOCK);
        if (form == BLOCK && !style.polished()) {
            if (style.metal() == Metal.NONE) {
                craft(id, "stone", style.stone() == Stone.LUMINITE ? "minecraft:stone" : "minecraft:calcite",
                        DUST, id, 8, "###", "#X#", "###");
            }
            String polished = new Style(style.stone(), true, style.metal()).id(BLOCK);
            craft(polished + "_from_polishing", "polish", full, null, polished, 4, "##", "##");
        }
        if (style.metal() == Metal.NONE) {
            for (var metal : List.of(Metal.GILDED, Metal.PATINATED)) {
                String result = new Style(style.stone(), style.polished(), metal).id(form);
                craft(result + "_from_finishing", "finish_" + form.name().toLowerCase(Locale.ROOT),
                        NS + id, metal == Metal.GILDED ? "minecraft:gold_ingot" : COPPER,
                        result, 8, "###", "#X#", "###");
            }
        }
        if (form != BLOCK) cut(full, id, form.cutCount());
        if (form.family() == form) return;
        String family = NS + style.id(form.family());
        if (!family.equals(full)) cut(family, id, form.cutCount());
        switch (form.kind) {
            case SLAB -> craft(id, "slabs", family, null, id, 6, "###");
            case STAIRS -> craft(id, "stairs", family, null, id, 4, "#  ", "## ", "###");
            case WALL -> craft(id, "walls", family, null, id, 6, "###", "###");
            default -> throw new IllegalStateException(id);
        }
    }

    private static void craft(String id, String group, String source, String center, String result, int count,
                              String... pattern) throws IOException {
        var key = obj("#", obj("item", source));
        if (center != null) key.put("X", obj("item", center));
        json(DATA + "recipes/" + id, obj("type", "minecraft:crafting_shaped", "category", "building",
                "group", NS + group, "pattern", pattern, "key", key, "result", obj("item", NS + result, "count", count)));
        unlock(id, source, center);
        crafting++;
    }

    private static void cut(String source, String result, int count) throws IOException {
        String id = result + "_from_" + source.substring(NS.length()) + "_stonecutting";
        json(DATA + "recipes/" + id, obj("type", "minecraft:stonecutting", "ingredient", obj("item", source),
                "result", NS + result, "count", count));
        unlock(id, source, null);
        cutting++;
    }

    private static void unlock(String id, String source, String center) throws IOException {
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
