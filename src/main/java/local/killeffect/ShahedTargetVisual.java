package local.killeffect;

import com.mojang.blaze3d.vertex.PoseStack;
import local.killeffect.EffectRenderContext;
import local.killeffect.EntitySnapshot;
import local.killeffect.ShahedFlight;
import local.killeffect.ShahedTargetPose;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

record ShahedTargetVisual(EntitySnapshot snapshot, Vec3 initialFeet, Vec3 retreat, float eyeHeight, double approachYaw, float bodyYaw, float headYaw, float headPitch, float stride, ShahedFlight flight) {
    static ShahedTargetVisual create(EntitySnapshot snapshot, Vec3 initialFeet, ShahedFlight flight, float eyeHeight) {
        LivingEntityRenderState state = snapshot.state();
        state.pose = Pose.STANDING;
        state.isAutoSpinAttack = false;
        if (state instanceof HumanoidRenderState humanoid) {
            humanoid.isCrouching = false;
            humanoid.isFallFlying = false;
            humanoid.isVisuallySwimming = false;
            humanoid.swimAmount = 0.0f;
            humanoid.isPassenger = false;
        }
        double approachYaw = ShahedTargetPose.yawOf(flight.approachStart().subtract(initialFeet), state.bodyRot);
        return new ShahedTargetVisual(snapshot, initialFeet, flight.kind() == StrikeKind.VAN ? Vec3.ZERO : flight.retreatDirection(), eyeHeight, approachYaw, state.bodyRot, state.yRot, state.xRot, state.walkAnimationPos, flight);
    }

    private static float wrapDegrees(float angle) {
        return angle - 360.0f * (float)Math.floor((double)((angle + 180.0f) / 360.0f));
    }

    void submit(EffectRenderContext context, Vec3 offset, ShahedFlight.Frame aircraft, long elapsedNanos) {
        if (!ShahedTargetPose.visible(elapsedNanos)) {
            return;
        }
        ShahedTargetPose pose = this.poseAt(aircraft, elapsedNanos);
        if (this.flight.kind() == StrikeKind.VAN) {
            double dragged = VanScene.dragged(VanScene.share(elapsedNanos));
            if (dragged > 0.0) {
                // held by both arms and walked to the open door, then up the step and inside
                Vec3 toVictim = VanScene.towardsVictim(this.flight);
                Vec3 inside = VanScene.doorStep(this.flight).subtract(toVictim.scale(0.55)).add(0.0, 0.38 * ShahedTiming.smooth(0.55, 1.0, dragged), 0.0);
                Vec3 feet = pose.feet().lerp(inside, dragged);
                float yaw = (float)ShahedTargetPose.yawOf(toVictim.scale(-1.0), (double)pose.bodyYaw());
                float turned = pose.bodyYaw() + (float)dragged * ShahedTargetVisual.wrapDegrees(yaw - pose.bodyYaw());
                this.submitAt(context, offset, feet, turned, 0.0f, 12.0f * (float)dragged, pose.stride() + (float)(dragged * 9.0), dragged < 1.0 ? 0.9f : 0.0f);
                return;
            }
        }
        this.submitAt(context, offset, pose.feet(), pose.bodyYaw(), pose.headYaw(), pose.headPitch(), pose.stride(), this.flight.kind() == StrikeKind.VAN ? 0.0f : pose.walkAmount());
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void submitAt(EffectRenderContext context, Vec3 offset, Vec3 feet, float bodyYaw, float headYaw, float headPitch, float stride, float walkAmount) {
        LivingEntityRenderState state = this.snapshot.state();
        state.bodyRot = bodyYaw;
        state.yRot = headYaw;
        state.xRot = headPitch;
        state.walkAnimationPos = stride;
        state.walkAnimationSpeed = walkAmount;
        PoseStack poses = context.poseStack();
        feet = offset.add(feet);
        poses.pushPose();
        try {
            poses.translate(feet.x, feet.y, feet.z);
            context.submitEntity(this.snapshot);
        } finally {
            poses.popPose();
        }
    }

    ShahedTargetPose poseAt(ShahedFlight.Frame aircraft, long elapsedNanos) {
        return ShahedTargetPose.sample(elapsedNanos, aircraft.position(), this.initialFeet, this.retreat, this.eyeHeight, this.approachYaw, this.bodyYaw, this.headYaw, this.headPitch, this.stride);
    }
}

