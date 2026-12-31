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

/**
 * Puts the Krunch library of the installed Valdroid where Android lets the game load it,
 * and records the result and every related error in <game dir>/valdroid-helper.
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
        line("=== KRUNCH KUTUBXONASINI JOYIGA QO'YISH ===");
        Optional<ModContainer> mod = FabricLoader.getInstance().getModContainer("vs_android");
        if (mod.isEmpty()) {
            line("Valdroid o'rnatilmagan, hech narsa qilinmadi.");
            return;
        }
        Optional<Path> source = mod.get().findPath("natives/libKrunchJniarm64.so");
        if (source.isEmpty() || !"aarch64".equals(System.getProperty("os.arch"))) {
            line("Mos kutubxona yo'q: os.arch=" + System.getProperty("os.arch"));
            return;
        }
        // Valkyrien Skies asks for "KrunchJni" from java.library.path. Android only lets
        // the game load libraries from the launcher's private storage, not from /storage.
        List<Path> dirs = new ArrayList<>();
        for (String s : System.getProperty("java.library.path", "").split(File.pathSeparator)) {
            if (s.startsWith("/data/user/") || s.startsWith("/data/data/")) dirs.add(Path.of(s));
        }
        dirs.sort(Comparator.comparing(p -> !p.endsWith("app_runtime_mod")));
        for (Path folder : dirs) {
            if (!Files.isDirectory(folder) || !Files.isWritable(folder)) continue;
            try {
                Path temp = folder.resolve("libKrunchJni.so.tmp");
                Files.copy(source.get(), temp, StandardCopyOption.REPLACE_EXISTING);
                Files.move(temp, folder.resolve("libKrunchJni.so"), StandardCopyOption.REPLACE_EXISTING);
                line("Nusxalandi: " + folder.resolve("libKrunchJni.so"));
            } catch (IOException e) {
                line("Nusxalab bo'lmadi: " + folder + " : " + e);
                continue;
            }
            try {
                System.loadLibrary("KrunchJni");
                line("OK: KrunchJni yuklandi");
                mapped();
            } catch (Throwable t) {
                line("XATO: KrunchJni yuklanmadi : " + t);
            }
            return;
        }
        line("XATO: yozish mumkin bo'lgan ichki papka topilmadi.");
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
