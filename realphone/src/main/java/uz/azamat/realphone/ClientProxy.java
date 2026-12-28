package uz.azamat.realphone;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLLog;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public class ClientProxy extends CommonProxy {
    static final int VW = 240, VH = 136;
    /** streaming speed; lower this if the phone stutters */
    static int fpsLimit = 8;

    static NBTTagCompound state = new NBTTagCompound();
    static String toast = "";
    static long toastUntil;
    static boolean pip = true;

    // video being watched
    static Picture video;
    static int fps;
    static long lastFrame;
    private static int partsFrame = -1, frames;
    private static long fpsStart, lastCapture, lastRing;
    private static final byte[][] parts = new byte[Net.MAX_PARTS][];
    private static int frameId;

    // camera
    static boolean wantPreview, wantPhoto;
    static Picture preview;
    static int photoW = 320, photoH = 180, maxPhotos = 10;

    private final java.util.Map<String, Framebuffer> buffers = new java.util.HashMap<>();

    /** A texture plus its size. */
    static class Picture {
        final int w, h;
        final DynamicTexture tex;
        final ResourceLocation id;

        Picture(int w, int h) {
            this.w = w;
            this.h = h;
            tex = new DynamicTexture(w, h);
            id = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("realphone", tex);
        }

        void set(byte[] raw) {
            int[] px = tex.getTextureData();
            for (int i = 0; i < w * h; i++) {
                int c = ((raw[i * 2] & 0xFF) << 8) | (raw[i * 2 + 1] & 0xFF);
                px[i] = 0xFF000000 | ((c >> 12) * 17 << 16) | (((c >> 7) & 15) * 17 << 8) | (((c >> 1) & 15) * 17);
            }
            tex.updateDynamicTexture();
        }

        void draw(int x, int y, int dw, int dh) {
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableTexture2D();
            Minecraft.getMinecraft().getTextureManager().bindTexture(id);
            quad(x, y, dw, dh, 0, 1, 1, 0);
        }

        void free() { Minecraft.getMinecraft().getTextureManager().deleteTexture(id); }
    }

    @Override
    public void init() {
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new Hand());
        Hand.register();
        ChargeRender.register();
    }

    @SubscribeEvent
    public void models(ModelRegistryEvent e) {
        for (RealPhone.PhoneItem p : RealPhone.PHONES) model(p);
        model(Item.getItemFromBlock(RealPhone.PAYNET));
        model(Item.getItemFromBlock(RealPhone.SOCKET));
        for (Charging.Part part : RealPhone.PARTS) model(part);
    }

    private static void model(Item i) {
        ModelLoader.setCustomModelResourceLocation(i, 0, new ModelResourceLocation(i.getRegistryName(), "inventory"));
    }

    @Override
    public void openPhone(Model m, boolean boot) {
        maxPhotos = m.maxPhotos();
        photoW = m == Model.NOVA ? 480 : 320;
        photoH = m == Model.NOVA ? 270 : 180;
        Minecraft.getMinecraft().displayGuiScreen(new GuiPhone(m, boot));
    }

    @Override
    public void openPaynet() {
        Minecraft.getMinecraft().displayGuiScreen(new GuiPaynet());
    }

    static boolean streaming() { return state.getBoolean("streaming"); }
    static String watching() { return state.getString("watching"); }

    static void notifyUser(String text) {
        toast = text;
        toastUntil = System.currentTimeMillis() + 4000;
    }

    @Override
    public void onSync(final NBTTagCompound t) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            String before = watching();
            state = t;
            if (!watching().equals(before)) {
                lastFrame = 0;
                fps = frames = 0;
                partsFrame = -1;
                if (video != null) video.set(new byte[VW * VH * 2]);
            }
            if (t.hasKey("toast")) {
                notifyUser(t.getString("toast"));
                if (!t.getCompoundTag("me").getBoolean("silent")) beep(SoundEvents.BLOCK_NOTE_PLING, 1.6F);
                Minecraft mc = Minecraft.getMinecraft();
                if (mc.player != null && !(mc.currentScreen instanceof GuiPhone)) {
                    mc.player.sendMessage(new TextComponentString("\u00a7b[Telefon] \u00a7f" + t.getString("toast")));
                }
            }
        });
    }

    static void beep(net.minecraft.util.SoundEvent s, float pitch) {
        Minecraft.getMinecraft().getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(s, pitch));
    }

    @SubscribeEvent
    public void disconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            state = new NBTTagCompound();
            toast = "";
            Voice.reset();
            wantPhoto = wantPreview = false;
        });
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !state.hasKey("call")) return;
        NBTTagCompound c = state.getCompoundTag("call");
        if (!c.getBoolean("active") && System.currentTimeMillis() - lastRing > 900
                && !state.getCompoundTag("me").getBoolean("silent")) {
            lastRing = System.currentTimeMillis();
            beep(SoundEvents.BLOCK_NOTE_BELL, c.getBoolean("out") ? 0.8F : 1.4F);
        }
    }

    // ---------- capture ----------

    /** Before the HUD only the world is on screen, so chat and buttons are never captured. */
    @SubscribeEvent
    public void beforeHud(RenderGameOverlayEvent.Pre e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        long now = System.currentTimeMillis();
        boolean due = (streaming() || wantPreview) && now - lastCapture >= 1000 / fpsLimit;
        if (!due && !wantPhoto) return;
        try {
            if (wantPhoto) {
                wantPhoto = false;
                savePhoto(grab(photoW, photoH), photoW, photoH);
            }
            if (due) {
                lastCapture = now;
                byte[] raw = grab(VW, VH);
                if (wantPreview) {
                    if (preview == null) preview = new Picture(VW, VH);
                    preview.set(raw);
                }
                if (streaming()) send(deflate(raw));
            }
        } catch (Throwable t) {
            wantPreview = wantPhoto = false;
            FMLLog.log.error("RealPhone capture failed", t);
            notifyUser("Kadr olib bo'lmadi");
            if (streaming()) {
                state.setBoolean("streaming", false);
                Net.send("live_stop");
            }
        }
    }

    /** Screen shrunk to w x h as RGB565, top row first. */
    private byte[] grab(int w, int h) {
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        byte[] out = new byte[w * h * 2];
        if (!OpenGlHelper.isFramebufferEnabled()) {
            ByteBuffer rgba = BufferUtils.createByteBuffer(mc.displayWidth * mc.displayHeight * 4);
            GL11.glReadPixels(0, 0, mc.displayWidth, mc.displayHeight, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgba);
            sample(rgba, mc.displayWidth, mc.displayHeight, out, w, h);
            return out;
        }
        Framebuffer main = mc.getFramebuffer();
        Framebuffer small = buffers.computeIfAbsent(w + "x" + h, k -> new Framebuffer(w, h, false));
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
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
        main.bindFramebufferTexture();
        quad(0, 0, 1, 1, 0, v, u, 0);
        ByteBuffer rgba = BufferUtils.createByteBuffer(w * h * 4);
        GL11.glReadPixels(0, 0, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgba);
        main.unbindFramebufferTexture();
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
        main.bindFramebuffer(true);
        sample(rgba, w, h, out, w, h);
        return out;
    }

    private static void sample(ByteBuffer rgba, int sw, int sh, byte[] out, int w, int h) {
        int o = 0;
        for (int y = 0; y < h; y++) {
            int sy = sh - 1 - y * sh / h;
            for (int x = 0; x < w; x++) {
                int i = (sy * sw + x * sw / w) * 4;
                int c = ((rgba.get(i) & 0xF0) << 8) | ((rgba.get(i + 1) & 0xF0) << 3) | ((rgba.get(i + 2) & 0xF0) >> 3);
                out[o++] = (byte) (c >> 8);
                out[o++] = (byte) c;
            }
        }
    }

    static byte[] deflate(byte[] raw) {
        Deflater d = new Deflater(Deflater.BEST_SPEED);
        d.setInput(raw);
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream(32768);
        byte[] buf = new byte[4096];
        while (!d.finished()) out.write(buf, 0, d.deflate(buf));
        d.end();
        return out.toByteArray();
    }

    static byte[] inflate(byte[] data, int size) {
        byte[] raw = new byte[size];
        Inflater inf = new Inflater();
        try {
            inf.setInput(data);
            int got = 0;
            while (got < size) {
                int n = inf.inflate(raw, got, size - got);
                if (n == 0) return null;
                got += n;
            }
            return raw;
        } catch (DataFormatException ex) {
            return null;
        } finally {
            inf.end();
        }
    }

    private void send(byte[] data) {
        int count = (data.length + Net.CHUNK - 1) / Net.CHUNK;
        if (count > Net.MAX_PARTS) return;
        frameId++;
        for (int i = 0; i < count; i++) {
            byte[] part = java.util.Arrays.copyOfRange(data, i * Net.CHUNK, Math.min(data.length, (i + 1) * Net.CHUNK));
            RealPhone.NET.sendToServer(new Net.Frame(frameId, i, count, part));
        }
    }

    @Override
    public void onFrame(final Net.Frame f) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (watching().isEmpty() || f.count < 1 || f.count > Net.MAX_PARTS || f.index < 0 || f.index >= f.count) return;
            if (f.frame != partsFrame) {
                partsFrame = f.frame;
                java.util.Arrays.fill(parts, null);
            }
            parts[f.index] = f.data;
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            for (int i = 0; i < f.count; i++) {
                if (parts[i] == null) return;
                all.write(parts[i], 0, parts[i].length);
            }
            byte[] raw = inflate(all.toByteArray(), VW * VH * 2);
            if (raw == null) return;
            if (video == null) video = new Picture(VW, VH);
            video.set(raw);
            long now = System.currentTimeMillis();
            lastFrame = now;
            frames++;
            if (now - fpsStart >= 1000) {
                fps = (int) Math.round(frames * 1000.0 / Math.max(1000, now - fpsStart));
                frames = 0;
                fpsStart = now;
            }
        });
    }

    @Override
    public void onVoice(final Net.Frame f) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (f.count == 1 && f.data.length <= Voice.PACKET) Voice.play(f.data);
        });
    }

    // ---------- photos ----------

    static File photoDir() {
        File d = new File(Minecraft.getMinecraft().mcDataDir, "realphone_photos");
        d.mkdirs();
        return d;
    }

    static File[] photos() {
        File[] f = photoDir().listFiles((dir, n) -> n.endsWith(".rp"));
        if (f == null) return new File[0];
        java.util.Arrays.sort(f);
        return f;
    }

    private static void savePhoto(byte[] raw, int w, int h) throws java.io.IOException {
        if (photos().length >= maxPhotos) {
            notifyUser("Xotira to'lgan (" + maxPhotos + " ta rasm)");
            return;
        }
        File f = new File(photoDir(), System.currentTimeMillis() + "_" + w + "x" + h + ".rp");
        Files.write(f.toPath(), deflate(raw));
        notifyUser("Rasm saqlandi");
        beep(SoundEvents.BLOCK_DISPENSER_DISPENSE, 1.5F);
    }

    static Picture loadPhoto(File f) {
        try {
            String n = f.getName();
            String[] size = n.substring(n.indexOf('_') + 1, n.length() - 3).split("x");
            int w = Integer.parseInt(size[0]), h = Integer.parseInt(size[1]);
            if (w < 1 || h < 1 || w > 640 || h > 360) return null;
            byte[] raw = inflate(Files.readAllBytes(f.toPath()), w * h * 2);
            if (raw == null) return null;
            Picture p = new Picture(w, h);
            p.set(raw);
            return p;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- HUD ----------

    @SubscribeEvent
    public void drawHud(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution res = new ScaledResolution(mc);
        if (streaming()) {
            Gui.drawRect(4, 4, 58, 16, 0xFFC62828);
            mc.fontRenderer.drawString("\u25cf JONLI", 8, 6, 0xFFFFFF);
        }
        if (mc.currentScreen instanceof GuiPhone) return;
        if (pip && !watching().isEmpty() && video != null) {
            int w = (int) (res.getScaledWidth() * 0.3), h = w * VH / VW;
            int x = res.getScaledWidth() - w - 6, y = 20;
            Gui.drawRect(x - 3, y - 3, x + w + 3, y + h + 13, 0xFF111111);
            video.draw(x, y, w, h);
            mc.fontRenderer.drawString(watching() + "  " + fps + " fps", x, y + h + 3, 0xFFFFFF);
            GlStateManager.color(1, 1, 1, 1);
        }
        if (state.hasKey("call") && !state.getCompoundTag("call").getBoolean("active")) {
            String t = "Qo'ng'iroq: " + state.getCompoundTag("call").getString("peer") + "  (telefonni oching)";
            int w = mc.fontRenderer.getStringWidth(t) + 12;
            int x = (res.getScaledWidth() - w) / 2;
            Gui.drawRect(x, 22, x + w, 36, 0xEE1B5E20);
            mc.fontRenderer.drawString(t, x + 6, 25, 0xFFFFFF);
        }
    }

    /** Textured quad. vBottom/vTop are the texture rows used at the two screen edges. */
    static void quad(double x, double y, double w, double h, double u0, double vBottom, double u1, double vTop) {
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
