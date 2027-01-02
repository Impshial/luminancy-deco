package dev.luminancy.deco;

import java.util.Locale;

/** Standalone furnishings, independent of the architecture material and finish variants. */
public enum Furnishing {
    FLOATING_CANDLE("Floating Candle"),
    TABLETOP_WAND_DISPLAY("Tabletop Wand Display"),
    WALL_WAND_DISPLAY("Wall Wand Display"),
    GLOBE("Globe"),
    POTION_WALL_SHELF("Potion Wall Shelf", 3, 2, 1),
    SOUL_VESSEL_RACK("Binder Rack", 3, 2, 1),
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
    LUMINITE_OBELISK(Architecture.Stone.LUMINITE),
    ALABASTITE_OBELISK(Architecture.Stone.ALABASTITE),
    TENEBRIS_OBELISK(Architecture.Stone.TENEBRIS),
    LYSIUM_OBELISK(Architecture.Stone.LYSIUM),
    VELSLATE_OBELISK(Architecture.Stone.VELSLATE),
    CORSLATE_OBELISK(Architecture.Stone.CORSLATE);

    public static final int TOME_VARIANTS = 6;
    public final String title;
    public final Architecture.Stone obeliskStone;
    public final int columns, rows, limit;

    Furnishing(String title) { this(title, 0, 0, 1); }

    Furnishing(Architecture.Stone stone) {
        this(stone.title() + " Obelisk", 0, 0, 1, stone);
    }

    Furnishing(String title, int columns, int rows, int limit) {
        this(title, columns, rows, limit, null);
    }

    Furnishing(String title, int columns, int rows, int limit, Architecture.Stone obeliskStone) {
        this.title = title;
        this.obeliskStone = obeliskStone;
        this.columns = columns;
        this.rows = rows;
        this.limit = limit;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public boolean wall() {
        return this == WALL_WAND_DISPLAY || this == POTION_WALL_SHELF || this == SOUL_VESSEL_RACK
                || this == GLASS_WALL_CABINET;
    }
    public boolean tabletop() {
        return switch (this) {
            case TABLETOP_WAND_DISPLAY, GLOBE, SMALL_INGREDIENT_JAR, MEDIUM_INGREDIENT_JAR,
                    LARGE_INGREDIENT_JAR, CANDELABRA, STACKED_TOMES, SCALES -> true;
            default -> false;
        };
    }
    public boolean wand() { return this == WALL_WAND_DISPLAY || this == TABLETOP_WAND_DISPLAY; }
    public boolean holder() { return wand() || this == DISPLAY_PEDESTAL; }
    public boolean storage() { return columns > 0; }
    public boolean hasDoors() { return this == GLASS_WALL_CABINET || this == STANDING_APOTHECARY; }
    public int doorFront() { return this == STANDING_APOTHECARY ? 13 : 7; }
    public String doorModel(boolean left) { return id() + (left ? "_left_door" : "_right_door"); }
    public boolean candle() { return this == FLOATING_CANDLE || this == CANDELABRA; }
    public boolean dynamic() { return storage() || holder() || this == GLOBE || candle(); }
    public int slots() { return holder() ? 1 : rows * columns; }
    public record Wick(double x, double y) {}
    private static final java.util.List<Wick> SINGLE = java.util.List.of(new Wick(8,5.75));
    private static final java.util.List<Wick> TRIPLE = java.util.List.of(new Wick(3,12.75),new Wick(8,13.75),new Wick(13,12.75));
    public java.util.List<Wick> wicks() { return this == FLOATING_CANDLE ? SINGLE : TRIPLE; }

    public int light() { return this == FLOATING_CANDLE ? 3 : this == CANDELABRA ? 15 : 0; }

    public String tool() {
        return switch (this) {
            case EMPTY_BENCH, STACKED_TOMES, WALL_WAND_DISPLAY, TABLETOP_WAND_DISPLAY,
                    GLASS_WALL_CABINET, STANDING_APOTHECARY, POTION_WALL_SHELF, SOUL_VESSEL_RACK, GLOBE -> "axe";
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
            case SOUL_VESSEL_RACK -> 8.5 - 6.5 * row;
            default -> throw new IllegalStateException(id());
        };
    }

    public int jarWidth() { return limit == 16 ? 6 : limit == 32 ? 8 : 10; }
}
