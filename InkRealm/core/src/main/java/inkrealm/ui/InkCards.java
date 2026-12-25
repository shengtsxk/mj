package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import inkrealm.core.Assets;

/** Horizontal card selector used for world types and game modes. */
public class InkCards extends Actor {
    public final String[] titles, subtitles;
    public int selected;
    public InkUI.IntListener listener;
    public float gap = 12f;
    /** When titles exceed this count the cards wrap into multiple rows (used by the 7 world types). */
    public int maxPerRow = 4;
    private int rows() { return Math.max(1, (titles.length + maxPerRow - 1) / maxPerRow); }
    private float cellW(int row) { int cnt = Math.min(maxPerRow, titles.length - row * maxPerRow); return (getWidth() - gap * (cnt - 1)) / Math.max(1, cnt); }
    private float cellH() { int r = rows(); return (getHeight() - gap * (r - 1)) / r; }
    private int hoverIndex = -1;
    private float[] anim;
    private boolean isHover(int idx) { return hoverIndex == idx; }

    public InkCards(String[] titles, String[] subtitles, int selected, float width, float height, InkUI.IntListener l) {
        this.titles = titles; this.subtitles = subtitles; this.selected = selected; this.listener = l;
        this.anim = new float[titles.length];
        anim[selected] = 1f;
        setSize(width, height); setTouchable(Touchable.enabled);
        addListener(new ClickListener() {
            @Override public boolean mouseMoved(InputEvent e, float x, float y) {
                Vector2 v = stageToLocalCoordinates(new Vector2(e.getStageX(), e.getStageY()));
                hoverIndex = pick(v.x, v.y);
                return false;
            }
            @Override public void exit(InputEvent e, float x, float y, int p, Actor to) { if (p == -1) hoverIndex = -1; }
            @Override public void clicked(InputEvent e, float x, float y) {
                Vector2 v = stageToLocalCoordinates(new Vector2(e.getStageX(), e.getStageY()));
                int idx = pick(v.x, v.y);
                if (idx >= 0 && idx != InkCards.this.selected) {
                    InkCards.this.selected = idx;
                    if (Assets.audio != null) Assets.audio.click();
                    if (InkCards.this.listener != null) InkCards.this.listener.changed(idx);
                }
            }
        });
    }
    private int pick(float localX, float localY) {
        int n = titles.length, r = rows();
        float ch = cellH();
        float fromTop = getHeight() - localY;
        int row = (int) Math.floor(fromTop / (ch + gap));
        if (row < 0) row = 0;
        if (row >= r) row = r - 1;
        // rows are laid out top-down: row 0 at the top of the widget
        float rowY = getHeight() - (row + 1) * ch - row * gap;
        if (localY < rowY - 2f || localY > rowY + ch + 4f) return -1;
        int cnt = Math.min(maxPerRow, n - row * maxPerRow);
        float cw = cellW(row);
        for (int i = 0; i < cnt; i++) if (localX >= i * (cw + gap) && localX <= i * (cw + gap) + cw) return row * maxPerRow + i;
        return -1;
    }
    public void setSelected(int i) { selected = i; }
    @Override public void act(float delta) {
        super.act(delta);
        for (int i = 0; i < anim.length; i++) anim[i] += (((i == selected) ? 1f : 0f) - anim[i]) * Math.min(1f, delta * 12f);
    }
    @Override public void draw(Batch batch, float pa) {
        float x = getX(), y = getY(), w = getWidth(), h = getHeight();
        int n = titles.length, r = rows();
        float ch = cellH();
        BitmapFont tf = Assets.body(r > 1 ? 19 : 22), sf = Assets.body(r > 1 ? 13 : 14);
        for (int i = 0; i < n; i++) {
            int row = i / maxPerRow;
            int col = i % maxPerRow;
            int cnt = Math.min(maxPerRow, n - row * maxPerRow);
            float cw = (w - gap * (cnt - 1)) / Math.max(1, cnt);
            // row 0 is the top row; Scene2D y grows upward
            float rowY = y + (r - 1 - row) * (ch + gap);
            float cx = x + col * (cw + gap), cy = rowY + anim[i] * 3f;
            boolean sel = i == selected;
            Color bg = sel ? new Color(InkUI.INK).lerp(InkUI.INK_SOFT, 0.25f) : new Color(InkUI.PAPER_HI.r, InkUI.PAPER_HI.g, InkUI.PAPER_HI.b, isHover(i) ? 0.98f : 0.78f);
            InkUI.fillRound(batch, 12f, cx + 1f, cy - 3f, cw, ch, new Color(0, 0, 0, sel ? 0.24f : 0.10f), pa);
            InkUI.fillRound(batch, 12f, cx, cy, cw, ch, bg, pa);
            if (sel) {
                InkUI.fillRound(batch, 14f, cx - 1.5f, cy - 1.5f, cw + 3f, ch + 3f, new Color(InkUI.GOLD.r, InkUI.GOLD.g, InkUI.GOLD.b, 0.55f), pa);
                InkUI.fillRound(batch, 12f, cx, cy, cw, ch, bg, pa);
                batch.setColor(InkUI.VERMILION.r, InkUI.VERMILION.g, InkUI.VERMILION.b, 0.9f * pa);
                batch.draw(InkUI.brushRegion, cx + cw * 0.18f, cy + 5f, cw * 0.64f, r > 1 ? 5f : 7f);
            }
            Color tc = sel ? InkUI.PAPER_HI : InkUI.TEXT;
            Color sc = sel ? new Color(0.80f, 0.78f, 0.70f, 0.86f) : InkUI.TEXT_MUTED;
            boolean hasSub = subtitles != null && subtitles[i] != null;
            InkUI.drawText(batch, tf, titles[i], cx + cw / 2f, cy + ch * (hasSub ? 0.60f : 0.5f), tc, pa, Align.center);
            if (hasSub) InkUI.drawText(batch, sf, subtitles[i], cx + cw / 2f, cy + ch * 0.26f, sc, pa, Align.center);
        }
        batch.setColor(Color.WHITE);
    }
}
