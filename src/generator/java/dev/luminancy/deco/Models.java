package dev.luminancy.deco;

import static dev.luminancy.deco.Architecture.*;
import static dev.luminancy.deco.Architecture.Form.*;
import static dev.luminancy.deco.Generate.*;

import java.io.IOException;
import java.util.*;

/** North is -Z. UVs stay in local block coordinates when a face is cut. */
final class Models {
    private static final List<String> SIDES = List.of("north", "east", "south", "west");
    private static final Box CUBE = new Box(0,0,0,16,16,16);
    private final String name;
    private final String texture;
    private final String top;
    private final List<Object> parts = new ArrayList<>();
    private final Map<String, String> textures = new LinkedHashMap<>();

    private Models(Style style, Form form) {
        name = style.id(form);
        texture = style.id(form.family()) + "_";
        top = style.id(BLOCK) + "_top";
    }

    static void generate(Style style) throws IOException {
        for (Form form : Form.values()) {
            var m = new Models(style, form);
            switch (form.kind) {
                case FULL -> m.full();
                case SLAB -> m.slab(style.id(form.family()));
                case STAIRS -> m.stairs();
                case WALL -> m.wall();
                case COLUMN -> m.column(style, form);
                case TRIM -> m.trim(style);
                case TILE -> m.tile(style);
            }
            json(ASSETS + "models/item/" + m.name, obj("parent", block(m.name)));
        }
    }

    private static String block(String id) { return NS + "block/" + id; }

    private void model(String suffix, String particle) throws IOException {
        textures.put("particle", block(particle));
        json(ASSETS + "models/block/" + name + suffix, obj("parent", "minecraft:block/block",
                "textures", textures, "elements", parts));
        textures.clear();
        parts.clear();
    }

    private void variants(Object states) throws IOException {
        json(ASSETS + "blockstates/" + name, obj("variants", states));
    }

    private Map<String, Object> rotation(String suffix, int x, int y) {
        return obj("model", block(name + suffix), "x", x, "y", y);
    }

    private void single(String particle) throws IOException {
        model("", particle);
        variants(obj("", rotation("", 0, 0)));
    }

    private Map<String, Object> part(Box box) {
        var faces = obj();
        parts.add(obj("from", List.of(box.x(), box.y(), box.z()), "to", List.of(box.x2(), box.y2(), box.z2()),
                "faces", faces));
        return faces;
    }

    private void face(Map<String, Object> faces, String side, String sprite, boolean cull,
                             double u, double v, double u2, double v2) {
        if (sprite == null) return;
        textures.put(sprite, block(sprite));
        var data = obj("uv", List.of(u,v,u2,v2), "texture", "#" + sprite);
        if (cull) data.put("cullface", side);
        faces.put(side, data);
    }

    private void box(Box b, String horizontal, String north, String east, String south, String west,
                     double v, double v2) {
        var f = part(b);
        face(f, "up", horizontal, b.y2() == 16, b.x(),b.z(),b.x2(),b.z2());
        face(f, "down", horizontal, b.y() == 0, b.x(),16-b.z2(),b.x2(),16-b.z());
        face(f, "north", north, b.z() == 0, 16-b.x2(),v,16-b.x(),v2);
        face(f, "east", east, b.x2() == 16, 16-b.z2(),v,16-b.z(),v2);
        face(f, "south", south, b.z2() == 16, b.x(),v,b.x2(),v2);
        face(f, "west", west, b.x() == 0, b.z(),v,b.z2(),v2);
    }

    private void wrap(Box b, String horizontal, String side, boolean flip) {
        box(b, horizontal, side, side, side, side, flip ? b.y2() : 16-b.y2(), flip ? b.y() : 16-b.y());
    }

    private void full() throws IOException {
        String main = texture + "front", side = texture + "side";
        box(CUBE, texture + "top", main, side, main, side, 0, 16);
        single(main);
    }

    private void slab(String parent) throws IOException {
        String main = texture + "half", side = texture + "return";
        for (int y : new int[]{0, 8}) {
            box(new Box(0,y,0,16,y+8,16), texture + "top", main, side, main, side, 8, 16);
            model(y == 0 ? "" : "_top", main);
        }
        variants(obj("type=bottom", rotation("",0,0), "type=top", rotation("_top",0,0),
                "type=double", obj("model", block(parent))));
    }

    private void stairs() throws IOException {
        String main = texture + "half", side = texture + "return";
        String tread = texture + "tread";
        // Default stair ascends east. Flip the actual model for upside-down stairs
        // so the metal stays on the broad half and never migrates onto the tread.
        for (String suffix : List.of("", "_inner", "_outer")) {
            box(new Box(0,0,0,16,8,16), tread, side, main, side, main, 8,16);
            String riser = texture + "riser";
            wrap(new Box(8,8,suffix.equals("_outer") ? 8 : 0,16,16,16), tread, riser, false);
            if (suffix.equals("_inner")) wrap(new Box(0,8,8,8,16,16), tread, riser, false);
            model(suffix, main);
        }
        var states = obj();
        for (int i = 0; i < 4; i++) {
            for (String half : List.of("bottom", "top")) {
                for (String shape : List.of("straight","inner_left","inner_right","outer_left","outer_right")) {
                    boolean upper = half.equals("top");
                    int turn = i + 3 + (shape.endsWith("left") ? 3 : 0) + (upper && !shape.equals("straight") ? 1 : 0);
                    String suffix = shape.equals("straight") ? "" : "_" + shape.substring(0,5);
                    states.put("facing=" + SIDES.get(i) + ",half=" + half + ",shape=" + shape,
                            rotation(suffix, upper ? 180 : 0, turn % 4 * 90));
                }
            }
        }
        variants(states);
    }

    private void post() {
        wrap(new Box(4,0,4,12,16,12), texture + "top", texture + "post", false);
    }

    private void wall() throws IOException {
        String arm = texture + "arm";
        var states = new ArrayList<>();
        post();
        model("_post", texture + "post");
        states.add(obj("when", obj("up","true"), "apply", rotation("_post",0,0)));
        // Terminate arms exactly at the post, or at the axis for postless runs.
        for (boolean post : new boolean[]{true,false}) {
            for (int h : new int[]{14,16}) {
                String height = h == 14 ? "low" : "tall";
                String suffix = "_" + height + (post ? "_short" : "_long");
                box(new Box(5,0,0,11,h,post ? 4 : 8), texture + "top", arm, arm, null, arm, 16-h,16);
                model(suffix, arm);
                for (int i = 0; i < 4; i++)
                    states.add(obj("when", obj("up",Boolean.toString(post), SIDES.get(i),height),
                            "apply", rotation(suffix,0,90*i)));
            }
        }
        json(ASSETS + "blockstates/" + name, obj("multipart", states));
        post();
        wrap(new Box(0,0,5,4,14,11), texture + "top", arm, false);
        wrap(new Box(12,0,5,16,14,11), texture + "top", arm, false);
        model("", texture + "post");
    }

    private void column(Style style, Form form) throws IOException {
        String shaft = style.prefix() + "_flutes";
        for (Box b : Architecture.column(form)) {
            boolean fluted = b.x() == 1;
            String end = b.x() == .5 ? style.prefix() + "_ledge" : top;
            wrap(b, end, fluted ? shaft : style.prefix() + "_step", !fluted && form == PILLAR_CAPITAL);
        }
        single(shaft);
    }

    private void trim(Style style) throws IOException {
        var states = obj();
        for (boolean upper : new boolean[]{true,false}) {
            String side = style.prefix() + "_trim";
            String suffix = upper ? "" : "_lower";
            for (Box b : Architecture.trim(upper)) wrap(b, top, side, !upper);
            model(suffix, side);
            for (int i = 0; i < 4; i++)
                states.put("facing=" + SIDES.get(i) + ",half=" + (upper ? "top" : "bottom"), rotation(suffix,0,90*i));
        }
        variants(states);
    }

    private void tile(Style style) throws IOException {
        String tile = style.prefix() + "_tile";
        wrap(CUBE, tile, tile, false);
        single(tile);
    }
}
