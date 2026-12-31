package local.killeffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/**
 * Olive minibus with a rounded roof line, tumble-home sides, glazing, wheel arches, grille, lights,
 * plates, mirrors and side lettering. The wheels, the sliding door and two crew figures are separate
 * batches so they can move.
 */
final class VanMesh {
    static final double WHEEL_RADIUS = 0.36;
    static final double WHEEL_X = 1.45;
    static final double WHEEL_Z = 0.8;
    /** The sliding door covers this span of the flank. */
    static final double DOOR_X0 = -0.86;
    static final double DOOR_X1 = 0.5;
    private static final double BELT = 1.22;
    private static final double SILL = 0.6;
    /** Side profile (x, y), clockwise from the rear bottom corner. */
    private static final double[][] PROFILE = new double[][]{
        {-2.35, 0.42}, {-2.39, 0.62}, {-2.37, 1.25}, {-2.29, 1.94}, {-2.14, 2.06}, {0.9, 2.08}, {1.28, 2.03}, {1.5, 1.91},
        {2.03, 1.22}, {2.32, 1.09}, {2.42, 0.96}, {2.45, 0.62}, {2.4, 0.42}};
    private static final String[][] LETTERS = new String[][]{
        {"#####", "..#..", "..#..", "..#..", "..#.."},
        {"#..#.", "#..#.", "#..#.", "#####", "....#"},
        {"#..#.", "#.#..", "##...", "#.#..", "#..#."}};
    static final List<ShahedMesh.Face> AIRFRAME = VanMesh.body();
    static final FaceBatch AIRFRAME_BATCH = new FaceBatch(AIRFRAME);
    static final FaceBatch WHEEL = new FaceBatch(VanMesh.wheel());
    static final FaceBatch[] DOOR = new FaceBatch[]{new FaceBatch(VanMesh.door(-1)), new FaceBatch(VanMesh.door(1))};
    static final FaceBatch[] INTERIOR = new FaceBatch[]{new FaceBatch(VanMesh.interior(-1)), new FaceBatch(VanMesh.interior(1))};
    /** Crew member in parts, so the limbs can swing: torso with head, one leg, one arm (pivots at the origin). */
    static final FaceBatch FIGURE_BODY = new FaceBatch(VanMesh.figureBody());
    static final FaceBatch FIGURE_LEG = new FaceBatch(VanMesh.figureLeg());
    static final FaceBatch FIGURE_ARM = new FaceBatch(VanMesh.figureArm());
    static final double HIP_Y = 0.86;
    static final double SHOULDER_Y = 1.42;
    /** Lamps that are only lit at times: brake lights, and the hazard indicators of each side. */
    static final FaceBatch BRAKE_LIGHTS = new FaceBatch(VanMesh.brakeLights());
    static final FaceBatch[] HAZARDS = new FaceBatch[]{new FaceBatch(VanMesh.hazards(-1)), new FaceBatch(VanMesh.hazards(1))};
    static final List<ShahedMesh.Piece> PIECES = VanMesh.pieces();

    private VanMesh() {
    }

    /** Half width of the body at a height: tucked-in sill, vertical flank, sides leaning in above the belt line. */
    static double halfWidth(double y) {
        if (y < SILL) {
            return 0.85 + 0.05 * (y - 0.42) / (SILL - 0.42);
        }
        if (y <= BELT) {
            return 0.9;
        }
        return 0.9 - 0.1 * (y - BELT) / (2.08 - BELT);
    }

    /** Quad lying on the flank, {@code lift} above the sheet metal. Keep y0..y1 inside one band of the side. */
    private static void sideQuad(List<ShahedMesh.Face> out, double x0, double x1, double y0, double y1, double lift, int side, int material) {
        double z0 = (VanMesh.halfWidth(y0) + lift) * (double)side;
        double z1 = (VanMesh.halfWidth(y1) + lift) * (double)side;
        ShahedMesh.face(out, new Vec3(x0, y0, z0), new Vec3(x0, y1, z1), new Vec3(x1, y1, z1), new Vec3(x1, y0, z0), side > 0, material, 0);
    }

    private static List<double[]> clip(List<double[]> polygon, double level, boolean keepAbove) {
        ArrayList<double[]> result = new ArrayList<double[]>();
        for (int i = 0; i < polygon.size(); ++i) {
            double[] a = polygon.get(i);
            double[] b = polygon.get((i + 1) % polygon.size());
            boolean ina = keepAbove ? a[1] >= level : a[1] <= level;
            boolean inb = keepAbove ? b[1] >= level : b[1] <= level;
            if (ina) {
                result.add(a);
            }
            if (ina != inb) {
                double t = (level - a[1]) / (b[1] - a[1]);
                result.add(new double[]{a[0] + (b[0] - a[0]) * t, level});
            }
        }
        return result;
    }

    private static List<ShahedMesh.Face> body() {
        ArrayList<ShahedMesh.Face> faces = new ArrayList<ShahedMesh.Face>();
        int n = PROFILE.length;
        // roof, nose, floor and tail: strips between the two flanks
        for (int i = 0; i < n; ++i) {
            double[] a = PROFILE[i];
            double[] b = PROFILE[(i + 1) % n];
            double wa = VanMesh.halfWidth(a[1]);
            double wb = VanMesh.halfWidth(b[1]);
            ShahedMesh.face(faces, new Vec3(a[0], a[1], -wa), new Vec3(b[0], b[1], -wb), new Vec3(b[0], b[1], wb), new Vec3(a[0], a[1], wa), true, 127, 0);
        }
        ArrayList<double[]> outline = new ArrayList<double[]>();
        for (double[] p : PROFILE) {
            outline.add(p);
        }
        List<List<double[]>> bands = List.of(VanMesh.clip(outline, SILL, false), VanMesh.clip(VanMesh.clip(outline, SILL, true), BELT, false), VanMesh.clip(outline, BELT, true));
        for (int side = -1; side <= 1; side += 2) {
            // the flank in three flat bands: sill, door height, glass house
            for (List<double[]> band : bands) {
                for (int i = 1; i < band.size() - 1; ++i) {
                    double[] p0 = band.get(0), p1 = band.get(i), p2 = band.get(i + 1);
                    ShahedMesh.face(faces, VanMesh.flank(p0, side), VanMesh.flank(p1, side), VanMesh.flank(p2, side), VanMesh.flank(p2, side), side > 0, 127, 0);
                }
            }
            // cab door glass follows the windscreen pillar; rear quarter glass
            double g = 0.012;
            ShahedMesh.face(faces, new Vec3(0.62, 1.3, (VanMesh.halfWidth(1.3) + g) * (double)side), new Vec3(0.62, 1.86, (VanMesh.halfWidth(1.86) + g) * (double)side), new Vec3(1.4, 1.86, (VanMesh.halfWidth(1.86) + g) * (double)side), new Vec3(1.82, 1.3, (VanMesh.halfWidth(1.3) + g) * (double)side), side > 0, 128, 0);
            VanMesh.sideQuad(faces, -2.12, -0.98, 1.3, 1.86, g, side, 128);
            // door shut lines, cab door handle, rubbing strip
            VanMesh.sideQuad(faces, 0.53, 0.55, 0.5, BELT, g, side, 134);
            VanMesh.sideQuad(faces, 0.53, 0.55, BELT, 1.95, g, side, 134);
            VanMesh.sideQuad(faces, 1.9, 1.92, 0.5, 1.16, g, side, 134);
            VanMesh.sideQuad(faces, 0.66, 0.8, 1.08, 1.12, 0.02, side, 130);
            VanMesh.sideQuad(faces, -2.3, 2.3, 0.86, 0.92, g, side, 134);
            VanMesh.sideQuad(faces, -2.3, 2.3, 0.44, 0.52, g, side, 134);
            // track of the sliding door, fuel filler
            VanMesh.sideQuad(faces, -2.05, DOOR_X0, 1.235, 1.26, g, side, 134);
            VanMesh.sideQuad(faces, 1.02, 1.16, 0.98, 1.1, g, side, 134);
            // rubber seals round the side glass, light streaks on it
            VanMesh.frame(faces, 0.62, 1.4, 1.3, 1.86, side);
            VanMesh.frame(faces, -2.12, -0.98, 1.3, 1.86, side);
            VanMesh.glint(faces, -1.9, 1.34, side);
            VanMesh.glint(faces, 0.78, 1.34, side);
            // road dirt along the sill, step under the sliding door, mud flaps, side repeater
            VanMesh.sideQuad(faces, -2.3, 2.3, 0.52, 0.6, g, side, 139);
            MeshKit.box(faces, (DOOR_X0 + DOOR_X1) * 0.5, 0.4, 0.93 * (double)side, 0.6, 0.02, 0.05, 134, 0);
            for (int axle = -1; axle <= 1; axle += 2) {
                MeshKit.box(faces, WHEEL_X * (double)axle - 0.44, 0.3, 0.84 * (double)side, 0.012, 0.14, 0.12, 134, 0);
            }
            VanMesh.sideQuad(faces, 1.98, 2.06, 1.0, 1.04, 0.016, side, 135);
            // wheel arches
            for (int axle = -1; axle <= 1; axle += 2) {
                VanMesh.arch(faces, WHEEL_X * (double)axle, side);
            }
            // mirror on a stalk
            MeshKit.box(faces, 1.62, 1.36, (0.98) * (double)side, 0.02, 0.02, 0.08, 134, 0);
            MeshKit.box(faces, 1.6, 1.42, (1.09) * (double)side, 0.045, 0.12, 0.05, 134, 0);
            // head lamp, indicator, tail lamp cluster
            MeshKit.box(faces, 2.44, 0.92, 0.62 * (double)side, 0.012, 0.085, 0.18, 131, 0);
            MeshKit.box(faces, 2.435, 0.92, 0.84 * (double)side, 0.012, 0.07, 0.04, 135, 0);
            MeshKit.box(faces, -2.385, 1.12, 0.76 * (double)side, 0.012, 0.2, 0.06, 132, 0);
            MeshKit.box(faces, -2.385, 0.86, 0.76 * (double)side, 0.012, 0.05, 0.06, 135, 0);
            VanMesh.lettering(faces, side);
        }
        // windscreen with wipers
        ShahedMesh.face(faces, new Vec3(1.53, 1.875, -0.73), new Vec3(1.53, 1.875, 0.73), new Vec3(2.015, 1.245, 0.8), new Vec3(2.015, 1.245, -0.8), false, 128, 0);
        for (int k = -1; k <= 1; k += 2) {
            ShahedMesh.face(faces, new Vec3(2.03, 1.24, 0.1 + 0.36 * (double)k), new Vec3(2.03, 1.24, 0.13 + 0.36 * (double)k), new Vec3(1.84, 1.5, 0.43 + 0.36 * (double)k), new Vec3(1.84, 1.5, 0.4 + 0.36 * (double)k), true, 134, 0);
        }
        // grille bars, plates, bumpers
        for (int bar = 0; bar < 3; ++bar) {
            MeshKit.box(faces, 2.44 - 0.012 * (double)bar, 0.98 - 0.07 * (double)bar, 0.0, 0.012, 0.022, 0.4, 134, 0);
        }
        MeshKit.box(faces, 2.5, 0.56, 0.0, 0.012, 0.055, 0.26, 133, 0);
        MeshKit.box(faces, 2.44, 0.56, 0.0, 0.06, 0.13, 0.9, 134, 0);
        MeshKit.box(faces, -2.4, 0.56, 0.0, 0.06, 0.13, 0.9, 134, 0);
        MeshKit.box(faces, -2.47, 0.56, 0.0, 0.012, 0.055, 0.26, 133, 0);
        // tailgate: window, split line and handle
        ShahedMesh.face(faces, new Vec3(-2.372, 1.32, -0.66), new Vec3(-2.372, 1.32, 0.66), new Vec3(-2.31, 1.86, 0.62), new Vec3(-2.31, 1.86, -0.62), false, 128, 0);
        MeshKit.box(faces, -2.385, 0.95, 0.0, 0.006, 0.3, 0.008, 134, 0);
        MeshKit.box(faces, -2.39, 1.14, 0.1, 0.012, 0.02, 0.06, 130, 0);
        // roof ribs, bonnet shut line, badge, fog lamps, tow eye, exhaust, high brake lamp housing, rear wiper
        for (int rib = 0; rib < 4; ++rib) {
            MeshKit.box(faces, -1.7 + 0.75 * (double)rib, 2.075, 0.0, 0.03, 0.012, 0.66, 127, 0);
        }
        ShahedMesh.face(faces, new Vec3(2.04, 1.222, -0.78), new Vec3(2.06, 1.222, -0.78), new Vec3(2.06, 1.222, 0.78), new Vec3(2.04, 1.222, 0.78), true, 134, 0);
        for (int i = 0; i < 10; ++i) {
            double a = Math.PI * 0.2 * (double)i, b = Math.PI * 0.2 * (double)(i + 1);
            ShahedMesh.face(faces, new Vec3(2.455, 0.94, 0.0), new Vec3(2.455, 0.94 + 0.06 * Math.sin(a), 0.06 * Math.cos(a)), new Vec3(2.455, 0.94 + 0.06 * Math.sin(b), 0.06 * Math.cos(b)), new Vec3(2.455, 0.94 + 0.06 * Math.sin(b), 0.06 * Math.cos(b)), true, 130, 0);
        }
        for (int k = -1; k <= 1; k += 2) {
            MeshKit.box(faces, 2.505, 0.5, 0.62 * (double)k, 0.008, 0.04, 0.08, 131, 0);
        }
        MeshKit.box(faces, 2.52, 0.46, -0.3, 0.02, 0.025, 0.03, 132, 0);
        MeshKit.box(faces, -2.36, 0.34, -0.55, 0.12, 0.03, 0.03, 130, 0);
        MeshKit.box(faces, -2.32, 1.99, 0.0, 0.012, 0.022, 0.16, 134, 0);
        ShahedMesh.face(faces, new Vec3(-2.378, 1.34, 0.0), new Vec3(-2.378, 1.34, 0.03), new Vec3(-2.36, 1.56, 0.33), new Vec3(-2.36, 1.56, 0.3), false, 134, 0);
        // roof aerial
        MeshKit.box(faces, new Vec3(1.0, 2.26, 0.0), new Vec3(0.008, 0.0, 0.0), new Vec3(-0.06, 0.18, 0.0), new Vec3(0.0, 0.0, 0.008), 134, 0);
        return List.copyOf(faces);
    }

    private static Vec3 flank(double[] p, int side) {
        return new Vec3(p[0], p[1], VanMesh.halfWidth(p[1]) * (double)side);
    }

    private static void arch(List<ShahedMesh.Face> out, double x, int side) {
        int steps = 10;
        double z = (0.9 + 0.013) * (double)side;
        for (int i = 0; i < steps; ++i) {
            double a = Math.PI * (double)i / (double)steps;
            double b = Math.PI * (double)(i + 1) / (double)steps;
            double inner = WHEEL_RADIUS + 0.03;
            double outer = WHEEL_RADIUS + 0.12;
            ShahedMesh.face(out, new Vec3(x + inner * Math.cos(a), WHEEL_RADIUS + inner * Math.sin(a), z), new Vec3(x + outer * Math.cos(a), WHEEL_RADIUS + outer * Math.sin(a), z), new Vec3(x + outer * Math.cos(b), WHEEL_RADIUS + outer * Math.sin(b), z), new Vec3(x + inner * Math.cos(b), WHEEL_RADIUS + inner * Math.sin(b), z), side < 0, 134, 0);
            // the dark wheel well behind the tyre
            ShahedMesh.face(out, new Vec3(x, WHEEL_RADIUS, z - 0.004 * (double)side), new Vec3(x + inner * Math.cos(a), WHEEL_RADIUS + inner * Math.sin(a), z - 0.004 * (double)side), new Vec3(x + inner * Math.cos(b), WHEEL_RADIUS + inner * Math.sin(b), z - 0.004 * (double)side), new Vec3(x + inner * Math.cos(b), WHEEL_RADIUS + inner * Math.sin(b), z - 0.004 * (double)side), side < 0, 129, 0);
        }
    }

    private static void lettering(List<ShahedMesh.Face> out, int side) {
        double pixel = 0.07;
        double startX = -2.2;
        double width = 3.0 * 5.0 * pixel + 0.16;
        for (int letter = 0; letter < LETTERS.length; ++letter) {
            for (int row = 0; row < 5; ++row) {
                for (int col = 0; col < 5; ++col) {
                    if (LETTERS[letter][row].charAt(col) != '#') continue;
                    double along = (double)letter * (5.0 * pixel + 0.08) + ((double)col + 0.5) * pixel;
                    // text runs towards +x on the right flank and towards -x on the left one
                    double x = side > 0 ? startX + along : startX + width - along;
                    double y = 1.2 - ((double)row + 0.5) * pixel;
                    VanMesh.sideQuad(out, x - pixel * 0.5, x + pixel * 0.5, y - pixel * 0.5, y + pixel * 0.5, 0.014, side, 133);
                }
            }
        }
    }

    /** One wheel centred on the origin, axle along Z: tyre, rim and five spokes on both faces. */
    private static List<ShahedMesh.Face> wheel() {
        ArrayList<ShahedMesh.Face> out = new ArrayList<ShahedMesh.Face>();
        int sides = 16;
        double half = 0.13;
        for (int i = 0; i < sides; ++i) {
            double a = Math.PI * 2 * (double)i / (double)sides;
            double b = Math.PI * 2 * (double)(i + 1) / (double)sides;
            double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
            double r = WHEEL_RADIUS;
            ShahedMesh.face(out, new Vec3(r * ca, r * sa, -half), new Vec3(r * cb, r * sb, -half), new Vec3(r * cb, r * sb, half), new Vec3(r * ca, r * sa, half), false, 129, 0);
            for (int face = -1; face <= 1; face += 2) {
                double z = half * (double)face;
                double rim = 0.23;
                // tyre wall, then the rim disc; every third sector is a dark gap between spokes
                ShahedMesh.face(out, new Vec3(rim * ca, rim * sa, z), new Vec3(r * ca, r * sa, z), new Vec3(r * cb, r * sb, z), new Vec3(rim * cb, rim * sb, z), face < 0, 129, 0);
                Vec3 hub = new Vec3(0.0, 0.0, z + 0.012 * (double)face);
                ShahedMesh.face(out, hub, new Vec3(rim * ca, rim * sa, z), new Vec3(rim * cb, rim * sb, z), new Vec3(rim * cb, rim * sb, z), face < 0, i % 3 == 0 ? 134 : 130, 0);
            }
        }
        return out;
    }

    /** Sliding door skin with its window and handle, in the closed position. */
    private static List<ShahedMesh.Face> door(int side) {
        ArrayList<ShahedMesh.Face> out = new ArrayList<ShahedMesh.Face>();
        VanMesh.sideQuad(out, DOOR_X0, DOOR_X1, 0.5, BELT, 0.02, side, 127);
        VanMesh.sideQuad(out, DOOR_X0, DOOR_X1, BELT, 1.95, 0.02, side, 127);
        VanMesh.sideQuad(out, DOOR_X0 + 0.1, DOOR_X1 - 0.1, 1.3, 1.86, 0.03, side, 128);
        VanMesh.sideQuad(out, DOOR_X0, DOOR_X1, 0.86, 0.92, 0.03, side, 134);
        VanMesh.sideQuad(out, DOOR_X1 - 0.2, DOOR_X1 - 0.06, 1.08, 1.12, 0.035, side, 130);
        VanMesh.sideQuad(out, DOOR_X0, DOOR_X0 + 0.02, 0.5, BELT, 0.03, side, 134);
        VanMesh.sideQuad(out, DOOR_X0, DOOR_X0 + 0.02, BELT, 1.95, 0.03, side, 134);
        return out;
    }

    /** The dark doorway that shows once the door has slid away: floor step, cabin and a seat back. */
    private static List<ShahedMesh.Face> interior(int side) {
        ArrayList<ShahedMesh.Face> out = new ArrayList<ShahedMesh.Face>();
        VanMesh.sideQuad(out, DOOR_X0 + 0.02, DOOR_X1, 0.52, BELT, 0.014, side, 129);
        VanMesh.sideQuad(out, DOOR_X0 + 0.02, DOOR_X1, BELT, 1.93, 0.014, side, 129);
        VanMesh.sideQuad(out, DOOR_X0 + 0.02, DOOR_X1, 0.52, 0.6, 0.016, side, 130);
        VanMesh.sideQuad(out, DOOR_X0 + 0.14, DOOR_X0 + 0.62, 0.68, BELT, 0.016, side, 134);
        VanMesh.sideQuad(out, DOOR_X0 + 0.14, DOOR_X0 + 0.62, BELT, 1.5, 0.016, side, 134);
        return out;
    }

    /** Rubber seal round a pane on the upper flank. */
    private static void frame(List<ShahedMesh.Face> out, double x0, double x1, double y0, double y1, int side) {
        double t = 0.025;
        VanMesh.sideQuad(out, x0 - t, x1 + t, y1, y1 + t, 0.016, side, 134);
        VanMesh.sideQuad(out, x0 - t, x1 + t, y0 - t, y0, 0.016, side, 134);
        VanMesh.sideQuad(out, x0 - t, x0, y0, y1, 0.016, side, 134);
    }

    /** Pale diagonal streak: sky reflected in the glass. */
    private static void glint(List<ShahedMesh.Face> out, double x, double y, int side) {
        double lift = 0.018;
        double z0 = (VanMesh.halfWidth(y) + lift) * (double)side;
        double z1 = (VanMesh.halfWidth(y + 0.46) + lift) * (double)side;
        ShahedMesh.face(out, new Vec3(x, y, z0), new Vec3(x + 0.2, y + 0.46, z1), new Vec3(x + 0.3, y + 0.46, z1), new Vec3(x + 0.1, y, z0), side > 0, 140, 0);
    }

    private static List<ShahedMesh.Face> brakeLights() {
        ArrayList<ShahedMesh.Face> out = new ArrayList<ShahedMesh.Face>();
        for (int side = -1; side <= 1; side += 2) {
            MeshKit.box(out, -2.4, 1.12, 0.76 * (double)side, 0.012, 0.19, 0.055, 141, 0);
        }
        MeshKit.box(out, -2.335, 1.99, 0.0, 0.012, 0.018, 0.15, 141, 0);
        return out;
    }

    private static List<ShahedMesh.Face> hazards(int side) {
        ArrayList<ShahedMesh.Face> out = new ArrayList<ShahedMesh.Face>();
        MeshKit.box(out, 2.45, 0.92, 0.84 * (double)side, 0.012, 0.068, 0.038, 142, 0);
        MeshKit.box(out, -2.4, 0.86, 0.76 * (double)side, 0.012, 0.048, 0.058, 142, 0);
        VanMesh.sideQuad(out, 1.975, 2.065, 0.995, 1.045, 0.02, side, 142);
        return out;
    }

    /** Torso, vest with pouches and radio, sleeve patch, neck, masked head with an eye slit, cap. Faces +X, feet at y = 0. */
    private static List<ShahedMesh.Face> figureBody() {
        ArrayList<ShahedMesh.Face> out = new ArrayList<ShahedMesh.Face>();
        // hips and belt, chest tapering to the shoulders
        MeshKit.box(out, 0.0, 0.92, 0.0, 0.115, 0.1, 0.19, 136, 0);
        MeshKit.box(out, 0.0, 0.99, 0.0, 0.122, 0.025, 0.196, 134, 0);
        MeshKit.box(out, 0.0, 1.2, 0.0, 0.12, 0.2, 0.2, 136, 0);
        MeshKit.box(out, 0.0, 1.41, 0.0, 0.115, 0.05, 0.235, 136, 0);
        // plate carrier front and back, pouches, radio with aerial
        MeshKit.box(out, 0.02, 1.2, 0.0, 0.15, 0.17, 0.175, 137, 0);
        for (int k = -1; k <= 1; ++k) {
            MeshKit.box(out, 0.185, 1.08, 0.11 * (double)k, 0.03, 0.065, 0.045, 137, 0);
        }
        MeshKit.box(out, 0.17, 1.33, -0.11, 0.025, 0.05, 0.035, 134, 0);
        MeshKit.box(out, 0.17, 1.44, -0.135, 0.006, 0.07, 0.006, 134, 0);
        // flag patches on the shoulders
        for (int side = -1; side <= 1; side += 2) {
            double z = 0.238 * (double)side;
            ShahedMesh.face(out, new Vec3(-0.05, 1.39, z), new Vec3(-0.05, 1.42, z), new Vec3(0.05, 1.42, z), new Vec3(0.05, 1.39, z), side > 0, 143, 0);
            ShahedMesh.face(out, new Vec3(-0.05, 1.36, z), new Vec3(-0.05, 1.39, z), new Vec3(0.05, 1.39, z), new Vec3(0.05, 1.36, z), side > 0, 135, 0);
        }
        // neck, head in a balaclava, eye slit, cap with peak
        MeshKit.box(out, 0.0, 1.49, 0.0, 0.06, 0.035, 0.07, 137, 0);
        MeshKit.box(out, 0.01, 1.65, 0.0, 0.115, 0.13, 0.11, 137, 0);
        MeshKit.box(out, 0.118, 1.68, 0.0, 0.01, 0.028, 0.085, 138, 0);
        for (int side = -1; side <= 1; side += 2) {
            MeshKit.box(out, 0.13, 1.682, 0.045 * (double)side, 0.004, 0.012, 0.016, 120, 0);
        }
        MeshKit.box(out, 0.0, 1.79, 0.0, 0.125, 0.04, 0.12, 136, 0);
        MeshKit.box(out, 0.16, 1.765, 0.0, 0.065, 0.01, 0.105, 136, 0);
        return out;
    }

    /** One leg hanging from the hip joint at the origin: thigh, knee pad, shin, boot. */
    private static List<ShahedMesh.Face> figureLeg() {
        ArrayList<ShahedMesh.Face> out = new ArrayList<ShahedMesh.Face>();
        MeshKit.box(out, 0.0, -0.21, 0.0, 0.085, 0.21, 0.085, 136, 0);
        MeshKit.box(out, 0.02, -0.43, 0.0, 0.085, 0.045, 0.08, 137, 0);
        MeshKit.box(out, 0.0, -0.58, 0.0, 0.075, 0.12, 0.075, 136, 0);
        MeshKit.box(out, 0.025, -0.78, 0.0, 0.115, 0.08, 0.082, 134, 0);
        return out;
    }

    /** One arm hanging from the shoulder joint at the origin: sleeve, forearm, gloved hand. */
    private static List<ShahedMesh.Face> figureArm() {
        ArrayList<ShahedMesh.Face> out = new ArrayList<ShahedMesh.Face>();
        MeshKit.box(out, 0.0, -0.15, 0.0, 0.07, 0.16, 0.065, 136, 0);
        MeshKit.box(out, 0.0, -0.42, 0.0, 0.058, 0.13, 0.055, 136, 0);
        MeshKit.box(out, 0.0, -0.6, 0.0, 0.055, 0.06, 0.05, 134, 0);
        return out;
    }

    /** The van drives off in one piece; the only "debris" is a little gravel thrown up by the wheels. */
    private static List<ShahedMesh.Piece> pieces() {
        ArrayList<ShahedMesh.Piece> pieces = new ArrayList<ShahedMesh.Piece>(11);
        Random random = new Random(2610L);
        for (int id = 1; id < 12; ++id) {
            Vec3 center = new Vec3((double)random.nextFloat() - 2.6, 0.1 + (double)random.nextFloat() * 0.2, (double)random.nextFloat() * 1.6 - 0.8);
            double lean = Math.PI * 2 * (double)random.nextFloat();
            Vec3 normal = new Vec3(0.5 * Math.cos(lean), 1.0, 0.5 * Math.sin(lean)).normalize();
            Vec3 tangent = normal.cross(new Vec3(1.0, 0.0, 0.0)).normalize();
            pieces.add(MeshKit.shard(random, id, center, normal, tangent, 0.04 + (double)random.nextFloat() * 0.03, 0.0, 134));
        }
        return List.copyOf(pieces);
    }
}
