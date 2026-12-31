package local.killeffect;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import local.killeffect.EntitySnapshot;
import local.killeffect.GameCompat;
import local.killeffect.ShahedAudio;
import local.killeffect.ShahedBlast;
import local.killeffect.ShahedDebrisTerrain;
import local.killeffect.ShahedFlight;
import local.killeffect.ShahedFragment;
import local.killeffect.ShahedGround;
import local.killeffect.ShahedSurface;
import local.killeffect.ShahedTargetVisual;
import local.killeffect.ShahedVisual;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

final class ShahedFactory {
    private ShahedFactory() {
    }

    static ShahedVisual create(ClientLevel level, LivingEntity target, long startedAt, StrikeKind kind) {
        Vec3 feet = target.position();
        ShahedSurface surface = ShahedSurface.find(level, (Entity)target, feet, target.onGround());
        Vec3 origin = surface.origin();
        Vec3 camera = GameCompat.camera(Minecraft.getInstance());
        double phase = ThreadLocalRandom.current().nextDouble() * Math.PI * 2.0;
        boolean fromLeft = ThreadLocalRandom.current().nextBoolean();
        ShahedFlight flight = new ShahedFlight(camera.subtract(origin), target.getBbHeight(), fromLeft, kind);
        double blastScale = kind.blastScale * KarasConfig.blastFactor();
        EntitySnapshot model = KarasConfig.victimReplay ? ShahedFactory.captureTarget(target) : null;
        ShahedTargetVisual targetVisual = model == null ? null : ShahedTargetVisual.create(model, feet.subtract(origin), flight, target.getEyeHeight());
        ShahedGround ground = KarasConfig.groundScorch && !kind.cold ? ShahedGround.capture(level, surface, phase / (Math.PI * 2), blastScale) : ShahedGround.EMPTY;
        ShahedDebrisTerrain terrain = new ShahedDebrisTerrain(level, origin);
        ShahedFlight.Frame impact = flight.frame(1900000000L, phase);
        List<ShahedFragment.Path> debris = ShahedFragment.split(impact, phase, terrain, kind);
        Vec3 retreat = flight.retreatDirection();
        boolean grounded = surface.block() != null;
        BlockPos lightPos = BlockPos.containing((Position)origin);
        double ambient = 0.65 + 0.35 * (double)GameCompat.skyLight(level, lightPos) / 15.0;
        ShahedBlast blast = ShahedBlast.create(flight.impactPoint(), phase, ambient, grounded, debris, Math.atan2(retreat.z, retreat.x), blastScale);
        ShahedVisual visual = new ShahedVisual(origin, flight, startedAt, phase, false, ambient, ground, targetVisual, debris, blast, kind);
        ShahedAudio.start(origin, camera, debris, startedAt, fromLeft, kind);
        return visual;
    }

    private static EntitySnapshot captureTarget(LivingEntity target) {
        if (target.isInvisible()) {
            return null;
        }
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        EntityRenderState entityRenderState = dispatcher.extractEntity((Entity)target, 1.0f);
        if (!(entityRenderState instanceof LivingEntityRenderState)) {
            return null;
        }
        LivingEntityRenderState state = (LivingEntityRenderState)entityRenderState;
        state.deathTime = 0.0f;
        state.walkAnimationSpeed = 0.0f;
        state.hasRedOverlay = false;
        state.displayFireAnimation = false;
        state.nameTag = null;
        if (state.pose == Pose.DYING) {
            state.pose = Pose.STANDING;
        }
        state.leashStates = null;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof HumanoidRenderState humanoid) {
            humanoid.isCrouching = false;
            humanoid.isFallFlying = false;
            humanoid.isVisuallySwimming = false;
            humanoid.swimAmount = 0.0f;
            humanoid.isPassenger = false;
        }
        return new EntitySnapshot(state, dispatcher.getRenderer((EntityRenderState)state), dispatcher.getPackedLightCoords((Entity)target, 1.0f));
    }
}

