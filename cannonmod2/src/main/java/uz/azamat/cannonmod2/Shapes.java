package uz.azamat.cannonmod2;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** Flat-shaded coloured solids, so the cannons need no textures. */
final class Shapes {

    private static void vertex(BufferBuilder b, double x, double y, double z, int color, float shade) {
        b.pos(x, y, z).color(
                Math.min(1.0F, (color >> 16 & 255) / 255.0F * shade),
                Math.min(1.0F, (color >> 8 & 255) / 255.0F * shade),
                Math.min(1.0F, (color & 255) / 255.0F * shade), 1.0F).endVertex();
    }

    /** Round tube along the Z axis, with end caps. */
    static void tube(double z0, double r0, double z1, double r1, int color) {
        int sides = 16;
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides;
            double c = Math.PI * 2 * (i + 1) / sides;
            float shade = 0.85F + 0.35F * (float) Math.sin((a + c) / 2);
            vertex(b, Math.cos(a) * r0, Math.sin(a) * r0, z0, color, shade);
            vertex(b, Math.cos(c) * r0, Math.sin(c) * r0, z0, color, shade);
            vertex(b, Math.cos(c) * r1, Math.sin(c) * r1, z1, color, shade);
            vertex(b, Math.cos(a) * r1, Math.sin(a) * r1, z1, color, shade);
            cap(b, z0, r0, a, c, color, 0.7F);
            cap(b, z1, r1, a, c, color, 0.95F);
        }
        t.draw();
    }

    private static void cap(BufferBuilder b, double z, double r, double a, double c, int color, float shade) {
        vertex(b, 0, 0, z, color, shade);
        vertex(b, Math.cos(a) * r, Math.sin(a) * r, z, color, shade);
        vertex(b, Math.cos(c) * r, Math.sin(c) * r, z, color, shade);
        vertex(b, 0, 0, z, color, shade);
    }

    static void box(double x0, double y0, double z0, double x1, double y1, double z1, int color) {
        double[][] p = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0},
                {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 5, 6, 2}, {3, 2, 6, 7}, {0, 1, 5, 4}};
        float[] shade = {0.8F, 0.9F, 0.7F, 0.75F, 1.1F, 0.55F};
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int f = 0; f < 6; f++) {
            for (int i : faces[f]) {
                vertex(b, p[i][0], p[i][1], p[i][2], color, shade[f]);
            }
        }
        t.draw();
    }
}
