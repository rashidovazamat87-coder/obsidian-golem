package uz.azamat.ustoz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** Draws the see-through design in the world, also when it sits on a ship. */
public final class Ghost {
    static void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (Build.project == null || Build.anchor == null || client.level == null) return;
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        PoseStack pose = context.matrixStack();
        Vec3 camera = context.camera().getPosition();
        BlockPos anchor = Build.anchor;

        pose.pushPose();
        Ship ship = VSGameUtilsKt.getShipObjectManagingPos(client.level, anchor);
        if (ship instanceof ClientShip clientShip) {
            Vector3d world = clientShip.getRenderTransform().getShipToWorld()
                    .transformPosition(new Vector3d(anchor.getX(), anchor.getY(), anchor.getZ()));
            Quaterniondc q = clientShip.getRenderTransform().getShipToWorldRotation();
            pose.translate(world.x - camera.x, world.y - camera.y, world.z - camera.z);
            pose.mulPose(new Quaternionf((float) q.x(), (float) q.y(), (float) q.z(), (float) q.w()));
        } else {
            pose.translate(anchor.getX() - camera.x, anchor.getY() - camera.y, anchor.getZ() - camera.z);
        }

        Step current = Build.current();
        MultiBufferSource faded = type -> new Faded(buffers.getBuffer(RenderType.translucent()), 110);
        var steps = Build.project.steps();
        for (int i = Build.locked ? Build.step : 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            if (!s.isBlock()) continue;
            BlockPos pos = Build.pos(s);
            BlockState actual = client.level.getBlockState(pos);
            if (Build.matches(s, actual)) continue;
            pose.pushPose();
            pose.translate(pos.getX() - anchor.getX(), pos.getY() - anchor.getY(), pos.getZ() - anchor.getZ());
            if (actual.isAir()) {
                BlockState want = Build.wanted(s);
                if (want != null) {
                    pose.pushPose();
                    pose.translate(0.05, 0.05, 0.05);
                    pose.scale(0.9f, 0.9f, 0.9f);
                    client.getBlockRenderer().renderSingleBlock(want, pose, faded, 0xF000F0, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }
                box(pose, buffers, 0.6f, 0.8f, 1f, 0.35f);
            } else {
                box(pose, buffers, 1f, 0.1f, 0.1f, 1f);
            }
            pose.popPose();
        }

        // The current step gets a bright frame
        if (current != null && current.points()) {
            BlockPos pos = Build.pos(current);
            pose.pushPose();
            pose.translate(pos.getX() - anchor.getX(), pos.getY() - anchor.getY(), pos.getZ() - anchor.getZ());
            box(pose, buffers, 1f, 0.9f, 0f, 1f);
            pose.translate(-0.03, -0.03, -0.03);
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
        public VertexConsumer vertex(double x, double y, double z) {
            to.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            to.color(r, g, b, alpha);
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            to.uv(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            to.overlayCoords(u, v);
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            to.uv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            to.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            to.endVertex();
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            to.defaultColor(r, g, b, alpha);
        }

        @Override
        public void unsetDefaultColor() {
            to.unsetDefaultColor();
        }
    }
}
