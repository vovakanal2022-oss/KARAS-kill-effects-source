package local.killeffect;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTerrainRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class KillEffectRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger((String)Karas.ID);
    private static final RenderPipeline PIPELINE = RenderPipelines.register((RenderPipeline)RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[]{RenderPipelines.DEBUG_FILLED_SNIPPET}).withLocation(Identifier.fromNamespaceAndPath((String)Karas.ID, (String)"pipeline/kill_effect")).build());
    private static final StagedVertexBuffer BUFFER = new StagedVertexBuffer(() -> "KARAS kill effect", 4194304);
    private static final Vector4f WHITE = new Vector4f(1.0f, 1.0f, 1.0f, 1.0f);
    private static final Vector3f ZERO = new Vector3f();
    private static final Matrix4f TEXTURE = new Matrix4f();
    private static final CopyOnWriteArrayList<ShahedVisual> activeShaheds = new CopyOnWriteArrayList<ShahedVisual>();
    private static StagedVertexBuffer.Draw draw;
    private static final Matrix4f inverseViewProjection = new Matrix4f();
    private static Vec3 frameCamera = Vec3.ZERO;
    private static boolean renderFailureLogged;
    private static final Vector3f FORWARD = new Vector3f();
    private static boolean hasForward;
    private static long lastFrameNanos;
    private static double frameMillis = 16.0;
    private static double modMillis;
    private static volatile float autoDetail = 1.0f;
    private static int drawnLastFrame;

    private KillEffectRenderer() {
    }

    public static void register() {
        ShahedGpuFireRenderer.register();
        LevelRenderEvents.BEFORE_RENDER_PASS.register(KillEffectRenderer::prepare);
        LevelRenderEvents.COLLECT_SUBMITS.register(KillEffectRenderer::submitShahedTarget);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!activeShaheds.isEmpty()) {
                ShahedGpuFireRenderer.prepareResources();
            }
        });
        LevelRenderEvents.END_MAIN.register(ignored -> {
            BUFFER.endFrame();
            ShahedGpuFireRenderer.endFrame();
        });
        KillEffectRenderer.warmUp();
    }

    /**
     * Builds the models and the noise volume and runs the debris simulation once on a background
     * thread, so the first kill does not pay for class loading and cold code.
     */
    private static void warmUp() {
        Thread thread = new Thread(() -> {
            try {
                ShahedNoiseAtlas.data();
                for (StrikeKind kind : StrikeKind.values()) {
                    kind.airframeBatch();
                    ShahedFlight flight = new ShahedFlight(new Vec3(6.0, 1.6, 4.0), 1.8f, true, kind);
                    ShahedDebrisTerrain terrain = new ShahedDebrisTerrain(Vec3.ZERO, pos -> List.of());
                    for (int i = 0; i < 3; ++i) {
                        ShahedFragment.split(flight.frame(1900000000L, (double)i), (double)i, terrain, kind);
                    }
                }
            } catch (Throwable throwable) {
                LOGGER.warn("KARAS warm-up skipped", throwable);
            }
        }, "KARAS kill effects warm-up");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    public static void trigger(ClientLevel level, LivingEntity target, StrikeKind kind) {
        if (activeShaheds.size() >= Math.max(1, KarasConfig.maxEffects)) {
            return;
        }
        try {
            activeShaheds.add(ShahedFactory.create(level, target, System.nanoTime(), kind));
        } catch (Throwable throwable) {
            if (!renderFailureLogged) {
                renderFailureLogged = true;
                LOGGER.error("KARAS kill effect could not be created", throwable);
            }
        }
    }

    public static void tickShahed() {
        if (activeShaheds.isEmpty()) {
            return;
        }
        long now = System.nanoTime();
        for (ShahedVisual visual : activeShaheds) {
            if (!visual.finished(now)) continue;
            activeShaheds.remove(visual);
            ShahedAudio.forget(visual.startedAtNanos());
        }
    }

    public static void clearShahed() {
        activeShaheds.clear();
        ShahedAudio.clear();
    }

    /** Live list of running effects (safe to iterate, never copied per frame). */
    public static List<ShahedVisual> activeShaheds() {
        return activeShaheds;
    }

    private static boolean inRange(ShahedVisual visual, Vec3 camera) {
        double range = (double)KarasConfig.renderDistance + 96.0;
        return visual.origin().distanceToSqr(camera) <= range * range;
    }

    private static void submitShahedTarget(LevelRenderContext context) {
        if (activeShaheds.isEmpty()) {
            return;
        }
        long now = System.nanoTime();
        Vec3 camera = context.levelState().cameraRenderState.pos;
        EffectRenderContext targetContext = null;
        for (ShahedVisual visual : activeShaheds) {
            long elapsed;
            if (visual.target() == null || (elapsed = visual.engineTime(now)) < 0L || !ShahedTargetPose.visible(elapsed) || elapsed >= visual.flight().biteNanos() || !KillEffectRenderer.inRange(visual, camera)) continue;
            if (targetContext == null) {
                targetContext = new EffectRenderContext(context.poseStack(), camera, ignored -> {}, snapshot -> Minecraft.getInstance().getEntityRenderDispatcher().submit((EntityRenderState)snapshot.state(), context.levelState().cameraRenderState, 0.0, 0.0, 0.0, context.poseStack(), context.submitNodeCollector()), (texture, consumer) -> {}, (texture, consumer) -> {});
            }
            Vec3 offset = visual.origin().subtract(camera);
            ShahedFlight.Frame frame = visual.flight().frame(elapsed, visual.phase());
            visual.target().submit(targetContext, offset, frame, elapsed);
        }
    }

    private static void prepare(LevelTerrainRenderContext context) {
        draw = null;
        long frameStart = System.nanoTime();
        if (lastFrameNanos != 0L) {
            double millis = (double)(frameStart - lastFrameNanos) * 1.0E-6;
            if (millis < 250.0) {
                frameMillis += (millis - frameMillis) * 0.08;
            }
        }
        lastFrameNanos = frameStart;
        ++ShahedVisual.frameIndex;
        if (activeShaheds.isEmpty()) {
            return;
        }
        CameraRenderState cameraState = context.levelState().cameraRenderState;
        frameCamera = cameraState.pos;
        if (cameraState.projectionMatrix != null && cameraState.viewRotationMatrix != null) {
            inverseViewProjection.set((Matrix4fc)cameraState.projectionMatrix).mul((Matrix4fc)cameraState.viewRotationMatrix).invert();
            // same un-projection the fire shader uses for its view rays
            inverseViewProjection.transformProject(FORWARD.set(0.0f, 0.0f, -1.0f));
            float length = FORWARD.length();
            hasForward = length > 1.0E-6f && !Float.isNaN(length);
            if (hasForward) {
                FORWARD.div(length);
            }
        } else {
            hasForward = false;
        }
        long now = System.nanoTime();
        RenderPipeline pipeline = PIPELINE;
        VertexFormat format = pipeline.getVertexFormatBinding(0);
        if (format == null) {
            return;
        }
        PrimitiveTopology topology = pipeline.getPrimitiveTopology();
        StagedVertexBuffer.Draw current = BUFFER.appendDraw(format, topology, topology == PrimitiveTopology.QUADS ? RenderSystem.getProjectionType().vertexSorting() : null);
        VertexConsumer out = BUFFER.getVertexBuilder(current);
        Vec3 camera = cameraState.pos;
        PoseStack poses = new PoseStack();
        int drawn = 0;
        EffectRenderContext effectContext = new EffectRenderContext(poses, camera, consumer -> consumer.accept(poses.last(), out), ignored -> {}, (texture, consumer) -> consumer.accept(poses.last(), out), (texture, consumer) -> consumer.accept(poses.last(), out));
        for (ShahedVisual visual : activeShaheds) {
            if (visual.finished(now) || !KillEffectRenderer.inRange(visual, camera)) continue;
            if (hasForward && visual.behindCamera(camera, (double)FORWARD.x, (double)FORWARD.y, (double)FORWARD.z, now)) continue;
            visual.submit(effectContext, camera, now);
            ++drawn;
        }
        drawnLastFrame = drawn;
        BUFFER.upload();
        draw = current;
        modMillis += ((double)(System.nanoTime() - frameStart) * 1.0E-6 - modMillis) * 0.1;
    }

    public static void draw(RenderPass pass) {
        StagedVertexBuffer.ExecuteInfo info;
        StagedVertexBuffer.Draw current = draw;
        if (current != null && (info = BUFFER.getExecuteInfo(current)) != null) {
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), WHITE, ZERO, TEXTURE);
            pass.pushDebugGroup(() -> "KARAS kill effect");
            pass.setPipeline(RenderSystem.getCompiledPipeline((RenderPipeline)PIPELINE));
            RenderSystem.bindDefaultUniforms((RenderPass)pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setVertexBuffer(0, info.vertexBuffer().slice());
            pass.setIndexBuffer(info.indexBuffer(), info.indexType());
            pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
            pass.popDebugGroup();
        }
        if (activeShaheds.isEmpty()) {
            return;
        }
        long now = System.nanoTime();
        boolean fire = false;
        boolean fireOff = KarasConfig.quality == KarasConfig.QUALITY_OFF;
        for (ShahedVisual shahed : activeShaheds) {
            if (fireOff || shahed.kind().cold || !KillEffectRenderer.inRange(shahed, frameCamera)) continue;
            fire |= ShahedGpuFireRenderer.render(pass, shahed, now, inverseViewProjection, frameCamera);
        }
        if (fire) {
            // automatic quality: trade ray-march density for frame rate only while the frame rate is low
            if (frameMillis > 19.0) {
                autoDetail = Math.max(0.34f, autoDetail * 0.972f);
            } else if (frameMillis < 14.5) {
                autoDetail = Math.min(1.0f, autoDetail * 1.012f);
            }
        }
    }

    /** Fire detail chosen by the automatic quality mode (1.0 = original look). */
    public static float autoDetail() {
        return autoDetail;
    }

    /** Smoothed CPU time the mod spends per frame, in milliseconds. */
    public static double modMillis() {
        return activeShaheds.isEmpty() ? 0.0 : modMillis;
    }

    public static double frameMillis() {
        return frameMillis;
    }

    public static int activeCount() {
        return activeShaheds.size();
    }

    public static int drawnCount() {
        return activeShaheds.isEmpty() ? 0 : drawnLastFrame;
    }

    public static void close() {
        BUFFER.close();
        ShahedGpuFireRenderer.close();
    }
}
