package inkrealm.core.save;

public class WorldMeta {
    public String id = "";
    public String name = "未命名世界";
    public long seed = 0L;
    public String worldType = "shanshui";
    public String mode = "creative"; // creative | survival
    public long created = 0L;
    public long lastPlayed = 0L;
    public long playtimeSeconds = 0L;
    public int rtMode = 1;
    public float timeOfDay = 0.34f;
    public int dayCount = 0;
    public String gameVersion = "1.0.0";

    public String typeName() {
        if ("bamboo".equals(worldType)) return "墨竹幽林";
        if ("snow".equals(worldType)) return "寒江雪岭";
        if ("islands".equals(worldType)) return "云梦群岛";
        if ("ocean".equals(worldType)) return "沧浪大洋";
        if ("desert".equals(worldType)) return "大漠孤烟";
        if ("jiangnan".equals(worldType)) return "江南水乡";
        return "青绿山水";
    }
    public String modeName() { return "survival".equals(mode) ? "生存" : "创造"; }
}
