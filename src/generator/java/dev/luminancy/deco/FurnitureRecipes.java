package dev.luminancy.deco;

import java.io.IOException;
import java.util.List;
import static dev.luminancy.deco.Generate.*;
import static dev.luminancy.deco.Furnishing.*;

final class FurnitureRecipes {
    private static String item(char key) {
        return switch (key) {
            case 'C' -> "minecraft:candle";
            case 'G' -> "minecraft:gold_ingot";
            case 'N' -> "minecraft:gold_nugget";
            case 'P' -> "minecraft:dark_oak_planks";
            case 'S' -> "minecraft:dark_oak_slab";
            case 'T' -> "minecraft:stick";
            case 'V' -> "minecraft:glass_pane";
            case 'Q' -> "minecraft:compass";
            case 'B' -> "minecraft:blue_dye";
            case 'D' -> "minecraft:green_dye";
            case 'K' -> "minecraft:book";
            case 'H' -> "minecraft:chain";
            case 'O' -> "minecraft:crying_obsidian";
            case 'F' -> "luminancy:infused_glowstone_dust";
            case 'I' -> "luminancy:steel_ingot";
            case 'L' -> "luminancy:infused_lumite_shard";
            case 'R' -> "luminancy:iron_gear";
            case 'Y' -> "luminancy:polished_crying_obsidian";
            case 'W' -> NS + GLASS_WALL_CABINET.id();
            case 'J' -> NS + SMALL_INGREDIENT_JAR.id();
            case 'M' -> NS + MEDIUM_INGREDIENT_JAR.id();
            default -> throw new IllegalArgumentException("Unknown ingredient " + key);
        };
    }

    static void generate() throws IOException {
        var candle = FLOATING_CANDLE.id();
        json(DATA + "recipes/" + candle, obj("type", "minecraft:crafting_shapeless", "category", "building",
                "ingredients", List.of(obj("item", item('C')), obj("item", item('F'))),
                "result", obj("item", NS + candle, "count", 1)));
        unlock(candle, item('C'), null);
        shape(CANDELABRA, 'I', "CCC", "GIG", " G ");
        shape(EMPTY_BENCH, 'S', "SSS", "P P", "P P");
        shape(TABLETOP_WAND_DISPLAY, 'T', "N N", "T T", " S ");
        shape(WALL_WAND_DISPLAY, 'T', "N N", "T T", " P ");
        shape(POTION_WALL_SHELF, 'S', "SS", "TT", "SS");
        shape(SOUL_VESSEL_RACK, 'S', "SSS", "N N", "SSS");
        shape(GLASS_WALL_CABINET, 'V', "PVP", "PVP", "PNP");
        shape(STANDING_APOTHECARY, 'W', "VWV", " W ", "PPP");
        shape(SMALL_INGREDIENT_JAR, 'V', " S ", "V V", " V ");
        shape(MEDIUM_INGREDIENT_JAR, 'J', "VJV", " V ");
        shape(LARGE_INGREDIENT_JAR, 'M', "VMV", " V ");
        shape(GLOBE, 'Q', " R ", "BQD", "GSG");
        shape(DISPLAY_PEDESTAL, 'Y', " L ", "GYG", "Y Y");
        shape(STACKED_TOMES, 'K', "K", "K", "K");
        shape(SCALES, 'H', "GGG", "H H", " I ");
        shape(CRYING_OBSIDIAN_OBELISK, 'O', "O", "O", "O");
        for (var piece : values()) if (piece.obeliskStone != null) {
            String block = NS + piece.obeliskStone.id() + "_block";
            // Retain the two original recipe keys.
            String key = piece == ALABASTITE_OBELISK ? "Z" : "U";
            write(piece, block, obj(key, obj("item", block)), key, key, key);
        }
    }

    private static void shape(Furnishing piece, char discovery, String... rows) throws IOException {
        var keys = obj();
        for (String row : rows) for (char c : row.toCharArray()) {
            if (c == ' ') continue;
            var value = obj("item", item(c));
            if ("JMW".indexOf(c) >= 0) value.put("type", NS + "empty_furniture");
            keys.put(String.valueOf(c), value);
        }
        write(piece, item(discovery), keys, rows);
    }

    private static void write(Furnishing piece, String discovery, java.util.Map<String, Object> keys, String... rows) throws IOException {
        json(DATA + "recipes/" + piece.id(), obj("type", "minecraft:crafting_shaped", "category", "building",
                "pattern", rows, "key", keys, "result", obj("item", NS + piece.id(), "count", piece == EMPTY_BENCH ? 2 : 1)));
        unlock(piece.id(), discovery, null);
    }
}
