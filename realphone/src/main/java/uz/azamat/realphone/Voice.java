package uz.azamat.realphone;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.LinkedList;
import net.minecraftforge.fml.common.FMLLog;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;

/**
 * Microphone through OpenAL capture and playback through a streaming source.
 * The launcher app must already hold Android's microphone permission: a mod cannot ask for it.
 * The capture calls are looked up by reflection because Android launchers replace LWJGL.
 */
public class Voice {
    static final int RATE = 8000, PACKET = 800; // 0.1 s

    static boolean micOn, recording;
    static String error = "";
    static int level;

    private static Object device;
    private static Class<?> alc10, alc11;
    private static final ByteArrayOutputStream memo = new ByteArrayOutputStream();
    private static int source = -1, frameId;
    private static final LinkedList<Integer> free = new LinkedList<>();

    private static Method find(Class<?> c, String name, int params) throws NoSuchMethodException {
        for (Method m : c.getMethods()) {
            Class<?>[] t = m.getParameterTypes();
            if (!m.getName().equals(name) || t.length != params) continue;
            if (name.equals("alcCaptureOpenDevice") && t[0] == ByteBuffer.class) continue;
            return m;
        }
        throw new NoSuchMethodException(name);
    }

    static boolean start() {
        if (device != null) return true;
        try {
            alc10 = Class.forName("org.lwjgl.openal.ALC10");
            alc11 = Class.forName("org.lwjgl.openal.ALC11");
            Object d = find(alc11, "alcCaptureOpenDevice", 4).invoke(null, null, RATE, AL10.AL_FORMAT_MONO16, RATE);
            if (d == null || (d instanceof Long && (Long) d == 0L)) {
                error = "Mikrofon ochilmadi: launcherga ruxsat bering";
                return false;
            }
            find(alc11, "alcCaptureStart", 1).invoke(null, d);
            device = d;
            error = "";
            return true;
        } catch (Throwable t) {
            FMLLog.log.error("Microphone failed", t);
            error = "Bu launcherda mikrofon ishlamadi";
            return false;
        }
    }

    static void stop() {
        micOn = recording = false;
        level = 0;
        if (device == null) return;
        try {
            find(alc11, "alcCaptureStop", 1).invoke(null, device);
            find(alc11, "alcCaptureCloseDevice", 1).invoke(null, device);
        } catch (Throwable t) {
            FMLLog.log.error("Microphone close failed", t);
        }
        device = null;
    }

    private static int available() throws Exception {
        final int what = 0x312; // ALC_CAPTURE_SAMPLES
        for (Method m : alc10.getMethods()) {
            Class<?>[] t = m.getParameterTypes();
            if (m.getName().equals("alcGetInteger") && t.length == 2 && m.getReturnType() == int.class) {
                return (Integer) m.invoke(null, device, what);
            }
        }
        java.nio.IntBuffer out = BufferUtils.createIntBuffer(1);
        find(alc10, "alcGetInteger", 3).invoke(null, device, what, out);
        return out.get(0);
    }

    /** Returns 0.1 s of 16 bit samples, or null if not enough has been recorded yet. */
    private static short[] read() {
        try {
            if (available() < PACKET) return null;
            ByteBuffer b = BufferUtils.createByteBuffer(PACKET * 2);
            find(alc11, "alcCaptureSamples", 3).invoke(null, device, b, PACKET);
            b.order(ByteOrder.nativeOrder());
            short[] s = new short[PACKET];
            int peak = 0;
            for (int i = 0; i < PACKET; i++) {
                s[i] = b.getShort(i * 2);
                peak = Math.max(peak, Math.abs(s[i]));
            }
            level = peak * 100 / 32768;
            return s;
        } catch (Throwable t) {
            FMLLog.log.error("Microphone read failed", t);
            error = "Mikrofondan o'qib bo'lmadi";
            stop();
            return null;
        }
    }

    // G.711 mu-law: halves the traffic
    static byte encode(short v) {
        int s = v, sign = 0;
        if (s < 0) {
            s = -s;
            sign = 0x80;
        }
        s = Math.min(s, 32635) + 132;
        int exp = 7;
        for (int mask = 0x4000; (s & mask) == 0 && exp > 0; mask >>= 1) exp--;
        return (byte) ~(sign | (exp << 4) | ((s >> (exp + 3)) & 15));
    }

    static short decode(byte u) {
        int v = ~u & 0xFF;
        int s = (((v & 15) << 3) + 132) << ((v >> 4) & 7);
        s -= 132;
        return (short) ((v & 0x80) != 0 ? -s : s);
    }

    static void startMemo() {
        if (!start()) return;
        memo.reset();
        recording = true;
    }

    /** Stops the voice recorder and plays it back. */
    static void playMemo() {
        recording = false;
        if (!micOn) stop();
        byte[] all = memo.toByteArray();
        for (int i = 0; i < all.length; i += PACKET) {
            play(java.util.Arrays.copyOfRange(all, i, Math.min(all.length, i + PACKET)));
        }
    }

    /** Called every client tick. */
    static void tick(boolean mayTalk) {
        refill();
        if (micOn && !mayTalk) {
            micOn = false;
            if (!recording) stop();
        }
        if (device == null) return;
        short[] s;
        while (device != null && (s = read()) != null) {
            byte[] u = new byte[s.length];
            for (int i = 0; i < s.length; i++) u[i] = encode(s[i]);
            if (recording && memo.size() < RATE * 10) memo.write(u, 0, u.length);
            else if (micOn) {
                Net.VoicePacket p = new Net.VoicePacket();
                p.frame = ++frameId;
                p.count = 1;
                p.data = u;
                RealPhone.NET.sendToServer(p);
            }
        }
    }

    static void play(byte[] ulaw) {
        try {
            if (source < 0) {
                source = AL10.alGenSources();
                AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
                for (int i = 0; i < 120; i++) free.add(AL10.alGenBuffers());
            }
            refill();
            if (free.isEmpty()) return;
            ByteBuffer pcm = ByteBuffer.allocateDirect(ulaw.length * 2).order(ByteOrder.nativeOrder());
            for (byte b : ulaw) pcm.putShort(decode(b));
            pcm.flip();
            int buf = free.removeFirst();
            AL10.alBufferData(buf, AL10.AL_FORMAT_MONO16, pcm, RATE);
            AL10.alSourceQueueBuffers(source, buf);
            if (AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) AL10.alSourcePlay(source);
        } catch (Throwable t) {
            FMLLog.log.error("Voice playback failed", t);
            error = "Ovozni chiqarib bo'lmadi";
        }
    }

    private static void refill() {
        if (source < 0) return;
        for (int n = AL10.alGetSourcei(source, AL10.AL_BUFFERS_PROCESSED); n > 0; n--) {
            free.add(AL10.alSourceUnqueueBuffers(source));
        }
    }

    /** The game recreates its sound system on resource reload, so forget old handles on leaving a world. */
    static void reset() {
        stop();
        source = -1;
        free.clear();
    }
}
