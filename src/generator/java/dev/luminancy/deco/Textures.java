package dev.luminancy.deco;

import static dev.luminancy.deco.Architecture.*;
import static dev.luminancy.deco.Architecture.Form.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Original stone pixel art. Coordinates are in sixteenths, with a second sample
 * per axis for half-pixel edges on the metal, polished bevels and joints.
 */
final class Textures {
    private static final int[] PLUM = {0x402348,0x4b2a52,0x562f5b,0x603563,0x6c3a6e,0x804779,0x904e87};
    private static final int[] IVORY = {0xc3a9b6,0xd1b9bb,0xdec8c6,0xead6cb,0xf1dfce,0xfaebd9,0xfff7e3};
    private static final int[] GOLD = {0x623017,0xbf6b17,0xec9f20,0xffce35,0xffea77,0xfff9c0};
    private static final int[] VERDIGRIS = {0x103a31,0x176648,0x209c68,0x32d998,0x73f5be,0xc2ffdc};

    private final Style style;
    private final boolean pale;
    private final int[] metal;
    private final int joint;

    private Textures(Style style) {
        this.style = style;
        pale = style.stone() == Stone.ALABASTITE;
        metal = style.metal() == Metal.GILDED ? GOLD : VERDIGRIS;
        joint = pale ? 0x957e90 : 0x29172f;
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
        int grain = fleck(x / 2, y / 2);
        if (style.polished()) {
            int base = pale ? 0xe7d5cd : 0x6e3d71;
            if (grain >= 249) return mix(base, pale ? 0xfffbe7 : 0xe08bc9, 47);
            return mix(base, grain < 115 ? joint : 0xffefea, grain % 9);
        }
        int patch = fleck(x / 4, y / 4 + 25);
        int index = (grain + 2 * patch + fleck(x / 8, y / 8 + 51)) * 7 / 1021;
        return (pale ? IVORY : PLUM)[index];
    }

    private int edge(int base, int x, int y, int left, int top, int right, int bottom) {
        if (!style.polished()) return base;
        if (x == right || y == bottom) return mix(base, joint, 70);
        if (x == left || y == top) return mix(base, pale ? 0xfffee7 : 0xf39edd, 57);
        return base;
    }

    private int bond(Form family, String face, int x, int y) {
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

    // Six by six stepped stud, centered over a single two-sample belt.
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
        paint(prefix + "top", (x,y) -> edge(bond(family, "top", x, y), x,y,0,0,31,31));
        // Local stairs ascend east. Keep the courses parallel to the risers
        // and give each eight-unit tread its own exposed polished edge.
        paint(prefix + "tread", (x,y) -> {
            int u = y, v = 31 - x;
            int start = v < 16 ? 0 : 16;
            return edge(bond(family, "tread", u, v), u, v, 0, start, 31, start + 15);
        });
        for (String face : new String[]{"front", "side", "half", "return", "riser", "post", "arm"}) {
            boolean half = face.equals("half") || face.equals("return");
            boolean stud = face.equals("front") || face.equals("half") || face.equals("post")
                    || (family == SMALL_BRICKS && (face.equals("side") || face.equals("return")));
            String bond = face.equals("return") ? "side" : face.equals("arm") ? "post" : face;
            paint(prefix + face, (x,y) -> {
                int background = bond(family, bond, x, y);
                int left = face.equals("post") ? 8 : 0;
                int top = half ? 16 : 0;
                int bottom = face.equals("riser") ? 15 : 31;
                background = edge(background, x,y,left,top,31-left,bottom);
                if (face.equals("riser")) return background;
                return belt(background, x, y - (half ? 24 : 16), stud);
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
        if (x >= 6 && x < 26 && (x - 6) % 8 < 4)
            return mix(joint, stone(x,y), (x - 6) % 8 == 0 ? 0 : 12);
        return stone(x, y);
    }

    private int step(int x, int y) {
        if (style.metal() != Metal.NONE && (y == 16 || y == 23)) return metal[x % 9 == 0 ? 5 : 3];
        if (y == 16 || y == 24) return mix(stone(x,y), 0xffead6, 20);
        if (y == 23 || y == 31) return mix(stone(x,y), joint, 37);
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
        if (y == 4 || y == 10) return mix(base, joint, 56);
        if (y == 0 || y == 8) return mix(base, 0xffebe2, 18);
        return base;
    }
}
