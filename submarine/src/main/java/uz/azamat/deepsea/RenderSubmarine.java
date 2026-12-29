package uz.azamat.deepsea;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/** A rounded hull 12 blocks long with a tower, portholes, fins and a turning propeller. */
public class RenderSubmarine extends Render<EntitySubmarine> {
    private static final ResourceLocation HULL = new ResourceLocation(DeepSea.ID, "textures/entity/hull.png");
    private static final ResourceLocation METAL = new ResourceLocation(DeepSea.ID, "textures/entity/metal.png");
    private static final ResourceLocation GLASS = new ResourceLocation(DeepSea.ID, "textures/entity/glass.png");
    private static final int SIDES = 20;
    // position along the hull and radius there
    private static final double[][] RINGS = {{-6, 0.15}, {-5.4, 0.6}, {-4.2, 1.15}, {-2.5, 1.55}, {0, 1.65},
            {2.5, 1.6}, {4.2, 1.35}, {5.3, 0.95}, {5.9, 0.5}, {6.1, 0.05}};

    RenderSubmarine(RenderManager m) {
        super(m);
        shadowSize = 0;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntitySubmarine e) { return HULL; }

    @Override
    public void doRender(EntitySubmarine e, double x, double y, double z, float yaw, float pt) {
        Minecraft mc = Minecraft.getMinecraft();
        // the helmsman looks out through the cockpit, not at the inside of the hull
        if (mc.player.getRidingEntity() == e && mc.gameSettings.thirdPersonView == 0) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 1.6, z);
        GlStateManager.rotate(-yaw, 0, 1, 0);
        GlStateManager.disableCull();
        GlStateManager.enableRescaleNormal();
        GlStateManager.color(1, 1, 1, 1);

        bindTexture(HULL);
        hull();

        bindTexture(METAL);
        // tower, its rail, periscope and lid
        box(-0.75, 1.4, -1.0, 0.75, 2.7, 1.4);
        box(-0.9, 2.7, -1.15, 0.9, 2.85, 1.55);
        box(-0.08, 2.85, 0.9, 0.08, 4.0, 1.06);
        box(-0.08, 3.85, 0.9, 0.08, 4.0, 1.4);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 2.86, -0.7);
        GlStateManager.rotate(-Math.min(100, e.hatch() * 10), 1, 0, 0);
        box(-0.5, 0, 0, 0.5, 0.14, 1.0);
        GlStateManager.popMatrix();
        // tail planes, rudder, side planes and ballast tanks
        box(-2.3, -0.08, -5.4, 2.3, 0.08, -4.4);
        box(-0.08, -1.9, -5.4, 0.08, 1.9, -4.4);
        box(-2.6, -0.3, 2.0, 2.6, -0.18, 2.9);
        box(-1.85, -1.3, -2.2, -1.25, -0.7, 2.6);
        box(1.25, -1.3, -2.2, 1.85, -0.7, 2.6);
        // propeller
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 0, -6.25);
        GlStateManager.rotate(e.lastPropeller + (e.propeller - e.lastPropeller) * pt, 0, 0, 1);
        box(-0.18, -0.18, -0.25, 0.18, 0.18, 0.25);
        for (int i = 0; i < 4; i++) {
            GlStateManager.rotate(90, 0, 0, 1);
            GlStateManager.pushMatrix();
            GlStateManager.rotate(25, 0, 1, 0);
            box(-0.16, 0.15, -0.03, 0.16, 1.15, 0.03);
            GlStateManager.popMatrix();
        }
        GlStateManager.popMatrix();

        // glowing portholes and headlight
        float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
        if (e.lights()) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        bindTexture(GLASS);
        for (int i = -2; i <= 2; i++) {
            double at = i * 1.5 + 0.4;
            double r = 1.66 - Math.abs(at) * 0.035;
            disc(r, 0.05, at, 0.42, true);
            disc(-r, 0.05, at, 0.42, true);
        }
        disc(0, 0.25, 6.08, 0.6, false);
        disc(0.77, 2.1, 0.2, 0.3, true);
        disc(-0.77, 2.1, 0.2, 0.3, true);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);

        GlStateManager.disableRescaleNormal();
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
    }

    private void hull() {
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
        for (int i = 0; i < RINGS.length - 1; i++) {
            for (int k = 0; k < SIDES; k++) {
                point(b, i, k);
                point(b, i + 1, k);
                point(b, i + 1, k + 1);
                point(b, i, k + 1);
            }
        }
        t.draw();
    }

    private void point(BufferBuilder b, int ring, int k) {
        double a = Math.PI * 2 * k / SIDES, r = RINGS[ring][1];
        b.pos(Math.cos(a) * r, Math.sin(a) * r, RINGS[ring][0]).tex((RINGS[ring][0] + 6) / 4.0, k / (double) SIDES * 2)
                .normal((float) Math.cos(a), (float) Math.sin(a), 0).endVertex();
    }

    /** A round window, facing sideways or forwards. */
    private void disc(double x, double y, double z, double r, boolean side) {
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
        float nx = side ? Math.signum((float) x) : 0, nz = side ? 0 : 1;
        double[][] c = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
        for (double[] p : c) {
            Vec3d v = side ? new Vec3d(x, y + p[1] * r, z + p[0] * r) : new Vec3d(x + p[0] * r, y + p[1] * r, z);
            b.pos(v.x, v.y, v.z).tex(p[2], p[3]).normal(nx, 0, nz).endVertex();
        }
        t.draw();
    }

    private void box(double x0, double y0, double z0, double x1, double y1, double z1) {
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
        face(b, 0, 0, 1, new double[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1});
        face(b, 0, 0, -1, new double[]{x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0});
        face(b, 1, 0, 0, new double[]{x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1});
        face(b, -1, 0, 0, new double[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0});
        face(b, 0, 1, 0, new double[]{x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0});
        face(b, 0, -1, 0, new double[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1});
        t.draw();
    }

    private static void face(BufferBuilder b, float nx, float ny, float nz, double[] v) {
        double[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int i = 0; i < 4; i++) {
            b.pos(v[i * 3], v[i * 3 + 1], v[i * 3 + 2]).tex(uv[i][0], uv[i][1]).normal(nx, ny, nz).endVertex();
        }
    }
}
