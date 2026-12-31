package local.killeffect;

import java.util.List;
import local.killeffect.ShahedNoiseAtlas;
import local.killeffect.ShahedTiming;
import net.minecraft.world.phys.Vec3;

final class ShahedVolume {
    private static final float END = 2.2999997f;
    private final Vec3 ground;
    private final double seed;
    private final double ambient;
    private final boolean grounded;
    private final Vec3 wind;
    private final List<Vec3> jetVelocities;

    ShahedVolume(Vec3 ground, double seed, double ambient, boolean grounded, Vec3 wind, List<Vec3> jetVelocities) {
        this.ground = ground;
        this.seed = seed;
        this.ambient = ambient;
        this.grounded = grounded;
        this.wind = wind;
        this.jetVelocities = List.copyOf(jetVelocities);
    }

    static double surgeFrontRadius(double tau) {
        return tau < 0.0 ? 0.0 : (double)(7.5f * ShahedVolume.rise((float)tau, 0.28f));
    }

    static double surgeWidth(double tau) {
        return 0.3f + 0.6f * (float)tau;
    }

    private static float surgeHeight(float tau) {
        return 0.25f + 0.75f * (1.0f - ShahedVolume.exp(-2.0f * tau));
    }

    private static float surgeDensity(float tau) {
        return tau < 0.0f ? 0.0f : 1.8f * ShahedVolume.smooth(0.01f, 0.06f, tau) * ShahedVolume.exp(-tau / 0.8f) * ShahedVolume.tail(tau, 0.6f);
    }

    FireParameters fireParameters(Vec3 cameraLocal, double seconds) {
        float tau = (float)seconds;
        float distance = (float)cameraLocal.distanceTo(this.ground);
        float horizontal = (float)Math.hypot(cameraLocal.x - this.ground.x, cameraLocal.z - this.ground.z);
        float radius = tau < 0.0f ? 0.0f : Math.min(3.0f * ShahedVolume.rise(tau, 0.055f) + 0.45f * tau, Math.max(0.9f, distance * 0.5f));
        float puffRadius = Math.min(0.8f + 1.3f * (1.0f - ShahedVolume.exp(-tau * 2.0f)), radius * 0.8f);
        Vec3 dome = this.ground.add(0.0, (double)(radius * 0.35f + 0.12f * tau), 0.0);
        Vec3 puff = this.ground.add(this.wind.scale((double)tau)).add(0.0, (double)(radius * 0.5f + 3.0f * ShahedVolume.rise(tau, 0.6f) + 0.45f * tau), 0.0);
        float density = tau < 0.0f ? 0.0f : 3.6f * ShahedVolume.smooth(0.0f, 0.015f, tau) * ShahedVolume.exp(-tau / 0.95f) * ShahedVolume.tail(tau, 0.8f);
        float puffDensity = 4.0f * ShahedVolume.smooth(0.03f, 0.2f, tau) * (1.0f - 0.45f * ShahedVolume.smooth(0.9f, 1.9f, tau)) * ShahedVolume.tail(tau, 0.9f);
        float front = this.grounded ? Math.min((float)ShahedVolume.surgeFrontRadius(tau), Math.max(3.0f, horizontal * 0.85f)) : 0.0f;
        float height = ShahedVolume.surgeHeight(tau);
        float width = (float)ShahedVolume.surgeWidth(tau);
        float jets = this.grounded && tau >= 0.0f ? 6.0f * ShahedVolume.smooth(0.0f, 0.02f, tau) * (1.0f - ShahedVolume.smooth(0.25f, 0.95f, tau)) : 0.0f;
        float travel = tau < 0.0f ? 0.0f : ShahedVolume.rise(tau, 0.1f);
        float gravity = 4.9f * tau * tau;
        Vec3[] tips = new Vec3[this.jetVelocities.size()];
        double[] thickness = new double[tips.length];
        double highest = this.ground.y;
        double widest = 0.0;
        for (int i = 0; i < tips.length; ++i) {
            Vec3 velocity = this.jetVelocities.get(i);
            Vec3 point = this.ground.add(velocity.scale((double)travel));
            tips[i] = new Vec3(point.x, Math.max(this.ground.y + (double)0.1f, point.y - (double)gravity), point.z);
            thickness[i] = 0.7f + 0.1f * ((float)velocity.length() - 5.5f);
            highest = Math.max(highest, tips[i].y);
            widest = Math.max(widest, Math.hypot(tips[i].x - this.ground.x, tips[i].z - this.ground.z));
        }
        double top = Math.max(Math.max(dome.y + (double)(radius * 1.2f), puff.y + (double)(puffRadius * 1.4f)), highest + (double)0.8f);
        double bottom = this.ground.y - (double)0.3f;
        double halfHeight = (top - bottom) * 0.5;
        double horizontalRadius = Math.max(Math.max((double)(radius * 1.35f), Math.hypot(puff.x - this.ground.x, puff.z - this.ground.z) + (double)(puffRadius * 1.4f)), widest + (double)0.8f);
        Vec3 boundCenter = new Vec3(this.ground.x, (top + bottom) * 0.5, this.ground.z);
        double boundRadius = Math.sqrt(halfHeight * halfHeight + horizontalRadius * horizontalRadius);
        float column = this.grounded ? 1.4f * ShahedVolume.smooth(0.6f, 1.2f, tau) * ShahedVolume.tail(tau, 0.7f) : 0.0f;
        return new FireParameters(this.ground, dome, radius, density, tau < 0.0f ? 0.0 : (double)ShahedVolume.exp(-tau / 0.28f), tau < 0.0f ? 0.0 : (double)ShahedVolume.exp(-tau / 0.03f), puff, puffRadius, puffDensity, ShahedVolume.smooth(0.0f, 0.03f, tau) * ShahedVolume.exp(-tau / 0.6f), front, height, this.grounded ? (double)ShahedVolume.surgeDensity(tau) : 0.0, width, this.grounded ? (double)(front + 2.5f * width) : 0.0, tips, jets, column, ShahedVolume.smooth(1.0f, 2.2999997f, tau), this.wind, this.seed, this.ambient, this.grounded, thickness, 0.18f + 0.3f * tau, 0.4f + 0.6f * tau, boundCenter, boundRadius);
    }

    double surgeDensity(Vec3 point, double tau) {
        if (!this.grounded || tau < 0.0 || tau >= 2.299999713897705) {
            return 0.0;
        }
        double y = point.y - this.ground.y;
        double height = ShahedVolume.surgeHeight((float)tau);
        if (y < -0.05 || y >= height * 3.5) {
            return 0.0;
        }
        double dr = (Math.hypot(point.x - this.ground.x, point.z - this.ground.z) - ShahedVolume.surgeFrontRadius(tau)) / ShahedVolume.surgeWidth(tau);
        if (dr >= 2.5) {
            return 0.0;
        }
        double nx = point.x * 0.16 + this.seed * 0.7;
        double nz = point.z * 0.16 + this.seed * 0.7;
        double ny = y * 0.3 - tau * 0.12 + this.seed * 0.7;
        double lump = ShahedVolume.noise3(nx, nz, ny) + (ShahedVolume.worley(nx, nz, ny) - 0.5) * 0.6;
        double front = Math.exp(-dr * dr) + 0.25 * (1.0 - ShahedTiming.smooth(-1.0, 0.0, dr));
        return (double)ShahedVolume.surgeDensity((float)tau) * front * Math.exp(-Math.max(y, 0.0) / (height * (0.5 + lump))) * ShahedTiming.smooth(0.4, 0.8, lump + front * 0.1);
    }

    static double noise3(double x, double y, double z) {
        return ShahedNoiseAtlas.sample(x, y, z, 0);
    }

    static double worley(double x, double y, double z) {
        return ShahedNoiseAtlas.sample(x, y, z, 1);
    }

    private static float exp(float t) {
        return (float)Math.exp(t);
    }

    private static float rise(float t, float duration) {
        return 1.0f - ShahedVolume.exp(-t / duration);
    }

    private static float tail(float t, float duration) {
        return 1.0f - ShahedVolume.smooth(2.2999997f - duration, 2.2999997f, t);
    }

    private static float smooth(float a, float b, float x) {
        float t = Math.max(0.0f, Math.min(1.0f, (x - a) / (b - a)));
        return t * t * (3.0f - 2.0f * t);
    }

    record FireParameters(Vec3 crater, Vec3 domeCenter, double domeRadius, double domeDensity, double domeFire, double domeFlash, Vec3 puffCenter, double puffRadius, double puffDensity, double puffFire, double surgeFront, double surgeHeight, double surgeDensity, double surgeWidth, double surgeBoundRadius, Vec3[] jetTips, double jetDensity, double column, double erode, Vec3 wind, double seed, double ambient, boolean grounded, double[] jetThickness, double jetRootRadius, double jetEndRadius, Vec3 boundCenter, double boundRadius) {
    }
}

