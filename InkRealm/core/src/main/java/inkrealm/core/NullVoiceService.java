package inkrealm.core;

public class NullVoiceService implements VoiceService {
    private final String msg;
    public NullVoiceService(String msg) { this.msg = msg; }
    public boolean start() { return false; }
    public void stop() {}
    public boolean isCapturing() { return false; }
    public byte[] pollFrame() { return null; }
    public void enqueuePlayback(byte[] pcm) {}
    public void setVolume(float volume) {}
    public String status() { return msg; }
    public void dispose() {}
}
