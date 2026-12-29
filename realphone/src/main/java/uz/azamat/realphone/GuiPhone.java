package uz.azamat.realphone;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/**
 * One screen for the whole phone. Every frame the current app draws itself and registers
 * the areas that can be tapped.
 */
public class GuiPhone extends GuiScreen {
    private static class Zone {
        final int x, y, w, h;
        final Runnable run;
        Zone(int x, int y, int w, int h, Runnable run) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.run = run;
        }
    }

    static final int[][] WALLPAPERS = {{0x1A2A6C, 0x4A1A6C}, {0x0F5E5E, 0x0B2F4A}, {0x8A2D3B, 0x2D1B4E},
            {0x2E6B2E, 0x123B1F}, {0x9A5A12, 0x3B1D0A}, {0x222222, 0x000000}};
    private int bodyX, bodyY, bodyW, bodyH, lastX, lastY;
    private boolean looking;
    private long watchStart;
    private int[][] canvas = new int[20][24];
    private int brush = 0xFFFFFFFF;
    private Games.Game2048 g2048;
    private Games.Flappy flappy;
    private static final int[] COLORS = {0xE0A800, 0xD32F2F, 0x7B1FA2, 0x1976D2, 0x388E3C, 0x00838F};
    private static final LinkedList<String> RECENT = new LinkedList<>();
    private static net.minecraft.client.audio.ISound music;

    private final Model model;
    private final List<Zone> zones = new ArrayList<>();
    private final Map<String, GuiTextField> fields = new HashMap<>();
    private final List<GuiTextField> shown = new ArrayList<>();

    private String app = "home", peer = "", group = "", sub = "";
    private int page, color = 1, photo;
    private boolean center, big;
    private int sx, sy, sw, sh; // screen area inside the body

    private Games.Snake snake;
    private Games.Tetris tetris;
    private Games.Chess chess;

    private String calc = "";
    private ClientProxy.Picture shot;
    private int shotIndex = -1;
    private int[] map;
    private long mapTime;

    private long bootAt;

    GuiPhone(Model m, boolean boot) {
        model = m;
        if (boot) bootAt = System.currentTimeMillis();
    }

    private String osName() {
        switch (model) {
            case KEYPAD: return "MineKey OS";
            case BLUEMAGIC: return "BlueOS";
            case NOVA: return "Nova UI";
            case AIKU: return "aiOS";
            case NOTE: case K90: return "Rubin OS";
            default: return "Vivid OS";
        }
    }

    /** Power-on screen: a turning ring in the phone's color, the OS name and a progress bar. */
    private boolean drawBoot() {
        long t = System.currentTimeMillis() - bootAt;
        if (t > 3200) return false;
        drawRect(sx, sy, sx + sw, sy + sh, 0xFF000000);
        int cx = sx + sw / 2, cy = sy + sh / 2 - 30;
        if (t < 700) return true;
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            boolean lit = (i - t / 50 % 24 + 24) % 24 < 8;
            int px = cx + (int) (Math.cos(a) * 24), py = cy + (int) (Math.sin(a) * 24);
            drawRect(px - 2, py - 2, px + 2, py + 2, lit ? 0xFF000000 | model.color : 0xFF2A2A2A);
        }
        center(osName(), cy + 40, 0xFFFFFF);
        if (model.smart()) center("Android " + model.android, cy + 52, 0x81C784);
        drawRect(sx + 24, cy + 70, sx + sw - 24, cy + 73, 0xFF333333);
        drawRect(sx + 24, cy + 70, sx + 24 + (int) ((sw - 48) * (t - 700) / 2500), cy + 73, 0xFFFFFFFF);
        return true;
    }

    private void powerOff() {
        Net.send("power", model.id);
        mc.displayGuiScreen(null);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        fontRenderer = HdFont.get();
        fields.clear();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        ClientProxy.wantPreview = false;
        if (shot != null) shot.free();
        shot = null;
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    boolean typing() {
        for (GuiTextField f : shown) if (f.isFocused()) return true;
        return false;
    }

    private NBTTagCompound me() { return ClientProxy.state.getCompoundTag("me"); }
    private NBTTagList list(NBTTagCompound c, String k, int type) { return c.getTagList(k, type); }

    private int battery() {
        for (ItemStack s : mc.player.inventory.mainInventory) {
            if (s.getItem() instanceof RealPhone.PhoneItem && ((RealPhone.PhoneItem) s.getItem()).model == model) {
                return RealPhone.battery(s) / 10;
            }
        }
        return RealPhone.battery(mc.player.getHeldItemOffhand()) / 10;
    }

    private String clock() {
        long t = (mc.world.getWorldTime() + 6000) % 24000;
        return String.format("%02d:%02d", t / 1000, t % 1000 * 60 / 1000);
    }

    private void open(String a) {
        app = a;
        sub = "";
        page = 0;
        center = false;
        if (!a.equals("home")) {
            RECENT.remove(a);
            RECENT.addFirst(a);
            while (RECENT.size() > model.maxRecent()) RECENT.removeLast();
        }
        if (a.equals("snake")) snake = new Games.Snake();
        if (a.equals("tetris")) tetris = new Games.Tetris();
        if (a.equals("chess") && chess == null) chess = new Games.Chess();
        if (a.equals("g2048") && g2048 == null) g2048 = new Games.Game2048();
        if (a.equals("flappy")) flappy = new Games.Flappy();
        if (a.equals("pong")) pong = new Games.Pong();
        if (a.equals("mines")) mines = new Games.Mines();
        if (a.equals("xo")) xo = new Games.XO();
        if (a.equals("memory")) memory = new Games.Memory();
        if (a.equals("race")) race = new Games.Race();
        if (a.equals("space")) space = new Games.Space();
    }

    // ---------- drawing helpers ----------

    private void zone(int x, int y, int w, int h, Runnable r) { zones.add(new Zone(x, y, w, h, r)); }

    private void text(String s, int x, int y, int c) { fontRenderer.drawString(s, x, y, c); }
    private void center(String s, int y, int c) { text(s, sx + (sw - fontRenderer.getStringWidth(s)) / 2, y, c); }
    private String cut(String s, int w) { return fontRenderer.trimStringToWidth(s, w); }

    private void button(String label, int x, int y, int w, int bg, Runnable r) {
        round(x, y, w, 14, 6, 0xFF000000 | bg);
        String s = cut(label, w - 2);
        text(s, x + (w - fontRenderer.getStringWidth(s)) / 2, y + 3, 0xFFFFFF);
        zone(x, y, w, 14, r);
    }

    private void wide(String label, int y, int bg, Runnable r) { button(label, sx + 6, y, sw - 12, bg, r); }

    private void picture(String name, float x, float y, float w, float h, int argb) {
        GlStateManager.color((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
        GlStateManager.enableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        mc.getTextureManager().bindTexture(new ResourceLocation(RealPhone.ID, "textures/ui/" + name + ".png"));
        quad(x, y, w, h, 0, 0, 1, 1);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.color(1, 1, 1, 1);
    }

    private void quad(float x, float y, float w, float h, float u0, float v0, float u1, float v1) {
        Tessellator t = Tessellator.getInstance();
        BufferBuilder q = t.getBuffer();
        q.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        q.pos(x, y + h, 0).tex(u0, v1).endVertex();
        q.pos(x + w, y + h, 0).tex(u1, v1).endVertex();
        q.pos(x + w, y, 0).tex(u1, v0).endVertex();
        q.pos(x, y, 0).tex(u0, v0).endVertex();
        t.draw();
    }

    private void icon(String name, int x, int y, int size) { picture(name, x, y, size, size, 0xFFFFFFFF); }

    /** A smooth rounded rectangle: the quarters of a circle stretched into nine parts. */
    private void round(int x, int y, int w, int h, int radius, int argb) {
        float r = Math.min(radius, Math.min(w, h) / 2.0F);
        GlStateManager.color((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
        GlStateManager.enableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        mc.getTextureManager().bindTexture(new ResourceLocation(RealPhone.ID, "textures/ui/round.png"));
        float[] xs = {x, x + r, x + w - r, x + w}, ys = {y, y + r, y + h - r, y + h}, uv = {0, 0.5F, 0.5F, 1};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                quad(xs[i], ys[j], xs[i + 1] - xs[i], ys[j + 1] - ys[j], uv[i], uv[j], uv[i + 1], uv[j + 1]);
            }
        }
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.color(1, 1, 1, 1);
    }

    /** A list row with an icon. */
    private void row(String ic, String title, String note, int y, Runnable r) {
        round(sx + 3, y, sw - 6, 22, 7, 0xE62A2F3A);
        if (ic != null) icon(ic, sx + 6, y + 3, 16);
        int x = sx + (ic != null ? 26 : 8);
        text(cut(title, sx + sw - x - 6), x, y + (note.isEmpty() ? 7 : 3), 0xFFFFFF);
        if (!note.isEmpty()) text(cut(note, sx + sw - x - 6), x, y + 13, 0x9AA4B2);
        if (r != null) zone(sx + 3, y, sw - 6, 22, r);
    }

    /** A text box; the text survives while the phone is open. */
    private String field(String key, String hint, int x, int y, int w, int max) {
        GuiTextField f = fields.get(key);
        if (f == null) {
            f = new GuiTextField(0, fontRenderer, x, y, w, 13);
            f.setMaxStringLength(max);
            fields.put(key, f);
        }
        round(x - 1, y - 1, w + 2, 15, 6, f.isFocused() ? 0xFF4C9BFF : 0xFF4A5160);
        round(x, y, w, 13, 5, 0xFF14171D);
        f.setEnableBackgroundDrawing(false);
        f.x = x + 4;
        f.y = y + 3;
        f.width = w - 8;
        f.drawTextBox();
        if (f.getText().isEmpty() && !f.isFocused()) text(cut(hint, w - 6), x + 4, y + 3, 0x777777);
        shown.add(f);
        return f.getText().trim();
    }

    private String value(String key) {
        GuiTextField f = fields.get(key);
        return f == null ? "" : f.getText().trim();
    }

    private void clear(String key) { if (fields.containsKey(key)) fields.get(key).setText(""); }

    private void pager(int total, int per, int y) {
        if (total <= per) return;
        button("<", sx + 6, y, 24, 0x455A64, () -> page = Math.max(0, page - 1));
        button(">", sx + sw - 30, y, 24, 0x455A64, () -> page = Math.min((total - 1) / per, page + 1));
    }

    private void lines(List<String> all, int y, int bottom) {
        List<String> wrapped = new ArrayList<>();
        for (String s : all) wrapped.addAll(fontRenderer.listFormattedStringToWidth(s, sw - 10));
        int fit = Math.max(0, (bottom - y) / 10);
        for (int i = Math.max(0, wrapped.size() - fit); i < wrapped.size(); i++, y += 10) {
            text(wrapped.get(i), sx + 5, y, 0xE0E0E0);
        }
    }

    // ---------- frame ----------

    @Override
    public void drawScreen(int mx, int my, float pt) {
        framed = false;
        drawPhone();
        // the body goes on top so that the screen gets its rounded corners
        if (framed) picture("body_" + model.id, bodyX - 4, bodyY - 4, bodyW + 8, bodyH + 8, 0xFFFFFFFF);
    }

    private boolean framed;

    private void drawPhone() {
        zones.clear();
        shown.clear();
        ClientProxy.wantPreview = false;
        int h = Math.min(height - 6, 236), w = model.smart() ? 156 : 130;
        // on the right, so the world stays visible while walking
        int x = width - w - 10, y = (height - h) / 2;
        bodyX = x;
        bodyY = y;
        bodyW = w;
        bodyH = h;
        sx = x + 5;
        sy = y + 9;
        sw = w - 10;
        sh = h - 18;

        if (big && app.equals("tube") && !ClientProxy.watching().isEmpty()) {
            drawBig();
            return;
        }

        framed = true;
        drawRect(sx, sy, sx + sw, sy + sh, 0xFF000000);
        int wall = Math.floorMod(me().getInteger("wall"), WALLPAPERS.length);
        if (model.smart()) picture("wall" + wall, sx, sy, sw, sh, 0xFFFFFFFF);
        else drawRect(sx, sy, sx + sw, sy + sh, 0xFF2F4A2F);
        lookButtons(x - 58, y + h - 44);

        if (battery() <= 0) {
            mc.displayGuiScreen(null);
            return;
        }
        if (drawBoot()) return;
        zone(x + w + 1, y + 40, 8, 30, this::powerOff); // side power button

        // status bar; tapping it opens the control center
        drawRect(sx, sy, sx + sw, sy + 11, 0x66000000);
        text(clock(), sx + 7, sy + 2, 0xFFFFFF);
        String op = me().hasKey("op") ? me().getString("op") : "SIM";
        if (me().getBoolean("net")) op += " \u21c5";
        text(cut(op, sw - 74), sx + 36, sy + 2, 0xD5DDE5);
        String bat = battery() + "%";
        text(bat, sx + sw - 7 - fontRenderer.getStringWidth(bat), sy + 2, battery() < 20 ? 0xFF5252 : 0x81C784);
        zone(sx, sy, sw, 11, () -> center = !center);

        int top = sy + 13, bottom = sy + sh - 16;
        if (center) drawCenter(top);
        else if (ClientProxy.state.hasKey("call")) drawCall(top, bottom);
        else drawApp(top, bottom);

        // navigation bar
        drawRect(sx, sy + sh - 14, sx + sw, sy + sh, 0x99000000);
        center("\u25cb", sy + sh - 11, 0xE8ECF2);
        zone(sx + sw / 3, sy + sh - 14, sw / 3, 14, () -> open("home"));
        text("\u25c0", sx + 14, sy + sh - 11, 0xE8ECF2);
        zone(sx, sy + sh - 14, sw / 3, 14, this::back);
        text("\u25a1", sx + sw - 20, sy + sh - 11, 0xE8ECF2);
        zone(sx + 2 * sw / 3, sy + sh - 14, sw / 3, 14, () -> center = !center);

        if (System.currentTimeMillis() < ClientProxy.toastUntil) {
            List<String> t = fontRenderer.listFormattedStringToWidth(ClientProxy.toast, sw - 16);
            round(sx + 4, sy + 13, sw - 8, 6 + t.size() * 10, 8, 0xF5263244);
            for (int i = 0; i < t.size(); i++) text(t.get(i), sx + 8, sy + 16 + i * 10, 0xFFFFFF);
        }
        GlStateManager.color(1, 1, 1, 1);
    }

    /** Looking around for launchers where dragging is awkward. */
    private void lookButtons(int x, int y) {
        button("\u25b2", x + 16, y, 18, 0x333333, () -> mc.player.turn(0, 100));
        button("\u25c0", x - 2, y + 16, 18, 0x333333, () -> mc.player.turn(-150, 0));
        button("\u25b6", x + 34, y + 16, 18, 0x333333, () -> mc.player.turn(150, 0));
        button("\u25bc", x + 16, y + 30, 18, 0x333333, () -> mc.player.turn(0, -100));
    }

    private void micButton(int y) {
        wide(Voice.micOn ? "Mikrofon: YOQILGAN " + Voice.level : "Mikrofon: o'chiq", y, Voice.micOn ? 0x2E7D32 : 0x616161, () -> {
            if (Voice.micOn) Voice.stop();
            else if (Voice.start()) Voice.micOn = true;
            else ClientProxy.notifyUser(Voice.error);
        });
    }

    private void drawBig() {
        drawRect(0, 0, width, height, 0xFF000000);
        int w = Math.min(width - 8, (height - 8) * ClientProxy.VW / ClientProxy.VH), h = w * ClientProxy.VH / ClientProxy.VW;
        if (ClientProxy.video != null) ClientProxy.video.draw((width - w) / 2, (height - h) / 2, w, h);
        text(ClientProxy.watching() + "  " + ClientProxy.fps + " fps", 6, height - 12, 0xFFFFFF);
        text("Bosing: kichraytirish", width - 120, height - 12, 0xAAAAAA);
        zone(0, 0, width, height, () -> big = false);
    }

    private void back() {
        if (center) center = false;
        else if (!sub.isEmpty()) {
            sub = "";
            page = 0;
        } else open("home");
    }

    private void drawCenter(int y) {
        text("Nazorat markazi", sx + 6, y + 2, 0xFFFFFF);
        String[][] t = {{"internet", "wifi", "Internet"}, {"light", "torch", "Fonar"}, {"silent", "silent", "Jim"}, {"saver", "battery", "Tejash"}};
        for (int i = 0; i < t.length; i++) {
            final String key = t[i][0];
            int bx = sx + 4 + (i % 2) * (sw / 2 - 2), by = y + 14 + (i / 2) * 30;
            round(bx, by, sw / 2 - 6, 26, 10, me().getBoolean(key) ? 0xFF1E88E5 : 0xD937404F);
            icon(t[i][1], bx + 4, by + 5, 16);
            text(t[i][2], bx + 23, by + 9, 0xFFFFFF);
            zone(bx, by, sw / 2 - 6, 26, () -> Net.send("toggle", key));
        }
        int yy = y + 78;
        long kb = me().getLong("kb");
        String traffic = !me().hasKey("op") ? "tarif yo'q" : kb < 0 ? "cheksiz" : String.format("%.2f GB", kb / 1048576.0);
        text("Trafik: " + traffic, sx + 6, yy, 0xB0BEC5);
        text("Balans: " + me().getLong("money") + " so'm", sx + 6, yy + 11, 0xB0BEC5);
        text("Ochiq ilovalar (" + RECENT.size() + "/" + model.maxRecent() + ")", sx + 6, yy + 24, 0xFFFFFF);
        int i = 0;
        for (String a : RECENT) {
            int bx = sx + 6 + (i % 5) * 27, by = yy + 35 + (i / 5) * 24;
            icon(iconOf(a), bx, by, 20);
            zone(bx, by, 20, 20, () -> open(a));
            i++;
        }
    }

    private static String iconOf(String app) {
        return app.equals("operator") ? "operator" : app;
    }

    private void drawCall(int y, int bottom) {
        NBTTagCompound c = ClientProxy.state.getCompoundTag("call");
        icon("phone", sx + sw / 2 - 16, y + 8, 32);
        center(c.getString("peer"), y + 46, 0xFFFFFF);
        center(c.getString("number"), y + 57, 0x9AA4B2);
        if (c.getBoolean("active")) {
            List<String> l = new ArrayList<>();
            NBTTagList n = list(c, "lines", 8);
            for (int i = 0; i < n.tagCount(); i++) l.add(n.getStringTagAt(i));
            micButton(y + 68);
            lines(l, y + 85, bottom - 36);
            String s = field("say", "Gapiring (yozing)...", sx + 5, bottom - 33, sw - 40, 80);
            button("OK", sx + sw - 32, bottom - 33, 28, 0x1976D2, () -> {
                Net.send("call_say", s);
                clear("say");
            });
        } else {
            center(c.getBoolean("out") ? "Chaqirilmoqda..." : "Sizga qo'ng'iroq", y + 72, 0xFFE082);
            if (!c.getBoolean("out")) wide("Qabul qilish", bottom - 34, 0x2E7D32, () -> Net.send("answer"));
        }
        wide("Tugatish", bottom - 16, 0xC62828, () -> Net.send("hangup"));
    }

    private void drawApp(int y, int bottom) {
        switch (app) {
            case "home": home(y); break;
            case "phone": dial(y, bottom); break;
            case "sms": messages("sms", y, bottom); break;
            case "gram": gram(y, bottom); break;
            case "contacts": contacts(y, bottom); break;
            case "tube": tube(y, bottom); break;
            case "tariffs": tariffs(y, bottom); break;
            case "operator": operator(y, bottom); break;
            case "store": store(y); break;
            case "snake": snake(y, bottom); break;
            case "tetris": tetris(y, bottom); break;
            case "chess": chess(y, bottom); break;
            case "camera": camera(y); break;
            case "gallery": gallery(y, bottom); break;
            case "maps": maps(y); break;
            case "music": music(y); break;
            case "calc": calculator(y); break;
            case "notes": notes(y, bottom); break;
            case "clock": alarm(y); break;
            case "settings": settings(y); break;
            case "weather": weather(y); break;
            case "compass": compass(y); break;
            case "bank": bank(y); break;
            case "recorder": recorder(y); break;
            case "draw": paint(y); break;
            case "stopwatch": stopwatch(y); break;
            case "g2048": game2048(y); break;
            case "flappy": flappy(y, bottom); break;
            case "games": games(y, bottom); break;
            case "pong": pong(y, bottom); break;
            case "mines": mines(y); break;
            case "xo": xo(y); break;
            case "memory": pairs(y); break;
            case "race": race(y, bottom); break;
            case "space": space(y, bottom); break;
            default: open("home");
        }
    }

    // ---------- apps ----------

    private void home(int y) {
        List<String[]> apps = new ArrayList<>();
        apps.add(new String[]{"phone", "Aloqa"});
        apps.add(new String[]{"sms", "SMS"});
        apps.add(new String[]{"contacts", "Kontakt"});
        if (model.smart()) {
            apps.add(new String[]{"gram", "MineGram"});
            apps.add(new String[]{"tube", "MineTube"});
            apps.add(new String[]{"store", "PlayMine"});
        }
        apps.add(new String[]{"tariffs", "Tariflar"});
        if (model.smart()) {
            if (me().hasKey("op")) apps.add(new String[]{"operator", me().getString("op")});
            apps.add(new String[]{"camera", "Kamera"});
            apps.add(new String[]{"gallery", "Galereya"});
            apps.add(new String[]{"maps", "Xarita"});
            apps.add(new String[]{"music", "Musiqa"});
            apps.add(new String[]{"calc", "Hisob"});
            apps.add(new String[]{"notes", "Qayd"});
            apps.add(new String[]{"bank", "MineBank"});
            apps.add(new String[]{"weather", "Ob-havo"});
            apps.add(new String[]{"compass", "Kompas"});
            apps.add(new String[]{"recorder", "Diktofon"});
            apps.add(new String[]{"draw", "Rasm"});
            apps.add(new String[]{"stopwatch", "Sekund"});
        }
        apps.add(new String[]{"clock", "Soat"});
        apps.add(new String[]{"settings", "Sozlama"});
        if (!model.smart()) apps.add(new String[]{"snake", "Ilon"});
        if (model.smart()) apps.add(new String[]{"games", "O'yinlar"});
        if (!model.smart()) {
            grid(apps, y + 2, 3, (sy + sh - 15 - y) / ((apps.size() + 2) / 3));
            return;
        }
        List<String[]> dock = new ArrayList<>();
        for (String id : new String[]{"phone", "sms", "camera", "settings"}) {
            for (int i = 0; i < apps.size(); i++) {
                if (apps.get(i)[0].equals(id)) dock.add(apps.remove(i));
            }
        }
        int dockY = sy + sh - 45, space = dockY - 11 - y;
        // the clock widget is dropped when the game window is too low for it
        if (space >= 130) {
            round(sx + 6, y + 2, sw - 12, 36, 12, 0x73000000);
            GlStateManager.pushMatrix();
            GlStateManager.translate(sx + 13, y + 7, 0);
            GlStateManager.scale(2.0F, 2.0F, 1);
            text(clock(), 0, 0, 0xFFFFFF);
            GlStateManager.popMatrix();
            String op = me().hasKey("op") ? me().getString("op") : "SIM yo'q";
            small(op, sx + 13, y + 27, 0xD5DDE5);
            icon("weather", sx + sw - 38, y + 8, 24);
            y += 42;
            space -= 42;
        }
        int rows = Math.max(2, Math.min(4, space / 32)), rowH = Math.min(38, space / rows), per = rows * 4;
        int pages = (apps.size() + per - 1) / per;
        page = Math.max(0, Math.min(page, pages - 1));
        grid(apps.subList(page * per, Math.min(apps.size(), (page + 1) * per)), y + 2, 4, rowH);
        for (int i = 0; i < pages; i++) {
            final int p = i;
            int px = sx + sw / 2 - pages * 6 + i * 12;
            round(px + 3, dockY - 8, 5, 5, 3, i == page ? 0xFFFFFFFF : 0x70FFFFFF);
            zone(px, dockY - 11, 12, 10, () -> page = p);
        }
        if (page > 0) button("<", sx + 6, dockY - 12, 20, 0x2A2F3A, () -> page--);
        if (page < pages - 1) button(">", sx + sw - 26, dockY - 12, 20, 0x2A2F3A, () -> page++);
        round(sx + 5, dockY, sw - 10, 29, 12, 0x80101318);
        int cell = (sw - 10) / 4;
        for (int i = 0; i < dock.size(); i++) {
            final String id = dock.get(i)[0];
            icon(iconOf(id), sx + 5 + i * cell + (cell - 23) / 2, dockY + 3, 23);
            zone(sx + 5 + i * cell, dockY, cell, 29, () -> open(id));
        }
    }

    private void small(String s, float cx, float y, int color) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, y, 0);
        GlStateManager.scale(0.75F, 0.75F, 1);
        text(s, 0, 0, color);
        GlStateManager.popMatrix();
    }

    private void grid(List<String[]> apps, int y, int cols, int rowH) {
        int cell = sw / cols;
        for (int i = 0; i < apps.size(); i++) {
            final String id = apps.get(i)[0];
            int bx = sx + (i % cols) * cell, by = y + (i / cols) * rowH;
            int is = Math.min(26, rowH - 9);
            icon(iconOf(id), bx + (cell - is) / 2, by, is);
            String n = cut(apps.get(i)[1], cell * 4 / 3);
            small(n, bx + (cell - fontRenderer.getStringWidth(n) * 0.75F) / 2, by + is + 1, 0xFFFFFF);
            zone(bx, by, cell, rowH, () -> open(id));
        }
    }

    private void dial(int y, int bottom) {
        center("Mening nomerim: " + (me().getString("number").isEmpty() ? "yo'q" : me().getString("number")), y + 1, 0x9AA4B2);
        String n = field("dial", "Nomer", sx + 6, y + 13, sw - 12, 12);
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "<", "0", "C"};
        GuiTextField f = fields.get("dial");
        for (int i = 0; i < keys.length; i++) {
            final String k = keys[i];
            button(k, sx + 8 + (i % 3) * ((sw - 16) / 3), y + 30 + (i / 3) * 18, (sw - 16) / 3 - 3, 0x37474F, () -> {
                String s = f.getText();
                if (k.equals("C")) f.setText("");
                else if (k.equals("<")) f.setText(s.isEmpty() ? s : s.substring(0, s.length() - 1));
                else f.setText(s + k);
                ClientProxy.beep(SoundEvents.UI_BUTTON_CLICK, 1.4F);
            });
        }
        wide("Qo'ng'iroq qilish", y + 104, 0x2E7D32, () -> Net.send("call", n));
        if (me().getString("number").isEmpty()) wide("Nomer olish", y + 122, 0x1976D2, () -> open("settings"));
    }

    private String nameFor(String number) {
        NBTTagList c = list(me(), "contacts", 10);
        for (int i = 0; i < c.tagCount(); i++) {
            if (c.getCompoundTagAt(i).getString("number").equals(number)) return c.getCompoundTagAt(i).getString("name");
        }
        return number;
    }

    /** SMS and MineGram private chats share this. */
    private void messages(String kind, int y, int bottom) {
        String mine = me().getString("number");
        NBTTagList all = list(me(), "msgs", 10);
        if (sub.equals("chat")) {
            text(cut((kind.equals("gram") ? "MineGram: " : "SMS: ") + nameFor(peer), sw - 8), sx + 5, y + 1, 0x64B5F6);
            List<String> l = new ArrayList<>();
            for (int i = 0; i < all.tagCount(); i++) {
                NBTTagCompound m = all.getCompoundTagAt(i);
                if (!m.getString("kind").equals(kind)) continue;
                boolean out = m.getString("from").equals(mine) && m.getString("to").equals(peer);
                boolean in = m.getString("from").equals(peer) && m.getString("to").equals(mine);
                if (out) l.add("\u00a7aSiz: \u00a7r" + m.getString("text"));
                else if (in) l.add("\u00a7e" + nameFor(peer) + ": \u00a7r" + m.getString("text"));
            }
            lines(l, y + 13, bottom - 18);
            String s = field(kind + "text", "Xabar...", sx + 5, bottom - 15, sw - 58, 100);
            button("\u2316", sx + sw - 50, bottom - 15, 16, 0x2E7D32, () -> {
                BlockPos at = new BlockPos(mc.player);
                Net.send("msg", peer, "Men shu yerdaman: " + at.getX() + " " + at.getY() + " " + at.getZ(), kind);
            });
            button("\u27a4", sx + sw - 32, bottom - 15, 28, 0x1976D2, () -> {
                Net.send("msg", peer, s, kind);
                clear(kind + "text");
            });
            return;
        }
        String n = field(kind + "num", "Nomer yozing", sx + 5, y + 2, sw - 46, 12);
        button("Ochish", sx + sw - 40, y + 1, 36, 0x1976D2, () -> {
            if (!n.isEmpty()) {
                peer = n;
                sub = "chat";
            }
        });
        Map<String, String> last = new java.util.LinkedHashMap<>();
        for (int i = all.tagCount() - 1; i >= 0; i--) {
            NBTTagCompound m = all.getCompoundTagAt(i);
            if (!m.getString("kind").equals(kind)) continue;
            String other = m.getString("from").equals(mine) ? m.getString("to") : m.getString("from");
            last.putIfAbsent(other, m.getString("text"));
        }
        int yy = y + 20;
        for (Map.Entry<String, String> e : last.entrySet()) {
            if (yy + 22 > bottom) break;
            row(kind.equals("gram") ? "gram" : "sms", nameFor(e.getKey()), e.getValue(), yy, () -> {
                peer = e.getKey();
                sub = "chat";
            });
            yy += 24;
        }
    }

    private void gram(int y, int bottom) {
        if (!me().getBoolean("net")) {
            icon("wifi", sx + sw / 2 - 16, y + 30, 32);
            center("Internet yoki tarif yo'q", y + 72, 0xFF8A80);
            wide("Tariflar", y + 90, 0x1976D2, () -> open("tariffs"));
            return;
        }
        NBTTagList groups = list(ClientProxy.state, "groups", 10);
        if (sub.equals("chat")) {
            messages("gram", y, bottom);
        } else if (sub.equals("group")) {
            NBTTagCompound g = Data.find(groups, group);
            if (g == null) {
                sub = "groups";
                return;
            }
            text(cut(group + " (" + list(g, "members", 8).tagCount() + " a'zo)", sw - 8), sx + 5, y + 1, 0x64B5F6);
            String add = field("gadd", "Nomer qo'shish", sx + 5, y + 12, sw - 36, 12);
            button("+", sx + sw - 28, y + 11, 24, 0x2E7D32, () -> {
                Net.send("group_add", group, add);
                clear("gadd");
            });
            List<String> l = new ArrayList<>();
            NBTTagList m = list(g, "msgs", 10);
            for (int i = 0; i < m.tagCount(); i++) {
                l.add("\u00a7e" + m.getCompoundTagAt(i).getString("from") + ": \u00a7r" + m.getCompoundTagAt(i).getString("text"));
            }
            lines(l, y + 29, bottom - 18);
            String s = field("gtext", "Xabar...", sx + 5, bottom - 15, sw - 40, 100);
            button("\u27a4", sx + sw - 32, bottom - 15, 28, 0x1976D2, () -> {
                Net.send("group_msg", group, s);
                clear("gtext");
            });
        } else if (sub.equals("groups")) {
            String n = field("gnew", "Yangi guruh", sx + 5, y + 2, sw - 46, 14);
            button("Ochish", sx + sw - 40, y + 1, 36, 0x2E7D32, () -> {
                Net.send("group_new", n);
                clear("gnew");
            });
            int yy = y + 20;
            for (int i = page * 5; i < Math.min(groups.tagCount(), page * 5 + 5); i++, yy += 24) {
                String name = groups.getCompoundTagAt(i).getString("name");
                row("contacts", name, "guruh", yy, () -> {
                    group = name;
                    sub = "group";
                });
            }
            pager(groups.tagCount(), 5, bottom - 15);
        } else {
            messages("gram", y, bottom - 18);
            wide("Guruhlar (" + groups.tagCount() + ")", bottom - 15, 0x0288D1, () -> {
                sub = "groups";
                page = 0;
            });
        }
    }

    private void contacts(int y, int bottom) {
        String n = field("cname", "Ism", sx + 5, y + 2, sw - 10, 14);
        String num = field("cnum", "Nomer", sx + 5, y + 18, sw - 36, 12);
        button("+", sx + sw - 28, y + 17, 24, 0x2E7D32, () -> {
            Net.send("contact_add", n, num);
            clear("cname");
            clear("cnum");
        });
        NBTTagList c = list(me(), "contacts", 10);
        int per = Math.max(1, (bottom - y - 54) / 24), yy = y + 36;
        for (int i = page * per; i < Math.min(c.tagCount(), page * per + per); i++, yy += 24) {
            final int idx = i;
            String number = c.getCompoundTagAt(i).getString("number");
            row("contacts", c.getCompoundTagAt(i).getString("name"), number, yy, null);
            button("\u260e", sx + sw - 54, yy + 4, 15, 0x2E7D32, () -> Net.send("call", number));
            button("\u2709", sx + sw - 37, yy + 4, 15, 0x1976D2, () -> {
                open("sms");
                peer = number;
                sub = "chat";
            });
            button("x", sx + sw - 20, yy + 4, 14, 0xC62828, () -> Net.send("contact_del", "" + idx));
        }
        pager(c.tagCount(), per, bottom - 15);
    }

    private void tube(int y, int bottom) {
        String watching = ClientProxy.watching();
        NBTTagList lives = list(ClientProxy.state, "lives", 10);
        if (!me().getBoolean("net")) {
            icon("wifi", sx + sw / 2 - 16, y + 30, 32);
            center("Internet yoki tarif yo'q", y + 72, 0xFF8A80);
            wide("Tariflar", y + 90, 0x1976D2, () -> open("tariffs"));
            return;
        }
        if (!watching.isEmpty()) {
            NBTTagCompound l = Data.find(lives, watching);
            int vw = sw - 4, vh = vw * ClientProxy.VH / ClientProxy.VW;
            drawRect(sx + 2, y, sx + 2 + vw, y + vh, 0xFF000000);
            if (ClientProxy.video != null) ClientProxy.video.draw(sx + 2, y, vw, vh);
            if (System.currentTimeMillis() - ClientProxy.lastFrame > 3000) center("kutilmoqda...", y + vh / 2, 0xFFFFFF);
            zone(sx + 2, y, vw, vh, () -> big = true);
            if (l == null) return;
            text(cut(watching + "  " + ClientProxy.fps + " fps  \u263a" + l.getInteger("viewers"), sw - 8), sx + 5, y + vh + 3, 0xFFFFFF);
            int by = y + vh + 14, third = (sw - 8) / 3;
            button("\u2665 " + l.getInteger("likes"), sx + 4, by, third - 2, 0xAD1457, () -> Net.send("like"));
            button(ClientProxy.pip ? "Oyna: on" : "Oyna: off", sx + 4 + third, by, third - 2, 0x455A64, () -> ClientProxy.pip = !ClientProxy.pip);
            button("Chiqish", sx + 4 + 2 * third, by, third - 2, 0xC62828, () -> Net.send("leave"));
            comments(l, by + 17, bottom);
        } else if (ClientProxy.streaming()) {
            NBTTagCompound l = Data.find(lives, ClientProxy.state.getString("name"));
            center("\u25cf Siz jonli efirdasiz", y + 4, 0xFF5252);
            if (l == null) return;
            center("Tomoshabin: " + l.getInteger("viewers") + "   \u2665 " + l.getInteger("likes"), y + 17, 0xFFFFFF);
            wide("Efirni tugatish", y + 30, 0xC62828, () -> Net.send("live_stop"));
            button("Tezlik: " + ClientProxy.fpsLimit + " fps", sx + 6, y + 47, sw - 12, 0x455A64,
                    () -> ClientProxy.fpsLimit = ClientProxy.fpsLimit >= 8 ? 3 : ClientProxy.fpsLimit >= 5 ? 8 : 5);
            wide("O'zim ko'rish (sinov)", y + 64, 0x1976D2,
                    () -> Net.send("watch", ClientProxy.state.getString("name")));
            micButton(y + 81);
            comments(l, y + 98, bottom);
        } else {
            wide("\u25cf Jonli efir boshlash", y + 2, 0xC62828, () -> Net.send("live_start"));
            if (lives.tagCount() == 0) center("Hozir efir yo'q", y + 30, 0x9AA4B2);
            int yy = y + 20;
            for (int i = 0; i < Math.min(5, lives.tagCount()); i++, yy += 24) {
                NBTTagCompound l = lives.getCompoundTagAt(i);
                String name = l.getString("name");
                row("tube", name, "\u263a " + l.getInteger("viewers") + "  \u2665 " + l.getInteger("likes"), yy,
                        () -> Net.send("watch", name));
            }
        }
    }

    private void comments(NBTTagCompound live, int y, int bottom) {
        List<String> l = new ArrayList<>();
        NBTTagList n = list(live, "comments", 8);
        for (int i = 0; i < n.tagCount(); i++) l.add(n.getStringTagAt(i));
        lines(l, y, bottom - 18);
        String s = field("comment", "Izoh...", sx + 5, bottom - 15, sw - 40, 80);
        button("\u27a4", sx + sw - 32, bottom - 15, 28, 0x1976D2, () -> {
            Net.send("comment", s);
            clear("comment");
        });
    }

    private static String gb(int gb) { return gb < 0 ? "cheksiz" : gb + " GB"; }

    private void tariffs(int y, int bottom) {
        NBTTagList ops = list(ClientProxy.state, "ops", 10);
        String mine = ClientProxy.state.getString("name");
        text("Balans: " + me().getLong("money") + " so'm", sx + 5, y + 1, 0xFFE082);
        if (sub.equals("tariffs")) {
            NBTTagCompound op = Data.find(ops, group);
            if (op == null) {
                sub = "";
                return;
            }
            NBTTagList t = list(op, "tariffs", 10);
            int yy = y + 13;
            for (int i = 0; i < t.tagCount(); i++, yy += 24) {
                final int idx = i;
                NBTTagCompound tf = t.getCompoundTagAt(i);
                row("tariffs", tf.getString("name") + "  " + gb(tf.getInteger("gb")), tf.getInteger("price") + " so'm / 30 kun", yy,
                        () -> Net.send("buy", group, "" + idx));
            }
            if (t.tagCount() == 0) center("Tarif hali yo'q", y + 30, 0x9AA4B2);
            return;
        }
        if (sub.equals("new")) {
            center("Yangi kompaniya", y + 14, 0xFFFFFF);
            String n = field("opname", "Kompaniya nomi", sx + 6, y + 28, sw - 12, 14);
            drawRect(sx + 6, y + 46, sx + sw - 6, y + 60, 0xFF000000 | COLORS[color]);
            center("Rang (bosing)", y + 49, 0xFFFFFF);
            zone(sx + 6, y + 46, sw - 12, 14, () -> color = (color + 1) % COLORS.length);
            wide("Ochish", y + 66, 0x2E7D32, () -> {
                Net.send("op_new", n, "" + COLORS[color]);
                sub = "";
            });
            return;
        }
        boolean owns = false;
        int per = 5, yy = y + 13;
        for (int i = 0; i < ops.tagCount(); i++) owns |= ops.getCompoundTagAt(i).getString("owner").equals(mine);
        for (int i = page * per; i < Math.min(ops.tagCount(), page * per + per); i++, yy += 24) {
            NBTTagCompound op = ops.getCompoundTagAt(i);
            String name = op.getString("name");
            round(sx + 3, yy, sw - 6, 22, 7, 0xFF000000 | op.getInteger("color"));
            text(name, sx + 9, yy + 3, 0xFFFFFF);
            text(list(op, "tariffs", 10).tagCount() + " ta tarif", sx + 9, yy + 13, 0xEEEEEE);
            zone(sx + 3, yy, sw - 6, 22, () -> {
                group = name;
                sub = "tariffs";
            });
        }
        pager(ops.tagCount(), per, bottom - 15);
        if (owns) wide("Mening kompaniyam", bottom - 31, 0x6A1B9A, () -> open("operator"));
        else wide("Kompaniya ochish", bottom - 31, 0x6A1B9A, () -> sub = "new");
    }

    private void operator(int y, int bottom) {
        NBTTagList ops = list(ClientProxy.state, "ops", 10);
        NBTTagCompound own = null;
        for (int i = 0; i < ops.tagCount(); i++) {
            if (ops.getCompoundTagAt(i).getString("owner").equals(ClientProxy.state.getString("name"))) own = ops.getCompoundTagAt(i);
        }
        NBTTagCompound op = me().hasKey("op") ? Data.find(ops, me().getString("op")) : null;
        if (sub.equals("") && op != null) {
            round(sx + 3, y, sw - 6, 66, 9, 0xFF000000 | op.getInteger("color"));
            center(op.getString("name"), y + 4, 0xFFFFFF);
            center("Nomer: " + me().getString("number"), y + 16, 0xFFFFFF);
            center("Tarif: " + me().getString("tariff") + " (" + me().getLong("days") + " kun)", y + 28, 0xFFFFFF);
            long kb = me().getLong("kb");
            center("Trafik: " + (kb < 0 ? "cheksiz" : String.format("%.2f GB", kb / 1048576.0)), y + 40, 0xFFFFFF);
            center("Balans: " + me().getLong("money") + " so'm", y + 52, 0xFFFFFF);
            wide("Tarifni almashtirish", y + 72, 0x1976D2, () -> open("tariffs"));
            if (own != null) wide("Kompaniyamni boshqarish", y + 90, 0x6A1B9A, () -> sub = "own");
            return;
        }
        if (own == null) {
            center("Avval tarif oling", y + 30, 0x9AA4B2);
            wide("Tariflar", y + 48, 0x1976D2, () -> open("tariffs"));
            return;
        }
        center(own.getString("name") + " (sizniki)", y + 1, 0xFFE082);
        String n = field("tname", "Tarif nomi", sx + 5, y + 12, sw - 10, 12);
        String p = field("tprice", "Narx", sx + 5, y + 28, (sw - 14) / 2, 8);
        String g = field("tgb", "GB (-1 = \u221e)", sx + 9 + (sw - 14) / 2, y + 28, (sw - 14) / 2, 4);
        wide("Tarif qo'shish", y + 44, 0x2E7D32, () -> {
            Net.send("op_tariff", n, p, g);
            clear("tname");
        });
        NBTTagList t = list(own, "tariffs", 10);
        int yy = y + 62;
        for (int i = 0; i < t.tagCount() && yy + 14 <= bottom; i++, yy += 16) {
            final int idx = i;
            NBTTagCompound tf = t.getCompoundTagAt(i);
            text(cut(tf.getString("name") + " " + gb(tf.getInteger("gb")) + " " + tf.getInteger("price"), sw - 26), sx + 6, yy + 3, 0xFFFFFF);
            button("x", sx + sw - 18, yy, 14, 0xC62828, () -> Net.send("op_del", "" + idx));
        }
    }

    private void store(int y) {
        text("Play Mine", sx + 6, y + 2, 0x81C784);
        String[][] g = GAMES;
        int per = 5;
        page = Math.min(page, (g.length - 1) / per);
        pager(g.length, per, y + 15 + per * 26);
        for (int i = page * per; i < Math.min(g.length, page * per + per); i++) {
            final String id = g[i][0];
            boolean has = me().getBoolean("game_" + id);
            int yy = y + 15 + (i - page * per) * 26;
            row(id, g[i][1], has ? "o'rnatilgan" : "bepul", yy, has ? () -> open(id) : null);
            button(has ? "O'chirish" : "Yuklash", sx + sw - 54, yy + 4, 48, has ? 0x757575 : 0x2E7D32, () -> {
                if (!has && !me().getBoolean("net")) ClientProxy.notifyUser("Yuklash uchun internet kerak");
                else Net.send("install", id);
            });
        }
    }

    private void snake(int y, int bottom) {
        snake.update();
        int c = 7, x0 = sx + (sw - Games.Snake.W * c) / 2;
        text("Hisob: " + snake.score + (snake.over ? "  Tugadi!" : ""), sx + 5, y, 0xFFFFFF);
        drawRect(x0, y + 10, x0 + Games.Snake.W * c, y + 10 + Games.Snake.H * c, 0xFF0D1F12);
        for (int[] p : snake.body) drawRect(x0 + p[0] * c, y + 10 + p[1] * c, x0 + p[0] * c + 6, y + 16 + p[1] * c, 0xFF66BB6A);
        drawRect(x0 + snake.fx * c, y + 10 + snake.fy * c, x0 + snake.fx * c + 6, y + 16 + snake.fy * c, 0xFFEF5350);
        int by = y + 13 + Games.Snake.H * c, m = sx + sw / 2;
        button("\u25b2", m - 16, by, 32, 0x455A64, () -> snake.turn(0, -1));
        button("\u25c0", m - 50, by + 15, 32, 0x455A64, () -> snake.turn(-1, 0));
        button("\u25bc", m - 16, by + 15, 32, 0x455A64, () -> snake.turn(0, 1));
        button("\u25b6", m + 18, by + 15, 32, 0x455A64, () -> snake.turn(1, 0));
        if (snake.over) button("Qayta", m + 18, by, 36, 0x2E7D32, () -> snake = new Games.Snake());
    }

    private void tetris(int y, int bottom) {
        tetris.update();
        int c = Math.max(5, (bottom - y - 30) / Games.Tetris.H), x0 = sx + (sw - Games.Tetris.W * c) / 2;
        text("Hisob: " + tetris.score + (tetris.over ? "  Tugadi!" : ""), sx + 5, y, 0xFFFFFF);
        drawRect(x0, y + 10, x0 + Games.Tetris.W * c, y + 10 + Games.Tetris.H * c, 0xFF000000);
        for (int r = 0; r < Games.Tetris.H; r++) {
            for (int k = 0; k < Games.Tetris.W; k++) {
                if (tetris.board[r][k] != 0) drawRect(x0 + k * c, y + 10 + r * c, x0 + k * c + c - 1, y + 9 + (r + 1) * c, tetris.board[r][k]);
            }
        }
        if (!tetris.over) {
            for (int[] p : tetris.piece) {
                int px = x0 + (tetris.px + p[0]) * c, py = y + 10 + (tetris.py + p[1]) * c;
                drawRect(px, py, px + c - 1, py + c - 1, Games.Tetris.COLORS[tetris.kind]);
            }
        }
        int by = bottom - 15, q = (sw - 8) / 4;
        button("\u25c0", sx + 4, by, q - 2, 0x455A64, () -> tetris.move(-1));
        button("\u21bb", sx + 4 + q, by, q - 2, 0x1976D2, () -> tetris.rotate());
        button("\u25bc", sx + 4 + 2 * q, by, q - 2, 0x6A1B9A, () -> tetris.drop());
        button("\u25b6", sx + 4 + 3 * q, by, q - 2, 0x455A64, () -> tetris.move(1));
        if (tetris.over) wide("Qayta", y + 60, 0x2E7D32, () -> tetris = new Games.Tetris());
    }

    private void chess(int y, int bottom) {
        chess.update();
        int c = sw / 8, x0 = sx + (sw - c * 8) / 2;
        center(chess.result.isEmpty() ? "Siz oqlar bilan" : chess.result, y, 0xFFFFFF);
        String[] glyph = {"", "\u265f", "\u265e", "\u265d", "\u265c", "\u265b", "\u265a"};
        for (int i = 0; i < 64; i++) {
            final int sq = i;
            int px = x0 + (i % 8) * c, py = y + 11 + (i / 8) * c;
            int bg = i == chess.selected ? 0xFF42A5F5 : (i % 8 + i / 8) % 2 == 0 ? 0xFFCBB38B : 0xFF8B6B4A;
            drawRect(px, py, px + c, py + c, bg);
            int p = chess.b[i];
            if (p != 0) {
                String s = glyph[Math.abs(p)];
                text(s, px + (c - fontRenderer.getStringWidth(s)) / 2 + 1, py + (c - 8) / 2, p > 0 ? 0xFFFFFF : 0x000000);
            }
            zone(px, py, c, c, () -> chess.tap(sq));
        }
        wide("Yangi o'yin", y + 15 + c * 8, 0x455A64, () -> chess = new Games.Chess());
    }

    private void camera(int y) {
        ClientProxy.wantPreview = true;
        int vw = sw - 4, vh = vw * ClientProxy.VH / ClientProxy.VW;
        drawRect(sx + 2, y + 10, sx + 2 + vw, y + 10 + vh, 0xFF000000);
        if (ClientProxy.preview != null) ClientProxy.preview.draw(sx + 2, y + 10, vw, vh);
        text("Rasm: " + ClientProxy.photos().length + "/" + model.maxPhotos(), sx + 5, y, 0xFFFFFF);
        icon("camera", sx + sw / 2 - 16, y + vh + 20, 32);
        zone(sx + sw / 2 - 16, y + vh + 20, 32, 32, () -> ClientProxy.wantPhoto = true);
        wide("Galereya", y + vh + 58, 0x455A64, () -> open("gallery"));
    }

    private void gallery(int y, int bottom) {
        File[] f = ClientProxy.photos();
        if (f.length == 0) {
            center("Rasm yo'q", y + 40, 0x9AA4B2);
            wide("Kamera", y + 60, 0x1976D2, () -> open("camera"));
            return;
        }
        photo = Math.max(0, Math.min(photo, f.length - 1));
        if (shot == null || shotIndex != photo) {
            if (shot != null) shot.free();
            shot = ClientProxy.loadPhoto(f[photo]);
            shotIndex = photo;
        }
        int vw = sw - 4, vh = vw * 9 / 16;
        if (shot != null) shot.draw(sx + 2, y + 30, vw, vh);
        center((photo + 1) + " / " + f.length, y + 4, 0xFFFFFF);
        button("<", sx + 6, y + vh + 40, 30, 0x455A64, () -> photo = (photo + f.length - 1) % f.length);
        button("O'chirish", sx + sw / 2 - 26, y + vh + 40, 52, 0xC62828, () -> {
            f[photo].delete();
            shotIndex = -1;
        });
        button(">", sx + sw - 36, y + vh + 40, 30, 0x455A64, () -> photo = (photo + 1) % f.length);
    }

    private void maps(int y) {
        int n = 48, c = Math.max(2, (sw - 8) / n), x0 = sx + (sw - n * c) / 2;
        BlockPos at = new BlockPos(mc.player);
        if (map == null || System.currentTimeMillis() - mapTime > 1000) {
            mapTime = System.currentTimeMillis();
            map = new int[n * n];
            for (int i = 0; i < n * n; i++) {
                BlockPos top = mc.world.getHeight(at.add((i % n - n / 2) * 2, 0, (i / n - n / 2) * 2)).down();
                if (top.getY() > 0) map[i] = 0xFF000000 | mc.world.getBlockState(top).getMapColor(mc.world, top).colorValue;
                else map[i] = 0xFF222222;
            }
        }
        for (int i = 0; i < n * n; i++) {
            int px = x0 + (i % n) * c, py = y + 2 + (i / n) * c;
            drawRect(px, py, px + c, py + c, map[i]);
        }
        int mid = x0 + n / 2 * c, my = y + 2 + n / 2 * c;
        drawRect(mid - 2, my - 2, mid + 2, my + 2, 0xFFFF1744);
        center("N", y + 3, 0xFFFFFF);
        center("X " + at.getX() + "  Y " + at.getY() + "  Z " + at.getZ(), y + 5 + n * c, 0xFFFFFF);
    }

    private void music(int y) {
        String[] names = {"Cat", "Blocks", "Chirp", "Mall", "Mellohi", "Stal"};
        net.minecraft.util.SoundEvent[] s = {SoundEvents.RECORD_CAT, SoundEvents.RECORD_BLOCKS, SoundEvents.RECORD_CHIRP,
                SoundEvents.RECORD_MALL, SoundEvents.RECORD_MELLOHI, SoundEvents.RECORD_STAL};
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            row("music", names[i], "", y + 2 + i * 24, () -> {
                stopMusic();
                music = PositionedSoundRecord.getMasterRecord(s[k], 1.0F);
                mc.getSoundHandler().playSound(music);
            });
        }
        wide("To'xtatish", y + 2 + names.length * 24, 0xC62828, this::stopMusic);
    }

    private void stopMusic() {
        if (music != null) mc.getSoundHandler().stopSound(music);
        music = null;
    }

    private void calculator(int y) {
        round(sx + 5, y + 2, sw - 10, 22, 8, 0xFF000000);
        String shownText = calc.isEmpty() ? "0" : calc;
        text(shownText, sx + sw - 9 - fontRenderer.getStringWidth(shownText), y + 9, 0xFFFFFF);
        String[] k = {"7", "8", "9", "/", "4", "5", "6", "*", "1", "2", "3", "-", "C", "0", ".", "+", "<", "="};
        int q = (sw - 10) / 4;
        for (int i = 0; i < k.length; i++) {
            final String key = k[i];
            button(key, sx + 6 + (i % 4) * q, y + 30 + (i / 4) * 20, key.equals("=") ? q * 3 - 3 : q - 3,
                    "/*-+=".contains(key) ? 0xEF6C00 : 0x37474F, () -> press(key));
        }
    }

    private void press(String k) {
        if (k.equals("C")) calc = "";
        else if (k.equals("<")) calc = calc.isEmpty() ? "" : calc.substring(0, calc.length() - 1);
        else if (k.equals("=")) calc = evaluate(calc);
        else if (calc.length() < 20) calc = calc.equals("Xato") ? k : calc + k;
    }

    /** + - * / with the usual precedence. */
    private static String evaluate(String s) {
        try {
            double total = 0, term = 0;
            char add = '+', mul = 0;
            int i = 0;
            while (i < s.length()) {
                int j = i + (s.charAt(i) == '-' ? 1 : 0);
                while (j < s.length() && "+-*/".indexOf(s.charAt(j)) < 0) j++;
                double v = Double.parseDouble(s.substring(i, j));
                term = mul == '*' ? term * v : mul == '/' ? term / v : v;
                char op = j < s.length() ? s.charAt(j) : 0;
                if (op == '*' || op == '/') mul = op;
                else {
                    total = add == '+' ? total + term : total - term;
                    add = op;
                    mul = 0;
                }
                i = j + 1;
            }
            if (Double.isInfinite(total) || Double.isNaN(total)) return "Xato";
            return total == Math.rint(total) && Math.abs(total) < 1e15 ? String.valueOf((long) total) : String.valueOf(total);
        } catch (RuntimeException e) {
            return "Xato";
        }
    }

    private void notes(int y, int bottom) {
        String s = field("note", "Yangi qayd", sx + 5, y + 2, sw - 36, 80);
        button("+", sx + sw - 28, y + 1, 24, 0x2E7D32, () -> {
            Net.send("note_add", s);
            clear("note");
        });
        NBTTagList n = list(me(), "notes", 8);
        int yy = y + 20;
        for (int i = n.tagCount() - 1; i >= 0; i--) {
            final int idx = i;
            List<String> l = fontRenderer.listFormattedStringToWidth(n.getStringTagAt(i), sw - 30);
            if (yy + l.size() * 10 > bottom) break;
            round(sx + 3, yy - 1, sw - 6, l.size() * 10 + 2, 5, 0xF04E4420);
            for (int k = 0; k < l.size(); k++) text(l.get(k), sx + 6, yy + 1 + k * 10, 0xFFF59D);
            button("x", sx + sw - 19, yy - 1, 14, 0xC62828, () -> Net.send("note_del", "" + idx));
            yy += Math.max(16, l.size() * 10 + 4);
        }
    }

    private void alarm(int y) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(sx + sw / 2.0F, y + 8, 0);
        GlStateManager.scale(3, 3, 1);
        text(clock(), -fontRenderer.getStringWidth(clock()) / 2, 0, 0xFFFFFF);
        GlStateManager.popMatrix();
        long day = mc.world.getWorldTime() / 24000 + 1;
        center(day + "-kun", y + 36, 0x9AA4B2);
        int al = me().getInteger("alarm");
        center(al < 0 ? "Budilnik o'chiq" : String.format("Budilnik: %02d:%02d", al / 60, al % 60), y + 54, 0xFFE082);
        String h = field("ah", "Soat", sx + 20, y + 68, 40, 2);
        String m = field("am", "Daqiqa", sx + sw - 60, y + 68, 40, 2);
        wide("Qo'yish", y + 86, 0x2E7D32, () -> Net.send("alarm", h, m));
        wide("O'chirish", y + 104, 0x757575, () -> Net.send("alarm", "", ""));
    }

    private void settings(int y) {
        if (sub.equals("about")) {
            icon("about", sx + sw / 2 - 16, y + 2, 32);
            center(model.title, y + 38, 0xFFFFFF);
            String[][] info = model.smart() ? new String[][]{
                    {"Tizim", osName()}, {"Android", model.android}, {"RAM", model.ram + " GB"}, {"Xotira", model.rom + " GB"},
                    {"Batareya", model.mah + " mAh"}, {"Quvvat", battery() + "%"},
                    {"Nomer", me().getString("number")}, {"Operator", me().getString("op")}}
                    : new String[][]{{"Batareya", model.mah + " mAh"}, {"Quvvat", battery() + "%"}, {"Nomer", me().getString("number")}};
            for (int i = 0; i < info.length; i++) {
                text(info[i][0], sx + 8, y + 54 + i * 12, 0x9AA4B2);
                String v = cut(info[i][1].isEmpty() ? "-" : info[i][1], sw - 62);
                text(v, sx + sw - 8 - fontRenderer.getStringWidth(v), y + 54 + i * 12, 0xFFFFFF);
            }
            return;
        }
        text("Nomeringiz (o'zingiz tanlang)", sx + 5, y + 2, 0x9AA4B2);
        String n = field("mynum", me().getString("number").isEmpty() ? "masalan 907777777" : me().getString("number"),
                sx + 5, y + 14, sw - 46, 12);
        button("Saqlash", sx + sw - 40, y + 13, 36, 0x2E7D32, () -> Net.send("number", n));
        String[][] t = {{"internet", "wifi", "Internet"}, {"silent", "silent", "Jim rejim"}, {"saver", "battery", "Quvvat tejash"}};
        for (int i = 0; i < t.length; i++) {
            final String key = t[i][0];
            row(t[i][1], t[i][2], me().getBoolean(key) ? "yoqilgan" : "o'chiq", y + 32 + i * 24, () -> Net.send("toggle", key));
        }
        row("gallery", "Fon rasmi", "bosib almashtiring", y + 104, () -> Net.send("wall"));
        row("about", "Telefon haqida", model.title, y + 128, () -> sub = "about");
        wide("\u23fb Telefonni o'chirish", y + 153, 0xC62828, this::powerOff);
    }

    private static final String[][] GAMES = {{"snake", "Ilon"}, {"tetris", "Tetris"}, {"chess", "Shaxmat"},
            {"g2048", "2048"}, {"flappy", "Qushcha"}, {"pong", "Ping-pong"}, {"mines", "Minalar"},
            {"xo", "X va O"}, {"memory", "Juftini top"}, {"race", "Poyga"}, {"space", "Koinot"}};

    private Games.Pong pong;
    private Games.Mines mines;
    private Games.XO xo;
    private Games.Memory memory;
    private Games.Race race;
    private Games.Space space;

    private void games(int y, int bottom) {
        List<String[]> mine = new ArrayList<>();
        for (String[] g : GAMES) if (me().getBoolean("game_" + g[0])) mine.add(g);
        if (mine.isEmpty()) center("O'yin yo'q", y + 40, 0x9AA4B2);
        int cell = sw / 3;
        for (int i = 0; i < mine.size(); i++) {
            String id = mine.get(i)[0];
            int bx = sx + (i % 3) * cell, by = y + 4 + (i / 3) * 37;
            icon(id, bx + (cell - 24) / 2, by, 24);
            String n = cut(mine.get(i)[1], cell + 8);
            GlStateManager.pushMatrix();
            GlStateManager.translate(bx + cell / 2.0F, by + 26, 0);
            GlStateManager.scale(0.75F, 0.75F, 1);
            text(n, -fontRenderer.getStringWidth(n) / 2, 0, 0xFFFFFF);
            GlStateManager.popMatrix();
            zone(bx, by, cell, 35, () -> open(id));
        }
        wide("Play Mine", bottom - 15, 0x2E7D32, () -> open("store"));
    }

    private void leftRight(int y, Runnable left, Runnable right) {
        button("\u25c0", sx + 8, y, sw / 2 - 12, 0x455A64, left);
        button("\u25b6", sx + sw / 2 + 4, y, sw / 2 - 12, 0x455A64, right);
    }

    private void pong(int y, int bottom) {
        int h = bottom - y - 30;
        pong.update(sw, h);
        text("Siz " + pong.you + " : " + pong.bot + " Telefon", sx + 5, y, 0xFFFFFF);
        int top = y + 11;
        drawRect(sx, top, sx + sw, top + h, 0xFF10131A);
        drawRect(sx + (int) pong.botX, top + 3, sx + (int) pong.botX + 28, top + 7, 0xFFEF5350);
        drawRect(sx + (int) pong.youX, top + h - 7, sx + (int) pong.youX + 28, top + h - 3, 0xFF42A5F5);
        drawRect(sx + (int) pong.x, top + (int) pong.y, sx + (int) pong.x + 5, top + (int) pong.y + 5, 0xFFFFFFFF);
        leftRight(bottom - 15, () -> pong.move(-14, sw), () -> pong.move(14, sw));
    }

    private void mines(int y) {
        int c = sw / 8, x0 = sx + (sw - 8 * c) / 2;
        center(mines.over ? "Portladi!" : mines.won() ? "Yutdingiz!" : mines.flagging ? "Bayroq rejimi" : "Minalar: 10", y, 0xFFFFFF);
        for (int i = 0; i < 64; i++) {
            final int k = i;
            int px = x0 + (i % 8) * c, py = y + 11 + (i / 8) * c;
            drawRect(px, py, px + c - 1, py + c - 1, mines.open[i] ? 0xFF37404F : 0xFF78909C);
            String s = "";
            if (mines.open[i] && mines.mine[i]) s = "\u00a7c*";
            else if (mines.open[i] && mines.near(i) > 0) s = "" + mines.near(i);
            else if (mines.flag[i]) s = "\u00a76F";
            text(s, px + c / 2 - 3, py + c / 2 - 4, 0xFFFFFF);
            zone(px, py, c, c, () -> mines.tap(k));
        }
        wide(mines.flagging ? "Ochish rejimi" : "Bayroq qo'yish", y + 14 + 8 * c, 0x455A64, () -> mines.flagging = !mines.flagging);
        wide("Yangi o'yin", y + 30 + 8 * c, 0x2E7D32, () -> mines = new Games.Mines());
    }

    private void xo(int y) {
        int c = (sw - 12) / 3, x0 = sx + (sw - 3 * c) / 2;
        center(xo.result.isEmpty() ? "Siz: X" : xo.result, y, 0xFFFFFF);
        for (int i = 0; i < 9; i++) {
            final int k = i;
            int px = x0 + (i % 3) * c, py = y + 13 + (i / 3) * c;
            drawRect(px + 1, py + 1, px + c - 1, py + c - 1, 0xFF2A2F3A);
            if (xo.b[i] != 0) {
                String s = xo.b[i] == 1 ? "X" : "O";
                GlStateManager.pushMatrix();
                GlStateManager.translate(px + c / 2.0F, py + c / 2.0F - 9, 0);
                GlStateManager.scale(2.5F, 2.5F, 1);
                text(s, -fontRenderer.getStringWidth(s) / 2, 0, xo.b[i] == 1 ? 0x42A5F5 : 0xEF5350);
                GlStateManager.popMatrix();
            }
            zone(px, py, c, c, () -> xo.tap(k));
        }
        wide("Yangi o'yin", y + 18 + 3 * c, 0x2E7D32, () -> xo = new Games.XO());
    }

    private void pairs(int y) {
        memory.update();
        String[] icons = {"phone", "camera", "music", "maps", "clock", "bank", "weather", "gram"};
        int c = (sw - 8) / 4, x0 = sx + (sw - 4 * c) / 2;
        center(memory.done() ? "Barchasi topildi! " + memory.tries : "Urinish: " + memory.tries, y, 0xFFFFFF);
        for (int i = 0; i < 16; i++) {
            final int k = i;
            int px = x0 + (i % 4) * c, py = y + 12 + (i / 4) * c;
            drawRect(px + 1, py + 1, px + c - 1, py + c - 1, 0xFF3949AB);
            if (memory.shown(i)) icon(icons[memory.cards[i]], px + 3, py + 3, c - 6);
            zone(px, py, c, c, () -> memory.tap(k));
        }
        wide("Yangi o'yin", y + 16 + 4 * c, 0x2E7D32, () -> memory = new Games.Memory());
    }

    private void race(int y, int bottom) {
        int h = bottom - y - 30, lane = (sw - 20) / 3;
        race.update(h);
        text("Hisob: " + race.score + (race.over ? "  Urildi!" : ""), sx + 5, y, 0xFFFFFF);
        int top = y + 11;
        drawRect(sx + 10, top, sx + sw - 10, top + h, 0xFF424242);
        for (int k = 1; k < 3; k++) {
            for (int d = (int) (race.road % 20) - 20; d < h; d += 20) {
                drawRect(sx + 10 + k * lane, top + Math.max(0, d), sx + 12 + k * lane, top + Math.max(0, Math.min(h, d + 10)), 0xFFEEEEEE);
            }
        }
        car(sx + 10 + race.lane * lane + lane / 2, top + h - 24, 0xFF1E88E5);
        for (double[] o : race.others) if (o[1] >= 0 && o[1] < h - 20) car(sx + 10 + (int) o[0] * lane + lane / 2, top + (int) o[1], 0xFFE53935);
        leftRight(bottom - 15, () -> race.steer(-1), () -> race.steer(1));
        if (race.over) wide("Qayta", top + h / 2, 0x2E7D32, () -> race = new Games.Race());
    }

    private void car(int cx, int y, int color) {
        drawRect(cx - 7, y, cx + 7, y + 20, color);
        drawRect(cx - 5, y + 4, cx + 5, y + 9, 0xFFB3E5FC);
        for (int dx : new int[]{-9, 7}) for (int dy : new int[]{2, 13}) drawRect(cx + dx, y + dy, cx + dx + 2, y + dy + 5, 0xFF000000);
    }

    private void space(int y, int bottom) {
        int h = bottom - y - 30;
        space.update(sw, h);
        text("Hisob: " + space.score + (space.over ? "  Tugadi!" : ""), sx + 5, y, 0xFFFFFF);
        int top = y + 11;
        drawRect(sx, top, sx + sw, top + h, 0xFF050818);
        for (int i = 0; i < 24; i++) {
            int stx = sx + (i * 53) % sw, sty = top + (int) ((i * 37 + System.currentTimeMillis() / 40) % h);
            drawRect(stx, sty, stx + 1, sty + 1, 0xFF8899BB);
        }
        int shipX = sx + (int) space.x;
        drawRect(shipX - 8, top + h - 8, shipX + 8, top + h - 3, 0xFF42A5F5);
        drawRect(shipX - 2, top + h - 15, shipX + 2, top + h - 8, 0xFFB3E5FC);
        for (double[] s : space.shots) drawRect(sx + (int) s[0] - 1, top + (int) s[1], sx + (int) s[0] + 1, top + (int) s[1] + 6, 0xFFFFEB3B);
        for (double[] r : space.rocks) drawRect(sx + (int) r[0] - 6, top + (int) r[1], sx + (int) r[0] + 6, top + (int) r[1] + 10, 0xFF8D6E63);
        leftRight(bottom - 15, () -> space.move(-14, sw), () -> space.move(14, sw));
        if (space.over) wide("Qayta", top + h / 2, 0x2E7D32, () -> space = new Games.Space());
    }

    private void weather(int y) {
        BlockPos at = new BlockPos(mc.player);
        boolean rain = mc.world.isRaining(), storm = mc.world.isThundering();
        icon("weather", sx + sw / 2 - 24, y + 8, 48);
        center(storm ? "Momaqaldiroq" : rain ? "Yog'ingarchilik" : "Ochiq havo", y + 64, 0xFFFFFF);
        center("Joy: " + mc.world.getBiome(at).getBiomeName(), y + 78, 0xB0BEC5);
        center(mc.world.isDaytime() ? "Kunduz" : "Tun", y + 90, 0xFFE082);
        center("Balandlik: " + at.getY(), y + 102, 0xB0BEC5);
    }

    private void compass(int y) {
        float yaw = ((mc.player.rotationYaw % 360) + 360) % 360;
        String[] names = {"Janub", "Janubi-g'arb", "G'arb", "Shimoli-g'arb", "Shimol", "Shimoli-sharq", "Sharq", "Janubi-sharq"};
        int cx = sx + sw / 2, cy = y + 62;
        String[] mark = {"S", "G'", "J", "Sh"}; // north, west, south, east
        double[] at = {180, 90, 0, 270};
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(at[i] - yaw);
            int px = cx + (int) (Math.sin(a) * 46), py = cy - (int) (Math.cos(a) * 46);
            text(mark[i], px - fontRenderer.getStringWidth(mark[i]) / 2, py - 4, i == 0 ? 0xFF5252 : 0xFFFFFF);
        }
        for (int i = 4; i < 36; i++) drawRect(cx - 1, cy - i, cx + 1, cy - i + 1, 0xFFFFC107);
        drawRect(cx - 3, cy - 3, cx + 3, cy + 3, 0xFFFFFFFF);
        center(names[Math.round(yaw / 45F) % 8] + "  " + Math.round(yaw) + "\u00b0", y + 122, 0xFFFFFF);
    }

    private void bank(int y) {
        center("MineBank", y + 2, 0x81C784);
        center(me().getLong("money") + " so'm", y + 16, 0xFFFFFF);
        String n = field("bnum", "Kimga (nomer)", sx + 8, y + 34, sw - 16, 12);
        String s = field("bsum", "Summa", sx + 8, y + 52, sw - 16, 8);
        wide("Yuborish", y + 72, 0x2E7D32, () -> {
            Net.send("bank", n, s);
            clear("bsum");
        });
    }

    private void recorder(int y) {
        icon("recorder", sx + sw / 2 - 24, y + 8, 48);
        center("Mikrofonni tekshirish (10 s)", y + 64, 0xFFFFFF);
        if (!Voice.recording) wide("Yozishni boshlash", y + 80, 0xC62828, () -> {
            Voice.startMemo();
            if (!Voice.error.isEmpty()) ClientProxy.notifyUser(Voice.error);
        });
        else wide("To'xtatib eshitish", y + 80, 0x2E7D32, Voice::playMemo);
        drawRect(sx + 8, y + 104, sx + sw - 8, y + 110, 0xFF000000);
        drawRect(sx + 8, y + 104, sx + 8 + (sw - 16) * Math.min(100, Voice.level) / 100, y + 110, 0xFF66BB6A);
        if (!Voice.error.isEmpty()) {
            List<String> l = fontRenderer.listFormattedStringToWidth(Voice.error, sw - 10);
            for (int i = 0; i < l.size(); i++) text(l.get(i), sx + 5, y + 118 + i * 10, 0xFF8A80);
        }
    }

    private void paint(int y) {
        int c = (sw - 6) / 20, x0 = sx + (sw - 20 * c) / 2;
        for (int i = 0; i < 20; i++) {
            for (int k = 0; k < 24; k++) {
                final int a = i, b = k;
                drawRect(x0 + i * c, y + k * c, x0 + (i + 1) * c, y + (k + 1) * c, canvas[i][k] == 0 ? 0xFF10131A : canvas[i][k]);
                zone(x0 + i * c, y + k * c, c, c, () -> canvas[a][b] = brush);
            }
        }
        int[] p = {0xFFFFFFFF, 0xFFEF5350, 0xFFFFCA28, 0xFF66BB6A, 0xFF42A5F5, 0xFFAB47BC, 0};
        int by = y + 24 * c + 3;
        for (int i = 0; i < p.length; i++) {
            final int col = p[i];
            drawRect(x0 + i * 16, by, x0 + i * 16 + 13, by + 12, col == 0 ? 0xFF555555 : col);
            if (brush == col) drawRect(x0 + i * 16, by + 13, x0 + i * 16 + 13, by + 15, 0xFFFFFFFF);
            zone(x0 + i * 16, by, 13, 12, () -> brush = col);
        }
        button("Toza", x0 + 114, by, 28, 0xC62828, () -> canvas = new int[20][24]);
    }

    private void stopwatch(int y) {
        long ms = watchStart > 0 ? System.currentTimeMillis() - watchStart : -watchStart;
        GlStateManager.pushMatrix();
        GlStateManager.translate(sx + sw / 2.0F, y + 30, 0);
        GlStateManager.scale(2.5F, 2.5F, 1);
        String s = String.format("%02d:%02d.%d", ms / 60000, ms / 1000 % 60, ms / 100 % 10);
        text(s, -fontRenderer.getStringWidth(s) / 2, 0, 0xFFFFFF);
        GlStateManager.popMatrix();
        wide(watchStart > 0 ? "To'xtatish" : "Boshlash", y + 70, watchStart > 0 ? 0xC62828 : 0x2E7D32,
                () -> watchStart = watchStart > 0 ? watchStart - System.currentTimeMillis() : System.currentTimeMillis() + watchStart);
        wide("Nolga qaytarish", y + 90, 0x616161, () -> watchStart = 0);
    }

    private void game2048(int y) {
        text("Hisob: " + g2048.score + (g2048.over ? "  Tugadi!" : ""), sx + 5, y, 0xFFFFFF);
        int c = (sw - 8) / 4, x0 = sx + 4;
        for (int i = 0; i < 16; i++) {
            int v = g2048.cells[i], px = x0 + (i % 4) * c, py = y + 11 + (i / 4) * c;
            drawRect(px + 1, py + 1, px + c - 1, py + c - 1, v == 0 ? 0xFF3A3F4B : 0xFF000000 | (0xEEC27A - Integer.numberOfTrailingZeros(v) * 0x000C08));
            if (v > 0) text("" + v, px + (c - fontRenderer.getStringWidth("" + v)) / 2, py + c / 2 - 4, 0x222222);
        }
        int by = y + 14 + 4 * c, m = sx + sw / 2;
        button("\u25b2", m - 16, by, 32, 0x455A64, () -> g2048.move(0));
        button("\u25c0", m - 50, by + 15, 32, 0x455A64, () -> g2048.move(3));
        button("\u25bc", m - 16, by + 15, 32, 0x455A64, () -> g2048.move(2));
        button("\u25b6", m + 18, by + 15, 32, 0x455A64, () -> g2048.move(1));
        button("Qayta", m + 18, by, 36, 0x2E7D32, () -> g2048 = new Games.Game2048());
    }

    private void flappy(int y, int bottom) {
        int h = bottom - y - 18;
        flappy.update(sw, h);
        drawRect(sx, y, sx + sw, y + h, 0xFF4FC3F7);
        int gx = sx + (int) flappy.pipe, gap = y + flappy.gap;
        if (gx < sx + sw - 14 && gx >= sx) {
            drawRect(gx, y, gx + 14, gap, 0xFF388E3C);
            drawRect(gx, gap + 48, gx + 14, y + h, 0xFF388E3C);
        }
        int by = y + (int) flappy.y;
        drawRect(sx + 24, by, sx + 32, by + 8, 0xFFFFEB3B);
        drawRect(sx + 30, by + 2, sx + 35, by + 5, 0xFFFF7043);
        text("Hisob: " + flappy.score + (flappy.over ? "  Tugadi!" : ""), sx + 4, y + 3, 0xFFFFFF);
        zone(sx, y, sw, h, flappy::jump);
        wide(flappy.over ? "Qayta" : "Uchish", bottom - 15, 0x2E7D32, () -> {
            if (flappy.over) flappy = new Games.Flappy();
            else flappy.jump();
        });
    }

    // ---------- input ----------

    @Override
    protected void mouseClicked(int x, int y, int button) throws IOException {
        for (GuiTextField f : shown) f.mouseClicked(x, y, button);
        if (button != 0) return;
        lastX = x;
        lastY = y;
        looking = !big && (x < bodyX - 4 || x > bodyX + bodyW + 4);
        List<Zone> copy = new ArrayList<>(zones);
        // the zone registered last lies on top
        for (int i = copy.size() - 1; i >= 0; i--) {
            Zone z = copy.get(i);
            if (x >= z.x && x < z.x + z.w && y >= z.y && y < z.y + z.h) {
                z.run.run();
                return;
            }
        }
    }

    /** Dragging outside the phone turns the head; dragging on the drawing app paints. */
    @Override
    protected void mouseClickMove(int x, int y, int button, long time) {
        if (looking) mc.player.turn((x - lastX) * 8, (lastY - y) * 8);
        else if (app.equals("draw")) {
            for (Zone z : new ArrayList<>(zones)) {
                if (x >= z.x && x < z.x + z.w && y >= z.y && y < z.y + z.h && z.h < 10) z.run.run();
            }
        }
        lastX = x;
        lastY = y;
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (key == Hand.KEY.getKeyCode()) {
            mc.displayGuiScreen(null);
            return;
        }
        for (GuiTextField f : shown) {
            if (f.isFocused() && f.textboxKeyTyped(c, key)) return;
        }
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(null);
    }
}
