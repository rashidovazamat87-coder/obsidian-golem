package uz.azamat.streamtest;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLLog;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public class ClientProxy extends CommonProxy {
    private static final int W = StreamTest.W, H = StreamTest.H;
    private static final long INTERVAL_MS = 200; // up to 5 frames per second

    private boolean capturing, big;
    private long lastCapture;
    private int frameId;
    private Framebuffer small;

    private String watching; // null = not watching
    private DynamicTexture texture;
    private ResourceLocation textureId;
    private final byte[][] parts = new byte[StreamTest.MAX_PARTS][];
    private int partsFrame = -1, frames, fps;
    private long fpsStart, lastFrame;

    @Override
    public void init() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void onState(final StateMessage m) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (m.type == StateMessage.CAPTURE_ON) capturing = true;
            else if (m.type == StateMessage.CAPTURE_OFF) capturing = false;
            else if (m.type == StateMessage.WATCH) startWatching(m.name);
            else if (m.type == StateMessage.UNWATCH) watching = null;
            else if (m.type == StateMessage.BIG) big = !big;
        });
    }

    @SubscribeEvent
    public void disconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            capturing = false;
            watching = null;
        });
    }

    private void startWatching(String name) {
        watching = name;
        partsFrame = -1;
        lastFrame = 0;
        fps = frames = 0;
        if (texture == null) {
            texture = new DynamicTexture(W, H);
            textureId = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("streamtest", texture);
        }
        int[] px = texture.getTextureData();
        java.util.Arrays.fill(px, 0xFF000000);
        texture.updateDynamicTexture();
    }

    // ---- streamer side ----

    /** Before the HUD is drawn the screen holds only the world, so chat is never streamed. */
    @SubscribeEvent
    public void beforeHud(RenderGameOverlayEvent.Pre e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL || !capturing) return;
        long now = System.currentTimeMillis();
        if (now - lastCapture < INTERVAL_MS) return;
        lastCapture = now;
        try {
            send(compress(grab()));
        } catch (Throwable t) {
            capturing = false;
            FMLLog.log.error("Stream capture failed", t);
            Minecraft.getMinecraft().player.sendMessage(new net.minecraft.util.text.TextComponentString(
                    "\u00a7c[Stream] Kadr olib bo'lmadi: " + t.getClass().getSimpleName()));
        }
    }

    /** Returns a W x H picture as RGB565, top row first. */
    private byte[] grab() {
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        byte[] out = new byte[W * H * 2];
        if (OpenGlHelper.isFramebufferEnabled()) {
            // shrink on the GPU first, then read back only the small picture
            Framebuffer main = mc.getFramebuffer();
            if (small == null) small = new Framebuffer(W, H, false);
            small.bindFramebuffer(true);
            double u = (double) main.framebufferWidth / main.framebufferTextureWidth;
            double v = (double) main.framebufferHeight / main.framebufferTextureHeight;
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.ortho(0, 1, 0, 1, -1, 1);
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.disableDepth();
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.disableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1, 1, 1, 1);
            main.bindFramebufferTexture();
            GlStateManager.disableCull();
            quad(0, 0, 1, 1, 0, v, u, 0);
            GlStateManager.enableCull();
            ByteBuffer rgba = BufferUtils.createByteBuffer(W * H * 4);
            GL11.glReadPixels(0, 0, W, H, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgba);
            main.unbindFramebufferTexture();
            GlStateManager.enableAlpha();
            GlStateManager.enableDepth();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            main.bindFramebuffer(true);
            sample(rgba, W, H, out);
        } else {
            int sw = mc.displayWidth, sh = mc.displayHeight;
            ByteBuffer rgba = BufferUtils.createByteBuffer(sw * sh * 4);
            GL11.glReadPixels(0, 0, sw, sh, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgba);
            sample(rgba, sw, sh, out);
        }
        return out;
    }

    private static void sample(ByteBuffer rgba, int sw, int sh, byte[] out) {
        int o = 0;
        for (int y = 0; y < H; y++) {
            int sy = sh - 1 - y * sh / H; // GL rows start at the bottom
            for (int x = 0; x < W; x++) {
                int i = (sy * sw + x * sw / W) * 4;
                int c = ((rgba.get(i) & 0xF0) << 8) | ((rgba.get(i + 1) & 0xF0) << 3) | ((rgba.get(i + 2) & 0xF0) >> 3);
                out[o++] = (byte) (c >> 8);
                out[o++] = (byte) c;
            }
        }
    }

    private static byte[] compress(byte[] raw) {
        Deflater d = new Deflater(Deflater.BEST_SPEED);
        d.setInput(raw);
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream(32768);
        byte[] buf = new byte[4096];
        while (!d.finished()) out.write(buf, 0, d.deflate(buf));
        d.end();
        return out.toByteArray();
    }

    private void send(byte[] data) {
        int count = (data.length + StreamTest.CHUNK - 1) / StreamTest.CHUNK;
        if (count > StreamTest.MAX_PARTS) return;
        frameId++;
        for (int i = 0; i < count; i++) {
            byte[] part = java.util.Arrays.copyOfRange(data, i * StreamTest.CHUNK,
                    Math.min(data.length, (i + 1) * StreamTest.CHUNK));
            StreamTest.NET.sendToServer(new FrameMessage(frameId, i, count, part));
        }
    }

    // ---- viewer side ----

    @Override
    public void onFrame(final FrameMessage m) {
        Minecraft.getMinecraft().addScheduledTask(() -> receive(m));
    }

    private void receive(FrameMessage m) {
        if (watching == null || m.count < 1 || m.count > StreamTest.MAX_PARTS || m.index < 0 || m.index >= m.count) return;
        if (m.frame != partsFrame) {
            partsFrame = m.frame;
            java.util.Arrays.fill(parts, null);
        }
        parts[m.index] = m.data;
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        for (int i = 0; i < m.count; i++) {
            if (parts[i] == null) return;
            all.write(parts[i], 0, parts[i].length);
        }
        byte[] raw = new byte[W * H * 2];
        Inflater inf = new Inflater();
        try {
            inf.setInput(all.toByteArray());
            int got = 0;
            while (got < raw.length) {
                int n = inf.inflate(raw, got, raw.length - got);
                if (n == 0) return;
                got += n;
            }
        } catch (DataFormatException ex) {
            return;
        } finally {
            inf.end();
        }
        int[] px = texture.getTextureData();
        for (int i = 0; i < W * H; i++) {
            int c = ((raw[i * 2] & 0xFF) << 8) | (raw[i * 2 + 1] & 0xFF);
            int r = (c >> 12) * 17, g = ((c >> 7) & 15) * 17, b = ((c >> 1) & 15) * 17;
            px[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        texture.updateDynamicTexture();
        long now = System.currentTimeMillis();
        lastFrame = now;
        frames++;
        if (now - fpsStart >= 1000) {
            fps = (int) Math.round(frames * 1000.0 / Math.max(1000, now - fpsStart));
            frames = 0;
            fpsStart = now;
        }
    }

    @SubscribeEvent
    public void drawHud(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution res = new ScaledResolution(mc);
        if (capturing) {
            Gui.drawRect(4, 4, 58, 16, 0xFFC62828);
            mc.fontRenderer.drawString("\u25cf JONLI", 8, 6, 0xFFFFFF);
        }
        if (watching == null) return;
        int w = (int) (res.getScaledWidth() * (big ? 0.7 : 0.38));
        int h = w * H / W;
        int x = big ? (res.getScaledWidth() - w) / 2 : res.getScaledWidth() - w - 8;
        int y = big ? (res.getScaledHeight() - h) / 2 - 8 : 18;
        Gui.drawRect(x - 4, y - 14, x + w + 4, y + h + 16, 0xFF111111); // phone body
        Gui.drawRect(x + w / 2 - 14, y - 9, x + w / 2 + 14, y - 6, 0xFF444444); // speaker
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableTexture2D();
        mc.getTextureManager().bindTexture(textureId);
        quad(x, y, w, h, 0, 1, 1, 0);
        Gui.drawRect(x + 2, y + 2, x + 40, y + 12, 0xFFC62828);
        mc.fontRenderer.drawString("JONLI", x + 6, y + 3, 0xFFFFFF);
        String state = lastFrame == 0 || System.currentTimeMillis() - lastFrame > 3000 ? "kutilmoqda..." : fps + " fps";
        mc.fontRenderer.drawString(watching + "  " + state, x, y + h + 4, 0xFFFFFF);
        GlStateManager.color(1, 1, 1, 1);
    }

    /** Textured quad. vBottom/vTop are the texture rows used at the two screen edges. */
    private static void quad(double x, double y, double w, double h, double u0, double vBottom, double u1, double vTop) {
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        b.pos(x, y + h, 0).tex(u0, vBottom).endVertex();
        b.pos(x + w, y + h, 0).tex(u1, vBottom).endVertex();
        b.pos(x + w, y, 0).tex(u1, vTop).endVertex();
        b.pos(x, y, 0).tex(u0, vTop).endVertex();
        t.draw();
    }
}
