package uz.azamat.ustoz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Draws the see-through design in the world. */
public final class Ghost {
    /** Keeps weak phones smooth. */
    private static final int MAX_SHOWN = 200;

    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft client = Minecraft.getInstance();
        if (Build.project == null || client.level == null) return;
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();

        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource faded = type -> new Faded(buffers.getBuffer(RenderType.translucent()), 110);

        var steps = Build.project.steps();
        Step current = Build.current();
        int layer = current.pos().getY();
        int shown = 0;
        int from = Build.locked && !Build.wholeDesign ? Build.step : 0;
        for (int i = from; i < steps.size() && shown < MAX_SHOWN; i++) {
            Step s = steps.get(i);
            if (!Build.wholeDesign && Build.locked && s.pos().getY() != layer) break;
            BlockPos pos = Build.pos(s);
            if (pos.distToCenterSqr(camera) > 32 * 32) continue;
            BlockState actual = client.level.getBlockState(pos);
            if (Build.matches(s, actual)) continue;
            shown++;
            pose.pushPose();
            pose.translate(pos.getX(), pos.getY(), pos.getZ());
            if (actual.isAir()) {
                pose.pushPose();
                pose.translate(0.05, 0.05, 0.05);
                pose.scale(0.9f, 0.9f, 0.9f);
                client.getBlockRenderer().renderSingleBlock(Build.wanted(s), pose, faded, 0xF000F0,
                        OverlayTexture.NO_OVERLAY);
                pose.popPose();
                box(pose, buffers, 0.6f, 0.8f, 1f, 0.35f);
            } else {
                box(pose, buffers, 1f, 0.1f, 0.1f, 1f);
            }
            pose.popPose();
        }

        if (Build.locked && !Build.done(client, current)) {
            BlockPos pos = Build.pos(current);
            pose.pushPose();
            pose.translate(pos.getX() - 0.03, pos.getY() - 0.03, pos.getZ() - 0.03);
            pose.scale(1.06f, 1.06f, 1.06f);
            box(pose, buffers, 1f, 0.9f, 0f, 1f);
            pose.popPose();
        }
        pose.popPose();
        buffers.endBatch(RenderType.translucent());
        buffers.endBatch(RenderType.lines());
    }

    private static void box(PoseStack pose, MultiBufferSource buffers, float r, float g, float b, float a) {
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), 0, 0, 0, 1, 1, 1, r, g, b, a);
    }

    /** Passes vertices on with a lower alpha. */
    private record Faded(VertexConsumer to, int alpha) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            to.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            to.setColor(r, g, b, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            to.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            to.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            to.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            to.setNormal(x, y, z);
            return this;
        }
    }
}
