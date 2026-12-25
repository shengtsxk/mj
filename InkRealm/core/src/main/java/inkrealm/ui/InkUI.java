package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import inkrealm.core.Assets;
import inkrealm.core.GameSettings;
import inkrealm.core.mods.ModLoader;

/** Palette, procedural drawables and layout helpers for the ink-wash UI. */
public final class InkUI implements Disposable {
    public static final Color INK = Color.valueOf("151a1c");
    public static final Color INK_SOFT = Color.valueOf("2b3234");
    public static final Color INK_MUTED = Color.valueOf("5f6866");
    public static final Color PAPER = Color.valueOf("f2ebdd");
    public static final Color PAPER_HI = Color.valueOf("faf5ea");
    public static final Color PAPER_DIM = Color.valueOf("e2d8c5");
    public static final Color TEXT = Color.valueOf("1b2122");
    public static final Color TEXT_MUTED = Color.valueOf("626b68");
    public static final Color VERMILION = Color.valueOf("b1392a");
    public static final Color VERMILION_HI = Color.valueOf("c94a36");
    public static final Color CELADON = Color.valueOf("6e9183");
    public static final Color CELADON_D = Color.valueOf("3f5f55");
    public static final Color GOLD = Color.valueOf("bd965a");
    public static final Color WHITE = Color.valueOf("fffdf7");
    public static final Color DANGER = Color.valueOf("a12d25");
    // dark-panel palette (settings screen, modelled after the dark "画面设置" reference)
    public static final Color TEXT_LIGHT = Color.valueOf("eef0ea");
    public static final Color TEXT_LIGHT_MUTED = Color.valueOf("a7aea8");
    public static final Color CELADON_BRIGHT = Color.valueOf("8fc2ad");

    public static Texture whiteTex, circleTex, paperTex, brushTex;
    public static NinePatchDrawable patch8, patch12, patch16, patch22, patch28;
    public static NinePatchDrawable fieldNormal, fieldFocus, cursorDrawable, selectionDrawable;
    public static TextureRegion whiteRegion, circleRegion, brushRegion;
    public static TextureRegionDrawable paperTile;
    public static GameSettings settings;
    public static final GlyphLayout layout = new GlyphLayout();
    public interface FloatListener { void changed(float value); }
    public interface BoolListener { void changed(boolean value); }
    public interface IntListener { void changed(int value); }

    private InkUI() {}

    public static void init(GameSettings s) {
        settings = s;
        whiteTex = makeWhite(2, 2);
        whiteRegion = new TextureRegion(whiteTex);
        circleTex = makeCircle(64);
        circleRegion = new TextureRegion(circleTex);
        // rounded white patches
        patch8 = makePatch(36, 9);
        patch12 = makePatch(48, 13);
        patch16 = makePatch(64, 18);
        patch22 = makePatch(80, 24);
        patch28 = makePatch(96, 30);
        paperTex = makePaper(256, 256);
        paperTex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        paperTile = new TextureRegionDrawable(new TextureRegion(paperTex));
        brushTex = makeBrush(360, 22);
        brushRegion = new TextureRegion(brushTex);
        fieldNormal = makeColoredPatch(60, 16, new Color(0.955f, 0.925f, 0.86f, 0.86f));
        fieldFocus = makeColoredPatch(60, 16, new Color(1f, 0.985f, 0.94f, 0.99f));
        cursorDrawable = makeColoredPatch(8, 2, VERMILION);
        // small red cursor patch: reset split so minWidth is sensible
        cursorDrawable.getPatch().setPadLeft(1); cursorDrawable.getPatch().setPadRight(1);
        selectionDrawable = makeColoredPatch(8, 2, new Color(CELADON_D.r, CELADON_D.g, CELADON_D.b, 0.35f));
    }

    private static NinePatchDrawable makeColoredPatch(int size, int radius, Color color) {
        Pixmap p = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        p.setColor(0, 0, 0, 0); p.fill();
        p.setColor(color);
        p.fillRectangle(radius, 0, size - radius * 2, size);
        p.fillRectangle(0, radius, size, size - radius * 2);
        p.fillCircle(radius, radius, radius);
        p.fillCircle(size - radius - 1, radius, radius);
        p.fillCircle(radius, size - radius - 1, radius);
        p.fillCircle(size - radius - 1, size - radius - 1, radius);
        Texture tex = new Texture(p); p.dispose();
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        int split = Math.min(radius, size / 2 - 1);
        return new NinePatchDrawable(new NinePatch(new TextureRegion(tex), split, split, split, split));
    }

    public static com.badlogic.gdx.scenes.scene2d.ui.TextField textField(String hint, int fontSize, float width, float height, boolean password) {
        com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldStyle st = new com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldStyle();
        st.font = Assets.body(fontSize);
        st.fontColor = new Color(TEXT);
        st.focusedFontColor = new Color(TEXT);
        st.background = fieldNormal;
        st.focusedBackground = fieldFocus;
        st.cursor = cursorDrawable;
        st.selection = selectionDrawable;
        st.messageFont = Assets.body(fontSize);
        st.messageFontColor = new Color(TEXT_MUTED.r, TEXT_MUTED.g, TEXT_MUTED.b, 0.75f);
        com.badlogic.gdx.scenes.scene2d.ui.TextField tf = new com.badlogic.gdx.scenes.scene2d.ui.TextField("", st);
        tf.setMessageText(hint);
        tf.setSize(width, height);
        tf.setPasswordMode(password);
        if (password) tf.setPasswordCharacter('•');
        tf.setMaxLength(64);
        return tf;
    }

    private static Texture makeWhite(int w, int h) {
        Pixmap p = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        p.setColor(Color.WHITE); p.fill();
        Texture t = new Texture(p); p.dispose(); return t;
    }

    private static Texture makeCircle(int size) {
        Pixmap p = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        p.setColor(0, 0, 0, 0); p.fill();
        p.setColor(Color.WHITE);
        p.fillCircle(size / 2, size / 2, size / 2 - 1);
        Texture t = new Texture(p);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        p.dispose(); return t;
    }

    private static Texture makeRounded(int size, int radius) {
        Pixmap p = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        p.setColor(0, 0, 0, 0); p.fill();
        p.setColor(Color.WHITE);
        p.fillRectangle(radius, 0, size - radius * 2, size);
        p.fillRectangle(0, radius, size, size - radius * 2);
        p.fillCircle(radius, radius, radius);
        p.fillCircle(size - radius - 1, radius, radius);
        p.fillCircle(radius, size - radius - 1, radius);
        p.fillCircle(size - radius - 1, size - radius - 1, radius);
        return new Texture(p);
    }

    private static NinePatchDrawable makePatch(int size, int radius) {
        Texture tex = makeRounded(size, radius);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        NinePatch patch = new NinePatch(new TextureRegion(tex), radius, radius, radius, radius);
        return new NinePatchDrawable(patch);
    }

    private static Texture makePaper(int w, int h) {
        Pixmap p = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        java.util.Random rnd = new java.util.Random(77);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int v = 235 + rnd.nextInt(20);
            float fiber = 0.5f + 0.5f * (float) Math.sin(x * 0.23 + y * 0.09) * (float) Math.sin(y * 0.31 - x * 0.05);
            int a = Math.min(255, 70 + (int) (fiber * 46) + rnd.nextInt(24));
            p.drawPixel(x, y, (234 << 24) | (221 << 16) | (190 << 8) | a);
        }
        // a few soft fibers
        for (int i = 0; i < 70; i++) {
            int x = rnd.nextInt(w), y = rnd.nextInt(h), len = 8 + rnd.nextInt(30);
            for (int k = 0; k < len; k++) {
                int px = (x + k) % w, py = (y + (int) (Math.sin(k * 0.4 + i) * 2)) % h;
                if (py < 0) py += h;
                p.drawPixel(px, py, (224 << 24) | (204 << 16) | (170 << 8) | 54);
            }
        }
        Texture t = new Texture(p); p.dispose(); return t;
    }

    private static Texture makeBrush(int w, int h) {
        Pixmap p = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        java.util.Random rnd = new java.util.Random(19);
        for (int x = 0; x < w; x++) {
            float u = x / (float) (w - 1);
            float taper = (float) Math.pow(Math.sin(Math.PI * Math.min(1f, u * 1.25f + 0.06f)), 0.35f) * (1f - 0.55f * u);
            float half = (h * 0.36f) * taper + (float) Math.sin(x * 0.11) * 0.9f;
            float cy = h * 0.5f + (float) Math.sin(x * 0.045) * 1.3f + (float) (rnd.nextDouble() - 0.5) * 0.8f;
            for (int y = 0; y < h; y++) {
                float d = Math.abs(y - cy);
                if (d > half) continue;
                float edge = 1f - (d / Math.max(0.5f, half));
                float dry = 0.72f + 0.28f * (float) Math.sin(x * 0.47 + y * 0.9) * (float) Math.cos(x * 0.13);
                int a = (int) (255 * Math.min(1f, edge * 2.3f) * Math.max(0.5f, dry));
                if (x > w * 0.82f && rnd.nextFloat() < (x - w * 0.82f) / (w * 0.18f) * 0.75f) continue; // flying white
                p.drawPixel(x, y, (255 << 24) | (255 << 16) | (255 << 8) | a);
            }
        }
        Texture t = new Texture(p);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        p.dispose(); return t;
    }

    public static NinePatchDrawable patchFor(float radius) {
        if (radius <= 9) return patch8;
        if (radius <= 13) return patch12;
        if (radius <= 18) return patch16;
        if (radius <= 24) return patch22;
        return patch28;
    }

    public static void fill(Batch batch, NinePatchDrawable patch, float x, float y, float w, float h, Color color, float parentAlpha) {
        batch.setColor(color.r, color.g, color.b, color.a * parentAlpha);
        patch.draw(batch, x, y, w, h);
    }
    public static void fillRound(Batch batch, float radius, float x, float y, float w, float h, Color color, float parentAlpha) {
        if (w <= 0 || h <= 0) return;
        fill(batch, patchFor(radius), x, y, w, h, color, parentAlpha);
    }
    public static void circle(Batch batch, float cx, float cy, float radius, Color color, float parentAlpha) {
        batch.setColor(color.r, color.g, color.b, color.a * parentAlpha);
        batch.draw(circleRegion, cx - radius, cy - radius, radius * 2, radius * 2);
    }

    public static float textWidth(BitmapFont font, String s) {
        layout.setText(font, s == null ? "" : s);
        return layout.width;
    }

    public static void drawText(Batch batch, BitmapFont font, String text, float x, float yCenter, Color color, float parentAlpha, int align) {
        if (text == null || text.isEmpty()) return;
        layout.setText(font, text);
        int len = text.length();
        float width = layout.width;
        float ty = yCenter + layout.height / 2f;
        float tx = x;
        if (align == Align.center) tx = x - width / 2f;
        else if (align == Align.right) tx = x - width;
        // Draw through the font cache so the requested color is always applied. Passing the shared
        // GlyphLayout to BitmapFont.draw is unsafe on newer LibGDX releases, which read per-glyph
        // colors from the layout instead of the font color.
        font.setColor(color.r, color.g, color.b, color.a * parentAlpha);
        font.draw(batch, text, tx, ty, 0, len, width, Align.left, false);
    }

    public static Label label(String text, BitmapFont font, Color color) {
        Label.LabelStyle st = new Label.LabelStyle(font, new Color(color));
        return new Label(text, st);
    }
    public static Label label(String text, BitmapFont font, Color color, boolean wrap) {
        Label l = label(text, font, color);
        l.setWrap(wrap);
        return l;
    }
    public static Label wrapped(String text, BitmapFont font, Color color, float width) {
        Label l = label(text, font, color);
        l.setWrap(true);
        l.setWidth(width);
        l.setAlignment(Align.left);
        return l;
    }
    public static Label htmlLike(String text, BitmapFont font, Color color) {
        // simple color markup helper: not used heavily
        return label(text, font, color);
    }

    public static void refreshMods() { ModLoader.modsDir(); }

    @Override public void dispose() {
        if (whiteTex != null) whiteTex.dispose();
        if (circleTex != null) circleTex.dispose();
        if (paperTex != null) paperTex.dispose();
        if (brushTex != null) brushTex.dispose();
    }
}
