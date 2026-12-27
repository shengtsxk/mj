package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.viewport.Viewport;
import inkrealm.core.Assets;

/** On-screen mobile controls: virtual stick, drag-to-look, tap to place, long-press to break, jump/fly, hotbar. */
public class TouchControls extends Actor {
    public interface Callback {
        void onLook(float dx, float dy);
        void onJump();
        void onFlyToggle();
        void onBreak(boolean down);
        void onPlace(boolean down);
        void onHotbar(int index);
        void onMenu();
        void onChat();
        void onSocial();
        void onVoice(boolean down);
        void onBackpack();
    }

    public float moveX, moveY;
    public boolean jumpHeld, descendHeld, breaking, placing;
    public boolean flying = false, creative = true, hasWings = false;
    /** 1.9.1: 手指在视角区落点的舞台坐标（轻点放置/长按破坏都按该点选方块，而非准星）。 */
    public float aimX = 0f, aimY = 0f;
    public boolean aimActive = false, aimTap = false;
    private final Callback cb;
    private int joyP = -1, lookP = -1, jumpP = -1, descP = -1, breakP = -1, placeP = -1, voiceP = -1;
    private float joyKnobX = 0, joyKnobY = 0, lastLX = 0, lastLY = 0;
    private float pulse = 0f;
    // 1.9.0 点击放置 / 长按破坏：触摸视角区的指针区分轻点、长按与拖动
    private float lookDownX = 0, lookDownY = 0, lookIdle = 0f;
    private boolean lookMoved = false, lookLong = false, tapPlace = false;
    private static final float LONG_PRESS = 0.34f, MOVE_SLOP = 12f;
    // 1.9.6 Android: shared immutable palette + scratch vector — draw() previously allocated ~25 Color objects every frame.
    private static final Color C_SHADOW = new Color(0f, 0f, 0f, 0.22f);
    private static final Color C_JOY_DARK = new Color(0.055f, 0.07f, 0.075f, 0.20f);
    private static final Color C_WHITE10 = new Color(1f, 1f, 1f, 0.10f);
    private static final Color C_WHITE075 = new Color(1f, 1f, 1f, 0.075f);
    private static final Color C_WALK = new Color(1f, 1f, 1f, 0.34f);
    private static final Color C_KNOB_SHADOW = new Color(0f, 0f, 0f, 0.25f);
    private static final Color C_KNOB = new Color(0.96f, 0.93f, 0.86f, 0.72f);
    private static final Color C_KNOB_CORE = new Color(InkUI.CELADON_D.r, InkUI.CELADON_D.g, InkUI.CELADON_D.b, 0.72f);
    private static final Color C_FILL_ACTIVE = new Color(0.78f, 0.26f, 0.19f, 0.78f);
    private static final Color C_FILL_IDLE = new Color(0.06f, 0.08f, 0.085f, 0.34f);
    private static final Color C_FILL_ACCENT = new Color(0.31f, 0.45f, 0.39f, 0.52f);
    private static final Color C_RING_ACTIVE = new Color(1f, 1f, 1f, 0.30f);
    private static final Color C_RING_IDLE = new Color(1f, 1f, 1f, 0.16f);
    private static final Color C_BTN_TEXT = new Color(0.98f, 0.95f, 0.88f, 0.94f);
    private static final Color C_HINT_TEXT = new Color(1f, 0.97f, 0.9f, 0.72f);
    private final Color voiceColor = new Color();
    private static final String HINT_IDLE = "轻点：放方块 / 攻击生物 · 长按：挖掘 · 拖动转视角";
    private static final String HINT_BREAKING = "正在长按 · 摧毁瞄准的方块…";
    private final Vector2 tmpVec = new Vector2();

    public static final float SLOT = 58f, GAP = 6f, HOTBAR_Y = 14f;
    public static final float HOTBAR_TOTAL = SLOT * 9 + GAP * 8;
    public static float hotbarX(float W) { return W / 2f - HOTBAR_TOTAL / 2f; }

    public TouchControls(Callback cb) {
        this.cb = cb;
        setTouchable(Touchable.enabled);
        addListener(new InputListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                Vector2 p = stageToLocalCoordinates(tmpVec.set(event.getStageX(), event.getStageY()));
                return down(p.x, p.y, pointer);
            }
            @Override public void touchDragged(InputEvent event, float x, float y, int pointer) {
                Vector2 p = stageToLocalCoordinates(tmpVec.set(event.getStageX(), event.getStageY()));
                drag(p.x, p.y, pointer);
            }
            @Override public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                up(pointer);
            }
        });
    }

    /** 1.9.0: 轻点后下一帧消费一次“放置方块”请求。 */
    public boolean consumeTapPlace() {
        if (tapPlace) { tapPlace = false; aimTap = false; return true; }
        return false;
    }

    @Override public void act(float delta) {
        super.act(delta);
        pulse += delta;
        if (lookP >= 0 && !lookMoved && !lookLong) {
            lookIdle += delta;
            if (lookIdle >= LONG_PRESS) { lookLong = true; breaking = true; cb.onBreak(true); }
        }
        if (getStage() != null) {
            Viewport vp = getStage().getViewport();
            setPosition(0, 0);
            setSize(vp.getWorldWidth(), vp.getWorldHeight());
        }
    }

    private static float dist(float x1, float y1, float x2, float y2) { return (float) Math.hypot(x1 - x2, y1 - y2); }

    private boolean down(float x, float y, int pointer) {
        float W = getWidth(), H = getHeight();
        // top-right shortcuts
        if (dist(x, y, W - 46, H - 46) <= 30) { cb.onMenu(); return true; }
        if (dist(x, y, W - 302, H - 46) <= 29) { cb.onBackpack(); return true; }
        if (dist(x, y, W - 110, H - 46) <= 30) { cb.onChat(); return true; }
        if (dist(x, y, W - 174, H - 46) <= 30) { cb.onSocial(); return true; }
        if (dist(x, y, W - 238, H - 46) <= 30) { voiceP = pointer; cb.onVoice(true); return true; }
        // hotbar
        float hx = hotbarX(W);
        if (x >= hx - 8 && x <= hx + HOTBAR_TOTAL + 8 && y >= 6 && y <= HOTBAR_Y + SLOT + 12) {
            int idx = (int) ((x - hx) / (SLOT + GAP));
            if (idx >= 0 && idx < 9) { cb.onHotbar(idx); return true; }
        }
        // action cluster
        if (dist(x, y, W - 136, 166) <= 64) { jumpP = pointer; jumpHeld = true; cb.onJump(); return true; }
        if (flying && dist(x, y, W - 136, 62) <= 40) { descP = pointer; descendHeld = true; return true; }
        if ((creative || hasWings) && dist(x, y, W - 238, 300) <= 40) { cb.onFlyToggle(); return true; }
        // joystick zone on the left
        if (x < W * 0.46f && dist(x, y, 156, 200) <= 150) {
            joyP = pointer; updateJoy(x, y); return true;
        }
        // 1.9.0: 其余区域一律为视角区 —— 轻点=放置方块，长按=持续摧毁方块，拖动=转视角
        lookP = pointer; lastLX = x; lastLY = y;
        lookDownX = x; lookDownY = y; lookMoved = false; lookLong = false; lookIdle = 0f;
        aimX = x; aimY = y; aimActive = true; aimTap = false;
        return true;
    }

    private void updateJoy(float x, float y) {
        float dx = x - 156, dy = y - 200;
        float len = (float) Math.hypot(dx, dy);
        float max = 78f;
        if (len > max) { dx = dx / len * max; dy = dy / len * max; len = max; }
        joyKnobX = dx; joyKnobY = dy;
        moveX = dx / max; moveY = dy / max;
        if (Math.abs(moveX) < 0.12f) moveX = 0f;
        if (Math.abs(moveY) < 0.12f) moveY = 0f;
    }

    private void drag(float x, float y, int pointer) {
        if (pointer == joyP) { updateJoy(x, y); }
        else if (pointer == lookP && !lookLong) {
            if (!lookMoved) {
                if (dist(x, y, lookDownX, lookDownY) < MOVE_SLOP) return;
                lookMoved = true;
            }
            float dx = x - lastLX, dy = y - lastLY;
            lastLX = x; lastLY = y;
            if (Math.abs(dx) + Math.abs(dy) > 0.01f) cb.onLook(dx, dy);
        }
    }

    private void up(int pointer) {
        if (pointer == joyP) { joyP = -1; moveX = 0; moveY = 0; joyKnobX = joyKnobY = 0; }
        if (pointer == lookP) {
            if (lookLong) { breaking = false; cb.onBreak(false); }
            else if (!lookMoved && lookIdle < 0.30f) {
                tapPlace = true; aimTap = true; aimX = lookDownX; aimY = lookDownY; cb.onPlace(true);
            }
            if (!lookLong) aimActive = false;
            lookP = -1; lookMoved = false; lookLong = false; lookIdle = 0f;
        }
        if (pointer == jumpP) { jumpP = -1; jumpHeld = false; }
        if (pointer == descP) { descP = -1; descendHeld = false; }
        if (pointer == breakP) { breakP = -1; breaking = false; cb.onBreak(false); }
        if (pointer == placeP) { placeP = -1; placing = false; cb.onPlace(false); }
        if (pointer == voiceP) { voiceP = -1; cb.onVoice(false); }
    }

    private void btn(Batch batch, float cx, float cy, float r, String label, boolean active, boolean accent) {
        Color fill = active ? C_FILL_ACTIVE : (accent ? C_FILL_ACCENT : C_FILL_IDLE);
        InkUI.circle(batch, cx, cy - 2.5f, r + 2f, C_SHADOW, 1f);
        InkUI.circle(batch, cx, cy, r, fill, 1f);
        InkUI.circle(batch, cx, cy, r, active ? C_RING_ACTIVE : C_RING_IDLE, 1f);
        InkUI.circle(batch, cx, cy, r - 2.2f, fill, 1f);
        InkUI.drawText(batch, Assets.title(24), label, cx, cy - 1f, C_BTN_TEXT, 1f, Align.center);
    }

    @Override public void draw(Batch batch, float pa) {
        if (getWidth() <= 0) return;
        float W = getWidth(), H = getHeight();
        // joystick
        InkUI.circle(batch, 156, 200, 94, C_JOY_DARK, 1f);
        InkUI.circle(batch, 156, 200, 94, C_WHITE10, 1f);
        InkUI.circle(batch, 156, 200, 91, C_JOY_DARK, 1f);
        InkUI.circle(batch, 156, 200, 78, C_WHITE075, 1f);
        InkUI.drawText(batch, Assets.body(14), "行走", 156, 176, C_WALK, 1f, Align.center);
        float kx = 156 + joyKnobX, ky = 200 + joyKnobY;
        InkUI.circle(batch, kx, ky - 2f, 35, C_KNOB_SHADOW, 1f);
        InkUI.circle(batch, kx, ky, 34, C_KNOB, 1f);
        InkUI.circle(batch, kx, ky, 18, C_KNOB_CORE, 1f);

        // action buttons
        btn(batch, W - 136, 166, 58, flying ? "升" : "跃", jumpP >= 0, false);
        if (flying) btn(batch, W - 136, 62, 34, "降", descP >= 0, false);
        if (creative || hasWings) btn(batch, W - 238, 300, 36, "翔", flying, true);
        // 1.9.0 操作提示（旧的“凿/置”按钮已移除：点击放置、长按破坏）
        String hint = breaking ? HINT_BREAKING : HINT_IDLE;
        InkUI.drawText(batch, Assets.body(15), hint, W / 2f, HOTBAR_Y + SLOT + 122, C_HINT_TEXT, 1f, Align.center);
        if (voiceP >= 0) {
            float p = 0.5f + 0.5f * (float) Math.sin(pulse * 7f);
            voiceColor.set(0.95f, 0.50f, 0.38f, 0.7f + 0.3f * p);
            InkUI.drawText(batch, Assets.body(16), "● 正在传音…", W / 2f, H - 108, voiceColor, 1f, Align.center);
        }

        // top-right shortcuts
        float ty = H - 46;
        btn(batch, W - 46, ty, 25, "≡", false, false);
        btn(batch, W - 110, ty, 25, "聊", false, false);
        btn(batch, W - 174, ty, 25, "友", false, false);
        btn(batch, W - 238, ty, 25, "音", voiceP >= 0, false);
        btn(batch, W - 302, ty, 25, "包", false, true);
        batch.setColor(Color.WHITE);
    }
}
