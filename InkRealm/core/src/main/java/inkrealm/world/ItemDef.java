package inkrealm.world;

/** Non-placeable item metadata (tools, weapons, armour, shield, smelted materials and food). */
public class ItemDef {
    public static final int TOOL_PICK = 1, TOOL_SWORD = 2, TOOL_AXE = 3, TOOL_HOE = 4, TOOL_SHOVEL = 5,
            SHIELD = 6, ARMOR = 7, MATERIAL = 8, FOOD = 9, CURRENCY = 10;

    public final int id;
    public final String key, name;
    public final int tile, type, tier;
    public final float speed, damage;
    public final int armorSlot, armorPoints, foodHeal;

    public ItemDef(int id, String key, String name, int tile, int type, int tier,
                   float speed, float damage, int armorSlot, int armorPoints, int foodHeal) {
        this.id = id; this.key = key; this.name = name; this.tile = tile; this.type = type; this.tier = tier;
        this.speed = speed; this.damage = damage;
        this.armorSlot = armorSlot; this.armorPoints = armorPoints; this.foodHeal = foodHeal;
    }

    public boolean isTool() { return type >= TOOL_PICK && type <= TOOL_SHOVEL; }
    public boolean isArmor() { return type == ARMOR; }
}