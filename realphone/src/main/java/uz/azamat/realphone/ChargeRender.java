package uz.azamat.realphone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.registry.ClientRegistry;

/** 3D socket, adapter, Type-C cable and phones lying in the world. */
public class ChargeRender {
    static void register() {
        ClientRegistry.bindTileEntitySpecialRenderer(Charging.Station.class, new Station());
        ClientRegistry.bindTileEntitySpecialRenderer(Charging.Lying.class, new Lying());
    }

    private static void begin(double x, double y, double z) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y, z + 0.5);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.color(1, 1, 1, 1);
    }

    private static void end() {
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }

    private static float ease(long at, float partial, float ticks) {
        float t = (Minecraft.getMinecraft().world.getTotalWorldTime() - at + partial) / ticks;
        t = Math.max(0, Math.min(1, t));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    private static Model modelOf(ItemStack s) {
        if (s.getItem() instanceof Charging.Part) return ((Charging.Part) s.getItem()).model;
        if (s.getItem() instanceof RealPhone.PhoneItem) return ((RealPhone.PhoneItem) s.getItem()).model;
        return Model.KEYPAD;
    }

    /** A phone lying flat with its bottom edge toward +z; charge < 0 means not charging. */
    private static void phone(ItemStack stack, int charge, float spin) {
        Model m = modelOf(stack);
        boolean smart = m.smart();
        float w = smart ? 0.28F : 0.22F, l = smart ? 0.56F : 0.44F;
        Hand.box(-w / 2, 0, -l / 2, w / 2, 0.035F, l / 2, m.color);
        Hand.box(w / 2, 0.01F, -0.1F, w / 2 + 0.008F, 0.028F, 0, 0x222222);
        float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        float px = (w - 0.02F) / 100F;
        int h = Math.round((l - 0.02F) / px);
        GlStateManager.pushMatrix();
        GlStateManager.translate(-(w - 0.02F) / 2, 0.0365F, -(l - 0.02F) / 2);
        GlStateManager.rotate(90, 1, 0, 0);
        GlStateManager.scale(px, px, -px);
        boolean dark = charge < 0 && (RealPhone.isOff(stack) || RealPhone.battery(stack) <= 0);
        if (dark) {
            Hand.rect(0, 0, 100, h, 0x050505, 0);
        } else if (charge >= 0) {
            Hand.rect(0, 0, 100, h, 0x0B1016, 0);
            int fill = charge * 80 / 100;
            Hand.rect(30, h / 2 - 46, 70, h / 2 + 40, 0x26313C, 0);
            GlStateManager.translate(0, 0, 0.2F);
            Hand.rect(30, h / 2 + 40 - fill, 70, h / 2 + 40, charge < 20 ? 0xE53935 : 0x43C463, 0);
            // a light travels up the battery while power flows
            if (charge < 100) {
                int wave = (int) (System.currentTimeMillis() / 18 % Math.max(1, fill + 1));
                GlStateManager.translate(0, 0, 0.2F);
                Hand.rect(30, h / 2 + 40 - wave - 3, 70, h / 2 + 40 - wave, 0xC8FFD8, 0);
            }
            Hand.label(charge + "%", h / 2 + 50, 0xFFFFFF);
            Hand.label(charge >= 100 ? "To'ldi" : "\u26a1" + Charging.watts(m) + "W", h / 2 + 62, 0x9BE7A8);
        } else {
            int[] wall = GuiPhone.WALLPAPERS[0];
            Hand.rect(0, 0, 100, h / 2, smart ? wall[0] : 0x8FB58F, 0);
            Hand.rect(0, h / 2, 100, h, smart ? wall[1] : 0x7EA37E, 0);
            String[] apps = {"phone", "sms", "gram", "tube", "camera", "store"};
            for (int i = 0; i < (smart ? 6 : 2); i++) Hand.icon(apps[i], 8 + (i % 3) * 31, 30 + (i / 3) * 31, 24);
            Hand.label(RealPhone.battery(stack) / 10 + "%", 8, 0xFFFFFF);
        }
        GlStateManager.popMatrix();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
        GlStateManager.color(1, 1, 1, 1);
    }

    static class Lying extends TileEntitySpecialRenderer<Charging.Lying> {
        @Override
        public void render(Charging.Lying te, double x, double y, double z, float pt, int stage, float alpha) {
            if (te.phone.isEmpty()) return;
            begin(x, y, z);
            GlStateManager.rotate(-te.yaw, 0, 1, 0);
            phone(te.phone, -1, 0);
            end();
        }
    }

    static class Station extends TileEntitySpecialRenderer<Charging.Station> {
        @Override
        public void render(Charging.Station te, double x, double y, double z, float pt, int stage, float alpha) {
            begin(x, y, z);
            // extension socket on the left, with a red power lamp
            Hand.box(-0.46F, 0, -0.34F, -0.16F, 0.08F, 0.10F, 0xE8E8EC);
            Hand.box(-0.40F, 0.08F, -0.27F, -0.22F, 0.085F, -0.09F, 0xB9BBC2);
            Hand.box(-0.36F, 0.085F, -0.20F, -0.33F, 0.087F, -0.16F, 0x202020);
            Hand.box(-0.29F, 0.085F, -0.20F, -0.26F, 0.087F, -0.16F, 0x202020);
            Hand.box(-0.34F, 0.08F, 0.02F, -0.28F, 0.095F, 0.07F, 0xE53935);
            Hand.box(-0.33F, 0, -0.50F, -0.29F, 0.04F, -0.34F, 0x9A9CA3);

            if (!te.adapter.isEmpty()) {
                Model m = modelOf(te.adapter);
                float drop = (1 - ease(te.adapterAt, pt, 14)) * 0.55F;
                float size = 0.065F + Charging.watts(m) * 0.0002F;
                Hand.box(-0.31F - size, 0.087F + drop, -0.18F - size, -0.31F + size, 0.23F + drop, -0.18F + size, 0xF4F4F6);
                Hand.box(-0.31F - size, 0.14F + drop, -0.18F - size - 0.001F, -0.31F + size, 0.17F + drop, -0.18F + size + 0.001F, m.color);
                Hand.box(-0.34F, 0.23F + drop, -0.195F, -0.28F, 0.233F + drop, -0.165F, 0x333333);
                if (drop > 0.001F) { // metal pins still visible
                    Hand.box(-0.35F, 0.05F + drop, -0.19F, -0.335F, 0.087F + drop, -0.17F, 0xC9CDD3);
                    Hand.box(-0.285F, 0.05F + drop, -0.19F, -0.27F, 0.087F + drop, -0.17F, 0xC9CDD3);
                }
            }

            float px = 0.20F, pz = -0.05F;
            if (!te.cable.isEmpty()) {
                Model m = modelOf(te.cable);
                float grow = ease(te.cableAt, pt, 18);
                float plug = te.phone.isEmpty() ? 0 : ease(te.phoneAt, pt, 16);
                // cable: a curve from the top of the adapter down to the phone port
                float[][] p = {{-0.31F, 0.25F, -0.18F}, {-0.20F, 0.55F, 0.05F}, {-0.10F, -0.05F, 0.48F},
                        {px, 0.02F, pz + 0.36F + (1 - plug) * 0.10F}};
                int steps = (int) (36 * grow);
                for (int i = 0; i <= steps; i++) {
                    float t = i / 36F, u = 1 - t;
                    float[] q = new float[3];
                    for (int k = 0; k < 3; k++) {
                        q[k] = u * u * u * p[0][k] + 3 * u * u * t * p[1][k] + 3 * u * t * t * p[2][k] + t * t * t * p[3][k];
                    }
                    float yy = Math.max(0.012F, q[1]);
                    boolean pulse = plug >= 1 && (System.currentTimeMillis() / 45 + 36 - i) % 36 < 3;
                    Hand.box(q[0] - 0.012F, yy - 0.012F, q[2] - 0.012F, q[0] + 0.012F, yy + 0.012F, q[2] + 0.012F,
                            pulse ? 0x7CFF9B : m.color);
                }
                if (grow >= 1) { // the Type-C plug
                    float[] e = p[3];
                    Hand.box(e[0] - 0.035F, 0.005F, e[2] - 0.05F, e[0] + 0.035F, 0.032F, e[2] + 0.01F, 0x2B2D33);
                    Hand.box(e[0] - 0.022F, 0.012F, e[2] - 0.075F, e[0] + 0.022F, 0.025F, e[2] - 0.05F, 0xD6DAE0);
                }
            }

            if (!te.phone.isEmpty()) {
                float slide = ease(te.phoneAt, pt, 12);
                GlStateManager.translate(px + (1 - slide) * 0.25F, (1 - slide) * 0.35F, pz);
                phone(te.phone, RealPhone.battery(te.phone) / 10, 0);
            }
            end();
        }
    }
}
