package inkrealm.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.Map;

public class AudioManager implements Disposable {
    private final Map<String, Sound> sounds = new HashMap<String, Sound>();
    private Music currentMusic;
    private String currentMusicName = "";
    private GameSettings settings;
    private float fade = 0f;

    public AudioManager(GameSettings settings) {
        this.settings = settings;
        loadSound("click", "audio/click.ogg");
        loadSound("open", "audio/open.ogg");
        loadSound("place", "audio/place.ogg");
        loadSound("break", "audio/break.ogg");
        loadSound("step", "audio/step.ogg");
        loadSound("splash", "audio/splash.ogg");
        loadSound("message", "audio/message.ogg");
        loadSound("join", "audio/join.ogg");
        loadSound("update", "audio/update.ogg");
        loadSound("voice_on", "audio/voice_on.ogg");
        loadSound("voice_off", "audio/voice_off.ogg");
        loadSound("mine", "audio/mine.ogg");
        loadSound("pickup", "audio/pickup.ogg");
        loadSound("swing", "audio/swing.ogg");
        loadSound("bow", "audio/bow.ogg");
        loadSound("arrow_hit", "audio/arrow_hit.ogg");
        loadSound("water", "audio/water.ogg");
    }

    private void loadSound(String name, String path) {
        try { sounds.put(name, Gdx.audio.newSound(InkFiles.asset(path))); } catch (Throwable ignored) {}
    }

    public void applyVolumes(GameSettings s) {
        this.settings = s;
        if (currentMusic != null) {
            try { currentMusic.setVolume(clamp01(s.masterVolume * s.musicVolume * 0.9f)); } catch (Throwable ignored) {}
        }
    }

    private static float clamp01(float v) { return Math.max(0f, Math.min(1f, v)); }

    public void playMusic(String name) {
        if (name.equals(currentMusicName) && currentMusic != null && currentMusic.isPlaying()) return;
        stopMusic();
        try {
            currentMusic = Gdx.audio.newMusic(InkFiles.asset("audio/" + name + ".ogg"));
            currentMusic.setLooping(true);
            currentMusic.setVolume(clamp01(settings.masterVolume * settings.musicVolume * 0.9f));
            currentMusic.play();
            currentMusicName = name;
            if (Gdx.app != null) Gdx.app.log("InkRealmAudio", "MUSIC_START " + name);
        } catch (Throwable t) {
            currentMusic = null;
            if (Gdx.app != null) Gdx.app.error("InkRealmAudio", "MUSIC_FAIL " + name, t);
        }
    }

    public void stopMusic() {
        if (currentMusic != null) {
            try { currentMusic.stop(); currentMusic.dispose(); } catch (Throwable ignored) {}
            currentMusic = null; currentMusicName = "";
        }
    }

    public void sfx(String name, float pitch, float volume) {
        Sound s = sounds.get(name);
        if (s == null || settings == null) return;
        try { s.play(clamp01(settings.masterVolume * settings.sfxVolume * volume), pitch, 0f); } catch (Throwable ignored) {}
    }
    public void sfx(String name) { sfx(name, 1f, 1f); }

    // ---- 1.10.14 近水环境音循环（靠近湖面/河流/水下落时淡入，离开淡出）
    private long waterLoopId = -1L;
    private float waterApplied = -1f;
    public void setWaterAmbient(float volume) {
        float target = clamp01(volume);
        if (settings != null) target *= clamp01(settings.masterVolume * settings.sfxVolume);
        if (Math.abs(target - waterApplied) < 0.012f) return;
        waterApplied = target;
        Sound s = sounds.get("water");
        if (s == null) return;
        try {
            if (target <= 0.012f) {
                if (waterLoopId != -1L) { s.stop(waterLoopId); waterLoopId = -1L; }
            } else if (waterLoopId == -1L) {
                waterLoopId = s.loop(target);
            } else {
                s.setVolume(waterLoopId, target);
            }
        } catch (Throwable ignored) {}
    }
    public void click() { sfx("click", 1.0f, 0.55f); }

    @Override public void dispose() {
        stopMusic();
        try { Sound ws = sounds.get("water"); if (ws != null && waterLoopId != -1L) ws.stop(waterLoopId); } catch (Throwable ignored) {}
        waterLoopId = -1L;
        for (Sound s : sounds.values()) { try { s.dispose(); } catch (Throwable ignored) {} }
        sounds.clear();
    }
}
