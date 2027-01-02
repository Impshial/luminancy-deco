package dev.luminancy.deco;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Registry, resource and recipe order. A change here also drives the offline generator. */
public final class Architecture {
    public static final String ID = "luminancy_deco";

    public enum Stone {
        LUMINITE, ALABASTITE, TENEBRIS, LYSIUM, VELSLATE, CORSLATE;

        public String id() { return name().toLowerCase(Locale.ROOT); }
        public String title() { return name().charAt(0) + id().substring(1); }
        public String dyeId() { return id() + "_dye"; }
    }

    public static final List<Stone> DYED = List.of(Stone.TENEBRIS, Stone.LYSIUM, Stone.VELSLATE, Stone.CORSLATE);
    public enum Metal { NONE, GILDED, PATINATED }
    public enum Kind { FULL, SLAB, STAIRS, WALL, COLUMN, TRIM, TILE }

    public enum Form {
        BLOCK(Kind.FULL), SLAB(Kind.SLAB), STAIRS(Kind.STAIRS), WALL(Kind.WALL),
        BRICKS(Kind.FULL), BRICK_SLAB(Kind.SLAB), BRICK_STAIRS(Kind.STAIRS), BRICK_WALL(Kind.WALL),
        SMALL_BRICKS(Kind.FULL), SMALL_BRICK_SLAB(Kind.SLAB), SMALL_BRICK_STAIRS(Kind.STAIRS),
        SMALL_BRICK_WALL(Kind.WALL), PILLAR(Kind.COLUMN), PILLAR_BASE(Kind.COLUMN),
        PILLAR_CAPITAL(Kind.COLUMN), TRIM(Kind.TRIM), SQUARE_TILE(Kind.TILE);

        public final Kind kind;
        Form(Kind kind) { this.kind = kind; }

        public Form family() {
            return switch (kind) {
                case SLAB, STAIRS, WALL -> values()[ordinal() - ordinal() % 4];
                default -> this;
            };
        }

        public int cutCount() { return kind == Kind.SLAB || kind == Kind.TRIM ? 2 : 1; }
    }

    public record Style(Stone stone, boolean polished, Metal metal) {
        public String prefix() {
            return ((metal == Metal.NONE ? "" : metal + "_") + (polished ? "polished_" : "") + stone)
                    .toLowerCase(Locale.ROOT);
        }

        public String id(Form form) { return prefix() + "_" + form.name().toLowerCase(Locale.ROOT); }

        public String title(Form form) {
            return Arrays.stream(id(form).split("_"))
                    .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                    .collect(Collectors.joining(" "));
        }
    }

    public static final List<Style> STYLES = Arrays.stream(Stone.values()).flatMap(stone ->
            List.of(false, true).stream().flatMap(polished ->
                    Arrays.stream(Metal.values()).map(metal -> new Style(stone, polished, metal)))).toList();

    /** Pixel-space bounds, shared between model generation and collision. */
    public record Box(double x, double y, double z, double x2, double y2, double z2) {
        public Box flip() { return new Box(x, 16 - y2, z, x2, 16 - y, z2); }
        public Box turn() { return new Box(16 - z2, y, x, 16 - z, y2, x2); }
    }

    public static List<Box> column(Form form) {
        if (form == Form.PILLAR) return List.of(new Box(1, 0, 1, 15, 16, 15));
        var base = List.of(new Box(0, 0, 0, 16, 4, 16), new Box(.5, 4, .5, 15.5, 8, 15.5),
                new Box(1, 8, 1, 15, 16, 15));
        return form == Form.PILLAR_BASE ? base : base.stream().map(Box::flip).toList();
    }

    // North-facing, back on the south plane. Lip, recess, ridge, apron.
    public static List<Box> trim(boolean upper) {
        var top = List.of(new Box(0, 14, 12, 16, 16, 16), new Box(0, 12, 14, 16, 14, 16),
                new Box(0, 11, 13, 16, 12, 16), new Box(0, 8, 14, 16, 11, 16));
        return upper ? top : top.stream().map(Box::flip).toList();
    }
}
