package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import inkrealm.core.Assets;

public class InkToggle extends Actor {
    public String label;
    private boolean value;
    private float anim, hover;
    private boolean hovered;
    private InkUI.BoolListener listener;
    /** Dark translucent style (two-line label + state) used by the 画面设置 panel. */
    public boolean dark = false;

    public InkToggle(String label, boolean value, float width, InkUI.BoolListener l) {
        this.label = label; this.value = value; this.listener = l;
        setSize(width, 40); setTouchable(Touchable.enabled);
        anim = value ? 1f : 0f;
        addListener(new ClickListener() {
            @Override public void enter(InputEvent e, float x, float y, int p, Actor from) { if (p == -1) InkToggle.this.hovered = true; }
            @Override public void exit(InputEvent e, float x, float y, int p, Actor to) { if (p == -1) InkToggle.this.hovered = false; }
            @Override public boolean touchDown(InputEvent e, float x, float y, int p, int b) { return true; }
            @Override public void touchUp(InputEvent e, float x, float y, int p, int b) {
                com.badlogic.gdx.math.Vector2 v = stageToLocalCoordinates(new com.badlogic.gdx.math.Vector2(e.getStageX(), e.getStageY()));
                if (v.x >= 0 && v.y >= 0 && v.x <= getWidth() && v.y <= getHeight()) {
                    InkToggle.this.value = !InkToggle.this.value; if (Assets.audio != null) Assets.audio.click();
                    if (InkToggle.this.listener != null) InkToggle.this.listener.changed(InkToggle.this.value);
                }
            }
        });
    }
    public boolean getValue() { return value; }
    public void setValue(boolean v) { value = v; anim = v ? 1f : 0f; }

    @Override public void act(float delta) {
        super.act(delta);
        anim += ((value ? 1f : 0f) - anim) * Math.min(1f, delta * 12f);
        hover += ((hovered ? 1f : 0f) - hover) * Math.min(1f, delta * 12f);
    }

    @Override public void draw(Batch batch, float pa) {
        float x = getX(), y = getY(), w = getWidth(), h = getHeight();
        if (dark) {
            InkUI.fillRound(batch, 9f, x - 4f, y + 2f, w + 8f, h - 4f, new Color(1f, 1f, 1f, 0.045f + 0.07f * hover), pa);
            InkUI.fillRound(batch, 9f, x - 4f, y + 2f, 3f, h - 4f, new Color(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, 0.25f + 0.65f * hover), pa);
            InkUI.drawText(batch, Assets.body(15), label, x + 8f, y + h - 13f, InkUI.TEXT_LIGHT_MUTED, pa, com.badlogic.gdx.utils.Align.left);
            Color vc = value ? InkUI.CELADON_BRIGHT : new Color(1f, 1f, 1f, 0.55f);
            InkUI.drawText(batch, Assets.body(21), value ? "开启" : "关闭", x + 8f, y + 15f, vc, pa, com.badlogic.gdx.utils.Align.left);
            float pw = 46f, ph = 24f, px = x + w - pw - 8f, py = y + h / 2f - ph / 2f;
            Color track = new Color(1f, 1f, 1f, 0.16f).lerp(InkUI.CELADON, anim);
            InkUI.fillRound(batch, ph / 2f, px, py, pw, ph, track, pa);
            float kr = ph / 2f - 3f, kx = px + 3f + kr + (pw - 6f - 2f * kr) * anim;
            InkUI.circle(batch, kx, py + ph / 2f, kr, InkUI.WHITE, pa);
            batch.setColor(Color.WHITE);
            return;
        }
        InkUI.drawText(batch, Assets.body(19), label, x, y + h / 2f, InkUI.TEXT, pa, com.badlogic.gdx.utils.Align.left);
        float pw = 50f, ph = 26f;
        float px = x + w - pw, py = y + (h - ph) / 2f;
        Color off = new Color(0.35f, 0.38f, 0.37f, 0.38f);
        Color on = new Color(InkUI.CELADON_D).lerp(InkUI.CELADON, 1f - anim * 0.4f);
        Color track = new Color(off).lerp(on, anim);
        InkUI.fillRound(batch, ph / 2f, px, py, pw, ph, track, pa);
        InkUI.fillRound(batch, ph / 2f, px - 1f, py - 1f, pw + 2f, ph + 2f, new Color(InkUI.INK.r, InkUI.INK.g, InkUI.INK.b, 0.22f + 0.15f * hover), pa * 0.5f);
        InkUI.fillRound(batch, ph / 2f, px, py, pw, ph, track, pa);
        float kr = ph / 2f - 3f;
        float kx = px + 3f + kr + (pw - 6f - 2f * kr) * anim;
        InkUI.circle(batch, kx, py + ph / 2f - 0.5f, kr + 1.2f, new Color(0f, 0f, 0f, 0.25f), pa);
        InkUI.circle(batch, kx, py + ph / 2f, kr, InkUI.PAPER_HI, pa);
        batch.setColor(Color.WHITE);
    }
}
