package dev.luminancy.deco;

import java.util.Locale;

/** Standalone furnishings, independent of the architecture material and finish variants. */
public enum Furnishing {
    FLOATING_CANDLE("Floating Candle"),
    TABLETOP_WAND_DISPLAY("Tabletop Wand Display"),
    WALL_WAND_DISPLAY("Wall Wand Display"),
    CRYSTAL_BALL("Crystal Ball"),
    GLOBE("Globe"),
    POTION_WALL_SHELF("Potion Wall Shelf", 3, 2, 1),
    SMALL_INGREDIENT_JAR("Small Ingredient Jar", 1, 1, 16),
    MEDIUM_INGREDIENT_JAR("Medium Ingredient Jar", 1, 1, 32),
    LARGE_INGREDIENT_JAR("Large Ingredient Jar", 1, 1, 64),
    EMPTY_BENCH("Empty Bench"),
    GLASS_WALL_CABINET("Glass-Doored Wall Cabinet", 2, 2, 64),
    STANDING_APOTHECARY("Standing Apothecary", 2, 5, 64),
    DISPLAY_PEDESTAL("Display Pedestal"),
    CANDELABRA("Candelabra"),
    STACKED_TOMES("Stacked Tomes"),
    SCALES("Scales"),
    CRYING_OBSIDIAN_OBELISK("Crying Obsidian Obelisk"),
    LUMINITE_OBELISK("Luminite Obelisk"),
    ALABASTITE_OBELISK("Alabastite Obelisk");

    public final String title;
    public final int columns, rows, limit;

    Furnishing(String title) { this(title, 0, 0, 1); }

    Furnishing(String title, int columns, int rows, int limit) {
        this.title = title;
        this.columns = columns;
        this.rows = rows;
        this.limit = limit;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public boolean wall() { return this == WALL_WAND_DISPLAY || this == POTION_WALL_SHELF || this == GLASS_WALL_CABINET; }
    public boolean tabletop() {
        return switch (this) {
            case TABLETOP_WAND_DISPLAY, CRYSTAL_BALL, GLOBE, SMALL_INGREDIENT_JAR, MEDIUM_INGREDIENT_JAR,
                    LARGE_INGREDIENT_JAR, CANDELABRA, STACKED_TOMES, SCALES -> true;
            default -> false;
        };
    }
    public boolean wand() { return this == WALL_WAND_DISPLAY || this == TABLETOP_WAND_DISPLAY; }
    public boolean holder() { return wand() || this == DISPLAY_PEDESTAL; }
    public boolean storage() { return columns > 0; }
    public boolean dynamic() { return storage() || holder() || this == GLOBE; }
    public int slots() { return holder() ? 1 : rows * columns; }
    public int light() { return this == FLOATING_CANDLE ? 3 : this == CANDELABRA ? 15 : 0; }

    public String tool() {
        return switch (this) {
            case EMPTY_BENCH, STACKED_TOMES, WALL_WAND_DISPLAY, TABLETOP_WAND_DISPLAY,
                    GLASS_WALL_CABINET, STANDING_APOTHECARY, POTION_WALL_SHELF, GLOBE -> "axe";
            case FLOATING_CANDLE -> "";
            default -> "pickaxe";
        };
    }

    // Pixel coordinates measured from the bottom left of the south-facing model.
    public double shelfY(int row) {
        return switch (this) {
            case STANDING_APOTHECARY -> 25.25 - 5.75 * row;
            case GLASS_WALL_CABINET -> 8.25 - 6.75 * row;
            case POTION_WALL_SHELF -> 8 - 7 * row;
            default -> throw new IllegalStateException(id());
        };
    }

    public int jarWidth() { return limit == 16 ? 6 : limit == 32 ? 8 : 10; }
}
