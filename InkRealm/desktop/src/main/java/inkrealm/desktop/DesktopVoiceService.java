package inkrealm.desktop;

import inkrealm.core.VoiceService;
import java.io.ByteArrayInputStream;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

/** Desktop push-to-talk voice using javax.sound at 16 kHz mono 16-bit PCM, 40 ms frames. */
public class DesktopVoiceService implements VoiceService {
    private static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);
    private static final int FRAME_BYTES = 1280; // 40ms @ 16k mono 16-bit
    private TargetDataLine capture;
    private Thread captureThread;
    private volatile boolean capturing = false;
    private final ConcurrentLinkedQueue<byte[]> frames = new ConcurrentLinkedQueue<byte[]>();
    private final ConcurrentLinkedQueue<byte[]> playback = new ConcurrentLinkedQueue<byte[]>();
    private Thread playThread;
    private volatile boolean playing = false;
    private volatile float volume = 1f;
    private volatile String status = "麦克风未开启";

    @Override public boolean start() {
        if (capturing) return true;
        try {
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
            if (!AudioSystem.isLineSupported(info)) { status = "未检测到可用的麦克风设备"; return false; }
            capture = (TargetDataLine) AudioSystem.getLine(info);
            capture.open(FORMAT);
            capture.start();
            frames.clear();
            capturing = true;
            status = "正在录音";
            captureThread = new Thread(new Runnable() {
                @Override public void run() {
                    byte[] buf = new byte[FRAME_BYTES];
                    int pos = 0;
                    while (capturing) {
                        int n;
                        try { n = capture.read(buf, pos, buf.length - pos); } catch (Throwable t) { break; }
                        if (n <= 0) break;
                        pos += n;
                        if (pos >= buf.length) {
                            frames.add(buf);
                            if (frames.size() > 40) frames.poll();
                            buf = new byte[FRAME_BYTES];
                            pos = 0;
                        }
                    }
                }
            }, "InkVoiceCapture");
            captureThread.setDaemon(true);
            captureThread.start();
            return true;
        } catch (Throwable t) {
            status = "无法打开麦克风：" + shortMsg(t);
            stop();
            return false;
        }
    }

    private static String shortMsg(Throwable t) {
        String m = t.getMessage();
        return m == null || m.isEmpty() ? t.getClass().getSimpleName() : m;
    }

    @Override public void stop() {
        capturing = false;
        try { if (capture != null) { capture.stop(); capture.close(); } } catch (Throwable ignored) {}
        capture = null;
        if (captureThread != null) { try { captureThread.join(200); } catch (Throwable ignored) {} captureThread = null; }
        frames.clear();
        status = "麦克风已关闭";
    }

    @Override public boolean isCapturing() { return capturing; }

    @Override public byte[] pollFrame() {
        if (!capturing) return null;
        return frames.poll();
    }

    @Override public void enqueuePlayback(byte[] pcm) {
        if (pcm == null || pcm.length == 0) return;
        playback.add(pcm);
        while (playback.size() > 50) playback.poll();
        if (!playing) {
            playing = true;
            playThread = new Thread(new Runnable() {
                @Override public void run() {
                    SourceDataLine line = null;
                    try {
                        DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
                        if (!AudioSystem.isLineSupported(info)) { playing = false; playback.clear(); return; }
                        line = (SourceDataLine) AudioSystem.getLine(info);
                        line.open(FORMAT, FRAME_BYTES * 4);
                        line.start();
                        while (playing) {
                            byte[] p = playback.poll();
                            if (p == null) {
                                try { Thread.sleep(8); } catch (InterruptedException e) { break; }
                                if (playback.isEmpty()) {
                                    // brief drain before idle
                                    try { Thread.sleep(120); } catch (InterruptedException e) { break; }
                                    if (playback.isEmpty()) break;
                                }
                                continue;
                            }
                            writeScaled(line, p, volume);
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        playing = false;
                        try { if (line != null) { line.drain(); line.stop(); line.close(); } } catch (Throwable ignored) {}
                    }
                }
            }, "InkVoicePlayback");
            playThread.setDaemon(true);
            playThread.start();
        }
    }

    private static void writeScaled(SourceDataLine line, byte[] pcm, float vol) {
        if (vol >= 0.99f) { line.write(pcm, 0, pcm.length); return; }
        byte[] out = new byte[pcm.length];
        int v = Math.max(0, Math.min(1000, (int) (vol * 1000f)));
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            int s = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
            s = s * v / 1000;
            out[i] = (byte) (s & 0xFF); out[i + 1] = (byte) ((s >> 8) & 0xFF);
        }
        line.write(out, 0, out.length);
    }

    @Override public void setVolume(float volume) { this.volume = Math.max(0f, Math.min(1f, volume)); }

    @Override public String status() { return status; }

    @Override public void dispose() {
        stop();
        playing = false;
        playback.clear();
        if (playThread != null) { try { playThread.join(200); } catch (Throwable ignored) {} playThread = null; }
    }
}
