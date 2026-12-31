package uz.azamat.lagdetektor;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.LongAdder;

/** One recording session: one world visit, one report file. */
class Recorder {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "LagDetektor-writer");
        t.setDaemon(true);
        return t;
    });

    private static final class Totals {
        int seconds;
        long frames;
        double tickSum;
        int tickSeconds;
    }

    private final Path file;
    private final String started = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    private final Map<String, Totals> states = new LinkedHashMap<>();
    private final ArrayDeque<String> events = new ArrayDeque<>();
    private final Map<Long, Long> threadCpu = new HashMap<>();
    private final Map<String, Double> threadTotals = new HashMap<>();
    private int freezes;
    private int seconds;
    private int lastLowLogged = -100;
    private int frames;
    private long worstFrame;
    private long lastFrame;
    private long secondStart = System.nanoTime();
    private long gcStart = gcMillis();
    private long gcLast = gcStart;
    private String ship = "";

    int fps;
    double mspt;
    String verdict = "kuzatilyapti";

    Recorder() {
        Stats.BLOCK_ENTITIES.clear();
        Stats.ENTITIES.clear();
        Stats.TICK_NANOS.reset();
        Stats.TICKS.reset();
        file = FabricLoader.getInstance().getGameDir().resolve("lag-hisobot").resolve(
                "hisobot_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".txt");
    }

    /** Forget the running second, so pauses and menus are not counted as freezes. */
    void skip() {
        lastFrame = 0;
        frames = 0;
        worstFrame = 0;
        secondStart = System.nanoTime();
        Stats.TICK_NANOS.reset();
        Stats.TICKS.reset();
    }

    void frame() {
        long now = System.nanoTime();
        if (lastFrame != 0) {
            worstFrame = Math.max(worstFrame, now - lastFrame);
        }
        lastFrame = now;
        frames++;
        long elapsed = now - secondStart;
        if (elapsed >= 1_000_000_000L) {
            second(elapsed);
            secondStart = now;
            frames = 0;
            worstFrame = 0;
        }
    }

    private void second(long elapsed) {
        int length = (int) Math.max(1, Math.round(elapsed / 1e9));
        seconds += length;
        fps = (int) Math.round(frames * 1e9 / elapsed);
        long ticks = Stats.TICKS.sumThenReset();
        long nanos = Stats.TICK_NANOS.sumThenReset();
        mspt = ticks == 0 ? 0 : nanos / 1e6 / ticks;
        long gc = gcMillis();
        long gcNow = gc - gcLast;
        gcLast = gc;
        sampleThreads();

        String state = Stats.shipState;
        if (!Stats.shipInfo.isEmpty()) {
            ship = Stats.shipInfo;
        }
        Totals t = states.computeIfAbsent(state, k -> new Totals());
        t.seconds += length;
        t.frames += frames;
        if (ticks > 0) {
            t.tickSum += mspt;
            t.tickSeconds++;
        }

        verdict = gcNow > 200 ? "xotira tozalash (GC) qotiryapti"
                : mspt > 50 ? "server/fizika sekin"
                : fps < 20 ? "grafika sekin" : "yaxshi";

        boolean freeze = worstFrame > 500_000_000L;
        boolean low = fps < 15 && seconds - lastLowLogged >= 5;
        if (freeze || low) {
            if (freeze) {
                freezes++;
            }
            lastLowLogged = seconds;
            events.add(String.format("%s | %s | FPS %d | eng uzun kadr %d ms | tick %d ms | GC %d ms | %s | %s",
                    LocalTime.now().format(TIME), freeze ? "QOTISH" : "past FPS", fps, worstFrame / 1_000_000,
                    Math.round(mspt), gcNow, state, verdict));
            while (events.size() > 150) {
                events.removeFirst();
            }
        }
        if (seconds % 15 < length || freeze) {
            save();
        }
    }

    private void sampleThreads() {
        try {
            ThreadMXBean bean = ManagementFactory.getThreadMXBean();
            for (long id : bean.getAllThreadIds()) {
                long cpu = bean.getThreadCpuTime(id);
                ThreadInfo info = bean.getThreadInfo(id);
                if (cpu < 0 || info == null) {
                    continue;
                }
                Long before = threadCpu.put(id, cpu);
                if (before != null) {
                    String name = info.getThreadName().replaceAll("[-#\\s]*\\d+$", "");
                    threadTotals.merge(name, (cpu - before) / 1e9, Double::sum);
                }
            }
        } catch (Throwable ignored) {
            // thread timing is not available on every Java runtime
        }
    }

    private static long gcMillis() {
        long total = 0;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            total += Math.max(0, gc.getCollectionTime());
        }
        return total;
    }

    String report() {
        StringBuilder out = new StringBuilder();
        Runtime runtime = Runtime.getRuntime();
        Minecraft mc = Minecraft.getInstance();
        out.append("=== LAG DETEKTOR HISOBOTI ===\n");
        out.append("Boshlandi: ").append(started).append(", davomiyligi: ").append(seconds / 60).append(" daq ")
                .append(seconds % 60).append(" s\n");
        out.append("Ko'rish masofasi: ").append(mc.options.renderDistance().get()).append(", simulyatsiya: ")
                .append(mc.options.simulationDistance().get()).append('\n');
        out.append("Xotira: ").append((runtime.totalMemory() - runtime.freeMemory()) >> 20).append(" / ")
                .append(runtime.maxMemory() >> 20).append(" MB, GC jami: ").append(gcMillis() - gcStart).append(" ms\n");
        out.append("Qotishlar soni (kadr > 500 ms): ").append(freezes).append('\n');
        out.append("Mashina: ").append(ship.isEmpty() ? "uchramadi" : ship).append("\n\n");

        out.append("--- Holatlar bo'yicha o'rtacha ---\n");
        states.forEach((name, t) -> out.append(String.format("%s: %d s, FPS %d, server tick %d ms%n", name, t.seconds,
                t.frames / Math.max(1, t.seconds), Math.round(t.tickSum / Math.max(1, t.tickSeconds)))));

        out.append("\n--- Protsessor: oqimlar (1.0 = bitta yadro to'liq band) ---\n");
        threadTotals.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(10)
                .forEach(e -> out.append(String.format("%s: %.2f%n", e.getKey(), e.getValue() / Math.max(1, seconds))));

        top(out, "\n--- Blok mexanizmlari (jami vaqt) ---\n", Stats.BLOCK_ENTITIES);
        top(out, "\n--- Jonivor va obyektlar (jami vaqt) ---\n", Stats.ENTITIES);

        out.append("\n--- Qotishlar va past FPS (oxirgi ").append(events.size()).append(") ---\n");
        events.forEach(e -> out.append(e).append('\n'));
        return out.toString();
    }

    private static void top(StringBuilder out, String title, ConcurrentHashMap<String, LongAdder> map) {
        out.append(title);
        map.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue().sum(), a.getValue().sum())).limit(10)
                .forEach(e -> out.append(e.getKey()).append(": ").append(e.getValue().sum() / 1_000_000).append(" ms\n"));
    }

    void save() {
        String text = report();
        WRITER.execute(() -> {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, text, StandardCharsets.UTF_8);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
}
