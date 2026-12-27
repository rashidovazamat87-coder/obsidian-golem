package uz.azamat.minetv;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** A list of frames: the built-in demo, or a GIF from the "tv" folder. */
class Video {
    private static final int MAX_FRAMES = 150;
    private static final int MAX_WIDTH = 256;
    private static final List<Video> VIDEOS = new ArrayList<>();

    final String name;
    final boolean demo;
    private final File file;
    private final List<BufferedImage> images = new ArrayList<>();
    private final List<Integer> ends = new ArrayList<>();
    private final List<DynamicTexture> textures = new ArrayList<>();
    private volatile boolean ready;
    private boolean loading;
    int length;
    String error;

    private Video(String name, File file) {
        this.name = name;
        this.file = file;
        this.demo = file == null;
    }

    static Video get(int channel) {
        if (VIDEOS.isEmpty()) {
            refresh();
        }
        return VIDEOS.get(Math.floorMod(channel, VIDEOS.size()));
    }

    static void refresh() {
        if (VIDEOS.isEmpty()) {
            VIDEOS.add(new Video("Sinov video", null));
        }
        File folder = new File(Minecraft.getMinecraft().mcDataDir, "tv");
        folder.mkdirs();
        File[] files = folder.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (!f.getName().toLowerCase().endsWith(".gif")) {
                continue;
            }
            boolean known = false;
            for (Video v : VIDEOS) {
                known |= f.equals(v.file);
            }
            if (!known) {
                VIDEOS.add(new Video(f.getName(), f));
            }
        }
    }

    /** OpenGL id of the frame to show, or -1 while loading. Call on the render thread. */
    int frame(long time) {
        if (!loading) {
            loading = true;
            Thread loader = new Thread(this::load, "MineTV-loader");
            loader.setDaemon(true);
            loader.start();
        }
        if (!ready || images.isEmpty()) {
            return -1;
        }
        // upload a few frames per game frame so the game does not freeze
        for (int i = 0; i < 4 && textures.size() < images.size(); i++) {
            textures.add(new DynamicTexture(images.get(textures.size())));
        }
        long at = time % length;
        int index = 0;
        while (index < ends.size() - 1 && ends.get(index) <= at) {
            index++;
        }
        return textures.get(Math.min(index, textures.size() - 1)).getGlTextureId();
    }

    private void add(BufferedImage image, int millis) {
        images.add(image);
        length += millis;
        ends.add(length);
    }

    private void load() {
        try {
            if (demo) {
                makeDemo();
            } else {
                readGif();
            }
            ready = true;
        } catch (Throwable e) {
            e.printStackTrace();
            error = "Videoni ochib bo'lmadi";
        }
    }

    /** 10 seconds at 15 frames a second: colour bars, a bouncing ball and a progress line. */
    private void makeDemo() {
        int[] bars = {0xFFFFFF, 0xFFFF00, 0x00FFFF, 0x00FF00, 0xFF00FF, 0xFF0000, 0x0000FF, 0x101010};
        for (int n = 0; n < 150; n++) {
            BufferedImage img = new BufferedImage(256, 144, BufferedImage.TYPE_INT_ARGB);
            double bx = 20 + Math.abs((n * 7) % 432 - 216);
            double by = 20 + Math.abs((n * 5) % 208 - 104);
            for (int x = 0; x < 256; x++) {
                for (int y = 0; y < 144; y++) {
                    int color = bars[(x + n * 2) / 32 % 8];
                    if ((x - bx) * (x - bx) + (y - by) * (y - by) < 200) {
                        color = 0x202020;
                    }
                    if (y > 134) {
                        color = x < n * 256 / 150 ? 0xFF3030 : 0x404040;
                    }
                    img.setRGB(x, y, 0xFF000000 | color);
                }
            }
            add(img, n % 3 == 0 ? 66 : 67);
        }
    }

    private static Node child(Node parent, String name) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n.getNodeName().equals(name)) {
                return n;
            }
        }
        return null;
    }

    private static int number(Node node, String attribute, int fallback) {
        Node value = node == null ? null : node.getAttributes().getNamedItem(attribute);
        return value == null ? fallback : Integer.parseInt(value.getNodeValue());
    }

    private void readGif() throws Exception {
        try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
            ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
            reader.setInput(in);
            Node screen = child(reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0"),
                    "LogicalScreenDescriptor");
            int width = number(screen, "logicalScreenWidth", reader.getWidth(0));
            int height = number(screen, "logicalScreenHeight", reader.getHeight(0));
            if (width > 1280 || height > 1280) {
                throw new IllegalStateException("GIF is too large");
            }
            int[] canvas = new int[width * height];
            int outW = Math.min(width, MAX_WIDTH);
            int outH = Math.max(1, height * outW / width);
            int count = reader.getNumImages(true);
            for (int i = 0; i < count && images.size() < MAX_FRAMES; i++) {
                BufferedImage part = reader.read(i);
                Node tree = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                Node place = child(tree, "ImageDescriptor");
                Node control = child(tree, "GraphicControlExtension");
                int left = number(place, "imageLeftPosition", 0);
                int top = number(place, "imageTopPosition", 0);
                for (int x = 0; x < part.getWidth() && left + x < width; x++) {
                    for (int y = 0; y < part.getHeight() && top + y < height; y++) {
                        int argb = part.getRGB(x, y);
                        if ((argb >>> 24) != 0) {
                            canvas[(top + y) * width + left + x] = argb;
                        }
                    }
                }
                BufferedImage out = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_ARGB);
                for (int x = 0; x < outW; x++) {
                    for (int y = 0; y < outH; y++) {
                        out.setRGB(x, y, 0xFF000000 | canvas[y * height / outH * width + x * width / outW]);
                    }
                }
                Node delay = control == null ? null : control.getAttributes().getNamedItem("delayTime");
                add(out, Math.max(2, delay == null ? 10 : Integer.parseInt(delay.getNodeValue())) * 10);
                Node disposal = control == null ? null : control.getAttributes().getNamedItem("disposalMethod");
                if (disposal != null && disposal.getNodeValue().equals("restoreToBackgroundColor")) {
                    for (int x = left; x < left + part.getWidth() && x < width; x++) {
                        for (int y = top; y < top + part.getHeight() && y < height; y++) {
                            canvas[y * width + x] = 0;
                        }
                    }
                }
            }
            reader.dispose();
        }
    }
}
