package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import inkrealm.core.Assets;

public class InkButton extends Actor {
    public static final int PRIMARY = 0, PAPER = 1, INK = 2, GHOST = 3, DANGER = 4, CELADON = 5;
    public String text;
    public String sub;
    public final int style;
    public final int fontSize;
    public final boolean brush;
    private Runnable action;
    private boolean hovered, pressed, disabled;
    private float hover = 0f, pressAnim = 0f;
    private final BitmapFont font, subFont;

    public InkButton(String text, int style, int fontSize, boolean brush, float width, float height, Runnable action) {
        this.text = text; this.style = style; this.fontSize = fontSize; this.brush = brush; this.action = action;
        setSize(width, height);
        setTouchable(Touchable.enabled);
        this.font = brush ? Assets.title(fontSize) : Assets.body(fontSize);
        this.subFont = Assets.body(14);
        addListener(new ClickListener() {
            @Override public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                if (pointer == -1) hovered = true;
            }
            @Override public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                if (pointer == -1) { hovered = false; pressed = false; }
            }
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (disabled) return false;
                pressed = true; return true;
            }
            @Override public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                boolean fire = pressed && !disabled && isOver(event);
                pressed = false;
                if (fire) {
                    if (Assets.audio != null) Assets.audio.click();
                    if (InkButton.this.action != null) InkButton.this.action.run();
                }
            }
            private boolean isOver(InputEvent e) {
                com.badlogic.gdx.math.Vector2 v = stageToLocalCoordinates(new com.badlogic.gdx.math.Vector2(e.getStageX(), e.getStageY()));
                return v.x >= 0 && v.y >= 0 && v.x <= getWidth() && v.y <= getHeight();
            }
        });
    }

    public InkButton sub(String s) { this.sub = s; return this; }
    public InkButton onClick(Runnable r) { this.action = r; return this; }
    public void setText(String t) { this.text = t; }
    public void setDisabled(boolean d) { this.disabled = d; if (d) { hovered = false; pressed = false; } }
    public boolean isDisabled() { return disabled; }

    @Override public void act(float delta) {
        super.act(delta);
        float target = (hovered && !disabled) ? 1f : 0f;
        hover += (target - hover) * Math.min(1f, delta * 13f);
        pressAnim += ((pressed ? 1f : 0f) - pressAnim) * Math.min(1f, delta * 22f);
    }

    @Override public void draw(Batch batch, float parentAlpha) {
        float x = getX(), y = getY(), w = getWidth(), h = getHeight();
        float lift = 1.8f * hover - 1.4f * pressAnim;
        float alpha = parentAlpha * (disabled ? 0.42f : 1f);
        float radius = Math.min(15f, h / 2f);

        Color bg, fg, border = null;
        switch (style) {
            case PRIMARY: bg = new Color(InkUI.VERMILION).lerp(InkUI.VERMILION_HI, hover); fg = InkUI.WHITE; break;
            case PAPER: bg = new Color(InkUI.PAPER).lerp(InkUI.PAPER_HI, hover); fg = InkUI.TEXT; border = new Color(InkUI.INK.r, InkUI.INK.g, InkUI.INK.b, 0.28f + 0.25f * hover); break;
            case INK: bg = new Color(InkUI.INK).lerp(InkUI.INK_SOFT, hover); fg = InkUI.PAPER; border = new Color(1f, 1f, 1f, 0.12f + 0.15f * hover); break;
            case GHOST: bg = new Color(1f, 0.98f, 0.93f, 0.06f + 0.10f * hover); fg = InkUI.PAPER; border = new Color(1f, 0.97f, 0.90f, 0.30f + 0.25f * hover); break;
            case DANGER: bg = new Color(0.36f, 0.10f, 0.09f, 0.85f + 0.1f * hover); fg = new Color(1f, 0.89f, 0.84f, 1f); border = new Color(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, 0.75f); break;
            default: bg = new Color(InkUI.CELADON).lerp(InkUI.CELADON_D, hover); fg = InkUI.WHITE; break;
        }
        // soft shadow
        if (style != GHOST) {
            InkUI.fillRound(batch, radius, x + 1f, y - 3.5f - lift * 0.5f, w, h, new Color(0.02f, 0.03f, 0.035f, 0.30f + 0.12f * hover), alpha);
        }
        InkUI.fillRound(batch, radius, x, y + lift, w, h, bg, alpha);
        if (border != null) {
            // thin outer border via slightly larger backdrop + inner fill
            InkUI.fillRound(batch, radius + 1.5f, x - 1.5f, y + lift - 1.5f, w + 3f, h + 3f, border, alpha);
            InkUI.fillRound(batch, radius, x, y + lift, w, h, bg, alpha);
        }
        if (style == PRIMARY || style == CELADON) {
            // brush accent underline inside
            batch.setColor(1f, 1f, 1f, 0.20f * alpha);
            batch.draw(InkUI.brushRegion, x + w * 0.14f, y + lift + 5f, w * 0.72f, 5f);
        }
        float base = y + lift;
        if (sub != null) {
            InkUI.drawText(batch, Assets.title(Math.max(20, fontSize - 5)), text, x + w / 2f, base + h * 0.64f, fg, alpha, com.badlogic.gdx.utils.Align.center);
            InkUI.drawText(batch, subFont, sub, x + w / 2f, base + h * 0.23f, new Color(fg.r, fg.g, fg.b, 0.66f), alpha, com.badlogic.gdx.utils.Align.center);
        } else {
            InkUI.drawText(batch, font, text, x + w / 2f, base + h * 0.5f, fg, alpha, com.badlogic.gdx.utils.Align.center);
        }
        batch.setColor(Color.WHITE);
    }
}
