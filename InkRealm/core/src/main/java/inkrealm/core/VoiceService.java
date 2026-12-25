package inkrealm.core;

/** Microphone capture + speaker playback abstraction (desktop Java Sound / Android AudioRecord). */
public interface VoiceService {
    boolean start();
    void stop();
    boolean isCapturing();
    /** Non-blocking poll of one 16 kHz mono 16-bit PCM frame (~40 ms / 1280 bytes), or null. */
    byte[] pollFrame();
    /** Queue a received PCM frame for playback. */
    void enqueuePlayback(byte[] pcm);
    void setVolume(float volume);
    String status();
    void dispose();
}
