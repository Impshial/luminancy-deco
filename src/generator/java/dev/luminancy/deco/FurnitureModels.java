package dev.luminancy.deco;

import java.io.IOException;
import java.nio.file.Files;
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
        if (f == STACKED_TOMES) {
            tomes();
            return;
        }
        if (f == CRYING_OBSIDIAN_OBELISK || f == LUMINITE_OBELISK || f == ALABASTITE_OBELISK) {
            obelisk(f);
        } else {
            m.build(f);
            m.model(name, 0, 16, false);
        }
        String item = name;
        if (f.candle()) {
            // The in-world renderer supplies live flames. The item has a fixed lit silhouette.
            for (var wick : f.wicks()) {
                double x = wick.x(), y = wick.y();
                m.part("saffron",x-.625,y,7.375,x+.625,y+1.25,8.625);
                m.part("wax",x-.25,y+1.25,7.75,x+.25,y+2,8.25);
            }
            item += "_inventory";
            m.model(item, 0, 16, false);
        }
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
        var icon = obj("parent", NS+"block/"+item);
        if (f == FLOATING_CANDLE) icon.put("display", obj("gui", obj("rotation", List.of(15,30,0),
                "translation", List.of(0,7.5,0), "scale", List.of(1.85,1.85,1.85))));
        json(ASSETS+"models/item/"+name, icon);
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
                case "pylon_side", "pylon_plate", "pylon_inner" -> "luminancy:block/"+material;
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

    // One mesh shared by all three stones. Consecutive rings make the plinth, shaft and pyramid.
    private static void obelisk(Furnishing f) throws IOException {
        String texture = switch (f) {
            case CRYING_OBSIDIAN_OBELISK -> "minecraft:block/crying_obsidian";
            case LUMINITE_OBELISK -> NS+"block/luminite_block_top";
            case ALABASTITE_OBELISK -> NS+"block/alabastite_block_top";
            default -> throw new IllegalArgumentException(f.id());
        };
        json(ASSETS+"models/block/"+f.id(), obj("parent","minecraft:block/block", "loader","forge:obj",
                "model",NS+"models/obelisk.obj", "automatic_culling",false, "emissive_ambient",false,
                "textures",obj("stone",texture,"particle","#stone")));
        if (f != CRYING_OBSIDIAN_OBELISK) return;

        Files.writeString(file(ASSETS+"models/obelisk.mtl"), "newmtl stone\nKd 1 1 1\nforge_TintIndex -1\nmap_Kd #stone\n");
        var mesh = new StringBuilder("mtllib obelisk.mtl\nusemtl stone\n");
        double[][] rings = {{0,6},{.625,6},{.625,5},{1.125,5},{1.125,4},{2,4},{2,3},{14,2}};
        for (double[] ring : rings) {
            double r = ring[1]/2;
            for (int i=0; i<4; i++) {
                double x = (i==0 || i==3) ? 8-r : 8+r;
                double z = i<2 ? 8+r : 8-r;
                mesh.append("v ").append(x/16).append(" ").append(ring[0]/16).append(" ").append(z/16).append("\n");
            }
        }
        mesh.append("v 0.5 1 0.5\nvt 0 0\nvt 0.375 0\nvt 0.375 0.375\nvt 0 0.375\nf 1/1 4/4 3/3 2/2\n");
        for (int row=0; row<rings.length; row++) {
            double y = rings[row][0], width = rings[row][1];
            boolean tip = row == rings.length-1;
            double h = tip ? 16-y : rings[row+1][0]-y;
            if (h==0) h = (width-rings[row+1][1])/2;
            double u = .5-width/32, v = y/16;
            mesh.append("vt "+u+" "+v+"\nvt "+(1-u)+" "+v+"\nvt "+(tip?.5:1-u)+" "+(v+h/16)+"\nvt "+u+" "+(v+h/16)+"\n");
            int uv = 5+row*4;
            for (int i=0; i<4; i++) {
                int a = 1+row*4+i, b = 1+row*4+(i+1)%4;
                mesh.append("f "+a+"/"+uv+" "+b+"/"+(uv+1)+" ");
                if (tip) mesh.append((4*rings.length+1)+"/"+(uv+2));
                else mesh.append((b+4)+"/"+(uv+2)+" "+(a+4)+"/"+(uv+3));
                mesh.append("\n");
            }
        }
        Files.writeString(file(ASSETS+"models/obelisk.obj"), mesh);
    }

    private static void tomes() throws IOException {
        var parts = new ArrayList<>();
        for (int variant=0; variant<TOME_VARIANTS; variant++) {
            for (boolean upper : new boolean[]{false,true}) {
                var m = new FurnitureModels();
                String name = STACKED_TOMES.id()+"_"+variant+(upper ? "_upper" : "");
                String[] covers = {"wine","jade","indigo","ebony","walnut"};
                int count = variant%2 == 0 ? 3 : 4;
                double y = upper ? 8 : 0;
                for (int i=0; i<count; i++) {
                    double w = 12 - (i+variant)%3, d = 10 - (variant*2+i)%3;
                    double x = 8 - w/2 + ((i+variant)%3-1)*.5;
                    double z = 8 - d/2 + ((2*i+variant)%3-1)*.5;
                    double h = count==4 ? 2 : (i==variant%3 ? 3 : 2.5);
                    m.book(x,y,z,w,d,h,covers[(variant+2*i)%covers.length]);
                    y += h;
                }
                m.model(name,0,16,false);
                int rotation = 0;
                for (String facing : List.of("south","west","north","east")) {
                    parts.add(obj("when", obj("facing",facing,upper?"top":"bottom",String.valueOf(upper?variant+1:variant)),
                            "apply", obj("model",NS+"block/"+name,"y",rotation)));
                    rotation += 90;
                }
            }
        }
        json(ASSETS+"blockstates/stacked_tomes", obj("multipart", parts));
        json(ASSETS+"models/item/stacked_tomes", obj("parent",NS+"block/stacked_tomes_0"));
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
            case GLOBE -> {
                tier(DARK,8,0,1); tier(GOLD,7,1,.5); tier(WOOD,5,1.5,1); tier(GOLD,6,2.5,.5);
                tier(GOLD,1,3,1); tier(GOLD,1,14,2);
                part(GOLD,2,3,7.5,7.5,4,8.5);
                part(GOLD,1,4,7.5,2,14,8.5);
                part(GOLD,2,14.5,7.5,7.5,15.5,8.5);
                part(GOLD,1.5,14,7.5,3,14.5,8.5);
            }
            case SMALL_INGREDIENT_JAR, MEDIUM_INGREDIENT_JAR, LARGE_INGREDIENT_JAR -> {
                int w = f.jarWidth();
                tier(DARK,w,0,.5); tier("glass",w,.5,w-1); tier(GOLD,w,w-.5,.5);
                tier(DARK,w-2,w,.5); tier("cork",w-2,w+.5,1.5);
            }
            case GLASS_WALL_CABINET, STANDING_APOTHECARY, POTION_WALL_SHELF -> cabinet(f);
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
            case DISPLAY_PEDESTAL -> {
                String stone = "pylon_side", plate = "pylon_plate";
                tier(stone,14,0,1.25); tier(stone,12,1.25,1.25); tier(stone,11,2.5,.5);
                tier(plate,10.5,3,.5); tier("pylon_inner",8,3.5,5.5);
                for (double x : new double[]{3,11.5}) for (double z : new double[]{3,7.25,11.5})
                    part(stone,x,3.5,z,x+1.5,9,z+1.5);
                for (double z : new double[]{3,11.5}) part(stone,7.25,3.5,z,8.75,9,z+1.5);
                tier(plate,10.5,9,.5); tier(stone,11,9.5,.5); tier(stone,12,10,.5);
                tier(stone,14,10.5,1); tier(stone,11,11.5,1.5);
                tier(plate,12,13,.5); tier(stone,12,13.5,2.5);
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
            double bottom = f.shelfY(f.rows-1);
            part(DARK,1,0,z+1,15,bottom-.75,front);
            part(DARK,1,bottom-.75,front-.875,15,bottom,front);
            // Seat the two panes between the stiles, clear of the shelf nosing and bottom rail.
            for (double x : new double[]{1,8.5}) part("glass",x,bottom,front-.5,x+6.5,height-1,front-.25);
            part(WOOD,7.5,bottom,front-.65,8.5,height-1,front);
            for (double x : new double[]{6.75,8.5})
                part(GOLD,x,height/2.-1,front,x+.75,height/2.+1,front+.5);
        }
        for (int i=0;i<f.rows;i++) {
            double y = f.shelfY(i);
            double edge = open ? front : front-.875;
            part(WOOD,open ? 0 : 1,y-.75,open ? 2 : z+1,open ? 16 : 15,y,edge);
            if (open) part(WOOD,1,y-.75,0,15,y,2);
            if (open || i < f.rows-1) part(GOLD,1,y-.5,edge,15,y-.25,edge+.1);
        }
    }

    private void candle(double x, int y, int h) {
        part("wax",x-1,y,7,x+1,y+h,9);
        part(DARK,x-.25,y+h,7.75,x+.25,y+h+.75,8.25);
    }

    private void book(double x, double y, double z, double w, double d, double height, String binding) {
        for (double h : new double[]{y,y+height-.5}) part(binding,x,h,z,x+w,h+.5,z+d);
        part("paper",x+.25,y+.5,z+.25,x+w-.25,y+height-.5,z+d-1);
        part(binding,x,y+.5,z+d-1,x+w,y+height-.5,z+d);
        for (double a : new double[]{x+1,x+w-1.5}) part(GOLD,a,y,z+d,a+.5,y+height,z+d+.1);
        part(GOLD,x+w*.38,y+.75,z+d,x+w*.62,y+1.5,z+d+.1);
    }
}
