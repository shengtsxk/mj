package inkrealm.entity;

/**
 * A creature that spawns around the player: original wildlife plus 1.6.0 farm animals, birds,
 * walled-city villagers/merchants and recruitable workers.
 */
public class Mob {
    public static final int DEER = 0, BOAR = 1, WOLF = 2,
            HORSE = 3, SHEEP = 4, PIG = 5, COW = 6, DOG = 7,
            CHICKEN = 8, DUCK = 9, SWALLOW = 10, GOOSE = 11,
            VILLAGER = 12, MERCHANT = 13, WORKER = 14,
            INK_GHOUL = 15, BONE_FIEND = 16, STONE_APE = 17, CRIMSON_FIEND = 18;
    public static final int TYPE_COUNT = 19;
    public static final int MONSTER_FIRST = INK_GHOUL, MONSTER_LAST = CRIMSON_FIEND;

    public int type;
    public float x, y, z, yaw;
    public float tx, tz;
    public float yVel = 0f;
    public float hp, maxHp;
    public float walkPhase = 0f;
    public float attackCD = 0f;
    public float hurtFlash = 0f;
    public float wanderTimer = 0f;
    public boolean aggro = false;
    public boolean alive = true;
    /** Population cap / despawn distance are managed by GameScreen. */
    public int id;
    /** 1.9.10: HUD line-of-sight cache (re-evaluated every few frames instead of every frame per mob). */
    public int barVisTick = -1;
    public boolean barVis = true;
    /** 1.6.0: a WORKER hired with silver follows the player and brings gathered resources. */
    public boolean hired = false;
    public float workTimer = 12f;
    /** 1.7.0: villager children born in ancient cities grow into adults after a short while. */
    public boolean baby = false;
    public float babyTimer = 0f;
    public float breedCD = 0f;
    /** 1.9.1: Minecraft-like AI state — panic/flee timer, strafe phase, graze timer and pack alert. */
    public float fleeTimer = 0f;
    public float strafePhase = 0f;
    public float grazeTimer = 0f;
    public float alertTimer = 0f;
    /** 1.9.6 HUD cache: label text/width only rebuilt when hp/maxHp/aggro/baby state changes (no per-frame Garbage). */
    public String hudLabel;
    public int hudLabelHp = Integer.MIN_VALUE, hudLabelMax = Integer.MIN_VALUE;
    public boolean hudLabelAggro, hudLabelBaby;
    public float hudLabelW;

    public Mob(int type, float x, float y, float z) {
        this.type = type; this.x = x; this.y = y; this.z = z; this.tx = x; this.tz = z;
        this.maxHp = baseHp(type);
        this.hp = maxHp;
        this.yaw = (float) (Math.random() * 360.0);
        this.workTimer = 10f + (float) Math.random() * 10f;
        this.strafePhase = (float) (Math.random() * 6.2831853);
        this.grazeTimer = 3f + (float) Math.random() * 8f;
    }

    private static float baseHp(int t) {
        switch (t) {
            case DEER: return 18f;
            case BOAR: return 32f;
            case WOLF: return 42f;
            case HORSE: return 40f;
            case SHEEP: return 20f;
            case PIG: return 22f;
            case COW: return 36f;
            case DOG: return 24f;
            case CHICKEN: return 8f;
            case DUCK: return 8f;
            case SWALLOW: return 4f;
            case GOOSE: return 12f;
            case VILLAGER: return 30f;
            case MERCHANT: return 30f;
            case WORKER: return 40f;
            case INK_GHOUL: return 46f;
            case BONE_FIEND: return 38f;
            case STONE_APE: return 66f;
            case CRIMSON_FIEND: return 34f;
            default: return 20f;
        }
    }

    public String name() {
        switch (type) {
            case DEER: return "山鹿";
            case BOAR: return "野猪";
            case WOLF: return "墨狼";
            case HORSE: return "马";
            case SHEEP: return "羊";
            case PIG: return "猪";
            case COW: return "牛";
            case DOG: return "狗";
            case CHICKEN: return "鸡";
            case DUCK: return "鸭";
            case SWALLOW: return "燕子";
            case GOOSE: return "大雁";
            case VILLAGER: return baby ? "幼年村民" : "村民";
            case MERCHANT: return "行商";
            case WORKER: return "工人";
            case INK_GHOUL: return "墨傀";
            case BONE_FIEND: return "白骨妖";
            case STONE_APE: return "山魈";
            case CRIMSON_FIEND: return "赤魇";
            default: return "生灵";
        }
    }

    public boolean isMonster() { return type >= MONSTER_FIRST && type <= MONSTER_LAST; }
    public boolean isHostile() { return type == WOLF || type == BOAR || isMonster(); }
    public boolean hostileAtNight() { return type == WOLF || type == BOAR || isMonster(); }
    public boolean isTown() { return type == VILLAGER || type == MERCHANT || type == WORKER; }
    public boolean isBird() { return type == CHICKEN || type == DUCK || type == SWALLOW || type == GOOSE; }
    public boolean isFarm() { return type >= HORSE && type <= GOOSE; }

    public float speed() {
        float sp;
        switch (type) {
            case DEER: return 3.4f;
            case BOAR: return 2.4f;
            case WOLF: return 3.1f;
            case HORSE: return 4.2f;
            case SHEEP: return 2.0f;
            case PIG: return 2.2f;
            case COW: return 1.9f;
            case DOG: return 3.5f;
            case CHICKEN: return 1.9f;
            case DUCK: return 1.7f;
            case SWALLOW: return 4.6f;
            case GOOSE: return 2.4f;
            case VILLAGER:
            case MERCHANT: return 1.5f;
            case WORKER: return 3.1f;
            case INK_GHOUL: return 3.0f;
            case BONE_FIEND: return 3.4f;
            case STONE_APE: return 2.7f;
            case CRIMSON_FIEND: return 3.9f;
            default: sp = 2.5f; break;
        }
        return baby ? sp * 0.62f : sp;
    }

    public float attackDamage() {
        if (type == WOLF) return 12f;
        if (type == BOAR) return 9f;
        if (type == INK_GHOUL) return 14f;
        if (type == BONE_FIEND) return 17f;
        if (type == STONE_APE) return 20f;
        if (type == CRIMSON_FIEND) return 12f;
        return 0f;
    }

    public float radius() {
        if (type == HORSE || type == COW) return 0.78f;
        if (type == CHICKEN || type == DUCK) return 0.38f;
        if (type == SWALLOW) return 0.30f;
        if (type == GOOSE || type == DOG) return 0.50f;
        if (type == PIG || type == SHEEP) return 0.62f;
        if (type == STONE_APE) return 0.78f;
        if (type == INK_GHOUL || type == BONE_FIEND) return 0.60f;
        if (type == CRIMSON_FIEND) return 0.55f;
        return 0.58f;
    }

    public float height() {
        switch (type) {
            case HORSE: return 2.35f;
            case DEER: return 1.95f;
            case COW: return 1.80f;
            case GOOSE: return 1.35f;
            case SHEEP: return 1.35f;
            case BOAR: return 1.35f;
            case PIG: return 1.15f;
            case WOLF: return 1.25f;
            case DOG: return 1.10f;
            case CHICKEN: return 0.85f;
            case DUCK: return 0.75f;
            case SWALLOW: return 0.55f;
            case VILLAGER:
            case MERCHANT:
            case WORKER: return 2.05f;
            case INK_GHOUL: return 2.35f;
            case BONE_FIEND: return 2.25f;
            case STONE_APE: return 2.45f;
            case CRIMSON_FIEND: return 1.75f;
            default: return 1.4f;
        }
    }

    /** Vertical visual offset for birds that hover/fly (swallows & geese). */
    public float hoverOffset() {
        if (type == SWALLOW) return 1.55f + 0.16f * (float) Math.sin(walkPhase * 2.1f);
        if (type == GOOSE) return 0.30f + 0.05f * (float) Math.sin(walkPhase * 1.7f);
        return 0f;
    }
}