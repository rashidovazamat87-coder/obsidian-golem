package uz.azamat.realphone;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Smooth phone font drawn from a high resolution atlas; same line height as the game font. */
public class HdFont extends FontRenderer {
    private static final ResourceLocation ATLAS = new ResourceLocation(RealPhone.ID, "textures/ui/font.png");
    private static final float SCALE = 9.0F / 48.0F, CELL = 64.0F, TEX = 1024.0F;
    private static HdFont instance;

    private HdFont(Minecraft mc) {
        super(mc.gameSettings, new ResourceLocation("textures/font/ascii.png"), mc.getTextureManager(), false);
        onResourceManagerReload(mc.getResourceManager());
    }

    static HdFont get() {
        if (instance == null) instance = new HdFont(Minecraft.getMinecraft());
        return instance;
    }

    private float advance(char c) {
        int i = Glyphs.CHARS.indexOf(c);
        return (i >= 0 ? Glyphs.WIDTHS[i] : 26) * SCALE;
    }

    private float measure(String s) {
        float w = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '\u00a7') {
                i++;
                continue;
            }
            w += advance(s.charAt(i));
        }
        return w;
    }

    @Override
    public int getStringWidth(String s) { return s == null ? 0 : (int) Math.ceil(measure(s)); }

    @Override
    public int getCharWidth(char c) { return c == '\u00a7' ? -1 : Math.round(advance(c)); }

    @Override
    public String trimStringToWidth(String s, int width) { return trimStringToWidth(s, width, false); }

    @Override
    public String trimStringToWidth(String s, int width, boolean reverse) {
        float w = 0;
        int n = 0;
        while (n < s.length()) {
            w += advance(s.charAt(reverse ? s.length() - 1 - n : n));
            if (w > width) break;
            n++;
        }
        return reverse ? s.substring(s.length() - n) : s.substring(0, n);
    }

    @Override
    public List<String> listFormattedStringToWidth(String s, int width) {
        List<String> out = new ArrayList<>();
        for (String part : s.split("\n")) {
            while (measure(part) > width) {
                int fit = Math.max(1, trimStringToWidth(part, width).length());
                int space = part.lastIndexOf(' ', fit);
                int end = space > 0 ? space : fit;
                out.add(part.substring(0, end));
                part = part.substring(space > 0 ? end + 1 : end);
            }
            out.add(part);
        }
        return out;
    }

    @Override
    public int drawString(String s, float x, float y, int color, boolean shadow) {
        if (s == null) return (int) x;
        if (shadow) paint(s, x + 0.6F, y + 0.6F, (color & 0xFF000000) | ((color & 0xFCFCFC) >> 2));
        paint(s, x, y, color);
        return (int) Math.ceil(x + measure(s));
    }

    private void paint(String s, float x, float y, int color) {
        if ((color & 0xFC000000) == 0) color |= 0xFF000000;
        int a = color >>> 24, r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        Minecraft.getMinecraft().getTextureManager().bindTexture(ATLAS);
        GlStateManager.enableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        GlStateManager.color(1, 1, 1, 1);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder q = t.getBuffer();
        q.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        float size = CELL * SCALE, top = y + 7 - 47 * SCALE;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00a7') {
                i++;
                continue;
            }
            int n = Glyphs.CHARS.indexOf(c);
            if (n > 0) {
                float u = (n % 16) * CELL / TEX, v = (n / 16) * CELL / TEX, d = CELL / TEX;
                float left = x - 2 * SCALE;
                q.pos(left, top + size, 0).tex(u, v + d).color(r, g, b, a).endVertex();
                q.pos(left + size, top + size, 0).tex(u + d, v + d).color(r, g, b, a).endVertex();
                q.pos(left + size, top, 0).tex(u + d, v).color(r, g, b, a).endVertex();
                q.pos(left, top, 0).tex(u, v).color(r, g, b, a).endVertex();
            }
            x += advance(c);
        }
        t.draw();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
    }
}
