package local.killeffect;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import local.killeffect.EffectAudio;
import local.killeffect.GameCompat;
import local.killeffect.ShahedDebris;
import local.killeffect.ShahedFragment;
import local.killeffect.ShahedVisual;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

final class ShahedAudio {
    private static final Map<Long, ShahedAudio> ACTIVE = new ConcurrentHashMap<Long, ShahedAudio>();
    private final long started;
    private final Vec3 origin;
    private final float volume;
    private final List<Contact> contacts;
    private int nextContact;
    private boolean explosionPlayed;
    private final StrikeKind kind;

    private ShahedAudio(long started, Vec3 origin, float volume, List<ShahedFragment.Path> debris, StrikeKind kind) {
        this.started = started;
        this.kind = kind;
        this.origin = origin;
        this.volume = volume;
        this.contacts = volume <= 0.0f ? List.of() : ShahedFragment.contacts(debris).stream().map(c -> {
            ShahedDebris.Contact hit = c.hit();
            return new Contact(hit.time(), c.piece(), origin.add(hit.point()), (float)Math.clamp(hit.speed() / 12.0, 0.0, 1.0));
        }).toList();
    }

    static void start(Vec3 origin, Vec3 camera, List<ShahedFragment.Path> debris, long started, boolean fromLeft, StrikeKind kind) {
        ShahedAudio sound = new ShahedAudio(started, origin, KarasConfig.volumeGain(), debris, kind);
        ACTIVE.put(started, sound);
        float gain = 0.35f + 0.65f * EffectAudio.distanceGain(camera, origin, 16.0, 90.0);
        SoundEvent recording = GameCompat.customSound(switch (kind) {
            case BALLISTIC -> "kill.ballistic";
            case FPV -> "kill.fpv";
            case KARAS -> "kill.karas";
            case SHARK -> "kill.shark";
            case VAN -> "kill.tck";
            default -> fromLeft ? "kill.shahed_left" : "kill.shahed_right";
        });
        EffectAudio.playUi(recording, sound.volume * gain * (float)KarasConfig.volumeApproach / 100.0f);
    }

    static void tick(ClientLevel level, ShahedVisual visual, long now) {
        ShahedAudio sound = ACTIVE.get(visual.startedAtNanos());
        if (sound == null) {
            return;
        }
        double tau = (double)(sound.kind.warp(now - sound.started) - 1900000000L) * 1.0E-9;
        if (sound.kind.cold) {
            // water effects carry their splashes in the recording itself
            if (tau >= 9.0) {
                ACTIVE.remove(sound.started, sound);
            }
            return;
        }
        if (tau >= 0.0 && !sound.explosionPlayed && sound.volume <= 0.0f) {
            sound.explosionPlayed = true;
        }
        if (tau >= 0.0 && !sound.explosionPlayed) {
            sound.explosionPlayed = true;
            Vec3 impact = visual.origin().add(visual.flight().impactPoint());
            level.playLocalSound(impact.x, impact.y, impact.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.MASTER, sound.kind.explosionVolume * sound.volume * (float)KarasConfig.volumeBlast / 100.0f, sound.kind == StrikeKind.BALLISTIC ? 0.62f : (sound.kind == StrikeKind.FPV ? 1.25f : 1.0f), false);
        }
        Random random = new Random(sound.started);
        while (sound.nextContact < sound.contacts.size() && sound.contacts.get((int)sound.nextContact).time <= tau) {
            boolean small;
            Contact c = sound.contacts.get(sound.nextContact++);
            if (!KarasConfig.debrisSounds) continue;
            boolean tail = c.piece == 3;
            boolean bl = small = c.piece >= 4;
            SoundEvent event = tail ? SoundEvents.ZOMBIE_ATTACK_IRON_DOOR : (small ? SoundEvents.CHAIN_FALL : SoundEvents.METAL_FALL);
            float gain = (tail || small ? 0.35f : 0.7f) * (0.3f + 0.7f * c.strength);
            float pitch = tail ? 0.6f : (small ? 1.3f + 0.3f * random.nextFloat() : 0.8f + 0.2f * random.nextFloat());
            level.playLocalSound(c.position.x, c.position.y, c.position.z, event, SoundSource.PLAYERS, sound.volume * gain, pitch, false);
        }
        if (tau >= 9.0) {
            ACTIVE.remove(sound.started, sound);
        }
    }

    static void forget(long startedAt) {
        ACTIVE.remove(startedAt);
    }

    static void clear() {
        ACTIVE.clear();
    }

    private record Contact(double time, int piece, Vec3 position, float strength) {
    }
}

