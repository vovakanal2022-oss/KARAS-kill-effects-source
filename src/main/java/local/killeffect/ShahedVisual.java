package local.killeffect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.world.phys.Vec3;

record ShahedVisual(Vec3 origin, ShahedFlight flight, long startedAtNanos, double phase, boolean gray, double ambient, ShahedGround ground, ShahedTargetVisual target, List<ShahedFragment.Path> debris, ShahedBlast blast, StrikeKind kind, int[] airframeColors) {
    /**
     * Frame counter set by the renderer. Face and ground colours are re-shaded on even frames and
     * reused on odd ones (geometry is always current), which halves the shading work.
     */
    static int frameIndex;

    ShahedVisual(Vec3 origin, ShahedFlight flight, long startedAtNanos, double phase, boolean gray, double ambient, ShahedGround ground, ShahedTargetVisual target, List<ShahedFragment.Path> debris, ShahedBlast blast, StrikeKind kind) {
        this(origin, flight, startedAtNanos, phase, gray, ambient, ground, target, debris, blast, kind, new int[kind.airframeBatch().count + 1]);
    }

    static final Vec3 LIGHT = new Vec3((double)0.35f, (double)0.88f, (double)0.3f).normalize();
    private static final double[] RADII = new double[]{0.0, 0.4, 0.7, 0.86, 0.93, 0.97, 1.0};
    /** Render-thread scratch: 3x3 rotation (column major) + translation. */
    private static final double[] XF = new double[12];
    private static int[] propScratch = new int[49 * 7];
    private static int[] looseScratch = new int[512];

    /** The transform the next batch is drawn through (3x3 rotation, column major, then translation). */
    static double[] transform() {
        return XF;
    }

    /** Draws a small moving part through the current transform; shaded every frame, no colour cache kept. */
    void drawLoose(PoseStack.Pose pose, VertexConsumer out, FaceBatch batch, Vec3 offset, int alpha, boolean solid) {
        if (looseScratch.length < batch.count + 1) {
            looseScratch = new int[batch.count + 1];
        }
        looseScratch[batch.count] = 0;
        int saved = frameIndex;
        frameIndex = 0;
        this.drawFaces(pose, out, batch, null, looseScratch, offset, alpha, -1.0, solid && alpha == 255);
        frameIndex = saved;
    }

    /** Engine time (impact at 1.9 s) for a real timestamp, or -1 when the effect is not alive. */
    long engineTime(long now) {
        long real = now - this.startedAtNanos;
        if (real < 0L || real >= this.kind.endNanos()) {
            return -1L;
        }
        return this.kind.warp(real);
    }

    /** True when everything this effect draws right now lies behind the camera plane. */
    boolean behindCamera(Vec3 camera, double fx, double fy, double fz, long now) {
        long elapsed = this.engineTime(now);
        if (elapsed < 0L) {
            return true;
        }
        double radius;
        Vec3 center;
        if (elapsed < 1900000000L) {
            center = this.origin.add(this.flight.positionAt(elapsed));
            radius = this.kind == StrikeKind.BALLISTIC ? 48.0 : 9.0;
            if (this.target != null) {
                // the replayed victim stands at the impact point
                double tx = this.origin.x - camera.x, ty = this.origin.y - camera.y, tz = this.origin.z - camera.z;
                if (tx * fx + ty * fy + tz * fz > -4.0) {
                    return false;
                }
            }
        } else {
            center = this.origin.add(0.0, 4.0, 0.0);
            radius = 24.0 * Math.max(1.0, this.blast.scale()) + (this.kind == StrikeKind.BALLISTIC ? 30.0 : 0.0);
        }
        double cx = center.x - camera.x, cy = center.y - camera.y, cz = center.z - camera.z;
        return cx * fx + cy * fy + cz * fz < -radius;
    }

    boolean finished(long now) {
        return now - this.startedAtNanos >= this.kind.endNanos();
    }

    void submit(EffectRenderContext context, Vec3 camera, long now) {
        long elapsed = this.engineTime(now);
        if (elapsed < 0L) {
            return;
        }
        double seconds = (double)elapsed * 1.0E-9;
        double tau = (double)(elapsed - 1900000000L) * 1.0E-9;
        ShahedFlight.Frame frame = this.flight.frame(elapsed, this.phase);
        Vec3 offset = this.origin.subtract(camera);
        if (this.target != null) {
            this.target.submit(context, offset, frame, elapsed);
        }
        int alpha = ShahedVisual.channel(ShahedTiming.appear(seconds) * (this.kind == StrikeKind.VAN ? 1.0 - ShahedTiming.smooth(1.68, 1.89, seconds) : 1.0));
        if (alpha == 0) {
            return;
        }
        PoseStack poses = context.poseStack();
        poses.pushPose();
        try {
            poses.translate(offset.x, offset.y, offset.z);
            context.submitQuads((pose, vertices) -> {
                if (tau < 0.0) {
                    ShahedVisual.frameTransform(frame);
                    this.drawFaces(pose, vertices, this.kind.airframeBatch(), null, this.airframeColors, offset, alpha, tau, this.canCull(offset, alpha));
                    for (StrikeKind.Rotor rotor : this.kind.rotors()) {
                        this.drawRotor(pose, vertices, rotor, false, seconds, alpha);
                    }
                    if (this.kind == StrikeKind.VAN) {
                        VanScene.draw(this, pose, vertices, frame, offset, elapsed, alpha);
                    }
                    StrikeExtras.approach(this, pose, vertices, frame, offset, elapsed, alpha);
                } else {
                    if (KarasConfig.groundScorch && !this.kind.cold) {
                        this.ground.render(pose, vertices, tau, this.ambient, (frameIndex & 1) == 0);
                    }
                    StrikeExtras.aftermath(this, pose, vertices, offset, tau);
                    if (!KarasConfig.debris || this.kind == StrikeKind.VAN) {
                        return;
                    }
                    for (ShahedFragment.Path path : this.debris) {
                        if (!path.transformAt(tau, XF)) continue;
                        this.drawFaces(pose, vertices, path.mesh().batch(), path.hot(), path.colors(), offset, alpha, this.kind.cold ? -1.0 : tau, false);
                        for (StrikeKind.Rotor rotor : this.kind.rotors()) {
                            if (rotor.piece() != path.piece()) continue;
                            this.drawRotor(pose, vertices, rotor, true, seconds, alpha);
                        }
                    }
                }
            });
            if (!this.kind.cold) {
                this.blast.submit(context, offset.scale(-1.0), tau);
            }
        } finally {
            poses.popPose();
        }
    }

    private static void frameTransform(ShahedFlight.Frame frame) {
        double[] m = XF;
        Vec3 f = frame.forward();
        Vec3 u = frame.up();
        Vec3 s = frame.side();
        Vec3 p = frame.position();
        m[0] = f.x; m[1] = f.y; m[2] = f.z;
        m[3] = u.x; m[4] = u.y; m[5] = u.z;
        m[6] = s.x; m[7] = s.y; m[8] = s.z;
        m[9] = p.x; m[10] = p.y; m[11] = p.z;
    }

    /**
     * Draws a face batch through the transform currently held in {@link #XF}.
     * With {@code cull}, faces of a closed hull that point away from the camera are skipped: they are
     * always hidden behind the front faces, so the picture is the same with about half the work.
     */
    private void drawFaces(PoseStack.Pose pose, VertexConsumer out, FaceBatch batch, double[] hot, int[] cache, Vec3 offset, int alpha, double tau, boolean cull) {
        int count = batch.count;
        boolean reshade = (frameIndex & 1) == 0 || cache[count] != alpha + 1;
        double[] m = XF;
        double m0 = m[0], m1 = m[1], m2 = m[2], m3 = m[3], m4 = m[4], m5 = m[5], m6 = m[6], m7 = m[7], m8 = m[8];
        double tx = m[9], ty = m[10], tz = m[11];
        double ox = offset.x, oy = offset.y, oz = offset.z;
        double sx = LIGHT.x, sy = LIGHT.y, sz = LIGHT.z;
        double seed = this.phase / (Math.PI * 2);
        double[] v = batch.vertices;
        double[] n = batch.normals;
        double[] c = batch.centers;
        boolean gray = this.gray;
        double ambient = this.ambient;
        int heatPiece = Integer.MIN_VALUE;
        double heat = 0.0;
        for (int i = 0; i < count; ++i) {
            int k = i * 3;
            double lx = c[k], ly = c[k + 1], lz = c[k + 2];
            double cx = tx + (m0 * lx + m3 * ly + m6 * lz);
            double cy = ty + (m1 * lx + m4 * ly + m7 * lz);
            double cz = tz + (m2 * lx + m5 * ly + m8 * lz);
            double ax = n[k], ay = n[k + 1], az = n[k + 2];
            double nx = m0 * ax + m3 * ay + m6 * az;
            double ny = m1 * ax + m4 * ay + m7 * az;
            double nz = m2 * ax + m5 * ay + m8 * az;
            double vx = -(ox + cx), vy = -(oy + cy), vz = -(oz + cz);
            boolean shadeNow = reshade;
            if (cull) {
                if (nx * vx + ny * vy + nz * vz < 0.0) {
                    cache[i] = 0;
                    continue;
                }
                // a face that has just turned towards the camera has no colour from the last shaded frame yet
                shadeNow |= cache[i] == 0;
            }
            int color;
            if (shadeNow) {
                int piece = batch.piece[i];
                if (tau >= 0.0 && piece != heatPiece) {
                    heatPiece = piece;
                    heat = ShahedPaint.heat(piece, tau, seed);
                }
                double vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
                if (vl < (double)1.0E-5f) {
                    vx = 0.0; vy = 0.0; vz = 0.0;
                } else {
                    vx /= vl; vy /= vl; vz /= vl;
                }
                color = ShahedPaint.shade(batch.dust[i], batch.seams[i], batch.soot[i], batch.material[i], piece, lx, ly, lz, nx, ny, nz, vx, vy, vz, sx, sy, sz, gray, ambient, alpha, tau, seed, batch.ember[i], hot == null ? 0.0 : hot[i], heat);
                cache[i] = color;
            } else {
                color = cache[i];
            }
            int q = i * 12;
            for (int j = 0; j < 12; j += 3) {
                double px = v[q + j], py = v[q + j + 1], pz = v[q + j + 2];
                out.addVertex(pose, (float)(tx + (m0 * px + m3 * py + m6 * pz)), (float)(ty + (m1 * px + m4 * py + m7 * pz)), (float)(tz + (m2 * px + m5 * py + m8 * pz))).setColor(color);
            }
        }
        if (reshade) {
            // remember which fade level these colours were shaded for
            cache[count] = alpha + 1;
        }
    }

    /** Back faces of the intact model may be skipped once it is fully opaque and its hull has no visible opening. */
    private boolean canCull(Vec3 offset, int alpha) {
        if (!this.kind.closedHull || alpha != 255) {
            return false;
        }
        if (this.kind == StrikeKind.SHAHED) {
            // the propeller hub is an open ring: from behind the tail one can look inside the fuselage
            double[] m = XF;
            double along = -((offset.x + m[9]) * m[0] + (offset.y + m[10]) * m[1] + (offset.z + m[11]) * m[2]);
            return along > -1.4;
        }
        return true;
    }

    private void drawRotor(PoseStack.Pose pose, VertexConsumer out, StrikeKind.Rotor rotor, boolean detached, double seconds, int alpha) {
        int slices = rotor.slices();
        double[] radii = RADII;
        int rings = radii.length;
        double blur = ShahedTiming.propBlur(seconds);
        double angle = ShahedTiming.propAngle(seconds) + rotor.phase();
        double shade = (this.gray ? 0.16 : 0.04) * (0.5 + 0.5 * this.ambient) * (detached ? 0.6 : 1.0);
        int color = ShahedVisual.rgb(shade, shade, shade);
        if (propScratch.length < (slices + 1) * rings) {
            propScratch = new int[(slices + 1) * rings];
        }
        int[] opacity = propScratch;
        boolean any = false;
        for (int i = 0; i <= slices; ++i) {
            double theta = Math.PI * 2 * (double)i / (double)slices;
            for (int j = 0; j < rings; ++j) {
                int o = ShahedVisual.propOpacity(theta, radii[j], blur, alpha);
                opacity[i * rings + j] = o;
                any |= o != 0;
            }
        }
        if (!any) {
            return;
        }
        double[] m = XF;
        boolean lift = rotor.axis() == 1;
        for (int i = 0; i < slices; ++i) {
            double a = angle + Math.PI * 2 * (double)i / (double)slices;
            double b = angle + Math.PI * 2 * (double)(i + 1) / (double)slices;
            double sa = Math.sin(a), ca = Math.cos(a), sb = Math.sin(b), cb = Math.cos(b);
            for (int j = 1; j < rings; ++j) {
                int ai = opacity[i * rings + j - 1];
                int ao = opacity[i * rings + j];
                int bi = opacity[(i + 1) * rings + j - 1];
                int bo = opacity[(i + 1) * rings + j];
                if ((ai | ao | bi | bo) == 0) continue;
                double inner = rotor.hub() + radii[j - 1] * rotor.radius();
                double outer = rotor.hub() + radii[j] * rotor.radius();
                ShahedVisual.rotorVertex(pose, out, m, rotor, lift, inner * sa, inner * ca, ai << 24 | color);
                ShahedVisual.rotorVertex(pose, out, m, rotor, lift, outer * sa, outer * ca, ao << 24 | color);
                ShahedVisual.rotorVertex(pose, out, m, rotor, lift, outer * sb, outer * cb, bo << 24 | color);
                ShahedVisual.rotorVertex(pose, out, m, rotor, lift, inner * sb, inner * cb, bi << 24 | color);
            }
        }
    }

    private static void rotorVertex(PoseStack.Pose pose, VertexConsumer out, double[] m, StrikeKind.Rotor rotor, boolean lift, double s, double c, int argb) {
        double px = lift ? rotor.x() + s : rotor.x();
        double py = lift ? rotor.y() : rotor.y() + s;
        double pz = rotor.z() + c;
        out.addVertex(pose, (float)(m[9] + (m[0] * px + m[3] * py + m[6] * pz)), (float)(m[10] + (m[1] * px + m[4] * py + m[7] * pz)), (float)(m[11] + (m[2] * px + m[5] * py + m[8] * pz))).setColor(argb);
    }

    private static int propOpacity(double theta, double rn, double blur, int alpha) {
        double w = 0.36 - 0.23 * rn;
        double b = Math.min(blur, Math.PI - w);
        double ph = theta - Math.PI * Math.floor((theta + b) / Math.PI);
        double soft = 0.02 + 0.1 * b / Math.PI;
        double blade = ShahedTiming.smooth(-b - soft, -b + soft, ph) * (1.0 - ShahedTiming.smooth(w - soft, w + soft, ph)) * w / (w + b);
        double ring = ShahedTiming.smooth(0.86, 0.93, rn) * (1.0 - ShahedTiming.smooth(0.93, 0.99, rn)) * 0.22 * b / Math.PI;
        return (int)Math.round((double)alpha * Math.clamp(Math.max(blade *= 1.0 - ShahedTiming.smooth(0.93, 1.0, rn), ring) * (1.0 - 0.15 * b / Math.PI), 0.0, 1.0));
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer out, Vec3 p, int argb) {
        out.addVertex(pose, (float)p.x, (float)p.y, (float)p.z).setColor(argb);
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer out, double x, double y, double z, int argb) {
        out.addVertex(pose, (float)x, (float)y, (float)z).setColor(argb);
    }

    static int rgb(double r, double g, double b) {
        return ShahedVisual.channel(r) << 16 | ShahedVisual.channel(g) << 8 | ShahedVisual.channel(b);
    }

    static int channel(double value) {
        return (int)Math.round(255.0 * Math.clamp(value, 0.0, 1.0));
    }
}
