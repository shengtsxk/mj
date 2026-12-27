package inkrealm.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.PixmapPacker;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import inkrealm.gfx.BlockTextures;
import inkrealm.gfx.InkRenderer;

/** Loads generated block atlas, calligraphic fonts, sounds, and the ink renderer. */
public final class Assets implements Disposable {
    public static Texture atlas;
    public static InkRenderer renderer;
    public static AudioManager audio;

    public static BitmapFont t24, t32, t46, t64, t96, t140;
    public static BitmapFont b14, b16, b19, b22, b26, b32, b40;
    private static final Array<FreeTypeFontGenerator> generators = new Array<FreeTypeFontGenerator>();
    private static final Array<PixmapPacker> packers = new Array<PixmapPacker>();
    public static boolean loaded = false;

    // Frequently used UI glyphs; anything else is generated lazily by the incremental FreeType fonts.
    private static final String WARM =
            "墨境云昭曦月山水方界启动游戏继续新的世界联机大厅模组管理更新中心设置关于退出登录注册账号密码记住确定取消返回保存删除创建进入" +
            "青绿山水墨竹幽林寒江雪岭云梦群岛创造生存种子随机名称开始冒险读取中请稍候加载完成世界类型游戏模式光追水墨浓度视野" +
            "距离渲染倍率帧率上限垂直同步音乐音效主音量语音灵敏度反转视角显示帧率自动保存粒子效果全屏画质标准极致关闭开启" +
            "多人服务器地址连接启动本地房间好友聊天发送消息输入回车确认添加请求接受拒绝私聊世界频道在线离线说话处按下" +
            "说话中麦克风不可用没有检测到欢迎来到云昭·曦月一笔开天地方寸见山河卷首语更新内容版本发现新立即检查已是最新进度" +
            "成功失败错误服务器离线在线人数描述作者数量启用禁用重启后生效打开文件夹导入模组提示操作说明前行走跳跃飞行" +
            "潜行挖掘放置切换物品栏背包暂停网络同步字节最近游玩创建时间游玩时长种子号输入框为空请输入正确的用户名或" +
            "者信息不能超过个字符至少位仅支持中英文数字与下划线已存在直接不存在先注册成功失败密码不正确签名校验" +
            "主菜单回到标题画面断开连接退出游戏是否确定要保存并当前进度本地服务器正在启动中连接失败超时重试取消连接" +
            "语音房间按住开启关闭好友列表暂无申请正在加载资源请稍后穿越薄雾抵达你的山水之间正在生成地形正在雕刻群峰" +
            "正在铺展云水正在种下松竹梅欢迎回来第一次来先创建一个账号吧选择世界继续你的旅程";
    private static final String ASCII = " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~·—…“”‘’《》【】（）×÷℃←→↑↓●○◆◇■□★☆";

    private Assets() {}

    private static BitmapFont loadFont(String path, int size, boolean title, boolean warm) {
        try {
            FreeTypeFontGenerator gen = new FreeTypeFontGenerator(InkFiles.asset(path));
            generators.add(gen);
            FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
            p.size = size;
            p.incremental = true;
            p.kerning = true;
            p.minFilter = Texture.TextureFilter.Linear;
            p.magFilter = Texture.TextureFilter.Linear;
            int page = size <= 22 ? 512 : 1024;
            PixmapPacker packer = new PixmapPacker(page, page, Pixmap.Format.RGBA8888, 2, false, new PixmapPacker.SkylineStrategy());
            packers.add(packer);
            p.packer = packer;
            p.characters = ASCII;
            BitmapFont font = gen.generateFont(p);
            font.setUseIntegerPositions(false);
            font.getData().markupEnabled = false;
            if (warm) {
                for (int i = 0; i < WARM.length(); i++) {
                    char c = WARM.charAt(i);
                    if (c > ' ') font.getData().getGlyph(c);
                }
            }
            return font;
        } catch (Throwable t) {
            System.err.println("[InkRealm] font load failed " + path + " " + size + ": " + t);
            return new BitmapFont();
        }
    }

    public static void init(GameSettings settings) {
        if (loaded) return;
        Blocks_init();
        atlas = BlockTextures.createAtlasTexture();
        Packs.ensureExamples();
        if (settings != null) Packs.apply(atlas, settings.shaderPack, settings.resourcePack);
        applyTextureQuality(settings != null ? settings.textureQuality : 2);
        String titlePath = "fonts/MaShanZheng-Regular.ttf";
        String bodyPath = "fonts/ZCOOLXiaoWei-Regular.ttf";
        t24 = loadFont(titlePath, 24, true, false);
        t32 = loadFont(titlePath, 32, true, false);
        t46 = loadFont(titlePath, 46, true, false);
        t64 = loadFont(titlePath, 64, true, false);
        t96 = loadFont(titlePath, 96, true, false);
        t140 = loadFont(titlePath, 140, true, false);
        b14 = loadFont(bodyPath, 14, false, true);
        b16 = loadFont(bodyPath, 16, false, true);
        b19 = loadFont(bodyPath, 19, false, true);
        b22 = loadFont(bodyPath, 22, false, true);
        b26 = loadFont(bodyPath, 26, false, true);
        b32 = loadFont(bodyPath, 32, false, true);
        b40 = loadFont(bodyPath, 40, false, true);
        renderer = new InkRenderer(atlas);
        audio = new AudioManager(settings);
        settings.applyAudio();
        loaded = true;
    }

    /** 1.9.4: re-applies selected resourcepack + shaderpack grade live (called from SettingsPanel). */
    public static void applyPacks(GameSettings settings) {
        if (settings == null || atlas == null) return;
        try { Packs.apply(atlas, settings.shaderPack, settings.resourcePack); } catch (Throwable ignored) {}
    }

    /** Applies the "贴图质量" setting to the block atlas: nearest / bilinear / 4× / 16× anisotropic. */
    public static void applyTextureQuality(int q) {
        if (atlas == null) return;
        try {
            if (q <= 0) {
                atlas.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
                atlas.setAnisotropicFilter(0f);
            } else {
                atlas.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
                float want = q == 1 ? 0f : (q == 2 ? 4f : 16f);
                if (want > 0f) {
                    atlas.setAnisotropicFilter(want);
                } else {
                    atlas.setAnisotropicFilter(0f);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void Blocks_init() { inkrealm.world.Blocks.initCore(); }

    public static BitmapFont body(int size) {
        if (size <= 14) return b14;
        if (size <= 16) return b16;
        if (size <= 19) return b19;
        if (size <= 22) return b22;
        if (size <= 26) return b26;
        if (size <= 32) return b32;
        return b40;
    }
    public static BitmapFont title(int size) {
        if (size <= 24) return t24;
        if (size <= 32) return t32;
        if (size <= 46) return t46;
        if (size <= 64) return t64;
        if (size <= 96) return t96;
        return t140;
    }

    @Override public void dispose() {
        for (FreeTypeFontGenerator g : generators) { try { g.dispose(); } catch (Throwable ignored) {} }
        for (PixmapPacker p : packers) { try { p.dispose(); } catch (Throwable ignored) {} }
        generators.clear(); packers.clear();
        if (renderer != null) renderer.dispose();
        if (atlas != null) atlas.dispose();
        if (audio != null) audio.dispose();
        loaded = false;
    }
}
