package local.killeffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import local.killeffect.ShahedPaint;
import net.minecraft.world.phys.Vec3;

final class ShahedMesh {
    static final double PROP_X = -1.79;
    static final double PROP_RADIUS = 0.39;
    static final double PROP_HUB = 0.075;
    static final double CUT_Z = 0.8;
    static final double CUT_X = -1.1;
    static final int FIRST_SHARD = 4;
    static final int PIECE_COUNT = 12;
    private static final double[] BODY_STATIONS = new double[]{-1.66f, -1.58f, -1.5, -1.4f, -1.3f, -1.2f, -1.1f, -1.0, -0.9f, -0.55f, -0.2f, 0.2f, 0.55f, 0.9f, 1.27f, 1.33f, 1.41f, 1.49f, 1.56f, 1.62f, 1.67f, 1.7f, 1.715f, 1.72f};
    private static final double[] WING_STATIONS = ShahedMesh.cosineRange(16);
    private static final int BODY_SIDES = 32;
    private static final int WING_CHORD_STEPS = 14;
    static final List<Face> AIRFRAME = ShahedMesh.airframe();
    static final FaceBatch AIRFRAME_BATCH = new FaceBatch(AIRFRAME);
    static final StrikeKind.Rotor[] ROTORS = new StrikeKind.Rotor[]{new StrikeKind.Rotor(-1.79, 0.0, 0.0, 0, 0.075, 0.315, 3, 48, 0.0)};
    private static final List<Piece> SHARDS = ShahedMesh.shards();

    private ShahedMesh() {
    }

    private static List<Face> airframe() {
        ArrayList<Face> faces = new ArrayList<Face>();
        for (int i = 1; i < BODY_STATIONS.length; ++i) {
            for (int j = 0; j < 32; ++j) {
                double a = Math.PI * 2 * (double)j / 32.0;
                double b = Math.PI * 2 * (double)((j + 1) % 32) / 32.0;
                ShahedMesh.face(faces, ShahedMesh.body(BODY_STATIONS[i - 1], a), ShahedMesh.body(BODY_STATIONS[i], a), ShahedMesh.body(BODY_STATIONS[i], b), ShahedMesh.body(BODY_STATIONS[i - 1], b), false, 0, BODY_STATIONS[i] <= -1.1 ? 3 : 0);
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (boolean upper : new boolean[]{true, false}) {
                for (int s = 1; s < WING_STATIONS.length; ++s) {
                    double root = WING_STATIONS[s - 1];
                    double tip = WING_STATIONS[s];
                    for (int c = 0; c < 14; ++c) {
                        double lead = ShahedMesh.chordSample(c);
                        double trail = ShahedMesh.chordSample(c + 1);
                        ShahedMesh.face(faces, ShahedMesh.wing(root, lead, side, upper), ShahedMesh.wing(root, trail, side, upper), ShahedMesh.wing(tip, trail, side, upper), ShahedMesh.wing(tip, lead, side, upper), upper != side > 0, 2, 0.12 + 1.13 * tip >= 0.8 ? ShahedMesh.wingPiece(side) : 0);
                    }
                }
            }
            for (int c = 0; c < 14; ++c) {
                double lead = ShahedMesh.chordSample(c);
                double trail = ShahedMesh.chordSample(c + 1);
                ShahedMesh.face(faces, ShahedMesh.wing(1.0, lead, side, true), ShahedMesh.wing(1.0, lead, side, false), ShahedMesh.wing(1.0, trail, side, false), ShahedMesh.wing(1.0, trail, side, true), side > 0, 3, ShahedMesh.wingPiece(side));
            }
            ShahedMesh.winglet(faces, side);
        }
        for (int j = 0; j < 32; ++j) {
            double a = Math.PI * 2 * (double)j / 32.0;
            double b = Math.PI * 2 * (double)((j + 1) % 32) / 32.0;
            Vec3 rear = new Vec3(-1.79, 0.075 * Math.sin(a), 0.075 * Math.cos(a));
            Vec3 rearNext = new Vec3(-1.79, 0.075 * Math.sin(b), 0.075 * Math.cos(b));
            ShahedMesh.face(faces, rear, ShahedMesh.body(BODY_STATIONS[0], a), ShahedMesh.body(BODY_STATIONS[0], b), rearNext, false, 4, 3);
        }
        return List.copyOf(faces);
    }

    static Piece detached(int piece, double seed) {
        if (piece >= 4) {
            return SHARDS.get(piece - 4);
        }
        if (piece == 3) {
            return ShahedMesh.detachedTail(seed);
        }
        return ShahedMesh.detachedWing(piece == 1 ? -1 : 1, seed);
    }

    private static Piece detachedWing(int side, double seed) {
        ArrayList<Face> faces = new ArrayList<Face>();
        int piece = ShahedMesh.wingPiece(side);
        int samples = 72;
        Vec3[][] edge = new Vec3[73][6];
        for (int i = 0; i <= 72; ++i) {
            double x = ShahedPaint.mix(-1.45, -0.18584070796460206, (double)i / 72.0);
            double span = Math.min(1.0, (0.62 - x) / 1.57);
            double tip = 0.12 + 1.13 * span;
            double cut = Math.min(tip, ShahedMesh.wingCut(x, seed, piece));
            for (int j = 0; j < 3; ++j) {
                double z = j == 0 ? cut : (j == 1 ? Math.min(tip, cut + 0.065) : tip);
                double s = (z - 0.12) / 1.13;
                double leading = 0.62 - 1.57 * s;
                double chord = Math.clamp((leading - x) / (leading + 1.45), 0.0, 1.0);
                edge[i][2 * j] = ShahedMesh.wing(s, chord, side, true);
                edge[i][2 * j + 1] = ShahedMesh.wing(s, chord, side, false);
            }
            if (i == 0) continue;
            for (int layer = 0; layer < 2; ++layer) {
                for (int row = 0; row < 4; row += 2) {
                    int j = layer + row;
                    ShahedMesh.face(faces, edge[i][j], edge[i - 1][j], edge[i - 1][j + 2], edge[i][j + 2], layer == 0 == side > 0, 2, piece);
                }
            }
            ShahedMesh.face(faces, edge[i][4], edge[i][5], edge[i - 1][5], edge[i - 1][4], side < 0, 3, piece);
        }
        ShahedMesh.winglet(faces, side);
        return new Piece(new Vec3(-1.05, -0.05, (double)side * 1.03), ShahedMesh.withCutHeat(faces, seed));
    }

    private static void winglet(List<Face> faces, int side) {
        int i;
        int layer;
        double[][] outline = new double[][]{{-0.93f, -0.02f}, {-1.24f, 0.38f}, {-1.5, 0.38f}, {-1.47f, -0.26f}, {-1.16f, -0.26f}};
        Vec3[][] ring = new Vec3[2][outline.length];
        for (layer = 0; layer < 2; ++layer) {
            for (i = 0; i < outline.length; ++i) {
                ring[layer][i] = new Vec3(outline[i][0], outline[i][1], (double)((float)side * 1.254f + (layer == 0 ? -0.018f : 0.018f)));
            }
        }
        for (layer = 0; layer < 2; ++layer) {
            for (i = 1; i < outline.length - 1; ++i) {
                ShahedMesh.face(faces, ring[layer][0], ring[layer][i], ring[layer][i + 1], ring[layer][i + 1], layer == 0, 3, ShahedMesh.wingPiece(side));
            }
        }
        for (int i2 = 0; i2 < outline.length; ++i2) {
            int next = (i2 + 1) % outline.length;
            ShahedMesh.face(faces, ring[0][i2], ring[0][next], ring[1][next], ring[1][i2], false, 3, ShahedMesh.wingPiece(side));
        }
    }

    private static Piece detachedTail(double seed) {
        int i;
        ArrayList<Face> faces = new ArrayList<Face>();
        int sides = 64;
        Vec3[][] rings = new Vec3[64][5];
        for (i = 0; i < 64; ++i) {
            double a = Math.PI * 2 * (double)i / 64.0;
            Vec3 rim = ShahedMesh.body(-1.1, a);
            double cut = ShahedMesh.tailCut(Math.atan2(rim.y, rim.z), seed);
            rings[i] = new Vec3[]{new Vec3(-1.79, 0.075 * Math.sin(a), 0.075 * Math.cos(a)), ShahedMesh.body(-1.66, a), ShahedMesh.body(-1.4, a), ShahedMesh.body(cut - 0.065, a), ShahedMesh.body(cut, a)};
        }
        for (i = 0; i < 64; ++i) {
            Vec3[] a = rings[i];
            Vec3[] b = rings[(i + 1) % 64];
            for (int j = 1; j < a.length; ++j) {
                ShahedMesh.face(faces, a[j - 1], a[j], b[j], b[j - 1], false, j == 1 ? 4 : 0, 3);
            }
        }
        return new Piece(new Vec3(-1.45, 0.0, 0.0), ShahedMesh.withCutHeat(faces, seed));
    }

    static double wingCut(double x, double seed, int piece) {
        return 0.8 + (ShahedPaint.noise2(x * 8.0, seed * 31.0 + (double)(piece * 5)) - 0.5) * 0.16 + (ShahedPaint.noise2(x * 30.0, seed * 7.0 + (double)piece) - 0.5) * 0.04;
    }

    static double tailCut(double around, double seed) {
        return -1.1 + (ShahedPaint.noise2(around * 2.5 + 7.0, seed * 17.0) - 0.5) * 0.15 + (ShahedPaint.noise2(around * 9.0, seed * 3.0) - 0.5) * 0.04;
    }

    private static List<Face> withCutHeat(List<Face> faces, double seed) {
        return faces.stream().map(f -> {
            Vec3 p = f.center;
            double edge = f.piece == 3 ? ShahedMesh.tailCut(Math.atan2(p.y, p.z), seed) - p.x : Math.abs(p.z) - ShahedMesh.wingCut(p.x, seed, f.piece);
            return f.withEdge(Math.max(0.0, edge));
        }).toList();
    }

    private static List<Piece> shards() {
        ArrayList<Piece> pieces = new ArrayList<Piece>(8);
        Random random = new Random(1361L);
        for (int id = 4; id < 12; ++id) {
            double x = -0.9f + random.nextFloat() * 2.1f;
            Vec3 center = ShahedMesh.body(x, Math.PI * 2 * (double)random.nextFloat());
            Vec3 normal = new Vec3(0.0, center.y / 0.8464, center.z).normalize();
            Vec3 tangent = normal.cross(new Vec3(1.0, 0.0, 0.0));
            double radius = 0.12f + random.nextFloat() * 0.16f;
            int sides = 5 + random.nextInt(2);
            Vec3[] rim = new Vec3[sides];
            for (int j = 0; j < sides; ++j) {
                double a = Math.PI * 2 * ((double)j + 0.6 * (double)random.nextFloat()) / (double)sides;
                double r = radius * (0.55 + 0.6 * (double)random.nextFloat());
                double bend = r * Math.sin(a);
                double curve = -bend * bend / (2.0 * Math.max(0.15, ShahedMesh.bodyRadius(x)));
                rim[j] = center.add(r * Math.cos(a), 0.0, 0.0).add(tangent.scale(bend)).add(normal.scale(curve));
            }
            ArrayList<Face> faces = new ArrayList<Face>(sides);
            for (int j = 0; j < sides; ++j) {
                Vec3 a = rim[j];
                Vec3 b = rim[(j + 1) % sides];
                faces.add(ShahedMesh.makeFace(center, a, b, b, false, 0, id, center.add(a).add(b).scale(0.3333333333333333), 0.02));
            }
            pieces.add(new Piece(center, List.copyOf(faces)));
        }
        return List.copyOf(pieces);
    }

    private static int wingPiece(int side) {
        return side < 0 ? 1 : 2;
    }

    static Vec3 body(double x, double angle) {
        double radius = ShahedMesh.bodyRadius(x);
        return new Vec3(x, 0.92 * radius * ShahedMesh.roundedAxis(Math.sin(angle)), radius * ShahedMesh.roundedAxis(Math.cos(angle)));
    }

    private static double bodyRadius(double x) {
        double radius = 0.225;
        if (x >= 1.72) {
            radius = 0.0;
        } else if (x > 1.27) {
            double t = (x - 1.27) / 0.44999999999999996;
            radius *= Math.sqrt(1.0 - t * t);
        } else if (x < -0.9) {
            double t = Math.min(1.0, (-0.9 - x) / 0.76);
            radius -= 0.125 * t * t;
        }
        return radius;
    }

    private static double roundedAxis(double x) {
        return Math.copySign(Math.pow(Math.abs(x), 0.76923078), x);
    }

    private static double chordSample(int step) {
        return (1.0 - Math.cos(Math.PI * (double)step / 14.0)) * 0.5;
    }

    private static double[] cosineRange(int segments) {
        double[] result = new double[segments + 1];
        for (int i = 0; i <= segments; ++i) {
            result[i] = (1.0 - Math.cos(Math.PI * (double)i / (double)segments)) * 0.5;
        }
        return result;
    }

    static Vec3 vertexNormal(Face face, Vec3 position) {
        Vec3 normal;
        if (face.piece >= 4 || face.material == 3 || face.material == 4) {
            return face.normal;
        }
        if (face.material == 2) {
            int side = position.z < 0.0 ? -1 : 1;
            boolean upper = face.normal.y >= 0.0;
            double span = Math.clamp((Math.abs(position.z) - 0.12) / 1.13, 0.0, 1.0);
            double leading = 0.62 - 1.57 * span;
            double chord = Math.clamp((leading - position.x) / (leading + 1.45), 0.0, 1.0);
            Vec3 a = ShahedMesh.wing(span, Math.min(1.0, chord + 0.001), side, upper).subtract(ShahedMesh.wing(span, Math.max(0.0, chord - 0.001), side, upper));
            Vec3 b = ShahedMesh.wing(Math.min(1.0, span + 0.001), chord, side, upper).subtract(ShahedMesh.wing(Math.max(0.0, span - 0.001), chord, side, upper));
            normal = a.cross(b);
        } else {
            double y = position.y / 0.92;
            double angle = Math.atan2(Math.copySign(Math.pow(Math.abs(y), 1.3), y), Math.copySign(Math.pow(Math.abs(position.z), 1.3), position.z));
            Vec3 a = ShahedMesh.body(position.x + 0.001, angle).subtract(ShahedMesh.body(position.x - 0.001, angle));
            Vec3 b = ShahedMesh.body(position.x, angle + 0.001).subtract(ShahedMesh.body(position.x, angle - 0.001));
            normal = a.cross(b);
        }
        if (normal.lengthSqr() < 1.0E-14) {
            return face.normal;
        }
        normal = normal.normalize();
        return normal.dot(face.normal) < 0.0 ? normal.scale(-1.0) : normal;
    }

    static Vec3 wing(double span, double chord, int side, boolean upper) {
        double z = (double)side * (0.12 + 1.13 * span);
        double leading = 0.62 - 1.57 * span;
        double length = leading + 1.45;
        double t = Math.clamp(chord, 0.0, 1.0);
        double profile = 0.2969 * Math.sqrt(t) + t * (-0.126 + t * (-0.3516 + t * (0.2843 - 0.1036 * t)));
        double thickness = 5.0 * (0.09 - 0.03 * span) * length * Math.max(0.0, profile);
        return new Vec3(leading - chord * length, -0.05 + (upper ? thickness : -thickness), z);
    }

    static void face(List<Face> faces, Vec3 a, Vec3 b, Vec3 c, Vec3 d, boolean reverse, int material, int piece) {
        Face face = ShahedMesh.makeFace(a, b, c, d, reverse, material, piece, a.add(b).add(c).add(d).scale(0.25), 1.0);
        if (face.normal.lengthSqr() != 0.0) {
            faces.add(face);
        }
    }

    static Face makeFace(Vec3 a, Vec3 b, Vec3 c, Vec3 d, boolean reverse, int material, int piece, Vec3 center, double edge) {
        Vec3 area = b.subtract(a).cross(c.subtract(a)).add(c.subtract(a).cross(d.subtract(a)));
        double length = area.length();
        Vec3 normal = length < 1.0E-10 ? Vec3.ZERO : area.scale((double)(reverse ? -1 : 1) / length);
        ShahedPaint paint = ShahedPaint.sample(center, a, b, c, d, material, piece);
        return new Face(a, reverse ? d : b, c, reverse ? b : d, normal, center, material, piece, paint, edge);
    }

    record Piece(Vec3 pivot, List<Face> faces, FaceBatch batch) {
        Piece(Vec3 pivot, List<Face> faces) {
            this(pivot, faces, new FaceBatch(faces));
        }
    }

    record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, Vec3 center, int material, int piece, ShahedPaint paint, double edge) {
        Face withEdge(double edge) {
            return new Face(this.a, this.b, this.c, this.d, this.normal, this.center, this.material, this.piece, this.paint, edge);
        }

        Face withPiece(int piece) {
            return new Face(this.a, this.b, this.c, this.d, this.normal, this.center, this.material, piece, this.paint, this.edge);
        }
    }
}

