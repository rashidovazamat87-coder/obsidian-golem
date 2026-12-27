package uz.azamat.offlineskin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ImageBufferDownload;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** The local player's skin choice, texture loading and the 3D preview. Client only. */
class Skins {
    final File folder;
    private final File config;
    private final Map<String, ResourceLocation> textures = new HashMap<>();
    private final ModelPlayer wide = new ModelPlayer(0.0F, false);
    private final ModelPlayer thin = new ModelPlayer(0.0F, true);

    String selected = "";
    boolean slim;
    byte[] data = new byte[0];
    int version;

    Skins(File gameDir) {
        folder = new File(gameDir, "skins");
        folder.mkdirs();
        config = new File(gameDir, "config/offlineskin.properties");
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(config)) {
            p.load(in);
        } catch (IOException ignored) {
            // first start
        }
        select(p.getProperty("skin", ""), Boolean.parseBoolean(p.getProperty("slim", "false")));
    }

    List<String> list() {
        List<String> names = new ArrayList<>();
        String[] files = folder.list();
        if (files != null) {
            for (String file : files) {
                if (file.toLowerCase().endsWith(".png")) {
                    names.add(file);
                }
            }
        }
        Collections.sort(names);
        return names;
    }

    /** Returns false if the file is not a usable skin. */
    boolean select(String file, boolean thinArms) {
        byte[] bytes = new byte[0];
        if (!file.isEmpty()) {
            File source = new File(folder, file);
            try {
                if (source.length() > SkinMessage.MAX_BYTES) {
                    return false;
                }
                bytes = Files.readAllBytes(source.toPath());
            } catch (IOException e) {
                return false;
            }
            if (!SkinMessage.isValidSkin(bytes)) {
                return false;
            }
        }
        selected = file;
        slim = thinArms;
        data = bytes;
        version++;
        save();
        return true;
    }

    private void save() {
        Properties p = new Properties();
        p.setProperty("skin", selected);
        p.setProperty("slim", String.valueOf(slim));
        config.getParentFile().mkdirs();
        try (OutputStream out = new FileOutputStream(config)) {
            p.store(out, "OfflineSkin");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    ResourceLocation texture(byte[] png) {
        String key = png.length + "_" + Integer.toHexString(Arrays.hashCode(png));
        ResourceLocation location = textures.get(key);
        if (location == null) {
            try {
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
                if (image == null) {
                    return null;
                }
                location = new ResourceLocation("offlineskin", "skins/" + key);
                Minecraft.getMinecraft().getTextureManager()
                        .loadTexture(location, new DynamicTexture(new ImageBufferDownload().parseUserSkin(image)));
                textures.put(key, location);
            } catch (Exception e) {
                e.printStackTrace();
                return null;
            }
        }
        return location;
    }

    /** Draws the player model. pixels = height of one block on screen. */
    void draw(int x, int y, float pixels, float yaw) {
        Minecraft mc = Minecraft.getMinecraft();
        ResourceLocation location = data.length > 0 ? texture(data) : null;
        boolean thinArms = location != null && slim;
        if (location == null) {
            location = DefaultPlayerSkin.getDefaultSkinLegacy();
        }
        ModelPlayer m = thinArms ? thin : wide;
        m.isChild = false;
        mc.getTextureManager().bindTexture(location);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 100.0F);
        GlStateManager.scale(pixels, pixels, pixels);
        GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableDepth();
        GlStateManager.disableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        float f = 0.0625F;
        m.bipedHead.render(f);
        m.bipedBody.render(f);
        m.bipedRightArm.render(f);
        m.bipedLeftArm.render(f);
        m.bipedRightLeg.render(f);
        m.bipedLeftLeg.render(f);
        m.bipedHeadwear.render(f);
        m.bipedBodyWear.render(f);
        m.bipedRightArmwear.render(f);
        m.bipedLeftArmwear.render(f);
        m.bipedRightLegwear.render(f);
        m.bipedLeftLegwear.render(f);
        GlStateManager.enableCull();
        GlStateManager.disableDepth();
        GlStateManager.popMatrix();
    }
}
