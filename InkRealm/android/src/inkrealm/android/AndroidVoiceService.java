package inkrealm.android;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Build;
import inkrealm.core.VoiceService;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Android push-to-talk voice: AudioRecord (16 kHz mono 16-bit PCM, 40 ms frames = 1280 bytes) and streaming
 * AudioTrack playback. Mirrors the desktop wire format so phone and PC players hear each other.
 */
public class AndroidVoiceService implements VoiceService {
    private static final int SAMPLE_RATE = 16000;
    private static final int REQ_MIC = 71;
    private final android.app.Activity activity;
    private static final int FRAME_BYTES = 1280; // 40 ms @ 16 kHz mono 16-bit
    private final Context context;
    private volatile AudioRecord record;
    private Thread captureThread;
    private volatile boolean capturing = false;
    private final ConcurrentLinkedQueue<byte[]> frames = new ConcurrentLinkedQueue<byte[]>();
    private final ConcurrentLinkedQueue<byte[]> playback = new ConcurrentLinkedQueue<byte[]>();
    private Thread playThread;
    private volatile boolean playing = false;
    private volatile float volume = 1f;
    private volatile String status = "麦克风未开启";

    public AndroidVoiceService(android.app.Activity activity, Context context) {
        this.activity = activity;
        this.context = context.getApplicationContext();
    }

    private static String shortMsg(Throwable t) {
        String m = t.getMessage();
        return m == null || m.isEmpty() ? t.getClass().getSimpleName() : m;
    }

    @Override public boolean start() {
        if (capturing) return true;
        // 首次开启语音时才申请麦克风权限；授权返回后玩家再次按住说话即可。
        try {
            if (Build.VERSION.SDK_INT >= 23 && activity != null
                    && activity.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                status = "请在弹窗中允许使用麦克风后再试";
                activity.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQ_MIC);
                return false;
            }
        } catch (Throwable t) {
            status = "麦克风权限申请失败：" + shortMsg(t);
            return false;
        }
        try {
            int min = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) min = FRAME_BYTES * 4;
            int bufBytes = Math.max(min, FRAME_BYTES * 4);
            AudioRecord rec;
            if (Build.VERSION.SDK_INT >= 23) {
                rec = new AudioRecord.Builder()
                        .setAudioSource(MediaRecorder.AudioSource.MIC)
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                                .build())
                        .setBufferSizeInBytes(bufBytes)
                        .build();
            } else {
                rec = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, bufBytes);
            }
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                status = "未检测到可用的麦克风设备";
                try { rec.release(); } catch (Throwable ignored) {}
                return false;
            }
            rec.startRecording();
            record = rec;
            frames.clear();
            capturing = true;
            status = "正在录音";
            captureThread = new Thread(new Runnable() {
                @Override public void run() {
                    byte[] buf = new byte[FRAME_BYTES];
                    int pos = 0;
                    while (capturing) {
                        AudioRecord r = record;
                        if (r == null) break;
                        int n;
                        try {
                            n = r.read(buf, pos, buf.length - pos);
                        } catch (Throwable t) {
                            break;
                        }
                        if (n <= 0) {
                            try { Thread.sleep(4); } catch (InterruptedException e) { break; }
                            continue;
                        }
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
        } catch (SecurityException se) {
            status = "未授予麦克风权限，请在系统设置中允许录音";
            return false;
        } catch (Throwable t) {
            status = "无法打开麦克风：" + shortMsg(t);
            stop();
            return false;
        }
    }

    @Override public void stop() {
        capturing = false;
        AudioRecord r = record;
        record = null;
        try { if (r != null) { r.stop(); } } catch (Throwable ignored) {}
        try { if (r != null) { r.release(); } } catch (Throwable ignored) {}
        if (captureThread != null) {
            try { captureThread.join(200); } catch (Throwable ignored) {}
            captureThread = null;
        }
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
                @SuppressLint("MissingPermission")
                @Override public void run() {
                    AudioTrack track = null;
                    try {
                        int min = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                        if (min <= 0) min = FRAME_BYTES * 4;
                        int bufBytes = Math.max(min, FRAME_BYTES * 4);
                        if (Build.VERSION.SDK_INT >= 23) {
                            track = new AudioTrack.Builder()
                                    .setAudioAttributes(new android.media.AudioAttributes.Builder()
                                            .setUsage(android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION)
                                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                                            .build())
                                    .setAudioFormat(new AudioFormat.Builder()
                                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                            .setSampleRate(SAMPLE_RATE)
                                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                            .build())
                                    .setBufferSizeInBytes(bufBytes)
                                    .setTransferMode(AudioTrack.MODE_STREAM)
                                    .build();
                        } else {
                            track = new AudioTrack(AudioManager.STREAM_VOICE_CALL, SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                                    AudioFormat.ENCODING_PCM_16BIT, bufBytes, AudioTrack.MODE_STREAM);
                        }
                        if (track.getState() != AudioTrack.STATE_INITIALIZED) return;
                        track.play();
                        while (playing) {
                            byte[] p = playback.poll();
                            if (p == null) {
                                try { Thread.sleep(8); } catch (InterruptedException e) { break; }
                                if (playback.isEmpty()) {
                                    try { Thread.sleep(120); } catch (InterruptedException e) { break; }
                                    if (playback.isEmpty()) break;
                                }
                                continue;
                            }
                            writeScaled(track, p, volume);
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        playing = false;
                        try { if (track != null) { track.stop(); } } catch (Throwable ignored) {}
                        try { if (track != null) { track.release(); } } catch (Throwable ignored) {}
                    }
                }
            }, "InkVoicePlayback");
            playThread.setDaemon(true);
            playThread.start();
        }
    }

    private static void writeScaled(AudioTrack track, byte[] pcm, float vol) {
        if (vol >= 0.99f) {
            track.write(pcm, 0, pcm.length);
            return;
        }
        byte[] out = new byte[pcm.length];
        int v = Math.max(0, Math.min(1000, (int) (vol * 1000f)));
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            int s = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
            s = s * v / 1000;
            out[i] = (byte) (s & 0xFF);
            out[i + 1] = (byte) ((s >> 8) & 0xFF);
        }
        track.write(out, 0, out.length);
    }

    @Override public void setVolume(float volume) { this.volume = Math.max(0f, Math.min(1f, volume)); }

    @Override public String status() { return status; }

    @Override public void dispose() {
        stop();
        playing = false;
        playback.clear();
        if (playThread != null) {
            try { playThread.join(200); } catch (Throwable ignored) {}
            playThread = null;
        }
    }
}