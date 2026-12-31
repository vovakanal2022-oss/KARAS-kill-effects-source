package local.killeffect;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

final class EffectAudio {
    private EffectAudio() {
    }

    static float distanceGain(Vec3 camera, Vec3 origin, double near, double far) {
        return (float)Math.clamp(1.0 - (camera.distanceTo(origin) - near) / (far - near), 0.0, 1.0);
    }

    static void playUi(SoundEvent event, float gain) {
        if (gain > 0.0f) {
            Minecraft.getInstance().getSoundManager().play((SoundInstance)SimpleSoundInstance.forUI((SoundEvent)event, (float)gain));
        }
    }
}

