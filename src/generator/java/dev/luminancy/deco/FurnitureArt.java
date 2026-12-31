package dev.luminancy.deco;

import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import static dev.luminancy.deco.Generate.*;

/** Pixel art for the furniture surfaces. All coordinates share a 16-unit grid. */
final class FurnitureArt {
    private static final String[] WORLD = {
            ".....ss.......ss","...sssss.......s","..llll....l.....",".lll.....lll..l.",
            "lllll...lllllll.","..lll....ll.lll.","...l.....l...ll.","....l...lll...l.",
            "....lll.llll....",".....lll.ll...l.",".....ll..ll..ll.",".....ll...l...l.",
            ".....l.......ll.",".....l..........","...s.....s...s..","ssssssssssssssss"
    };

    static void generate() throws IOException {
        paint("walnut", 0x724033, 0x834d38, 0x985c40, 0x60323a);
        paint("ebony", 0x341f32, 0x48283b, 0x543042, 0x2a1b2b);
        paint("brass", 0xb57133, 0xe4a646, 0xffdb78, 0x9d5426);
        paint("saffron", 0xd98935, 0xffcd60, 0xffed91);
        paint("wax", 0xf0d9b8, 0xfff2d9, 0xe8bd98);
        paint("paper", 0xf2d4a0, 0xffeac6, 0xc18f66);
        paint("wine", 0x872441, 0xaf3550, 0x641c35);
        paint("jade", 0x14525a, 0x277576, 0x38958a);
        paint("indigo", 0x533471, 0x66478d, 0x382851);
        paint("cork", 0xbc7b4a, 0x8e5734, 0xdf9b55);
        paint("glass", 0xc4faff);
        paint("ocean", 0x174978, 0x22658c, 0x348bab);
        paint("orb", 0x743fbb, 0x995edf, 0x804fd8);
    }

    private static void paint(String name, int... colors) throws IOException {
        var image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int v = 0; v < 32; v++) for (int u = 0; u < 32; u++) {
            int x = u/2, y = v/2;
            int hash = Math.floorMod(179*x + 271*y + 37*x*y + y*y*43, 101);
            int color = colors[hash % colors.length];
            switch (name) {
                case "walnut", "ebony" -> {
                    int grain = (y * 7 + x/5 + y*y + (hash < 11 ? 2 : 0)) % 9;
                    color = colors[grain < 4 ? 0 : grain < 7 ? 1 : grain == 7 ? 2 : 3];
                }
                case "brass" -> color = colors[hash < 9 ? 3 : hash < 26 ? 2 : hash < 70 ? 1 : 0];
                case "paper" -> color = v % 3 == 2 ? colors[2] : colors[hash % 2];
                case "glass" -> {
                    // Transparent gaps preserve item depth, even with fast graphics.
                    if (u == 0 || v == 0 || u == 31 || v == 31) color = 0x7da6ae;
                    else if ((u+v == 10 || u+v == 14) && u > 2 && v > 2 || u+v == 53 && v < 29) color = 0xd0f6fc;
                    else continue;
                }
                case "ocean" -> {
                    char tile = WORLD[y].charAt(x);
                    if (tile == 's') color = 0xb1e3da;
                    if (tile == 'l') color = hash > 75 ? 0xdcb46b : hash < 23 ? 0x57975e : 0xa6bc64;
                }
                case "orb" -> {
                    double r = Math.hypot(x - 7.5, y - 7.5);
                    if (r > 6.5) color = 0x412b7d;
                    else if (y < 6) color = hash < 50 ? 0x72e4fb : 0x5bb8f9;
                    else if (y > 10) color = hash < 62 ? 0xd58bff : 0x975de4;
                    else if (x+y < 15) color = 0x737af9;
                    if (x == 5 && y >= 4 && y <= 6 || x == 6 && y == 4 || x == 10 && y == 9) color = 0xe4ffff;
                }
                default -> { }
            }
            image.setRGB(u,v,0xff000000 | color);
        }
        ImageIO.write(image, "png", file(ASSETS + "textures/block/furn_" + name + ".png").toFile());
    }
}
