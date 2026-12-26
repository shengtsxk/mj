package inkrealm.world;

/** 365-day calendar (starting on March 1st), four seasons and deterministic daily weather. */
public final class WorldCalendar {
    public static final int CLEAR = 0, PARTLY = 1, OVERCAST = 2, RAIN = 3, THUNDER = 4, SNOW = 5, FOG = 6;
    public static final String[] WEATHER_NAMES = {"晴", "多云", "阴", "小雨", "雷阵雨", "落雪", "大雾"};
    public static final String[] SEASON_NAMES = {"春", "夏", "秋", "冬"};
    public static final String[] SEASON_KEYS = {"spring", "summer", "autumn", "winter"};
    public static final String[] MONTH_NAMES = {"一月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "十一月", "十二月"};
    public static final int[] MONTH_DAYS = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
    /** dayCount offsets so that dayCount 0 = March 1st (spring). */
    public static final int[] SEASON_START = {0, 92, 184, 275};
    private static final int MARCH_FIRST_DOY = 59;

    private WorldCalendar() {}

    public static final class Sample {
        public int weather = CLEAR;
        public int season = 0;
        public int month = 3;
        public int dayOfMonth = 1;
        public int year = 1;
        public int dayOfYear = MARCH_FIRST_DOY;
        public String seasonName = "春";
        public String monthName = "三月";
        public String weatherName = "晴";
        public float cloud = 0.2f, precip = 0f, snow = 0f, thunder = 0f, fog = 0.05f, wet = 0f;
        public float temperature = 16f, windAngle = 0.6f, windStrength = 0.4f, moonPhase = 0f;
        /** 月面被照亮比例 0(初一新月)→1(十五满月)；血月时为满月。 */
        public float moonIllum = 0f;
        public boolean newMoon = false, fullMoon = false, bloodMoon = false;
        public String moonName = "新月";
        public boolean forced = false;
    }

    public static int seasonOfMonth(int month1) {
        if (month1 >= 3 && month1 <= 5) return 0;
        if (month1 >= 6 && month1 <= 8) return 1;
        if (month1 >= 9 && month1 <= 11) return 2;
        return 3;
    }

    public static String dateText(int dayCount) {
        int day = Math.max(0, dayCount);
        int doy = ((day % 365) + MARCH_FIRST_DOY) % 365;
        int month = 1, rest = doy;
        for (int i = 0; i < 12; i++) {
            if (rest < MONTH_DAYS[i]) { month = i + 1; break; }
            rest -= MONTH_DAYS[i];
        }
        return SEASON_NAMES[seasonOfMonth(month)] + " · " + month + "月" + (rest + 1) + "日";
    }

    public static Sample sample(long dayCount, float timeOfDay, String worldType, int weatherOverride, Sample out) {
        if (out == null) out = new Sample();
        long day = Math.max(0L, dayCount);
        int year = (int) (day / 365L) + 1;
        int doy = (int) (((day % 365L) + MARCH_FIRST_DOY) % 365L);
        int month = 1, rest = doy;
        for (int i = 0; i < 12; i++) {
            if (rest < MONTH_DAYS[i]) { month = i + 1; break; }
            rest -= MONTH_DAYS[i];
        }
        int season = seasonOfMonth(month);
        int w = weatherOverride >= 0 && weatherOverride <= FOG ? weatherOverride : naturalWeather(day, season, worldType);
        out.year = year;
        out.dayOfYear = doy;
        out.month = month;
        out.dayOfMonth = rest + 1;
        out.season = season;
        out.seasonName = SEASON_NAMES[season];
        out.monthName = MONTH_NAMES[month - 1];
        out.weather = w;
        out.weatherName = WEATHER_NAMES[w];
        out.forced = weatherOverride >= 0 && weatherOverride <= FOG;

        // ---- 1.9.3 太阴历：初一新月（整夜无月），逐日阴晴圆缺，十五满月；每年七月十五血月
        int dim = MONTH_DAYS[month - 1];
        int dom = rest + 1;
        float ph;
        if (dom <= 1) ph = 0f;
        else if (dom < 15) ph = 0.5f * (dom - 1) / 14f;                    // 初二→十四：由朔渐盈
        else if (dom == 15) ph = 0.5f;                                     // 十五：望，满月
        else ph = 0.5f + 0.5f * (dom - 15) / (float) Math.max(1, dim - 15 + 1); // 十六→月底：由盈渐亏
        out.moonPhase = ph;
        out.moonIllum = 0.5f - 0.5f * (float) Math.cos(ph * Math.PI * 2.0);
        out.newMoon = dom == 1;
        out.fullMoon = dom == 15;
        out.bloodMoon = (month == 7 && dom == 15);
        out.moonName = moonPhaseName(ph, out.bloodMoon);

        float cloud, precip, snow, thunder, fog, wet;
        switch (w) {
            case PARTLY: cloud = 0.44f; precip = 0f; snow = 0f; thunder = 0f; fog = 0.08f; break;
            case OVERCAST: cloud = 0.84f; precip = 0f; snow = 0f; thunder = 0f; fog = 0.20f; break;
            case RAIN: cloud = 0.93f; precip = 0.72f; snow = 0f; thunder = 0f; fog = 0.28f; break;
            case THUNDER: cloud = 0.99f; precip = 1f; snow = 0f; thunder = 0.95f; fog = 0.34f; break;
            case SNOW: cloud = 0.90f; precip = 0f; snow = 0.82f; thunder = 0f; fog = 0.34f; break;
            case FOG: cloud = 0.58f; precip = 0f; snow = 0f; thunder = 0f; fog = 1f; break;
            default: cloud = 0.18f; precip = 0f; snow = 0f; thunder = 0f; fog = 0.05f; break;
        }
        wet = clamp(precip * 0.65f + (w == THUNDER ? 0.2f : 0f) + snow * 0.35f, 0f, 1f);
        out.cloud = cloud; out.precip = precip; out.snow = snow; out.thunder = thunder; out.fog = fog; out.wet = wet;

        float baseTemp = season == 0 ? 16f : (season == 1 ? 28f : (season == 2 ? 17f : 2f));
        if ("snow".equals(worldType)) baseTemp -= 9f;
        else if ("islands".equals(worldType)) baseTemp += 2f;
        else if ("ocean".equals(worldType)) baseTemp += 1f;
        else if ("desert".equals(worldType)) baseTemp += 8f;
        else if ("jiangnan".equals(worldType)) baseTemp += 2f;
        else if ("bamboo".equals(worldType)) baseTemp -= 1f;
        float weatherAdj = w == CLEAR ? 2f : (w == PARTLY ? 1f : (w == OVERCAST || w == FOG ? -1f : (w == SNOW ? -4f : -3f)));
        float diurnal = 5.5f * (float) Math.sin((timeOfDay - 0.30f) * Math.PI * 2f);
        out.temperature = Math.round(baseTemp + weatherAdj + diurnal);

        float wh = Noise.hash2((int) (day & 0x7fffffffL), 17, 7711);
        out.windAngle = wh * (float) (Math.PI * 2) + timeOfDay * 0.9f;
        out.windStrength = 0.32f + 0.42f * cloud + 0.55f * precip + 0.25f * snow;
        return out;
    }

    /** 月相名称：朔(无月)/蛾眉月/上弦月/盈凸月/满月/亏凸月/下弦月/残月；七月十五为血月。 */
    public static String moonPhaseName(float phase, boolean bloodMoon) {
        if (bloodMoon) return "血月";
        if (phase <= 0.004f) return "新月（初一·无月）";
        if (phase < 0.22f) return "蛾眉月";
        if (phase < 0.29f) return "上弦月";
        if (phase < 0.47f) return "盈凸月";
        if (phase <= 0.515f) return "满月";
        if (phase < 0.71f) return "亏凸月";
        if (phase < 0.78f) return "下弦月";
        return "残月";
    }

    public static int naturalWeather(long day, int season, String worldType) {
        float r = Noise.hash2((int) (day & 0x7fffffffL), 31, 9107);
        if (r < 0f) r = -r;
        r = r - (float) Math.floor(r);
        boolean snowy = "snow".equals(worldType) || season == 3;
        if (snowy) {
            if ("snow".equals(worldType)) {
                if (r < 0.20f) return CLEAR;
                if (r < 0.38f) return PARTLY;
                if (r < 0.52f) return OVERCAST;
                if (r < 0.82f) return SNOW;
                return FOG;
            }
            if (r < 0.26f) return CLEAR;
            if (r < 0.46f) return PARTLY;
            if (r < 0.62f) return OVERCAST;
            if (r < 0.88f) return SNOW;
            return FOG;
        }
        if (season == 0) { // spring
            if (r < 0.30f) return CLEAR;
            if (r < 0.62f) return PARTLY;
            if (r < 0.72f) return OVERCAST;
            if (r < 0.92f) return RAIN;
            if (r < 0.97f) return THUNDER;
            return FOG;
        }
        if (season == 1) { // summer
            if (r < 0.24f) return CLEAR;
            if (r < 0.48f) return PARTLY;
            if (r < 0.56f) return OVERCAST;
            if (r < 0.72f) return RAIN;
            if (r < 0.92f) return THUNDER;
            return FOG;
        }
        // autumn
        if (r < 0.38f) return CLEAR;
        if (r < 0.70f) return PARTLY;
        if (r < 0.80f) return OVERCAST;
        if (r < 0.90f) return RAIN;
        if (r < 0.97f) return FOG;
        return THUNDER;
    }

    /** @return weather id, -2 for "auto", or -1 when unrecognised. */
    public static int parseWeather(String token) {
        if (token == null) return -1;
        String t = token.trim().toLowerCase();
        if (t.equals("auto") || t.equals("natural") || t.equals("自然")) return -2;
        if (t.equals("clear") || t.equals("sunny") || t.equals("晴")) return CLEAR;
        if (t.equals("cloudy") || t.equals("partly") || t.equals("多云")) return PARTLY;
        if (t.equals("overcast") || t.equals("阴")) return OVERCAST;
        if (t.equals("rain") || t.equals("小雨") || t.equals("雨")) return RAIN;
        if (t.equals("thunder") || t.equals("storm") || t.equals("雷阵雨") || t.equals("雷雨")) return THUNDER;
        if (t.equals("snow") || t.equals("落雪") || t.equals("雪")) return SNOW;
        if (t.equals("fog") || t.equals("mist") || t.equals("雾") || t.equals("大雾")) return FOG;
        return -1;
    }

    public static int parseSeason(String token) {
        if (token == null) return -1;
        String t = token.trim().toLowerCase();
        if (t.equals("spring") || t.equals("春") || t.equals("春季")) return 0;
        if (t.equals("summer") || t.equals("夏") || t.equals("夏季")) return 1;
        if (t.equals("autumn") || t.equals("fall") || t.equals("秋") || t.equals("秋季")) return 2;
        if (t.equals("winter") || t.equals("冬") || t.equals("冬季")) return 3;
        return -1;
    }

    /** Jump to the first day of a season while keeping the current year. */
    public static int dayCountForSeason(int currentDay, int season) {
        int base = Math.max(0, currentDay) / 365 * 365;
        return base + SEASON_START[Math.max(0, Math.min(3, season))];
    }

    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : (v > hi ? hi : v); }
}