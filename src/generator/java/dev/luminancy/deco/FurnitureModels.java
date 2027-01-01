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
    private static final String[] COVERS = {"wine","jade","indigo",DARK,WOOD};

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
        if (f.hasDoors()) {
            boolean tall = f == STANDING_APOTHECARY;
            if (tall) m.model(name + "_upper", 16, 32, false);
            // The world uses two hinged models. Keep the item preview assembled and closed.
            for (boolean left : new boolean[]{true,false}) {
                var door = new FurnitureModels();
                door.door(f, left);
                door.model(f.doorModel(left), 0, tall ? 32 : 16, false);
                m.parts.addAll(door.parts);
            }
            item += "_inventory";
            m.model(item, 0, tall ? 32 : 16, tall);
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
        if (f == SOUL_VESSEL_RACK) icon.put("display", obj("gui", obj("rotation", List.of(20,32,0),
                "translation", List.of(2,0,0), "scale", List.of(.85,.85,.85))));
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
                // Use the same two-by-two brass highlight on all four square fittings.
                if (material.equals(GOLD) && name.equals(SOUL_VESSEL_RACK.id())) {
                    u = 7; v = 4; w = h = 2;
                }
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
                int count = variant%2 == 0 ? 3 : 4;
                double y = upper ? 8 : 0;
                for (int i=0; i<count; i++) {
                    double w = 12 - (i+variant)%3, d = 10 - (variant*2+i)%3;
                    double x = 8 - w/2 + ((i+variant)%3-1)*.5;
                    double z = 8 - d/2 + ((2*i+variant)%3-1)*.5;
                    double h = count==4 ? 2 : (i==variant%3 ? 3 : 2.5);
                    m.book(x,y,z,w,d,h,COVERS[(variant+2*i)%COVERS.length]);
                    y += h;
                }
                m.model(name,0,16,false);
                tomePart(parts, name, "flat", upper, variant);
            }
            for (boolean left : new boolean[]{true,false}) {
                var m = new FurnitureModels();
                String name = "stacked_tomes_"+variant+(left ? "_left" : "_right");
                m.uprightBooks(left ? 0 : 8, variant);
                m.model(name, 0, 16, false);
                tomePart(parts, name, left ? "left" : "right", false, variant);
                tomePart(parts, name, left ? "right" : "left", true, variant);
            }
        }
        json(ASSETS+"blockstates/stacked_tomes", obj("multipart", parts));
        json(ASSETS+"models/item/stacked_tomes", obj("parent",NS+"block/stacked_tomes_0"));
    }

    private static void tomePart(List<Object> parts, String name, String layout, boolean second, int variant) {
        int rotation = 0;
        for (String facing : List.of("south","west","north","east")) {
            var when = obj("facing", facing, "layout", layout, second ? "top" : "bottom",
                    String.valueOf(second ? variant+1 : variant));
            parts.add(obj("when", when, "apply", obj("model",NS+"block/"+name,"y",rotation)));
            rotation += 90;
        }
    }

    private void uprightBooks(double x, int variant) {
        // Each group spans exactly eight pixels, including its two outside covers.
        double[][] widths = {{3,2,3},{2,2.5,1.5,2},{2.5,3.5,2},{1.5,2,2.5,2},{2,3,3},{2.5,1.5,2.5,1.5}};
        for (int i=0; i<widths[variant].length; i++) {
            double w = widths[variant][i], height = 10 + (variant*3+i*2+i/2)%4;
            double back = 3.5 + (variant+i)%3*.5;
            String binding = COVERS[(variant+2*i)%COVERS.length];
            part(binding,x,0,back,x+.375,height,12.5);
            part(binding,x+w-.375,0,back,x+w,height,12.5);
            part("paper",x+.375,.125,back+.25,x+w-.375,height-.25,11.75);
            part(binding,x+.375,0,11.75,x+w-.375,height,12.5);
            for (double y : new double[]{1,height-1.5}) part(GOLD,x,y,12.5,x+w,y+.5,12.625);
            part(GOLD,x+.375,height-4.25,12.5,x+w-.375,height-3.25,12.625);
            x += w;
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
            case SOUL_VESSEL_RACK -> vesselRack();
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

    private void vesselRack() {
        String oak = "dark_oak";
        double base = SOUL_VESSEL_RACK.shelfY(1), middle = SOUL_VESSEL_RACK.shelfY(0);
        part(oak,0,.5,0,16,base,6.5);
        part(oak,0,12.25,0,16,13.75,6.5);
        part("oak_back",1.25,base,0,14.75,12.25,1);
        part(oak,1.25,middle-.625,1,14.75,middle,6);
        for (double x : new double[]{.75,15.25}) {
            part(oak,x-.75,0,0,x+.75,.5,6.5);
            part(oak,x-.5,base,0,x+.5,12.25,6);
            for (double y : new double[]{1.25,13})
                part(GOLD,x-.4375,y-.4375,6.5,x+.4375,y+.4375,6.75);
        }
    }

    private void cabinet(Furnishing f) {
        boolean open = f == POTION_WALL_SHELF, tall = f == STANDING_APOTHECARY;
        int z = tall ? 3 : 0, front = open ? 5 : f.doorFront(), height = open ? 15 : tall ? 32 : 16;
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
        }
        for (int i=0;i<f.rows;i++) {
            double y = f.shelfY(i);
            double edge = open ? front : front-.875;
            part(WOOD,open ? 0 : 1,y-.75,open ? 2 : z+1,open ? 16 : 15,y,edge);
            if (open) part(WOOD,1,y-.75,0,15,y,2);
            if (open || i < f.rows-1) part(GOLD,1,y-.5,edge,15,y-.25,edge+.1);
        }
    }

    private void door(Furnishing f, boolean left) {
        int height = f == STANDING_APOTHECARY ? 32 : 16;
        double front = f.doorFront(), bottom = f.shelfY(f.rows-1);
        double x = left ? 1 : 8.0625, end = left ? 7.9375 : 15;
        part("glass", x+.5,bottom+.5,front-.5,end-.5,height-1.5,front-.25);
        for (double rail : new double[]{x,end-.5})
            part(WOOD,rail,bottom,front-.65,rail+.5,height-1,front);
        for (double rail : new double[]{bottom,height-1.5})
            part(WOOD,x+.5,rail,front-.65,end-.5,rail+.5,front);
        double handle = left ? end-.75 : x;
        part(GOLD,handle,height/2.-1,front,handle+.75,height/2.+1,front+.5);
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
