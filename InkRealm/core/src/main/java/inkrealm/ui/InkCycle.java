package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import inkrealm.core.Assets;

public class InkCycle extends Actor {
    public String label;
    public final String[] options;
    public int index;
    public int fontSize = 19;
    /** Dark translucent style (two-line label + value) used by the 画面设置 panel. */
    public boolean dark = false;
    public InkUI.IntListener listener;
    private boolean hovered;
    private float hover;
    public InkCycle(String label, String[] options, int index, float width, InkUI.IntListener l) {
        this.label = label; this.options = options; this.index = index; this.listener = l;
        setSize(width, 46); setTouchable(Touchable.enabled);
        addListener(new ClickListener() {
            @Override public void enter(InputEvent e, float x, float y, int p, Actor from) { if (p == -1) hovered = true; }
            @Override public void exit(InputEvent e, float x, float y, int p, Actor to) { if (p == -1) hovered = false; }
            @Override public void clicked(InputEvent e, float x, float y) {
                InkCycle.this.index = (InkCycle.this.index + 1) % InkCycle.this.options.length;
                if (Assets.audio != null) Assets.audio.click();
                if (InkCycle.this.listener != null) InkCycle.this.listener.changed(InkCycle.this.index);
            }
        });
    }
    public void setLabel(String s) { label = s; }
    public void setIndex(int i) { index = i; }
    @Override public void act(float delta) {
        super.act(delta);
        hover += ((hovered ? 1f : 0f) - hover) * Math.min(1f, delta * 12f);
    }
    @Override public void draw(Batch batch, float pa) {
        float x = getX(), y = getY(), w = getWidth(), h = getHeight();
        if (dark) {
            Color hl = new Color(1f, 1f, 1f, 0.045f + 0.07f * hover);
            InkUI.fillRound(batch, 9f, x - 4f, y + 2f, w + 8f, h - 4f, hl, pa);
            InkUI.fillRound(batch, 9f, x - 4f, y + 2f, 3f, h - 4f, new Color(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, 0.25f + 0.65f * hover), pa);
            InkUI.drawText(batch, Assets.body(15), label == null ? "" : label, x + 8f, y + h - 13f, InkUI.TEXT_LIGHT_MUTED, pa, Align.left);
            InkUI.drawText(batch, Assets.body(21), options[index], x + 8f, y + 15f, InkUI.TEXT_LIGHT, pa, Align.left);
            InkUI.drawText(batch, Assets.body(20), "‹", x + w - 26f, y + h / 2f - 2f, new Color(1f, 1f, 1f, 0.30f + 0.45f * hover), pa, Align.center);
            InkUI.drawText(batch, Assets.body(20), "›", x + w - 8f, y + h / 2f - 2f, new Color(1f, 1f, 1f, 0.30f + 0.45f * hover), pa, Align.center);
            batch.setColor(Color.WHITE);
            return;
        }
        if (label != null) InkUI.drawText(batch, Assets.body(fontSize), label, x, y + h / 2f, InkUI.TEXT, pa, Align.left);
        float pw = Math.min(230f, w * 0.56f), ph = 34f;
        float px = x + w - pw, py = y + (h - ph) / 2f;
        InkUI.fillRound(batch, 10f, px, py, pw, ph, new Color(InkUI.INK.r, InkUI.INK.g, InkUI.INK.b, 0.07f + 0.06f * hover), pa);
        InkUI.drawText(batch, Assets.body(fontSize), "‹", px + 13f, py + ph / 2f, new Color(InkUI.INK_SOFT.r, InkUI.INK_SOFT.g, InkUI.INK_SOFT.b, 0.65f), pa, Align.center);
        InkUI.drawText(batch, Assets.body(fontSize), options[index], px + pw / 2f, py + ph / 2f, InkUI.TEXT, pa, Align.center);
        InkUI.drawText(batch, Assets.body(fontSize), "›", px + pw - 13f, py + ph / 2f, new Color(InkUI.INK_SOFT.r, InkUI.INK_SOFT.g, InkUI.INK_SOFT.b, 0.65f), pa, Align.center);
        batch.setColor(Color.WHITE);
    }
}
