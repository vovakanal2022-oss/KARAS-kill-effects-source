package local.killeffect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import local.killeffect.EffectRenderContext;
import local.killeffect.GameCompat;
import local.killeffect.ShahedDebris;
import local.killeffect.ShahedFragment;
import local.killeffect.ShahedTiming;
import local.killeffect.ShahedVisual;
import local.killeffect.ShahedVolume;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

final class ShahedBlast {
    static final double DURATION = 2.3000000000000003;
    static final String ATLAS = Karas.ID + ":textures/effect/shahed_blast.png";
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final Comparator<Card> BACK_TO_FRONT = Comparator.comparingDouble(Card::distance).reversed();
    private final List<Puff> puffs;
    private final List<Puff> groundJets;
    private final List<Puff> contactSparks;
    private final List<Smoke> smoke;
    private final ShahedVolume centralVolume;
    private final Vec3 wind;
    private final double ambient;
    private final boolean grounded;
    private final double scale;

    private ShahedBlast(List<Puff> puffs, List<Puff> groundJets, List<Puff> contactSparks, List<Smoke> smoke, ShahedVolume centralVolume, Vec3 wind, double ambient, boolean grounded, double scale) {
        this.puffs = List.copyOf(puffs);
        this.groundJets = List.copyOf(groundJets);
        this.contactSparks = List.copyOf(contactSparks);
        this.smoke = List.copyOf(smoke);
        this.centralVolume = centralVolume;
        this.wind = wind;
        this.ambient = ambient;
        this.grounded = grounded;
        this.scale = scale;
    }

    static ShahedBlast create(Vec3 realHit, double phase, double ambient, boolean grounded, List<ShahedFragment.Path> debris, double heading, double scale) {
        Vec3 hit = scale == 1.0 ? realHit : realHit.scale(1.0 / scale);
        Vec3 direction;
        int i;
        Random rng = new Random(Double.doubleToLongBits(phase));
        Random rigRandom = new Random(Double.doubleToLongBits(phase));
        ArrayList<Puff> puffs = new ArrayList<Puff>(96);
        Vec3 base = grounded ? Vec3.ZERO : hit.add(0.0, -0.65, 0.0);
        List<Puff> groundJets = ShahedBlast.groundJets(heading, rigRandom, grounded);
        double windAngle = heading + (double)((float)(rigRandom.nextBoolean() ? 1 : -1) * (0.9f + 0.6f * rigRandom.nextFloat()));
        Vec3 drift = ShahedBlast.radial(windAngle).scale((double)(0.45f + 0.3f * rigRandom.nextFloat()));
        puffs.add(new Puff(3, 0, hit, Vec3.ZERO, 0.0, 0.0, 0.0, 0.15, 0.18, 1.68, 0.9, 0.96, 0.0, 0.0));
        puffs.add(new Puff(1, 0, hit, new Vec3(0.0, 0.7, 0.0), 2.1, 0.0, 0.0, 0.44, 0.25, 1.56, 0.88, 0.96, -0.2, 0.5));
        for (i = 0; i < 9; ++i) {
            direction = ShahedBlast.radial(phase + (double)i * (Math.PI * 2) / 9.0 + ShahedBlast.signed(rng, 0.21));
            Vec3 center = base.add(direction.scale(0.18)).add(0.0, 0.38 + rng.nextDouble() * 0.38, 0.0);
            double delay = 0.018 + rng.nextDouble() * 0.056;
            Vec3 travel = direction.scale(4.2 + rng.nextDouble() * 2.4).add(0.0, 0.8 + rng.nextDouble() * 1.8, 0.0);
            puffs.add(new Puff(0, i % 4, center, travel, 3.3, 0.0, delay, 1.25 + rng.nextDouble() * 0.75, 0.25, 0.95 + rng.nextDouble() * 0.55, 0.82, 0.62, ShahedBlast.signed(rng, 0.64), ShahedBlast.signed(rng, 0.84)));
            if (i % 2 != 0) continue;
            puffs.add(new Puff(1, 1 + i / 2 % 3, center.add(0.0, 0.28, 0.0), travel.scale(0.65), 3.1, 0.0, delay + 0.02, 0.44 + rng.nextDouble() * 0.4, 0.2, 0.78 + rng.nextDouble() * 0.46, 0.95, 0.78, ShahedBlast.signed(rng, 0.58), ShahedBlast.signed(rng, 0.72)));
        }
        for (i = 0; i < 24; ++i) {
            direction = ShahedBlast.radial(rng.nextDouble() * (Math.PI * 2));
            Vec3 speed = direction.scale(2.5 + rng.nextDouble() * 5.5).add(0.0, 1.2 + rng.nextDouble() * 4.3, 0.0);
            puffs.add(new Puff(3, 1, hit.add(direction.scale(0.18)), speed, 0.68, 6.9, rng.nextDouble() * 0.21, 0.42 + rng.nextDouble() * 0.48, 0.033, 0.022 + rng.nextDouble() * 0.04, 2.4, 0.85, ShahedBlast.signed(rng, 1.25), ShahedBlast.signed(rng, 2.2)));
        }
        ArrayList<Smoke> smoke = new ArrayList<Smoke>();
        if (grounded) {
            for (int i2 = 0; i2 < 24; ++i2) {
                Vec3 basePoint = ShahedBlast.radial(phase + (double)i2 * 2.4).scale(0.08 + rng.nextDouble() * 0.14).add(0.0, 0.14, 0.0);
                smoke.add(new Smoke(i2 % 4, basePoint, 0.55 + (double)i2 * 0.32 + rng.nextDouble() * 0.07, 2.9 + rng.nextDouble() * 0.85, 0.73 + rng.nextDouble() * 0.29, 0.92 + rng.nextDouble() * 0.26, 0.43 + rng.nextDouble() * 0.15, phase + (double)i2 * 2.4, true));
            }
        }
        for (ShahedFragment.Path piece : debris) {
            double start;
            ShahedDebris.Pose pose;
            ShahedDebris.Track track;
            ShahedDebris.Contact contact;
            if (piece.piece() >= 4 || (contact = (track = piece.track()).firstContact()) == null) continue;
            for (double delay = start = contact.time() + 0.1 + 0.15 * (double)piece.piece(); delay < 6.9 && (pose = track.at(delay)) != null; delay += 0.63 + rng.nextDouble() * 0.31) {
                smoke.add(new Smoke(rng.nextInt(4), pose.center().add(0.0, 0.19, 0.0), delay, 1.9 + rng.nextDouble() * 0.72, 0.44 + rng.nextDouble() * 0.21, 0.56 + rng.nextDouble() * 0.19, 0.27 + rng.nextDouble() * 0.16, rng.nextDouble() * (Math.PI * 2), false));
            }
        }
        List<Vec3> jetTips = groundJets.stream().map(jet -> jet.velocity).toList();
        ShahedVolume volume = new ShahedVolume(base, phase / (Math.PI * 2), ambient, grounded, drift, jetTips);
        return new ShahedBlast(puffs, groundJets, ShahedBlast.contactSparks(debris, rng), smoke, volume, drift, ambient, grounded, scale);
    }

    private static List<Puff> groundJets(double phase, Random rng, boolean grounded) {
        if (!grounded) {
            return List.of();
        }
        ArrayList<Puff> jets = new ArrayList<Puff>(8);
        for (int i = 0; i < 8; ++i) {
            double angle = phase + (double)((((float)i + 0.5f) * 0.125f - 0.5f) * 3.8f) + (double)((rng.nextFloat() - 0.5f) * 0.35f);
            double elevation = 0.55f + rng.nextFloat() * 0.65f;
            double speed = 5.5f + rng.nextFloat() * 3.0f;
            double strength = (speed - 5.5) / 3.0;
            Vec3 center = Vec3.ZERO;
            Vec3 velocity = ShahedBlast.radial(angle).scale(Math.cos(elevation) * speed).add(0.0, Math.sin(elevation) * speed, 0.0);
            jets.add(new Puff(0, i % 4, center, velocity, 0.74, 8.5, 0.012 + 0.045 * rng.nextDouble(), 0.82 + 0.24 * strength, 0.12, 0.34 + 0.14 * strength, 2.8, 0.42 + 0.14 * strength, angle, ShahedBlast.signed(rng, 0.2)));
        }
        return jets;
    }

    int groundJetCount() {
        return this.groundJets.size();
    }

    /** Fire parameters in the blast's own unit space; the shader scales them by {@link #scale()}. */
    ShahedVolume.FireParameters fireParameters(Vec3 cameraLocal, double tau) {
        return this.centralVolume.fireParameters(this.scale == 1.0 ? cameraLocal : cameraLocal.scale(1.0 / this.scale), tau);
    }

    double scale() {
        return this.scale;
    }

    private static List<Puff> contactSparks(List<ShahedFragment.Path> debris, Random rng) {
        ArrayList<Puff> sparks = new ArrayList<Puff>();
        for (ShahedFragment.Contact contact : ShahedFragment.contacts(debris)) {
            ShahedDebris.Contact hit = contact.hit();
            double strength = Math.clamp(hit.speed() / 12.0, 0.0, 1.0);
            int count = contact.piece() >= 4 ? 2 : 4;
            for (int i = 0; i < count; ++i) {
                Vec3 direction = ShahedBlast.radial(rng.nextDouble() * (Math.PI * 2));
                Vec3 travel = direction.scale(0.4 + strength * rng.nextDouble()).add(0.0, 0.85 + strength * 1.5, 0.0);
                sparks.add(new Puff(3, 1, hit.point().add(0.0, 0.035, 0.0), travel, 0.8, 5.0, hit.time(), 0.14 + rng.nextDouble() * 0.13, 0.035, 0.016, 1.8, 0.4 + 0.5 * strength, ShahedBlast.signed(rng, 1.0), ShahedBlast.signed(rng, 4.0)));
            }
        }
        return sparks;
    }

    void submit(EffectRenderContext context, Vec3 cameraLocal, double tau) {
        List<Card> cards = this.rendererCards(cameraLocal, tau, true);
        if (!cards.isEmpty()) {
            context.submitTexture(ATLAS, (pose, out) -> {
                for (Card card : cards) {
                    card.draw((PoseStack.Pose)pose, (VertexConsumer)out);
                }
            });
        }
    }

    List<Card> rendererCards(Vec3 cameraLocal, double tau, boolean centralAccents) {
        if (tau < 0.0 || tau >= 9.0) {
            return List.of();
        }
        double scale = this.scale;
        Vec3 unitCamera = scale == 1.0 ? cameraLocal : cameraLocal.scale(1.0 / scale);
        ArrayList<Card> cards = new ArrayList<Card>(tau < 2.3000000000000003 ? this.puffs.size() + 96 : 32);
        if (centralAccents && tau < 2.3000000000000003) {
            double opacity = 1.0 - ShahedTiming.smooth(2.04, 2.3000000000000003, tau);
            this.addPuffCards(cards, this.puffs, unitCamera, tau, opacity, this.grounded);
            if (KarasConfig.smoke) {
                this.addLegacyVolumeCards(cards, unitCamera, tau);
            }
        }
        if (KarasConfig.smoke) {
            this.addSmokeCards(cards, unitCamera, tau, true);
        }
        if (scale != 1.0) {
            for (int i = 0; i < cards.size(); ++i) {
                Card card = cards.get(i);
                cards.set(i, new Card(card.polygon, card.face, card.color, card.distance * scale, scale));
            }
        }
        this.addPuffCards(cards, this.contactSparks, cameraLocal, tau, ShahedTiming.smokeFade(tau), false);
        if (KarasConfig.smoke) {
            this.addSmokeCards(cards, cameraLocal, tau, false);
        }
        cards.sort(BACK_TO_FRONT);
        return cards;
    }

    private void addLegacyVolumeCards(List<Card> cards, Vec3 cameraLocal, double tau) {
        ShahedVolume.FireParameters p = this.centralVolume.fireParameters(cameraLocal, tau);
        double hot = Math.max(p.domeFire(), p.puffFire());
        double fireAlpha = Math.clamp(0.16 + 0.14 * hot, 0.0, 0.46);
        double smokeAlpha = Math.clamp(0.06 + 0.12 * (p.domeDensity() + p.puffDensity()), 0.0, 0.34);
        this.addVolumeBlob(cards, cameraLocal, p.domeCenter(), p.domeRadius(), p.domeDensity(), hot > 0.16 ? 1 : 0, fireAlpha, 10, 0.44, true, tau * 0.8);
        this.addVolumeBlob(cards, cameraLocal, p.puffCenter(), p.puffRadius(), p.puffDensity(), p.puffFire() > 0.08 ? 1 : 2, smokeAlpha, 8, 0.52, false, tau * -0.6);
        if (p.grounded()) {
            this.addDustCurtain(cards, cameraLocal, p, tau);
            this.addJetCards(cards, cameraLocal, p, tau);
        }
        if (p.column() > 0.01) {
            this.addColumnCards(cards, cameraLocal, p, tau);
        }
    }

    private void addVolumeBlob(List<Card> cards, Vec3 cameraLocal, Vec3 center, double radius, double density, int row, double opacity, int count, double spread, boolean clipAtGround, double spin) {
        if (density <= 0.001 || radius <= 0.001) {
            return;
        }
        double strength = Math.clamp(density * opacity, 0.0, 0.62);
        for (int i = 0; i < count; ++i) {
            double angle = Math.PI * 2 * (double)i / (double)count + spin;
            double ring = 0.22 + 0.58 * ((double)(i % 3) / 2.0);
            Vec3 point = center.add(new Vec3(Math.cos(angle) * radius * spread * ring, ((double)(i % 4) - 1.5) * radius * 0.16, Math.sin(angle) * radius * spread * ring));
            Vec3 eye = cameraLocal.subtract(point);
            double distance = eye.length();
            if (distance < 1.0E-4) continue;
            double alpha = strength * (0.72 + 0.28 * (1.0 - (double)(i % 4) / 4.0));
            ShahedBlast.addCard(cards, row, (i * 3 + row) % 4, point, eye.scale(1.0 / distance), distance, radius * (0.52 + 0.18 * (double)(i % 3)), 0.82 + 0.24 * (double)(i % 2), angle, ShahedVisual.channel(alpha) << 24 | ShahedVisual.rgb(1.0, 1.0, 1.0), clipAtGround);
        }
    }

    private void addDustCurtain(List<Card> cards, Vec3 cameraLocal, ShahedVolume.FireParameters p, double tau) {
        double density = p.surgeDensity();
        if (density <= 0.001) {
            return;
        }
        int count = 18;
        double radius = Math.max(0.4, p.surgeFront());
        for (int i = 0; i < count; ++i) {
            double angle = Math.PI * 2 * (double)i / (double)count + p.seed() * 2.1;
            double r = radius + (double)(i % 3 - 1) * p.surgeWidth() * 0.35;
            Vec3 point = p.crater().add(new Vec3(Math.cos(angle) * r, p.surgeHeight() * (0.18 + (double)(i % 4) * 0.16), Math.sin(angle) * r));
            Vec3 eye = cameraLocal.subtract(point);
            double distance = eye.length();
            if (distance < 1.0E-4) continue;
            int alpha = ShahedVisual.channel(Math.clamp(density * 0.18, 0.0, 0.28));
            ShahedBlast.addCard(cards, (i & 1) == 0 ? 0 : 2, i * 5 % 4, point, eye.scale(1.0 / distance), distance, 0.48 + p.surgeWidth() * 0.38, 0.72 + (double)(i & 1) * 0.2, angle + tau, alpha << 24 | ShahedVisual.rgb(0.9, 0.84, 0.72), true);
        }
    }

    private void addJetCards(List<Card> cards, Vec3 cameraLocal, ShahedVolume.FireParameters p, double tau) {
        if (p.jetDensity() <= 0.001) {
            return;
        }
        for (int i = 0; i < p.jetTips().length; ++i) {
            Vec3 end;
            Vec3 start = p.crater();
            Vec3 point = start.lerp(end = p.jetTips()[i], 0.52);
            Vec3 eye = cameraLocal.subtract(point);
            double distance = eye.length();
            if (distance < 1.0E-4) continue;
            double length = start.distanceTo(end);
            int alpha = ShahedVisual.channel(Math.clamp(p.jetDensity() * 0.11, 0.0, 0.3));
            ShahedBlast.addCard(cards, (i & 1) == 0 ? 0 : 1, i % 4, point, eye.scale(1.0 / distance), distance, Math.max(0.18, length * 0.22), 2.8, tau * 2.0 + (double)i, alpha << 24 | ShahedVisual.rgb(1.0, 0.86, 0.65), false);
        }
    }

    private void addColumnCards(List<Card> cards, Vec3 cameraLocal, ShahedVolume.FireParameters p, double tau) {
        int count = 7;
        for (int i = 0; i < count; ++i) {
            double y = p.crater().y + p.surgeHeight() * 0.45 + (double)i * 0.42;
            Vec3 point = p.crater().add(p.wind().scale(y - p.crater().y).scale(0.55)).add(0.0, y - p.crater().y, 0.0);
            Vec3 eye = cameraLocal.subtract(point);
            double distance = eye.length();
            if (distance < 1.0E-4) continue;
            int alpha = ShahedVisual.channel(Math.clamp(p.column() * 0.12, 0.0, 0.2) * (1.0 - (double)i / 10.0));
            ShahedBlast.addCard(cards, 2, (i + 1) % 4, point, eye.scale(1.0 / distance), distance, 0.42 + (double)i * 0.055, 1.5, tau + (double)i * 0.7, alpha << 24 | ShahedVisual.rgb(0.62, 0.62, 0.58), false);
        }
    }

    private void addPuffCards(List<Card> cards, List<Puff> effects, Vec3 cameraLocal, double tau, double opacity, boolean clipAtGround) {
        for (Puff puff : effects) {
            double fade;
            double appear;
            double near;
            int alpha;
            Vec3 eye;
            double distance;
            double age = tau - puff.delay;
            if (age < 0.0 || age >= puff.life) continue;
            double t = age / puff.life;
            double travel = puff.drag == 0.0 ? age : -Math.expm1(-puff.drag * age) / puff.drag;
            Vec3 center = puff.center.add(puff.velocity.scale(travel)).add(0.0, -0.5 * puff.gravity * age * age, 0.0);
            if (clipAtGround && center.y < 0.0 || (distance = (eye = cameraLocal.subtract(center)).length()) < 1.0E-4 || (alpha = ShahedVisual.channel(puff.opacity * (near = ShahedTiming.smooth(0.35, puff.row == 3 && puff.col == 0 ? 2.0 : 1.25, distance)) * (appear = puff.row == 3 && puff.col == 0 ? 1.0 : ShahedTiming.smooth(0.0, 0.075, age)) * (fade = 1.0 - ShahedTiming.smooth(puff.row == 3 ? 0.18 : 0.22, 1.0, t)) * opacity)) <= 1) continue;
            double radius = puff.from + (puff.to - puff.from) * Math.pow(t, 0.48);
            double brightness = puff.row == 1 || puff.row == 3 ? 1.0 : 0.49 + 0.51 * this.ambient;
            int rgb = ShahedVisual.rgb(brightness, brightness, brightness);
            ShahedBlast.addCard(cards, puff.row, puff.col, center, eye.scale(1.0 / distance), distance, radius, puff.aspect, puff.roll + puff.spin * age, alpha << 24 | rgb, clipAtGround);
        }
    }

    private void addSmokeCards(List<Card> cards, Vec3 cameraLocal, double tau, boolean craterPass) {
        double sceneOpacity = ShahedTiming.smokeFade(tau);
        for (Smoke wisp : this.smoke) {
            double lifeOpacity;
            double age = tau - wisp.delay;
            if (wisp.crater != craterPass || age <= 0.0 || age >= wisp.life) continue;
            double t = age / wisp.life;
            double rise = age * wisp.speed * (1.0 - 0.24 * t);
            double curl = wisp.swirl + age * 0.95;
            Vec3 center = wisp.base.add(this.wind.scale(0.8 * rise)).add(ShahedBlast.radial(curl).scale(0.15 * rise)).add(0.0, rise, 0.0);
            Vec3 eye = cameraLocal.subtract(center);
            double distance = eye.length();
            double near = ShahedTiming.smooth(0.35, 1.25, distance);
            int alpha = ShahedVisual.channel(wisp.opacity * near * (lifeOpacity = ShahedTiming.smooth(0.0, 0.32, age) * (1.0 - ShahedTiming.smooth(0.32, 1.0, t))) * sceneOpacity);
            if (alpha <= 1) continue;
            double radius = (0.25 + 0.14 * rise + 0.17 * Math.sqrt(t)) * wisp.width;
            double shade = (0.58 + 0.42 * this.ambient) * (0.87 + 0.13 * t);
            int color = alpha << 24 | ShahedVisual.rgb(shade, shade, shade);
            ShahedBlast.addCard(cards, 2, wisp.tile, center, eye.scale(1.0 / distance), distance, radius, wisp.crater ? 1.45 : 1.2, 0.46 * Math.sin(curl), color, wisp.crater);
        }
    }

    private static void addCard(List<Card> cards, int row, int col, Vec3 center, Vec3 face, double distance, double radius, double aspect, double roll, int color, boolean clipAtGround) {
        Vec3 right = UP.cross(face).normalize();
        if (right.lengthSqr() < 1.0E-6) {
            right = new Vec3(1.0, 0.0, 0.0);
        }
        Vec3 up = face.cross(right).normalize();
        double sin = Math.sin(roll);
        double cos = Math.cos(roll);
        Vec3 r = right.scale(cos * radius).add(up.scale(sin * radius));
        Vec3 u = up.scale(cos * radius * aspect).subtract(right.scale(sin * radius * aspect));
        float x = (float)col * 0.25f + 0.001953125f;
        float y = (float)row * 0.25f + 0.001953125f;
        float size = 0.24609375f;
        Vertex[] quad = new Vertex[]{new Vertex(center.subtract(r).subtract(u), x, y + size), new Vertex(center.add(r).subtract(u), x + size, y + size), new Vertex(center.add(r).add(u), x + size, y), new Vertex(center.subtract(r).add(u), x, y)};
        List<Vertex> polygon = clipAtGround ? ShahedBlast.clip(quad) : List.of(quad);
        List<Vertex> list = polygon;
        if (polygon.size() >= 3) {
            cards.add(new Card(polygon, face, color, distance, 1.0));
        }
    }

    private static List<Vertex> clip(Vertex[] quad) {
        double floor = 0.025;
        ArrayList<Vertex> result = new ArrayList<Vertex>(5);
        Vertex from = quad[3];
        for (Vertex to : quad) {
            boolean a = from.pos.y >= floor;
            boolean b = to.pos.y >= floor;
            boolean bl = b;
            if (a != b) {
                double t = (floor - from.pos.y) / (to.pos.y - from.pos.y);
                result.add(new Vertex(from.pos.lerp(to.pos, t), (float)((double)from.u + (double)(to.u - from.u) * t), (float)((double)from.v + (double)(to.v - from.v) * t)));
            }
            if (b) {
                result.add(to);
            }
            from = to;
        }
        return result;
    }

    private static Vec3 radial(double angle) {
        return new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
    }

    private static double signed(Random rng, double amount) {
        return (rng.nextDouble() * 2.0 - 1.0) * amount;
    }

    private record Puff(int row, int col, Vec3 center, Vec3 velocity, double drag, double gravity, double delay, double life, double from, double to, double aspect, double opacity, double roll, double spin) {
    }

    private record Smoke(int tile, Vec3 base, double delay, double life, double speed, double width, double opacity, double swirl, boolean crater) {
    }

    record Vertex(Vec3 pos, float u, float v) {
    }

    record Card(List<Vertex> polygon, Vec3 face, int color, double distance, double scale) {
        void draw(PoseStack.Pose pose, VertexConsumer out) {
            if (this.polygon.size() == 4) {
                for (Vertex v : this.polygon) {
                    this.vertex(pose, out, v);
                }
            } else {
                for (int i = 1; i < this.polygon.size() - 1; ++i) {
                    this.vertex(pose, out, this.polygon.getFirst());
                    this.vertex(pose, out, this.polygon.get(i));
                    this.vertex(pose, out, this.polygon.get(i + 1));
                    this.vertex(pose, out, this.polygon.get(i + 1));
                }
            }
        }

        private void vertex(PoseStack.Pose pose, VertexConsumer out, Vertex v) {
            out.addVertex(pose, (float)(v.pos.x * this.scale), (float)(v.pos.y * this.scale), (float)(v.pos.z * this.scale)).setColor(this.color).setUv(v.u, v.v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, (float)this.face.x, (float)this.face.y, (float)this.face.z);
        }
    }
}

