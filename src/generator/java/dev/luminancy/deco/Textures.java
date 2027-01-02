package dev.luminancy.deco;

import static dev.luminancy.deco.Architecture.*;
import static dev.luminancy.deco.Architecture.Form.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Each source pixel occupies two samples per axis. Metalwork, bevels and
 * carved details can use half pixels without filtering the underlying stone.
 */
final class Textures {
    private static final int[] IVORY = {0xc3a9b6,0xd1b9bb,0xdec8c6,0xead6cb,0xf1dfce,0xfaebd9,0xfff7e3};
    private static final int[] GOLD = {0x623017,0xbf6b17,0xec9f20,0xffce35,0xffea77,0xfff9c0};
    private static final int[] VERDIGRIS = {0x103a31,0x176648,0x209c68,0x32d998,0x73f5be,0xc2ffdc};

    private final Style style;
    private final boolean pale;
    private final int[] metal;
    private final int joint;
    private final BufferedImage stoneFace, bricks;

    private Textures(Style style) throws IOException {
        this.style = style;
        pale = style.stone() == Stone.ALABASTITE;
        metal = style.metal() == Metal.GILDED ? GOLD : VERDIGRIS;
        stoneFace = pale ? null : source(style.stone(), style.polished() ? Face.POLISHED : Face.NATURAL);
        bricks = pale ? null : source(style.stone(), Face.BRICKS);
        joint = pale ? 0x957e90 : bricks.getRGB(15, 0);
    }

    enum Face { NATURAL, BRICKS, POLISHED }

    static BufferedImage source(Stone stone, Face face) throws IOException {
        String id = stone.id();
        String name = switch (stone) {
            case ALABASTITE -> throw new IllegalArgumentException("Alabastite uses procedural textures");
            case LUMINITE -> switch (face) {
                case NATURAL -> "stone_plum";
                case BRICKS -> "stone_bricks_plum";
                case POLISHED -> "polished_luminite_plum";
            };
            case TENEBRIS, LYSIUM, VELSLATE, CORSLATE -> switch (face) {
                case NATURAL -> id;
                case BRICKS -> id + "_bricks";
                case POLISHED -> "polished_" + id;
            };
        };
        String path = "/" + id + "/" + name + ".png";
        try (var in = Textures.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("Missing " + path);
            var image = ImageIO.read(in);
            if (image == null || image.getWidth() != 16 || image.getHeight() != 16)
                throw new IOException("Expected a 16x16 PNG at " + path);
            return image;
        }
    }

    @FunctionalInterface
    private interface Pixel { int at(int x, int y); }

    private void paint(String suffix, Pixel pixel) throws IOException {
        var image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 32; y++)
            for (int x = 0; x < 32; x++) image.setRGB(x, y, pixel.at(x, y));
        var path = Generate.file(Generate.ASSETS + "textures/block/" + style.prefix() + "_" + suffix + ".png");
        ImageIO.write(image, "png", path.toFile());
    }

    static void draw(Style style) throws IOException {
        var art = new Textures(style);
        for (Form family : new Form[]{BLOCK, BRICKS, SMALL_BRICKS}) art.masonry(family);
        art.paint("tile", art::tile);
        art.paint("flutes", art::flutes);
        art.paint("step", art::step);
        art.paint("ledge", art::ledge);
        art.paint("trim", art::trim);
    }

    private static int mix(int a, int b, int weight) {
        int color = 0;
        for (int shift = 0; shift <= 16; shift += 8)
            color |= (((a >> shift & 255) * (100 - weight) + (b >> shift & 255) * weight) / 100) << shift;
        return color;
    }

    private static int fleck(int x, int y) {
        int n = x * 12241 + y * 7919 + 127;
        n = (n ^ (n >>> 13)) * 0x45d9f3b;
        return (n ^ (n >>> 16)) & 255;
    }

    private int stone(int x, int y) {
        if (!pale) return stoneFace.getRGB(x/2, y/2);
        int grain = fleck(x / 2, y / 2);
        if (style.polished()) {
            int base = 0xe7d5cd;
            if (grain >= 249) return mix(base, 0xfffbe7, 47);
            return mix(base, grain < 115 ? joint : 0xffefea, grain % 9);
        }
        int patch = fleck(x / 4, y / 4 + 25);
        int index = (grain + 2 * patch + fleck(x / 8, y / 8 + 51)) * 7 / 1021;
        return IVORY[index];
    }

    private int edge(int base, int x, int y, int left, int top, int right, int bottom) {
        if (!pale || !style.polished()) return base;
        if (x == right || y == bottom) return mix(base, joint, 70);
        if (x == left || y == top) return mix(base, 0xfffee7, 57);
        return base;
    }

    // Keep the original stagger and one-pixel mortar. For the smaller bond,
    // sample both ends of each four-pixel span, including the seam at 7 or 15.
    private int sampleBrick(boolean small, int x, int y) {
        int u = small ? smallSample(x) : x;
        int v = small ? smallSample(y) : y;
        int across = (u + (v < 8 ? 0 : 8)) % 16;
        if (!style.polished() || across == 15 || v % 8 == 7)
            return bricks.getRGB(u,v);

        // Move the polished stone's lit edges to each brick. Use only the
        // interior grain where a brick continues across a block boundary.
        int px = across == 0 ? 0 : Math.min(14, Math.max(1, x));
        int py = v % 8 == 0 ? 0 : y;
        return stoneFace.getRGB(px,py);
    }

    private static int smallSample(int p) {
        return p % 8 * 2 + (p % 4 == 0 ? 0 : 1);
    }

    private int bond(Form family, String face, int x, int y) {
        if (!pale && family != BLOCK) return sampleBrick(family == SMALL_BRICKS, x/2, y/2);
        int base = stone(x, y);
        if (family == BLOCK) return base;
        boolean small = family == SMALL_BRICKS;
        int height = small ? 8 : 16;
        int course = y / height;
        boolean side = face.equals("side");
        int seam = small ? (course % 2 == 0 ? 14 : 6) : switch (face) {
            case "top" -> course == 0 ? 12 : -10;
            case "tread" -> course == 0 ? 12 : 16;
            case "side" -> course == 0 ? 9 : 20;
            case "post" -> -10;
            default -> course == 0 ? -10 : 14;
        };
        int dx = small ? Math.floorMod(x - seam + (side ? 4 : 0), 16) : x - seam;
        int dy = y % height;
        if (dy >= height - 2 || dx == 0 || dx == 1) {
            if (face.equals("top") && y >= 30 && !small) return base;
            return mix(joint, 0x180d24, (dy == height - 2 || dx == 0) ? 12 : 0);
        }
        if (style.polished() && (dx == 2 || dy == 0)) return mix(base, 0xffe3ef, 13);
        return base;
    }

    private int surface(Form family, String face, int x, int y, int inset, int top, int bottom) {
        if (!pale && style.polished() && family == BLOCK) {
            // A slab, tread or wall post cuts off part of the supplied rim.
            // Move only that edge to the cut, leaving the other pixels intact.
            int u = x/2, v = y/2;
            if (u == inset/2) u = 0;
            if (u == (31-inset)/2) u = 15;
            if (v == top/2) v = 0;
            if (v == bottom/2) v = 15;
            return stoneFace.getRGB(u,v);
        }
        return edge(bond(family,face,x,y), x,y,inset,top,31-inset,bottom);
    }

    // Stepped stud centered over a single two-sample belt.
    private int belt(int base, int x, int relativeY, boolean stud) {
        if (style.metal() == Metal.NONE) return base;
        int dx = Math.abs(x * 2 - 31), dy = Math.abs(relativeY * 2 + 1);
        if (stud && dx <= 7 && dy <= 7 && dx + dy <= 8) {
            if (dx == 7 || dy == 7 || dx + dy == 8) return metal[1];
            return metal[relativeY < -1 || x < 15 ? 4 : relativeY > 0 || x > 16 ? 2 : 5];
        }
        if (relativeY == -1) return metal[x % 11 == 1 ? 5 : 4];
        if (relativeY == 0) return metal[2];
        if (relativeY == 1) return mix(base, metal[0], 65);
        return base;
    }

    private void masonry(Form family) throws IOException {
        String prefix = family.name().toLowerCase(java.util.Locale.ROOT) + "_";
        paint(prefix + "top", (x,y) -> surface(family,"top",x,y,0,0,31));
        // Local stairs ascend east. Keep the courses parallel to the risers
        // and give each eight-unit tread its own exposed polished edge.
        paint(prefix + "tread", (x,y) -> {
            int u = y, v = 31 - x;
            int start = v < 16 ? 0 : 16;
            return surface(family,"tread",u,v,0,start,start+15);
        });
        for (String face : new String[]{"front", "side", "half", "return", "riser", "post", "arm"}) {
            boolean half = face.equals("half") || face.equals("return");
            String bond = face.equals("return") ? "side" : face.equals("arm") ? "post" : face;
            paint(prefix + face, (x,y) -> {
                int left = face.equals("post") ? 8 : 0;
                int top = half ? 16 : 0;
                int bottom = face.equals("riser") ? 15 : 31;
                int background = surface(family,bond,x,y,left,top,bottom);
                if (face.equals("riser")) return background;
                // Only wall arms carry the band without a stud. The post has its own.
                return belt(background, x, y - (half ? 24 : 16), !face.equals("arm"));
            });
        }
    }

    private int tile(int x, int y) {
        int base = edge(stone(x,y),x,y,0,0,31,31);
        int dx = Math.abs(x * 2 - 31), dy = Math.abs(y * 2 - 31);
        if (style.metal() == Metal.NONE) return dx == 1 || dy == 1 ? joint : base;
        if (dx <= 3 && dy <= 3) return dx == 1 && dy == 1 ? metal[5] : metal[2];
        if (dx == 1 || dy == 1) return x == 15 || y == 15 ? metal[4] : metal[1];
        return base;
    }

    private int flutes(int x, int y) {
        if (style.metal() != Metal.NONE && (x == 2 || x == 29)) return metal[y % 13 == 1 ? 5 : 3];
        // The shaft samples [2,30). Each groove is exactly four samples wide.
        if (!pale && x >= 6 && x <= 26) {
            return switch ((x - 6) % 8) {
                case 0 -> joint;
                case 1, 2 -> bricks.getRGB(y/2,7);
                case 3 -> bricks.getRGB(0,6);
                case 4 -> highlight(y);
                default -> stone(x,y);
            };
        }
        if (x >= 6 && x < 26 && (x - 6) % 8 < 4)
            return mix(joint, stone(x,y), (x - 6) % 8 == 0 ? 0 : 12);
        return stone(x, y);
    }

    private int highlight(int position) {
        // The last pixel of the top course is mortar, not an illuminated edge.
        int u = Math.min(position/2, 14);
        return (style.polished() ? stoneFace : bricks).getRGB(u,0);
    }

    private int step(int x, int y) {
        if (style.metal() != Metal.NONE && (y == 16 || y == 23)) return metal[x % 9 == 0 ? 5 : 3];
        if (y == 16 || y == 24) return pale ? mix(stone(x,y), 0xffead6, 20) : highlight(x);
        if (y == 23 || y == 31) return pale ? mix(stone(x,y), joint, 37) : joint;
        return stone(x, y);
    }

    // The projecting half-unit lip links the shaft's corner strips to the step.
    private int ledge(int x, int y) {
        if (style.metal() != Metal.NONE && (x == 1 || x == 30 || y == 1 || y == 30)) return metal[3];
        return stone(x,y);
    }

    private int trim(int x, int y) {
        if (style.metal() != Metal.NONE && (y == 3 || y == 9)) return metal[x % 7 == 0 ? 5 : 3];
        int base = stone(x,y);
        if (y == 4 || y == 10) return pale ? mix(base, joint, 56) : joint;
        if (y == 0 || y == 8) return pale ? mix(base, 0xffebe2, 18) : highlight(x);
        return base;
    }
}
