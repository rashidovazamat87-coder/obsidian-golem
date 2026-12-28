package uz.azamat.cannonmod2;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Textured, shaded solids. One set of HD materials is shared by all cannons. */
final class Shapes {
    static final ResourceLocation METAL = material("metal");
    static final ResourceLocation IRON = material("iron");
    static final ResourceLocation BRASS = material("brass");
    static final ResourceLocation WOOD = material("wood");
    static final ResourceLocation BLACK = material("black");
    static final ResourceLocation ROPE = material("rope");
    static final ResourceLocation GLOW = material("glow");
    static final ResourceLocation STONE = material("stone");
    static final ResourceLocation FIRE = material("fire");

    /** A lumpy boulder of the given radius, the same shape every time. */
    static void rock(double radius, ResourceLocation texture) {
        int around = 20;
        int up = 12;
        BufferBuilder b = begin(texture);
        for (int j = 0; j < up; j++) {
            for (int i = 0; i < around; i++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] c : corners) {
                    double lat = -Math.PI / 2 + Math.PI * c[1] / up;
                    double lon = Math.PI * 2 * c[0] / around;
                    double r = radius;
                    if (c[1] > 0 && c[1] < up) {
                        int k = c[0] % around;
                        r *= 0.84 + 0.3 * Math.abs(Math.sin(k * 12.9898 + c[1] * 78.233) * 43758.5453 % 1.0);
                    }
                    float shade = 0.7F + 0.3F * (float) Math.sin(lat) + 0.08F * (float) Math.cos(lon);
                    vertex(b, Math.cos(lat) * Math.cos(lon) * r, Math.sin(lat) * r,
                            Math.cos(lat) * Math.sin(lon) * r, 2.0 * c[0] / around, (double) c[1] / up, shade);
                }
            }
        }
        Tessellator.getInstance().draw();
    }

    private static ResourceLocation material(String name) {
        return new ResourceLocation(CannonMod.MODID, "textures/models/" + name + ".png");
    }

    private static void vertex(BufferBuilder b, double x, double y, double z, double u, double v, float shade) {
        float s = Math.min(1.0F, shade);
        b.pos(x, y, z).tex(u, v).color(s, s, s, 1.0F).endVertex();
    }

    private static BufferBuilder begin(ResourceLocation texture) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        return b;
    }

    /** Round tube along the Z axis, with end caps. */
    static void tube(double z0, double r0, double z1, double r1, ResourceLocation texture) {
        int sides = 32;
        BufferBuilder b = begin(texture);
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides;
            double c = Math.PI * 2 * (i + 1) / sides;
            float sa = 0.68F + 0.32F * (float) Math.sin(a);
            float sc = 0.68F + 0.32F * (float) Math.sin(c);
            double u0 = 2.0D * i / sides;
            double u1 = 2.0D * (i + 1) / sides;
            vertex(b, Math.cos(a) * r0, Math.sin(a) * r0, z0, u0, z0, sa);
            vertex(b, Math.cos(c) * r0, Math.sin(c) * r0, z0, u1, z0, sc);
            vertex(b, Math.cos(c) * r1, Math.sin(c) * r1, z1, u1, z1, sc);
            vertex(b, Math.cos(a) * r1, Math.sin(a) * r1, z1, u0, z1, sa);
            cap(b, z0, r0, a, c, 0.6F);
            cap(b, z1, r1, a, c, 0.85F);
        }
        Tessellator.getInstance().draw();
    }

    private static void cap(BufferBuilder b, double z, double r, double a, double c, float shade) {
        vertex(b, 0, 0, z, 0.5, 0.5, shade);
        vertex(b, Math.cos(a) * r, Math.sin(a) * r, z, 0.5 + Math.cos(a) * r, 0.5 + Math.sin(a) * r, shade);
        vertex(b, Math.cos(c) * r, Math.sin(c) * r, z, 0.5 + Math.cos(c) * r, 0.5 + Math.sin(c) * r, shade);
        vertex(b, 0, 0, z, 0.5, 0.5, shade);
    }

    static void box(double x0, double y0, double z0, double x1, double y1, double z1, ResourceLocation texture) {
        double[][] p = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0},
                {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 5, 6, 2}, {3, 2, 6, 7}, {0, 1, 5, 4}};
        float[] shade = {0.75F, 0.82F, 0.65F, 0.7F, 1.0F, 0.5F};
        BufferBuilder b = begin(texture);
        for (int f = 0; f < 6; f++) {
            for (int i : faces[f]) {
                // grain runs along the length of each part
                double u = f < 2 ? p[i][0] : p[i][2];
                double v = f < 2 || f > 3 ? (f < 2 ? p[i][1] : p[i][0]) : p[i][1];
                vertex(b, p[i][0], p[i][1], p[i][2], u, v, shade[f]);
            }
        }
        Tessellator.getInstance().draw();
    }
}
