package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.utils.Align;
import inkrealm.core.Assets;
import java.util.Locale;

public class InkSlider extends Actor {
    public String label;
    public float min, max, step, value;
    public String suffix = "";
    public InkUI.FloatListener listener;
    private boolean dragging, hovered;
    private float hover, hoverAnim;
    /** Dark translucent style used by the 画面设置 panel. */
    public boolean dark = false;

    public InkSlider(String label, float min, float max, float step, float value, float width, InkUI.FloatListener l) {
        this.label = label; this.min = min; this.max = max; this.step = step; this.value = value; this.listener = l;
        setSize(width, 52); setTouchable(Touchable.enabled);
        addListener(new InputListener() {
            @Override public boolean touchDown(InputEvent e, float x, float y, int p, int b) {
                dragging = true; updateFromEvent(e); return true;
            }
            @Override public void touchDragged(InputEvent e, float x, float y, int p) { if (dragging) updateFromEvent(e); }
            @Override public void touchUp(InputEvent e, float x, float y, int p, int b) { dragging = false; }
            @Override public void enter(InputEvent e, float x, float y, int p, Actor from) { if (p == -1) hovered = true; }
            @Override public void exit(InputEvent e, float x, float y, int p, Actor to) { if (p == -1) hovered = false; }
        });
    }
    private void updateFromEvent(InputEvent e) {
        Vector2 v = stageToLocalCoordinates(new Vector2(e.getStageX(), e.getStageY()));
        float pad = 12f;
        float t = MathUtils.clamp((v.x - pad) / Math.max(1f, getWidth() - pad * 2f), 0f, 1f);
        float nv = min + (max - min) * t;
        if (step > 0) nv = Math.round(nv / step) * step;
        nv = MathUtils.clamp(nv, min, max);
        if (Math.abs(nv - value) > 0.0001f) { value = nv; if (listener != null) listener.changed(value); }
    }
    public void setValue(float v) { value = MathUtils.clamp(v, min, max); }
    public String formatValue() {
        if ("%".equals(suffix)) return Math.round(value * 100f) + "%";
        if (step >= 1f) return String.format(Locale.US, "%.0f", value) + suffix;
        return String.format(Locale.US, "%.2f", value) + suffix;
    }
    @Override public void act(float delta) {
        super.act(delta);
        hoverAnim += ((hovered || dragging ? 1f : 0f) - hoverAnim) * Math.min(1f, delta * 14f);
    }
    @Override public void draw(Batch batch, float pa) {
        float x = getX(), y = getY(), w = getWidth(), h = getHeight();
        float pad = 12f, ty = y + 14f, th = 6f;
        float t = MathUtils.clamp((value - min) / Math.max(0.0001f, max - min), 0f, 1f);
        if (dark) {
            InkUI.fillRound(batch, 9f, x - 4f, y + 2f, w + 8f, h - 4f, new Color(1f, 1f, 1f, 0.045f + 0.07f * hoverAnim), pa);
            InkUI.fillRound(batch, 9f, x - 4f, y + 2f, 3f, h - 4f, new Color(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, 0.25f + 0.65f * hoverAnim), pa);
            InkUI.drawText(batch, Assets.body(15), label, x + 8f, y + h - 13f, InkUI.TEXT_LIGHT_MUTED, pa, Align.left);
            InkUI.drawText(batch, Assets.body(20), formatValue(), x + w - 8f, y + h - 13f, InkUI.CELADON_BRIGHT, pa, Align.right);
            InkUI.fillRound(batch, 3f, x + pad, ty - th / 2f, w - pad * 2f, th, new Color(1f, 1f, 1f, 0.16f), pa);
            float kx = x + pad + (w - pad * 2f) * t;
            Color fill = new Color(InkUI.CELADON_D).lerp(InkUI.CELADON_BRIGHT, 0.6f + 0.4f * hoverAnim);
            InkUI.fillRound(batch, 3f, x + pad, ty - th / 2f, Math.max(5f, kx - (x + pad)), th, fill, pa);
            float kr = 7.5f + hoverAnim * 1.5f;
            InkUI.circle(batch, kx, ty - 1f, kr + 1.4f, new Color(0, 0, 0, 0.35f), pa);
            InkUI.circle(batch, kx, ty, kr, InkUI.WHITE, pa);
            InkUI.circle(batch, kx, ty, kr - 4f, fill, pa);
            batch.setColor(Color.WHITE);
            return;
        }
        InkUI.drawText(batch, Assets.body(19), label, x, y + h - 15f, InkUI.TEXT, pa, Align.left);
        InkUI.drawText(batch, Assets.body(19), formatValue(), x + w, y + h - 15f, InkUI.VERMILION, pa, Align.right);
        InkUI.fillRound(batch, 4f, x + pad - 1f, ty - th / 2f - 1f, w - pad * 2f + 2f, th + 2f, new Color(InkUI.INK.r, InkUI.INK.g, InkUI.INK.b, 0.20f), pa);
        InkUI.fillRound(batch, 4f, x + pad, ty - th / 2f, w - pad * 2f, th, new Color(0.42f, 0.41f, 0.38f, 0.28f), pa);
        float kx = x + pad + (w - pad * 2f) * t;
        Color fill = new Color(InkUI.CELADON_D).lerp(InkUI.CELADON, hoverAnim);
        InkUI.fillRound(batch, 4f, x + pad, ty - th / 2f, Math.max(6f, kx - (x + pad)), th, fill, pa);
        float kr = 8.5f + hoverAnim * 1.5f;
        InkUI.circle(batch, kx, ty - 1.2f, kr + 1.5f, new Color(0, 0, 0, 0.20f), pa);
        InkUI.circle(batch, kx, ty, kr, InkUI.PAPER_HI, pa);
        InkUI.circle(batch, kx, ty, kr - 4.5f, fill, pa);
        batch.setColor(Color.WHITE);
    }
}
