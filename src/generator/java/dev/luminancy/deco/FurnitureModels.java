package dev.luminancy.deco;

import java.io.IOException;
import java.util.*;
import static dev.luminancy.deco.Furnishing.*;
import static dev.luminancy.deco.Generate.*;

/** Local +Z is the front. The tall cabinet is drawn once, then sliced across the block boundary. */
final class FurnitureModels {
    private record Part(String material, double x, double y, double z, double a, double b, double c) {}
    private final List<Part> parts = new ArrayList<>();
    private static final String WOOD = "walnut", DARK = "ebony", GOLD = "brass";

    static void generate(Furnishing f) throws IOException {
        String name = f.id();
        var m = new FurnitureModels();
        if (f == DISPLAY_PEDESTAL) {
            json(ASSETS + "models/block/" + name, obj("parent", "luminancy:block/pylon"));
        } else {
            m.build(f);
            m.model(name, 0, 16, false);
        }
        String item = name;
        if (f == STANDING_APOTHECARY) {
            m.model(name + "_upper", 16, 32, false);
            item += "_inventory";
            m.model(item, 0, 32, true);
        }
        if (f == GLOBE) {
            var ball = new FurnitureModels();
            ball.globe();
            ball.model("globe_sphere", 0, 16, false);
            m.parts.addAll(ball.parts);
            item += "_inventory";
            m.model(item, 0, 16, false);
        }
        var states = obj();
        int rotation = 0;
        for (String side : List.of("south","west","north","east")) {
            String key = "facing=" + side;
            if (f == STANDING_APOTHECARY) {
                states.put(key + ",half=upper", obj("model", NS+"block/"+name+"_upper", "y", rotation));
                key += ",half=lower";
            }
            states.put(key, obj("model", NS+"block/"+name, "y", rotation));
            rotation += 90;
        }
        json(ASSETS+"blockstates/"+name, obj("variants", states));
        json(ASSETS+"models/item/"+name, obj("parent", NS+"block/"+item));
    }

    private void model(String name, int min, int max, boolean tallItem) throws IOException {
        var textures = obj();
        var elements = new ArrayList<>();
        int origin = tallItem ? 8 : min;
        for (var p : parts) {
            if (p.b <= min || p.y >= max) continue;
            String material = p.material;
            double y = Math.max(min,p.y), b = Math.min(max,p.b);
            textures.putIfAbsent(material, switch (material) {
                case "crying" -> "minecraft:block/crying_obsidian";
                case "luminite", "alabastite" -> NS+"block/"+material+"_block_top";
                default -> NS+"block/furn_"+material;
            });
            var faces = obj();
            for (String side : List.of("north","east","south","west","up","down")) {
                boolean cap = side.equals("up") || side.equals("down");
                if (side.equals("up") && p.b > max || side.equals("down") && p.y < min) continue;
                boolean lateral = side.equals("east") || side.equals("west");
                double u = lateral ? p.z : p.x, w = lateral ? p.c-p.z : p.a-p.x;
                double h = cap ? p.c-p.z : b-y, v = cap ? p.z : Math.max(0,Math.ceil(b/16)*16-b);
                if (v+h > 16) { v = 0; h = Math.min(16,h); }
                if (material.equals("glass")) {
                    u = 0; v = 0; w = 16; h = 16;
                    if (!cap && p.b-p.y > 16) {
                        // Map the window continuously across the two halves, including row three.
                        v = 16 * (p.b-b) / (p.b-p.y);
                        h = 16 * (b-y) / (p.b-p.y);
                    }
                } else if (material.equals("orb") && !cap) {
                    u = (u-3)*1.6;
                    v = (13-b)*1.6;
                    h *= 1.6; w *= 1.6;
                }
                faces.put(side, obj("texture", "#"+material, "uv", List.of(u,v,u+w,v+h)));
            }
            var element = obj("from", List.of(p.x,y-origin,p.z), "to", List.of(p.a,b-origin,p.c), "faces", faces);
            if (material.equals("saffron")) element.put("shade", false);
            elements.add(element);
        }
        textures.put("particle", "#" + textures.keySet().iterator().next());
        var model = obj("parent","minecraft:block/block","textures",textures,"elements",elements,
                "render_type", textures.containsKey("glass") ? "minecraft:cutout" : "minecraft:solid");
        if (tallItem) model.put("display",obj("gui",obj("rotation",List.of(25,32,0),"scale",List.of(.43,.43,.43)),
                "firstperson_righthand",obj("rotation",List.of(0,35,0),"scale",List.of(.32,.32,.32)),
                "thirdperson_righthand",obj("rotation",List.of(70,35,0),"scale",List.of(.23,.23,.23))));
        json(ASSETS+"models/block/"+name,model);
    }

    private void part(String material, double x, double y, double z, double a, double b, double c) {
        parts.add(new Part(material,x,y,z,a,b,c));
    }
    private void tier(String material, double width, double y, double height) {
        double inset = 8 - width/2;
        part(material,inset,y,inset,16-inset,y+height,16-inset);
    }
    // One map around the full circumference. Each cell has the same color on all exposed faces.
    private static final String[] WORLD = {
            "........................",
            "####....#####...........",
            "####...########...##....",
            ".##...###...##...####...",
            "..##...###.......###....",
            "..###...##....##...###..",
            "..##..........##....##..",
            "........................"
    };

    private void globe() {
        // Eight broad steps across the existing ten-unit diameter. Merge same-color runs.
        double step = 10.0 / WORLD.length;
        for (int row = 0; row < WORLD.length; row++) {
            double y = 14 - row * step;
            for (int z = 0; z < WORLD.length; z++) {
                int start = 0;
                char previous = ' ';
                for (int x = 0; x <= WORLD.length; x++) {
                    char cell = globeCell(x, row, z);
                    if (cell == previous) continue;
                    if (previous != ' ') part(previous == '#' ? "land" : "ocean",
                            3 + start * step, y-step, 3 + z * step, 3 + x * step, y, 3 + (z+1) * step);
                    start = x;
                    previous = cell;
                }
            }
        }
    }

    private static char globeCell(int x, int row, int z) {
        double radius = WORLD.length / 2.0;
        double dx = x + .5 - radius, dy = row + .5 - radius, dz = z + .5 - radius;
        if (dx*dx + dy*dy + dz*dz >= radius*radius) return ' ';
        String band = WORLD[row];
        double longitude = Math.atan2(dx, dz) / (2 * Math.PI);
        int column = (int)Math.floor(longitude * band.length() + 4);
        return band.charAt(Math.floorMod(column, band.length()));
    }

    private void sphere(String material, int bottom) {
        for (int i = 0; i < 10; i++) {
            int radius = new int[]{2,3,4,4,5,5,4,4,3,2}[i];
            int flat = new int[]{1,2,2,3,2,2,3,2,2,1}[i];
            int y = bottom+i;
            part(material,8-radius,y,8-flat,8+radius,y+1,8+flat);
            part(material,8-flat,y,8-radius,8+flat,y+1,8-flat);
            part(material,8-flat,y,8+flat,8+flat,y+1,8+radius);
            if (radius-flat > 1) for (int sign : new int[]{-1,1}) {
                int z = sign == 1 ? 8+flat : 9-radius;
                part(material,9-radius,y,z,8-flat,y+1,z+radius-flat-1);
                part(material,8+flat,y,z,7+radius,y+1,z+radius-flat-1);
            }
        }
    }

    private void build(Furnishing f) {
        switch (f) {
            case FLOATING_CANDLE -> candle(8,0,5);
            case CANDELABRA -> {
                tier(DARK,6,0,1); tier(GOLD,5,1,1); tier(GOLD,1.5,2,8); tier(DARK,2.5,4,.75);
                part(GOLD,2.5,6,7.5,13.5,7,8.5);
                for (int x : new int[]{3,8,13}) {
                    int h = x == 8 ? 10 : 8;
                    part(GOLD,x-.5,7,7.5,x+.5,h,8.5);
                    part(DARK,x-1.75,h-.75,6.25,x+1.75,h-.25,9.75);
                    part(GOLD,x-1.5,h-.25,6.5,x+1.5,h,9.5);
                    candle(x,h,x == 8 ? 3 : 4);
                }
            }
            case EMPTY_BENCH -> {
                part(DARK,0,13,0,16,14,16);
                for (int i=0;i<4;i++) part(WOOD,0,14,i*4,16,16,i*4+4);
                part(WOOD,1,11,1,15,13,15);
                for (int x : new int[]{1,12}) for (int z : new int[]{1,12}) {
                    part(DARK,x,0,z,x+3,1.5,z+3); part(GOLD,x,1.5,z,x+3,2,z+3);
                    part(WOOD,x+.25,2,z+.25,x+2.75,10,z+2.75); part(DARK,x,10,z,x+3,11,z+3);
                }
                part(GOLD,1,12,15,15,12.5,15.1);
                part(GOLD,7,11.5,15.1,9,13,15.25);
            }
            case TABLETOP_WAND_DISPLAY, WALL_WAND_DISPLAY -> {
                double y = f.wall() ? 4.25 : 0, z = f.wall() ? 3.25 : 8;
                if (f.wall()) part(WOOD,1,5,0,15,11,1.5);
                else {
                    part(DARK,1,0,5,15,1,11); part(WOOD,1.5,1,5.5,14.5,1.5,10.5);
                    part(GOLD,6.5,.25,11,9.5,.75,11.2);
                }
                for (int x : new int[]{4,12}) {
                    part(DARK,x-1,y+1,z-2,x+1,y+3,z+1);
                    part(GOLD,x-1,y+3,z-1.5,x+1,y+3.5,z+1.5);
                    for (double a : new double[]{z-1.5,z+.75}) part(GOLD,x-.75,y+3.5,a,x+.75,y+5,a+.75);
                }
            }
            case GLOBE, CRYSTAL_BALL -> {
                tier(DARK,8,0,1); tier(GOLD,7,1,.5); tier(WOOD,5,1.5,1); tier(GOLD,6,2.5,.5);
                if (f == CRYSTAL_BALL) {
                    sphere("orb",3);
                    for (int x : new int[]{4,11}) for (int z : new int[]{4,11}) part(GOLD,x,2.5,z,x+1,5,z+1);
                } else {
                    tier(GOLD,1,3,1); tier(GOLD,1,14,2);
                    part(GOLD,2,3,7.5,7.5,4,8.5);
                    part(GOLD,1,4,7.5,2,14,8.5);
                    part(GOLD,2,14.5,7.5,7.5,15.5,8.5);
                    part(GOLD,1.5,14,7.5,3,14.5,8.5);
                }
            }
            case SMALL_INGREDIENT_JAR, MEDIUM_INGREDIENT_JAR, LARGE_INGREDIENT_JAR -> {
                int w = f.jarWidth();
                tier(DARK,w,0,.5); tier("glass",w,.5,w-1); tier(GOLD,w,w-.5,.5);
                tier(DARK,w-2,w,.5); tier("cork",w-2,w+.5,1.5);
            }
            case GLASS_WALL_CABINET, STANDING_APOTHECARY, POTION_WALL_SHELF -> cabinet(f);
            case STACKED_TOMES -> {
                book(2,0,3,12,10,"wine"); book(3,2.25,4,11,9,"jade"); book(2.5,4.5,3.5,10,8,"indigo");
            }
            case SCALES -> {
                tier(DARK,6,0,1); tier(GOLD,4,1,1); tier(GOLD,1,2,10); tier("jade",2,11,1.5);
                part(GOLD,2,10,7.5,14,11,8.5);
                for (int x : new int[]{3,13}) {
                    part(DARK,x-.5,9,7.5,x+.5,10,8.5);
                    for (int dx : new int[]{-1,1}) {
                        double a=x+dx*1.75;
                        part(GOLD,a-.25,5,7.75,a+.25,10,8.25);
                    }
                    part(GOLD,x-2.5,4,5.5,x+2.5,5,10.5);
                    part(GOLD,x-1.5,3.5,6.5,x+1.5,4,9.5);
                }
            }
            case CRYING_OBSIDIAN_OBELISK, LUMINITE_OBELISK, ALABASTITE_OBELISK -> {
                String stone = f == CRYING_OBSIDIAN_OBELISK ? "crying" : f == LUMINITE_OBELISK ? "luminite" : "alabastite";
                tier(stone,12,0,1.5); tier(stone,10,1.5,1.5);
                tier(stone,8,3,3); tier(stone,7,6,3); tier(stone,6,9,3);
                for (int i=0;i<4;i++) tier(stone,5-i*1.25,12+i,1);
            }
            default -> throw new IllegalArgumentException(f.id());
        }
    }

    private void cabinet(Furnishing f) {
        boolean open = f == POTION_WALL_SHELF, tall = f == STANDING_APOTHECARY;
        int z = tall ? 3 : 0, front = open ? 5 : tall ? 13 : 7, height = open ? 15 : tall ? 32 : 16;
        if (open) {
            for (int x : new int[]{0,15}) {
                part(DARK,x,0,0,x+1,height,2);
                part(GOLD,x,12,2,x+1,13,2.25);
            }
        } else {
            part(WOOD,1,0,z,15,height,z+1);
            for (int x : new int[]{0,15}) part(DARK,x,0,z,x+1,height,front);
            part(DARK,1,height-1, z+1,15,height,front);
            part(GOLD,0,height-1,front,16,height-.5,front+.15);
            part(DARK,1,0,z+1,15,tall ? 1.5 : .75,front);
            part("glass",1,1,front-.5,15,height-1,front-.25);
            part(WOOD,7.5,1,front-.25,8.5,height-1,front);
            for (double x : new double[]{6.75,8.5})
                part(GOLD,x,height/2.-1,front,x+.75,height/2.+1,front+.5);
        }
        for (int i=0;i<f.rows;i++) {
            double y = f.shelfY(i);
            part(WOOD,open ? 0 : 1,y-.75,open ? 2 : z+1,open ? 16 : 15,y,open ? front : front-.5);
            if (open) part(WOOD,1,y-.75,0,15,y,2);
            part(GOLD,1,y-.5,open ? front : front-.55,15,y-.25,open ? front+.1 : front-.5);
        }
    }

    private void candle(double x, int y, int h) {
        part("wax",x-1,y,7,x+1,y+h,9);
        part(DARK,x-.25,y+h,7.75,x+.25,y+h+.75,8.25);
        part("saffron",x-.625,y+h+.75,7.375,x+.625,y+h+2,8.625);
        part("wax",x-.25,y+h+2,7.75,x+.25,y+h+2.75,8.25);
    }

    private void book(double x, double y, double z, double w, double d, String binding) {
        for (double h : new double[]{y,y+1.75}) part(binding,x,h,z,x+w,h+.5,z+d);
        part("paper",x+.25,y+.5,z+.25,x+w-.25,y+1.75,z+d-1);
        part(binding,x,y+.5,z+d-1,x+w,y+1.75,z+d);
        for (double a : new double[]{x+1,x+w-1.5}) part(GOLD,a,y,z+d,a+.5,y+2.25,z+d+.1);
        part(GOLD,x+w*.38,y+.75,z+d,x+w*.62,y+1.5,z+d+.1);
    }
}
