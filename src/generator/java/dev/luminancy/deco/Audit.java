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
    private static final String[] STYLES = ("luminite gilded_luminite patinated_luminite polished_luminite "
            + "gilded_polished_luminite patinated_polished_luminite alabastite gilded_alabastite "
            + "patinated_alabastite polished_alabastite gilded_polished_alabastite patinated_polished_alabastite").split(" ");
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
            check(metadata.contains("modId=\"luminancy\"\nmandatory=true\nversionRange=\"[0.12.4,)\"\nordering=\"AFTER\"\nside=\"BOTH\""),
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
            check(lang.size() == 205 && lang.has("itemGroup.luminancy_deco"), "Translations");
            checkAccents();
            tags("blocks/mineable/pickaxe", expected);
            for (String kind : List.of("stairs","slab","wall")) {
                var group = new TreeSet<String>();
                expected.stream().filter(x -> x.endsWith("_" + kind)).forEach(group::add);
                String plural = kind.equals("stairs") ? kind : kind + "s";
                for (String folder : List.of("items/", "blocks/")) tags(folder + plural, group);
            }
            count(CLIENT + "blockstates/", 204);
            count(CLIENT + "models/item/", 204);
            count(CLIENT + "models/block/", models.size());
            count(CLIENT + "textures/", sprites.size());
            count(DATA + "loot_tables/", 204);
            count(DATA + "recipes/", 516);
            count(DATA + "advancements/", 516);
            for (String path : paths) {
                if (!path.startsWith(DATA + "recipes/") || !path.endsWith(".json")) continue;
                String id = path.substring((DATA + "recipes/").length(),path.length()-5);
                var advancement = json(DATA + "advancements/recipes/building_blocks/" + id);
                check(advancement.getAsJsonObject("rewards").getAsJsonArray("recipes").get(0).getAsString()
                        .equals(NS + id), "Unlock " + id);
                var ingredients = advancement.getAsJsonObject("criteria").getAsJsonObject("ingredients")
                        .getAsJsonObject("conditions").getAsJsonArray("items");
                var recipe = json(DATA + "recipes/" + id);
                var inputs = new HashSet<String>();
                if (recipe.has("key")) recipe.getAsJsonObject("key").entrySet().forEach(e ->
                        inputs.add(e.getValue().getAsJsonObject().get("item").getAsString()));
                else inputs.add(recipe.getAsJsonObject("ingredient").get("item").getAsString());
                for (var criterion : ingredients)
                    check(inputs.remove(criterion.getAsJsonObject().getAsJsonArray("items").get(0).getAsString()), id);
                check(inputs.isEmpty(), "Missing unlock input " + id);
            }
            System.out.printf("Verified 204 items, %d models, %d sprites and 516 recipe unlocks in %s%n",
                    models.size(),sprites.size(),args[0]);
        }
    }

    private static java.awt.image.BufferedImage sprite(String id) throws IOException {
        String path = CLIENT + "textures/block/" + id + ".png";
        try (var data = jar.getInputStream(jar.getEntry(path))) {
            return ImageIO.read(data);
        }
    }

    private static void checkAccents() throws IOException {
        for (String style : STYLES) {
            String plain = style.replaceFirst("^(patinated|gilded)_", "");
            if (style.equals(plain)) continue;
            for (String part : List.of("flutes", "step", "trim", "block_top", "bricks_top", "small_bricks_top",
                    "block_tread", "bricks_tread", "small_bricks_tread")) {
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
