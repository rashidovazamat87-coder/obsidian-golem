package uz.azamat.valdroidhelper;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Writes <game dir>/valdroid-helper/log_<time>.txt: the launcher environment, what the
 * Valdroid jar contains, a load attempt for every ARM64 library in it, and every related
 * log line or error until the game closes.
 */
public class Helper implements PreLaunchEntrypoint {
    private static PrintWriter out;
    private static Path dir;

    @Override
    public void onPreLaunch() {
        try {
            Path game = FabricLoader.getInstance().getGameDir();
            dir = game.resolve("valdroid-helper");
            Files.createDirectories(dir);
            String time = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
            out = new PrintWriter(Files.newBufferedWriter(dir.resolve("log_" + time + ".txt"), StandardCharsets.UTF_8), true);
            watchLog();
            environment();
            libraries();
            line("=== O'YIN DAVOMIDAGI XABARLAR ===");
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                mapped();
                line("=== O'yin yopildi ===");
            }));
        } catch (Throwable t) {
            // A helper must never stop the game from starting.
            line("Helper xatosi: " + trace(t));
        }
    }

    private static synchronized void line(String s) {
        if (out != null) out.println(s);
    }

    private static String trace(Throwable t) {
        StringWriter w = new StringWriter();
        t.printStackTrace(new PrintWriter(w));
        return w.toString();
    }

    private static void environment() {
        line("=== MUHIT ===");
        for (String k : new String[]{"java.version", "java.home", "os.name", "os.version", "os.arch",
                "java.io.tmpdir", "user.dir", "user.home", "java.library.path",
                "jna.boot.library.path", "jna.tmpdir", "org.lwjgl.librarypath"}) {
            line(k + " = " + System.getProperty(k));
        }
        for (String k : new String[]{"ZALITH_VERSION_CODE", "POJAV_NATIVEDIR", "LD_LIBRARY_PATH", "TMPDIR",
                "HOME", "POJAV_RENDERER"}) {
            line("env " + k + " = " + System.getenv(k));
        }
        for (String id : new String[]{"valkyrienskies", "vs_android"}) {
            Optional<ModContainer> mod = FabricLoader.getInstance().getModContainer(id);
            line(id + ": " + mod.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("O'RNATILMAGAN"));
        }
    }

    private static void libraries() throws IOException {
        line("=== VALDROID ICHIDAGI FAYLLAR ===");
        Optional<ModContainer> mod = FabricLoader.getInstance().getModContainer("vs_android");
        if (mod.isEmpty()) return;
        List<Path> found = new ArrayList<>();
        Path out2 = dir.resolve("libs");
        for (Path root : mod.get().getRootPaths()) {
            List<Path> files;
            try (Stream<Path> walk = Files.walk(root)) {
                files = walk.filter(Files::isRegularFile).toList();
            }
            for (Path f : files) {
                String name = root.relativize(f).toString();
                line(name + " (" + Files.size(f) + ")");
                if (name.endsWith(".json")) {
                    line(Files.readString(f));
                } else if (name.endsWith(".jar")) {
                    try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(f))) {
                        for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                            if (e.isDirectory()) continue;
                            line("  " + name + "!" + e.getName());
                            if (e.getName().contains(".so")) extract(zip.readAllBytes(), out2, e.getName(), found);
                        }
                    }
                } else if (name.contains(".so")) {
                    extract(Files.readAllBytes(f), out2, name, found);
                }
            }
        }
        load(found);
    }

    /** Copies one library out of the jar, only if it is built for 64-bit ARM. */
    private static void extract(byte[] data, Path to, String name, List<Path> found) throws IOException {
        boolean arm64 = data.length > 20 && data[0] == 0x7f && data[1] == 'E' && data[18] == (byte) 183;
        line("  -> " + name + (arm64 ? " ARM64" : " boshqa tizim uchun"));
        if (!arm64) return;
        Path target = to.resolve(name.replace('\\', '/').replace("/", "_")).normalize();
        if (!target.startsWith(to)) return;
        // Keep the original file name in its own folder so the linker sees the right soname.
        String file = name.substring(name.lastIndexOf('/') + 1);
        target = target.resolveSibling(target.getFileName() + ".d").resolve(file);
        Files.createDirectories(target.getParent());
        Files.write(target, data);
        found.add(target);
    }

    private static void load(List<Path> libs) {
        line("=== KUTUBXONALARNI YUKLAB KO'RISH (" + libs.size() + " ta) ===");
        List<Path> left = new ArrayList<>(libs);
        Map<Path, String> errors = new HashMap<>();
        // Repeat while something new loads: one library may need another one first.
        boolean progress = true;
        while (progress) {
            progress = false;
            for (Iterator<Path> it = left.iterator(); it.hasNext(); ) {
                Path p = it.next();
                line("yuklanmoqda: " + p.getFileName());
                try {
                    System.load(p.toAbsolutePath().toString());
                    line("OK: " + p.getFileName());
                    it.remove();
                    progress = true;
                } catch (Throwable t) {
                    errors.put(p, String.valueOf(t));
                }
            }
        }
        for (Path p : left) line("XATO: " + p.getFileName() + " : " + errors.get(p));
    }

    private static void mapped() {
        line("=== XOTIRADA TURGAN FIZIKA KUTUBXONALARI ===");
        try {
            Files.readAllLines(Path.of("/proc/self/maps")).stream()
                    .map(l -> l.substring(l.lastIndexOf(' ') + 1))
                    .filter(l -> l.toLowerCase(Locale.ROOT).matches(".*(krunch|physx|valkyrien|vs_).*"))
                    .distinct().forEach(Helper::line);
        } catch (Throwable t) {
            line("o'qib bo'lmadi: " + t);
        }
    }

    private static void watchLog() {
        AbstractAppender appender = new AbstractAppender("ValdroidHelper", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent e) {
                String msg = e.getMessage().getFormattedMessage();
                Throwable t = e.getThrown();
                String all = (e.getLoggerName() + " " + msg + " " + (t == null ? "" : trace(t))).toLowerCase(Locale.ROOT);
                if (all.matches("(?s).*(krunch|physx|valkyrien|valdroid|vs_android|unsatisfiedlink|dlopen|encountered an unexpected exception).*")) {
                    line("[" + e.getLevel() + "] [" + e.getLoggerName() + "] " + msg);
                    if (t != null) line(trace(t));
                    if (msg.contains("unexpected exception") || all.contains("not loaded")) mapped();
                }
            }
        };
        appender.start();
        Logger root = (Logger) LogManager.getRootLogger();
        root.addAppender(appender);
    }
}
