package local.killeffect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import local.killeffect.ShahedDebris;
import local.killeffect.ShahedFlight;
import local.killeffect.ShahedMesh;
import net.minecraft.world.phys.Vec3;

record ShahedFragment(ShahedFlight.Frame frame, Vec3 pivot, Vec3 position, ShahedDebris.Rotation rotation) {
    static List<Path> split(ShahedFlight.Frame frame, double phase, ShahedDebris.Terrain terrain, StrikeKind kind) {
        double energy = kind == StrikeKind.SHAHED ? 1.0 : 0.72 + 0.28 * kind.blastScale;
        ArrayList<Path> paths = new ArrayList<Path>(11);
        Random random = new Random(Double.doubleToLongBits(phase));
        for (int piece = 1; piece < 12; ++piece) {
            double gravity;
            double spin;
            Vec3 axis;
            Vec3 velocity;
            ShahedMesh.Piece mesh = kind.piece(piece, phase / (Math.PI * 2));
            Vec3 start = frame.position().add(frame.rotate(mesh.pivot()));
            if (piece >= 4) {
                double direction = Math.PI * 2 * random.nextDouble();
                double speed = (double)(5.0f + 7.0f * random.nextFloat()) * energy;
                velocity = new Vec3(speed * Math.cos(direction), (double)(4.0f + 7.0f * random.nextFloat()) * energy, speed * Math.sin(direction));
                axis = new Vec3(Math.sin(direction), random.nextDouble() - 0.5, -Math.cos(direction)).normalize();
                spin = 12.0 + 18.0 * random.nextDouble();
                gravity = 18.0;
            } else {
                int side = piece == 1 ? -1 : (piece == 2 ? 1 : 0);
                Vec3 travel = frame.side().scale(((double)side * 3.0 + 0.35 * Math.cos(phase + (double)piece)) * energy).add(frame.forward().scale((side == 0 ? -2.8 : 1.9) * energy));
                axis = frame.rotate(new Vec3(0.8, 0.4 * (double)side, 0.5)).normalize();
                velocity = new Vec3(travel.x, 2.8 + 0.6 * Math.sin(phase + (double)piece * 2.31), travel.z);
                spin = 4.4 + 0.9 * (double)piece;
                gravity = 9.0;
            }
            List<Vec3> hull = ShahedFragment.probes(mesh, piece >= 4).stream().map(point -> frame.rotate(point.subtract(mesh.pivot()))).toList();
            ShahedDebris.Track track = ShahedDebris.simulate(terrain, start, velocity, axis, spin, gravity, 9.0, hull);
            paths.add(new Path(piece, frame, mesh, axis, track, Path.hotSpots(mesh.batch(), phase / (Math.PI * 2)), new int[mesh.batch().count + 1]));
        }
        return List.copyOf(paths);
    }

    private static List<Vec3> probes(ShahedMesh.Piece mesh, boolean shard) {
        LinkedHashSet<Vec3> unique = new LinkedHashSet<Vec3>();
        for (ShahedMesh.Face face : mesh.faces()) {
            unique.add(face.a());
            unique.add(face.b());
            unique.add(face.c());
            unique.add(face.d());
        }
        ArrayList<Vec3> vertices = new ArrayList<Vec3>(unique);
        if (shard) {
            return vertices;
        }
        LinkedHashSet<Vec3> probes = new LinkedHashSet<Vec3>();
        for (int x = -1; x <= 1; ++x) {
            for (int y = -1; y <= 1; ++y) {
                for (int z = -1; z <= 1; ++z) {
                    if ((x | y | z) == 0) continue;
                    Vec3 axis = new Vec3((double)x, (double)y, (double)z);
                    Vec3 extreme = vertices.getFirst();
                    for (Vec3 v : vertices) {
                        if (!(v.dot(axis) > extreme.dot(axis))) continue;
                        extreme = v;
                    }
                    probes.add(extreme);
                }
            }
        }
        ShahedMesh.Face lower = null;
        ShahedMesh.Face upper = null;
        Vec3 center = Vec3.ZERO;
        for (Vec3 p : probes) {
            center = center.add(p);
        }
        center = center.scale(1.0 / (double)probes.size());
        double upperDist = Double.POSITIVE_INFINITY;
        double lowerDist = Double.POSITIVE_INFINITY;
        for (ShahedMesh.Face face : mesh.faces()) {
            double dist = face.center().distanceToSqr(center);
            if (face.normal().y < -0.15 && dist < lowerDist) {
                lower = face;
                lowerDist = dist;
            }
            if (!(face.normal().y > 0.15) || !(dist < upperDist)) continue;
            upper = face;
            upperDist = dist;
        }
        if (lower != null) {
            probes.add(lower.center());
        }
        if (upper != null) {
            probes.add(upper.center());
        }
        return List.copyOf(probes);
    }

    Vec3 transform(Vec3 vertex) {
        return this.position.add(this.rotate(vertex.subtract(this.pivot)));
    }

    Vec3 rotate(Vec3 vector) {
        return this.rotation.apply(this.frame.rotate(vector));
    }

    static List<Contact> contacts(List<Path> paths) {
        return paths.stream().filter(path -> path.track.firstContact() != null).map(path -> new Contact(path.piece, path.track.firstContact())).sorted(Comparator.comparingDouble((Contact hit) -> hit.hit().time()).thenComparingInt(Contact::piece)).toList();
    }

    record Path(int piece, ShahedFlight.Frame frame, ShahedMesh.Piece mesh, Vec3 axis, ShahedDebris.Track track, double[] hot, int[] colors) {
        static double[] hotSpots(FaceBatch batch, double seed) {
            double[] hot = new double[batch.count];
            for (int i = 0; i < hot.length; ++i) {
                hot[i] = ShahedPaint.hotSpot(batch.centers[i * 3], batch.centers[i * 3 + 1], batch.centers[i * 3 + 2], seed);
            }
            return hot;
        }

        /** Writes this piece's world transform at {@code tau} into {@code m} (3x3 column major + translation). */
        boolean transformAt(double tau, double[] m) {
            ShahedDebris.Pose pose = this.track.at(tau);
            if (pose == null) {
                return false;
            }
            double sin = Math.sin(pose.angle());
            double cos = Math.cos(pose.angle());
            Vec3 axis = this.axis;
            double ax = axis.x, ay = axis.y, az = axis.z;
            for (int col = 0; col < 3; ++col) {
                Vec3 p = col == 0 ? this.frame.forward() : (col == 1 ? this.frame.up() : this.frame.side());
                double d = (ax * p.x + ay * p.y + az * p.z) * (1.0 - cos);
                m[col * 3] = p.x * cos + (ay * p.z - az * p.y) * sin + ax * d;
                m[col * 3 + 1] = p.y * cos + (az * p.x - ax * p.z) * sin + ay * d;
                m[col * 3 + 2] = p.z * cos + (ax * p.y - ay * p.x) * sin + az * d;
            }
            Vec3 pivot = this.mesh.pivot();
            Vec3 c = pose.center();
            m[9] = c.x - (m[0] * pivot.x + m[3] * pivot.y + m[6] * pivot.z);
            m[10] = c.y - (m[1] * pivot.x + m[4] * pivot.y + m[7] * pivot.z);
            m[11] = c.z - (m[2] * pivot.x + m[5] * pivot.y + m[8] * pivot.z);
            return true;
        }

        ShahedFragment at(double tau) {
            ShahedDebris.Pose pose = this.track.at(tau);
            return pose == null ? null : new ShahedFragment(this.frame, this.mesh.pivot(), pose.center(), new ShahedDebris.Rotation(this.axis, pose.angle()));
        }
    }

    record Contact(int piece, ShahedDebris.Contact hit) {
    }
}

