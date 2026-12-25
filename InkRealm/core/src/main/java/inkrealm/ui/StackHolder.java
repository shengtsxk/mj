package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;

/** A lightweight layered box: a tinted background drawable with one content actor stretched on top. */
public class StackHolder extends com.badlogic.gdx.scenes.scene2d.Group {
    private Drawable background;
    private Color bgColor = Color.WHITE;
    private Actor content;

    public StackHolder() {
        setTouchable(Touchable.childrenOnly);
    }

    public StackHolder background(Drawable d, float alpha) {
        background = d;
        bgColor = new Color(1f, 1f, 1f, alpha);
        return this;
    }

    public StackHolder background(Drawable d, Color tint, float alpha) {
        background = d;
        bgColor = new Color(tint.r, tint.g, tint.b, alpha);
        return this;
    }

    public StackHolder content(Actor a) {
        if (content != null) content.remove();
        content = a;
        if (a != null) {
            addActor(a);
            a.setBounds(0, 0, getWidth(), getHeight());
        }
        return this;
    }

    @Override public void setBounds(float x, float y, float width, float height) {
        super.setBounds(x, y, width, height);
        if (content != null) content.setBounds(0, 0, width, height);
    }

    @Override public void draw(Batch batch, float parentAlpha) {
        if (background != null) {
            float old = batch.getPackedColor();
            Color c = getColor();
            batch.setColor(bgColor.r * c.r, bgColor.g * c.g, bgColor.b * c.b, bgColor.a * c.a * parentAlpha);
            background.draw(batch, getX(), getY(), getWidth(), getHeight());
            batch.setPackedColor(old);
        }
        super.draw(batch, parentAlpha);
    }
}
