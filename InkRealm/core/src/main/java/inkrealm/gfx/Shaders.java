package inkrealm.gfx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;

/** All shaders are GLSL ES 1.0 / GLSL 1.20 compatible and run on desktop OpenGL and Android GLES. */
public final class Shaders {
    // GLSL ES only guarantees mediump in fragment shaders; highp must be requested behind the
    // GL_FRAGMENT_PRECISION_HIGH guard so drivers without fragment highp can still compile.
    private static final String PRECISION = "#ifdef GL_ES\n#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n#endif\n";

    public static final String WORLD_VERT =
            "attribute vec3 a_position;\n" +
            "attribute vec2 a_texCoord0;\n" +
            "attribute vec4 a_color;\n" +
            "uniform mat4 u_projView;\n" +
            "uniform vec3 u_camPos;\n" +
            "uniform float u_wave;\n" +
            "uniform float u_time;\n" +
            "uniform float u_fogDensity;\n" +
            "varying vec2 v_uv;\n" +
            "varying vec4 v_color;\n" +
            "varying float v_fog;\n" +
            "varying vec3 v_wpos;\n" +
            "void main() {\n" +
            "  vec3 p = a_position;\n" +
            "  // 1.10.4: waves only exist on the water pass (u_wave=1); opaque terrain & figure batches bind\n" +
            "  // this shader with u_wave=0, so a uniform branch skips 2 sin() + muls for every terrain vertex.\n" +
            "  if (u_wave > 0.0) {\n" +
            "    float w = sin(p.x * 0.65 + u_time * 1.5 + p.z * 0.5) * 0.55 + sin(p.z * 1.1 - u_time * 1.15 + p.x * 0.2) * 0.25 + 0.7;\n" +
            "    p.y += u_wave * w * 0.055;\n" +
            "  }\n" +
            "  gl_Position = u_projView * vec4(p, 1.0);\n" +
            "  v_uv = a_texCoord0;\n" +
            "  v_color = a_color;\n" +
            "  v_wpos = p;\n" +
            "  // 1.10.4: squared-distance fog: (length(v)*density)^2 == dot(v,v)*density^2; skips a per-vertex\n" +
            "  // sqrt on millions of terrain vertices per frame and is numerically identical to float precision.\n" +
            "  vec3 vd = p - u_camPos;\n" +
            "  float f2 = dot(vd, vd) * (u_fogDensity * u_fogDensity);\n" +
            "  v_fog = clamp(1.0 - exp(-f2), 0.0, 1.0);\n" +
            "}\n";

    public static final String WORLD_FRAG = PRECISION +
            "uniform sampler2D u_tex;\n" +
            "uniform vec3 u_fogColor;\n" +
            "uniform vec3 u_light;\n" +
            "uniform float u_alpha;\n" +
            "uniform float u_emissive;\n" +
            "uniform vec3 u_tint;\n" +
            "uniform vec3 u_seasonTint;\n" +
            "uniform float u_wet;\n" +
            "uniform float u_lnum;\n" +
            "uniform vec3 u_lpos[10];\n" +
            "uniform vec3 u_lcol[10];\n" +
            "uniform float u_linvr[10];\n" +
            "uniform float u_time;\n" +
            "varying vec2 v_uv;\n" +
            "varying vec4 v_color;\n" +
            "varying vec3 v_wpos;\n" +
            "varying float v_fog;\n" +
            "void main() {\n" +
            "  vec4 t = texture2D(u_tex, v_uv);\n" +
            "  if (t.a < 0.35) discard;\n" +
            "  vec3 tuned = mix(vec3(1.0), u_seasonTint, 0.32) * mix(1.0, 0.86, u_wet);\n" +
            "  vec3 base = t.rgb * v_color.rgb * u_light * u_tint * tuned;\n" +
            "  // ---- lantern point lights (warm/cool pools of light that breathe and flicker)\n" +
            "  vec3 lamp = vec3(0.0);\n" +
            "  if (u_lnum > 0.5) {\n" +
            "    vec3 albedo = t.rgb * v_color.rgb * u_tint * tuned;\n" +
            "    // 1.10.1: flicker is folded into u_lcol on the CPU and 1/radius arrives precomputed (u_linvr),\n" +
            "    // removing a sin() and a division per light per fragment on phones.\n" +
            "    for (int i = 0; i < 10; i++) {\n" +
            "      if (float(i) >= u_lnum) break;\n" +
            "      vec3 d = u_lpos[i] - v_wpos;\n" +
            "      float dist = length(d);\n" +
            "      float att = clamp(1.0 - dist * u_linvr[i], 0.0, 1.0);\n" +
            "      att = att * att * (0.62 + 0.38 * att);\n" +
            "      float up = 0.72 + 0.28 * max(d.y / max(dist, 0.001), 0.0);\n" +
            "      lamp += u_lcol[i] * att * up;\n" +
            "    }\n" +
            "    // 1.10.14: 多盏近灯叠加时钳制总亮度，避免玄曜石/深色方块被洗成惨白。\n" +
            "    lamp = min(lamp, vec3(1.38));\n" +
            "    base += albedo * lamp;\n" +
            "  }\n" +
            "  vec3 glow = t.rgb * vec3(1.62, 1.36, 0.98) * u_tint;\n" +
            "  float em = clamp(v_color.a + u_emissive, 0.0, 1.0);\n" +
            "  vec3 col = mix(base, glow, em);\n" +
            "  col = mix(col, u_fogColor, v_fog);\n" +
            "  gl_FragColor = vec4(col, u_alpha * t.a);\n" +
            "}\n";

    public static final String WATER_VERT = WORLD_VERT;

    /** 1.10.14 镜面感动态水面：天空反射 / 菲涅尔 / 多层波纹 / 太阳金色波光 / 灯笼倒影。 */
    public static final String WATER_FRAG = PRECISION +
            "uniform sampler2D u_tex;\n" +
            "uniform vec3 u_fogColor;\n" +
            "uniform vec3 u_light;\n" +
            "uniform float u_alpha;\n" +
            "uniform vec3 u_seasonTint;\n" +
            "uniform float u_lnum;\n" +
            "uniform vec3 u_lpos[10];\n" +
            "uniform vec3 u_lcol[10];\n" +
            "uniform float u_linvr[10];\n" +
            "uniform float u_time;\n" +
            "uniform vec3 u_camPos;\n" +
            "uniform vec3 u_sunDir;\n" +
            "uniform vec3 u_sunColor;\n" +
            "uniform float u_day01;\n" +
            "uniform float u_dusk;\n" +
            "varying vec2 v_uv;\n" +
            "varying vec4 v_color;\n" +
            "varying vec3 v_wpos;\n" +
            "varying float v_fog;\n" +
            "void main() {\n" +
            "  float t = u_time;\n" +
            "  vec3 viewDir = normalize(u_camPos - v_wpos);\n" +
            "  // 多层流动波纹法线（世界坐标，避免贴图格子重复感）\n" +
            "  vec2 p = vec2(v_wpos.x + v_wpos.z * 0.57, v_wpos.z - v_wpos.x * 0.41);\n" +
            "  float wa = sin(p.x * 0.58 + t * 1.35 + sin(p.y * 0.41 + t * 0.35) * 1.15);\n" +
            "  float wb = sin(p.y * 0.86 - t * 1.05 + p.x * 0.24 + sin(p.x * 0.33 + t * 0.5) * 0.8);\n" +
            "  float wc = sin((p.x + p.y) * 1.75 + t * 2.15);\n" +
            "  float wd = cos(p.x * 2.45 - p.y * 1.95 - t * 1.65);\n" +
            "  float we = sin(p.x * 4.7 + p.y * 3.9 + t * 2.8);\n" +
            "  vec3 n = normalize(vec3(wa * 0.070 + wc * 0.036 + wd * 0.022 + we * 0.010, 1.0, wb * 0.078 + wc * 0.030 - wd * 0.024 + we * 0.008));\n" +
            "  vec2 duv = v_uv + n.xz * 0.0022;\n" +
            "  vec3 tex = texture2D(u_tex, duv).rgb;\n" +
            "  float ndv = max(dot(n, viewDir), 0.0);\n" +
            "  float f = 1.0 - ndv; float f2 = f * f; float f4 = f2 * f2;\n" +
            "  float fres = 0.035 + 0.965 * f4 * f;\n" +
            "  // 水体本色：参考图里的深蓝—青蓝湖水\n" +
            "  vec3 body = vec3(0.022, 0.080, 0.155) * (0.42 + 0.66 * u_day01);\n" +
            "  body = mix(body, u_light * vec3(0.050, 0.150, 0.260), 0.42);\n" +
            "  body = mix(body, tex * vec3(0.18, 0.46, 0.74) * (0.35 + 0.65 * u_day01), 0.20);\n" +
            "  body *= mix(vec3(1.0), u_seasonTint, 0.14);\n" +
            "  // 解析天空反射：地平线暖色 + 天顶蓝 + 云层柔光\n" +
            "  vec3 refl = reflect(-viewDir, n);\n" +
            "  float rUp = clamp(refl.y * 0.5 + 0.5, 0.0, 1.0);\n" +
            "  vec3 skyTopD = vec3(0.12, 0.36, 0.76);\n" +
            "  vec3 skyHorD = vec3(0.78, 0.82, 0.84);\n" +
            "  vec3 skyTopN = vec3(0.018, 0.044, 0.10);\n" +
            "  vec3 skyHorN = vec3(0.075, 0.13, 0.22);\n" +
            "  vec3 skyTop = mix(skyTopN, skyTopD, u_day01);\n" +
            "  vec3 skyHor = mix(skyHorN, skyHorD, u_day01);\n" +
            "  vec3 reflSky = mix(skyHor, skyTop, smoothstep(0.02, 0.62, rUp));\n" +
            "  // 晚霞 / 日出金橙光带\n" +
            "  float sunSide = max(dot(normalize(vec2(refl.x, refl.z) + vec2(0.0001)), normalize(vec2(u_sunDir.x, u_sunDir.z) + vec2(0.0001))), 0.0);\n" +
            "  vec3 duskCol = vec3(1.15, 0.62, 0.28);\n" +
            "  reflSky = mix(reflSky, duskCol, u_day01 * u_dusk * (0.22 + 0.55 * sunSide * (1.0 - smoothstep(0.0, 0.5, rUp))));\n" +
            "  float cloudBand = sin(refl.x * 3.2 + t * 0.05) * 0.5 + sin(refl.z * 4.1 - t * 0.04) * 0.5;\n" +
            "  reflSky += vec3(0.85, 0.90, 0.96) * smoothstep(0.25, 0.78, cloudBand) * 0.16 * u_day01;\n" +
            "  vec3 col = mix(body, reflSky, clamp(fres * 0.88, 0.0, 0.88));\n" +
            "  // 波纹高光与涟漪带\n" +
            "  float rip = smoothstep(0.72, 0.99, wa * 0.5 + 0.5) * smoothstep(0.0, 0.35, abs(wb));\n" +
            "  col = mix(col, vec3(0.78, 0.90, 1.0) * (0.25 + 0.85 * u_day01), rip * 0.20);\n" +
            "  float crest = smoothstep(0.58, 0.98, wc * 0.5 + 0.5);\n" +
            "  col += vec3(0.80, 0.92, 1.0) * crest * 0.045 * (0.4 + 0.6 * u_day01);\n" +
            "  // 太阳波光：窄高光 + 宽光晕，形成参考图里的金色水光之路\n" +
            "  vec3 sdir = u_sunDir;\n" +
            "  float sdot = max(dot(reflect(-sdir, n), viewDir), 0.0);\n" +
            "  float s2 = sdot * sdot; float s4 = s2 * s2; float s8 = s4 * s4; float s16 = s8 * s8; float s32 = s16 * s16;\n" +
            "  float s64 = s32 * s32; float s128 = s64 * s64; float s256 = s128 * s128;\n" +
            "  float glint = s256 * 3.4 + s64 * 0.55 + s16 * 0.10;\n" +
            "  col += u_sunColor * glint * u_day01 * (0.70 + 0.55 * u_dusk);\n" +
            "  float mdot = max(dot(reflect(sdir, n), viewDir), 0.0);\n" +
            "  float m2 = mdot * mdot; float m4 = m2 * m2; float m8 = m4 * m4; float m16 = m8 * m8; float m32 = m16 * m16; float m64 = m32 * m32;\n" +
            "  col += vec3(0.72, 0.84, 1.0) * m64 * (1.0 - u_day01) * 0.85;\n" +
            "  // 灯笼倒影\n" +
            "  if (u_lnum > 0.5) {\n" +
            "    for (int i = 0; i < 10; i++) {\n" +
            "      if (float(i) >= u_lnum) break;\n" +
            "      vec3 d = u_lpos[i] - v_wpos;\n" +
            "      float dist = length(d);\n" +
            "      float att = clamp(1.0 - dist * u_linvr[i], 0.0, 1.0);\n" +
            "      float band = 0.55 + 0.45 * sin(p.x * 4.0 + float(i) * 2.1 + t * 1.4);\n" +
            "      float gd = max(dot(normalize(vec3(d.x, 0.35, d.z)), viewDir), 0.0);\n" +
            "      float g2 = gd * gd; float gl = g2 * g2 * g2;\n" +
            "      col += u_lcol[i] * att * att * band * (0.24 + 0.42 * gl);\n" +
            "    }\n" +
            "  }\n" +
            "  col = mix(col, u_fogColor, v_fog);\n" +
            "  gl_FragColor = vec4(col, clamp(u_alpha + fres * 0.08, 0.0, 0.985) * mix(1.0, 0.78, v_fog));\n" +
            "}\n";

    public static final String SPRITE_VERT =
            "attribute vec3 a_position;\n" +
            "attribute vec2 a_texCoord0;\n" +
            "attribute vec4 a_color;\n" +
            "uniform mat4 u_projView;\n" +
            "varying vec2 v_uv;\n" +
            "varying vec4 v_color;\n" +
            "void main() { gl_Position = u_projView * vec4(a_position, 1.0); v_uv = a_texCoord0; v_color = a_color; }\n";

    public static final String SPRITE_FRAG = PRECISION +
            "uniform sampler2D u_tex;\n" +
            "uniform vec3 u_light;\n" +
            "varying vec2 v_uv;\n" +
            "varying vec4 v_color;\n" +
            "void main() { vec4 t = texture2D(u_tex, v_uv); gl_FragColor = vec4(t.rgb * v_color.rgb * u_light, t.a * v_color.a); }\n";

    public static final String SKY_VERT =
            "attribute vec2 a_position;\n" +
            "varying vec2 v_ndc;\n" +
            "void main() { v_ndc = a_position; gl_Position = vec4(a_position, 1.0, 1.0); }\n";

    /** Realistic seasonal sky: atmospheric gradient, sun disc with limb darkening, phased moon, stars/milky way, layered clouds, weather, lightning & seasonal ink ridges. */
    public static final String SKY_FRAG = PRECISION +
            "varying vec2 v_ndc;\n" +
            "uniform mat4 u_invVP;\n" +
            "uniform vec3 u_camPos;\n" +
            "uniform vec3 u_sunDir;\n" +
            "uniform vec3 u_moonDir;\n" +
            "uniform float u_time;\n" +
            "uniform float u_day;\n" +
            "uniform vec2 u_wind;\n" +
            "uniform float u_cloud;\n" +
            "uniform float u_cloudDist;\n" +
            "uniform float u_cloudQ;\n" +
            "uniform float u_precip;\n" +
            "uniform float u_thunder;\n" +
            "uniform float u_fogAmt;\n" +
            "uniform float u_moonPhase;\n" +
            "uniform float u_moonBlood;\n" +
            "uniform sampler2D u_moonTex;\n" +
            "uniform float u_season;\n" +
            "uniform float u_lightning;\n" +
            "uniform float u_dim;\n" +
            "float hash21(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }\n" +
            "float hash31(vec3 p) { p = fract(p * vec3(0.1031, 0.1030, 0.0973)); p += dot(p, p.yzx + 33.33); return fract((p.x + p.y) * p.z); }\n" +
            "float inkNoise2(vec2 p) {\n" +
            "  vec2 i = floor(p), f = fract(p);\n" +
            "  f = f * f * (3.0 - 2.0 * f);\n" +
            "  float a = hash21(i), b = hash21(i + vec2(1.0, 0.0)), c = hash21(i + vec2(0.0, 1.0)), d = hash21(i + vec2(1.0, 1.0));\n" +
            "  return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);\n" +
            "}\n" +
            "float fbm3(vec2 p) {\n" +
            "  float s = 0.0, a = 0.5;\n" +
            "  for (int i = 0; i < 3; i++) { s += a * inkNoise2(p); p = p * 2.03 + vec2(17.3, 9.1); a *= 0.5; }\n" +
            "  return s;\n" +
            "}\n" +
            "float fbm4(vec2 p) {\n" +
            "  float s = 0.0, a = 0.5;\n" +
            "  for (int i = 0; i < 4; i++) { s += a * inkNoise2(p); p = p * 2.03 + vec2(17.3, 9.1); a *= 0.5; }\n" +
            "  return s;\n" +
            "}\n" +
            "float starLayer(vec3 d, float scale, float thresh, float t) {\n" +
            "  vec3 p = d * scale;\n" +
            "  vec3 ip = floor(p);\n" +
            "  vec3 fp = fract(p) - 0.5;\n" +
            "  float h = hash31(ip);\n" +
            "  vec2 off = (vec2(hash31(ip + 17.0), hash31(ip + 43.0)) - 0.5) * 0.55;\n" +
            "  float tw = 0.62 + 0.38 * sin(t * (1.2 + h * 2.0) + h * 80.0);\n" +
            "  float core = smoothstep(0.34, 0.02, length(fp.xy - off));\n" +
            "  return step(thresh, h) * core * tw;\n" +
            "}\n" +
            "void main() {\n" +
            "  vec4 far4 = u_invVP * vec4(v_ndc, 1.0, 1.0);\n" +
            "  vec3 dir = normalize(far4.xyz / far4.w - u_camPos);\n" +
            "  float elev = dir.y;\n" +
            "  float az = atan(dir.x, dir.z);\n" +
            "  // 1.10.3: env.sunDir / env.moonDir arrive unit length from computeEnv; skip two per-pixel normalizes\n" +
            "  vec3 sdir = u_sunDir;\n" +
            "  vec3 mdir = u_moonDir;\n" +
            "  float day01 = smoothstep(0.10, 0.42, u_day);\n" +
            "  float night = 1.0 - day01;\n" +
            "  float sunset = clamp(1.0 - abs(sdir.y) * 2.4, 0.0, 1.0) * smoothstep(-0.22, 0.05, sdir.y);\n" +
            "  float cloudAmt = clamp(u_cloud, 0.0, 1.0);\n" +
            "  float overcast = smoothstep(0.45, 0.95, cloudAmt);\n" +
            "  float storm = clamp(u_precip * 0.7 + u_thunder, 0.0, 1.0);\n" +
            // bright, photographic daylight palette (Minecraft-like real sky)
            "  vec3 dayTop = vec3(0.13, 0.40, 0.86);\n" +
            "  vec3 dayHor = vec3(0.63, 0.83, 0.98);\n" +
            "  if (u_season > 2.5) { dayTop = vec3(0.20, 0.42, 0.76); dayHor = vec3(0.76, 0.86, 0.96); }\n" +
            "  else if (u_season > 1.5) { dayTop = vec3(0.16, 0.42, 0.82); dayHor = vec3(0.74, 0.85, 0.95); }\n" +
            "  else if (u_season > 0.5) { dayTop = vec3(0.09, 0.38, 0.90); dayHor = vec3(0.58, 0.84, 1.00); }\n" +
            "  vec3 duskTop = vec3(0.24, 0.34, 0.66);\n" +
            "  vec3 duskHor = vec3(1.16, 0.58, 0.25);\n" +
            "  vec3 nTop = vec3(0.012, 0.022, 0.055);\n" +
            "  vec3 nHor = vec3(0.060, 0.095, 0.170);\n" +
            "  vec2 horiz = normalize(vec2(dir.x, dir.z) + vec2(0.00001));\n" +
            "  vec2 sunAz = normalize(vec2(sdir.x, sdir.z) + vec2(0.00001));\n" +
            "  float azGlow = pow(max(dot(horiz, sunAz), 0.0), 3.0);\n" +
            "  float sunSide = pow(max(dot(horiz, sunAz), 0.0), 1.6);\n" +
            "  vec3 horD = mix(dayHor, duskHor, sunset * (0.14 + 0.66 * sunSide));\n" +
            "  vec3 topD = mix(dayTop, duskTop, sunset * (0.10 + 0.24 * sunSide));\n" +
            "  vec3 daySky = mix(horD, topD, smoothstep(-0.01, 0.40, elev));\n" +
            "  daySky = mix(daySky, vec3(1.10, 0.60, 0.24), sunset * azGlow * exp(-max(elev, 0.0) * 4.2) * 0.66);\n" +
            "  vec3 nightSky = mix(nHor, nTop, smoothstep(-0.02, 0.70, elev));\n" +
            "  vec3 sky = mix(nightSky, daySky, day01);\n" +
            "  vec3 greySky = mix(vec3(0.08, 0.11, 0.17), mix(vec3(0.66, 0.72, 0.80), vec3(0.42, 0.46, 0.53), u_thunder * 0.6), day01);\n" +
            "  sky = mix(sky, greySky, clamp(overcast * 0.82 + u_precip * 0.26, 0.0, 0.94));\n" +
            // stars & milky way (attenuated by cloud cover)
            "  float cloudOccl = cloudAmt * 0.92;\n" +
            "  float starVis = night * smoothstep(-0.02, 0.16, elev) * (1.0 - clamp(cloudOccl, 0.0, 0.96));\n" +
            "  if (starVis > 0.01) {\n" +
            "    float st = starLayer(dir, 110.0, 0.9945, u_time) + starLayer(dir, 190.0, 0.9965, u_time) * 0.75 + starLayer(dir, 300.0, 0.9978, u_time) * 0.55;\n" +
            "    float starWarm = hash31(floor(dir * 110.0)) * 0.55;\n" +
            "    vec3 starCol = mix(vec3(0.78, 0.86, 1.0), vec3(1.0, 0.88, 0.74), starWarm);\n" +
            "    sky += starCol * st * starVis * 1.85;\n" +
            "    float band = exp(-pow(abs(dot(dir, normalize(vec3(0.48, 0.42, 0.77)))) * 2.4, 2.0));\n" +
            "    float mw = fbm3(vec2(az * 2.2, dir.y * 4.5) + vec2(3.0, 1.0));\n" +
            "    sky += vec3(0.42, 0.52, 0.72) * band * smoothstep(0.35, 0.78, mw) * starVis * 0.42;\n" +
            "  }\n" +
            // sun: disc with limb darkening + layered corona
            "  float sd = max(dot(dir, sdir), 0.0);\n" +
            "  vec3 t1 = normalize(cross(sdir, vec3(0.0, 1.0, 0.0001)));\n" +
            "  vec3 t2 = cross(sdir, t1);\n" +
            "  vec2 sp = vec2(dot(dir, t1), dot(dir, t2)) * 70.0;\n" +
            "  float sr = length(sp);\n" +
            "  float sunUp = smoothstep(-0.10, 0.03, sdir.y);\n" +
            "  vec3 sunHot = mix(vec3(1.0, 0.66, 0.38), vec3(1.0, 0.98, 0.93), smoothstep(0.0, 0.40, sdir.y));\n" +
            "  float corona = pow(sd, 260.0) * 0.60 + pow(sd, 40.0) * 0.10 + pow(sd, 8.0) * 0.010;\n" +
            "  float cloudNearSun = cloudAmt * (0.55 + 0.45 * smoothstep(0.3, 1.0, cloudAmt));\n" +
            "  sky += sunHot * corona * day01 * sunUp * (1.0 - cloudNearSun * 0.82) * (1.0 - u_precip * 0.35);\n" +
            "  float sunDisc = smoothstep(1.03, 0.94, sr) * step(0.0, dot(dir, sdir)) * sunUp;\n" +
            "  if (sunDisc > 0.001) {\n" +
            "    float limb = sqrt(max(1.0 - sr * sr * 0.92, 0.0));\n" +
            "    vec3 discCol = mix(vec3(1.0, 0.60, 0.32), vec3(1.0, 0.985, 0.94), smoothstep(0.0, 0.50, sdir.y));\n" +
            "    discCol *= 0.75 + 0.45 * limb;\n" +
            "    float sunA = sunDisc * day01 * (1.0 - cloudNearSun * 0.88) * (1.0 - overcast * 0.6);\n" +
            "    sky = mix(sky, discCol, clamp(sunA, 0.0, 1.0));\n" +
            "  }\n" +
            // moon with phase, maria and halo
            "  float md = max(dot(dir, mdir), 0.0);\n" +
            "  vec3 moonT1 = normalize(cross(mdir, vec3(0.0, 1.0, 0.0001)));\n" +
            "  vec3 moonT2 = cross(mdir, moonT1);\n" +
            "  vec2 mp = vec2(dot(dir, moonT1), dot(dir, moonT2)) * 34.0;\n" +
            "  float mr = length(mp);\n" +
            "  float moonUp = smoothstep(-0.04, 0.10, mdir.y);\n" +
            "  float moonIllum = 0.5 - 0.5 * cos(u_moonPhase * 6.2831853);\n" +
            "  float moonShow = smoothstep(0.0, 0.04, moonIllum);\n" +
            "  float moonHalo = (pow(md, 160.0) * 0.42 + pow(md, 16.0) * 0.12) * moonShow;\n" +
            "  vec3 moonTint = mix(vec3(0.74, 0.83, 0.98), vec3(1.0, 0.30, 0.20), u_moonBlood);\n" +
            "  sky += moonTint * moonHalo * night * moonUp * (1.0 - cloudOccl * 0.85);\n" +
            "  float moonDisc = smoothstep(1.05, 0.95, mr) * step(0.0, dot(dir, mdir)) * moonUp * step(0.001, moonShow);\n" +
            "  if (moonDisc > 0.001) {\n" +
            "    float nz = sqrt(max(1.0 - mr * mr * 0.96, 0.0));\n" +
            "    float phaseAng = u_moonPhase * 6.2831853;\n" +
            "    vec3 lnorm = normalize(vec3(sin(phaseAng), 0.10, -cos(phaseAng)));\n" +
            "    float lit = smoothstep(-0.12, 0.22, mp.x * lnorm.x + mp.y * lnorm.y + nz * lnorm.z);\n" +
            "    float maria = fbm3(mp * 1.7 + vec2(4.0, 9.0));\n" +
            "    vec3 procCol = mix(vec3(0.88, 0.91, 0.95), vec3(0.58, 0.64, 0.74), smoothstep(0.42, 0.68, maria));\n" +
            // 1.9.0: real photographic full-moon texture (ui/moon.png) replaces procedural marble surface
            "    vec4 rm = texture2D(u_moonTex, clamp(mp * 0.5 + 0.5, 0.002, 0.998));\n" +
            "    float rmUse = step(0.55, rm.a);\n" +
            "    vec3 mcol = mix(procCol, pow(rm.rgb, vec3(1.12)) * 1.10, rmUse);\n" +
            "    mcol *= mix(0.72 + 0.36 * nz, 0.86 + 0.22 * nz, rmUse);\n" +
            "    mcol = mix(mcol, mcol * vec3(1.42, 0.25, 0.14) + vec3(0.09, 0.006, 0.0), u_moonBlood);\n" +
            "    sky += moonTint * moonDisc * (1.0 - lit) * 0.045 * night * moonShow;\n" +
            "    sky = mix(sky, mcol * (0.55 + 0.65 * night) * (1.0 + 0.28 * u_moonBlood), moonDisc * lit * night * (1.0 - cloudOccl * 0.82));\n" +
            "  }\n" +
            // 1.9.1: rainbow ring opposite the sun + volumetric golden shafts
            "  float rAng = acos(clamp(dot(dir, sdir), -1.0, 1.0));\n" +
            "  float rBand = (1.0 - smoothstep(0.012, 0.085, abs(rAng - 0.72)));\n" +
            "  float rMask = clamp(smoothstep(0.02, 0.22, u_precip) * 0.85 + smoothstep(0.35, 0.85, sunset) * 0.34, 0.0, 1.0) * smoothstep(0.0, 0.12, elev) * day01;\n" +
            "  if (rBand * rMask > 0.002) {\n" +
            "    float rp = (rAng - 0.64) * 58.0;\n" +
            "    vec3 rc = vec3(0.95, 0.22, 0.18) * (1.0 - smoothstep(0.05, 0.85, abs(rp - 0.35))) + vec3(1.0, 0.72, 0.18) * (1.0 - smoothstep(0.05, 0.85, abs(rp - 1.15))) + vec3(0.25, 0.85, 0.32) * (1.0 - smoothstep(0.05, 0.85, abs(rp - 1.95))) + vec3(0.25, 0.48, 1.0) * (1.0 - smoothstep(0.05, 0.85, abs(rp - 2.75))) + vec3(0.55, 0.28, 0.92) * (1.0 - smoothstep(0.05, 0.85, abs(rp - 3.55)));\n" +
            "    sky += rc * rBand * rMask * 0.72;\n" +
            "  }\n" +
            "  float shaft = pow(max(dot(dir, sdir), 0.0), 24.0) * (0.55 + 0.45 * fbm3(dir.xz * 5.0 + u_time * 0.03));\n" +
            "  sky += vec3(1.0, 0.66, 0.30) * shaft * sunset * day01 * (1.0 - u_cloud * 0.55) * 0.38;\n" +
            // 1.6.0 volumetric-feel cumulus + cirrus decks: domain warp, billow puffs, sun-side self shadow, silver lining
            "  float cloudAlpha = 0.0;\n" +
            "  float cloudQ = clamp(u_cloudQ, 0.0, 3.0);\n" +
            "  vec3 cloudCol = vec3(0.0);\n" +
            "  if (elev > -0.01) {\n" +
            "    float inv = 1.0 / (max(elev, 0.0) + 0.10);\n" +
            "    vec2 cp = dir.xz * inv * 0.36 * (128.0 / max(u_cloudDist, 32.0));\n" +
            "    vec2 wind = u_wind * u_time * 0.010;\n" +
            "    float wx = fbm3(cp * 0.55 + vec2(1.7, 4.2) + wind * 0.4) - 0.5;\n" +
            "    float wz = fbm3(cp * 0.55 + vec2(7.3, 9.1) - wind * 0.3) - 0.5;\n" +
            "    vec2 q = cp + vec2(wx, wz) * 0.55 + wind;\n" +
            "    float f1 = fbm4(q * 0.82 + vec2(3.1, 7.7));\n" +
            "    float f2 = fbm3(q * 2.15 + vec2(-5.2, 1.3) + vec2(wx, wz) * 0.8);\n" +
            "    float billow = 1.0 - abs(2.0 * fbm3(q * 1.33 + vec2(9.1, 2.4)) - 1.0);\n" +
            "    float dens = f1 * 0.62 + f2 * 0.22 + billow * 0.16;\n" +
            "    float thr = mix(0.72, 0.25, cloudAmt);\n" +
            "    float cl = smoothstep(thr, thr + 0.11, dens);\n" +
            "    float height = clamp((dens - thr) / 0.34, 0.0, 1.0);\n" +
            "    vec2 sunShift = normalize(sdir.xz + vec2(0.0001, 0.0001)) * 0.23;\n" +
            "    float dsun = fbm4((q + sunShift * 0.75) * 0.82 + vec2(3.1, 7.7));\n" +
            "    float shadow = smoothstep(thr - 0.02, thr + 0.24, dsun);\n" +
            "    float sunFacing = clamp(sd * 0.5 + 0.5, 0.0, 1.0);\n" +
            "    float lightSide = clamp(0.48 + sunFacing * 0.34 + (1.0 - shadow) * 0.24 - height * 0.32, 0.0, 1.0);\n" +
            "    float edge = cl * (1.0 - smoothstep(thr + 0.05, thr + 0.22, dens));\n" +
            "    vec3 litCol = mix(vec3(1.0, 0.995, 0.985), vec3(1.0, 0.82, 0.66), sunset * 0.55);\n" +
            "    litCol = mix(litCol, sunHot, sunset * 0.20);\n" +
            "    vec3 midCol = mix(vec3(0.72, 0.79, 0.90), vec3(0.44, 0.48, 0.56), overcast * 0.65);\n" +
            "    vec3 darkCol = mix(vec3(0.50, 0.58, 0.72), vec3(0.16, 0.18, 0.22), clamp(storm + overcast * 0.55, 0.0, 1.0));\n" +
            "    vec3 dCloud = mix(darkCol, midCol, clamp(lightSide * 1.25, 0.0, 1.0));\n" +
            "    dCloud = mix(dCloud, litCol, smoothstep(0.36, 0.94, lightSide));\n" +
            "    dCloud += sunHot * edge * (0.24 + 0.42 * sunFacing) * day01;\n" +
            "    dCloud = mix(dCloud * vec3(0.15, 0.19, 0.29), dCloud, day01);\n" +
            "    dCloud += vec3(0.72, 0.80, 0.98) * u_lightning * 0.90;\n" +
            "    cloudCol = dCloud;\n" +
            "    cloudAlpha = clamp(cl * (0.86 + 0.02 * cloudQ + 0.04 * cloudAmt), 0.0, 0.985) * smoothstep(0.004, 0.10, elev);\n" +
            "    // high wispy cirrus streaks (stretched + domain warped)\n" +
            "    vec2 cq = vec2(cp.x * 0.30 + cp.y * 0.11, cp.y * 0.82 - cp.x * 0.13) + wind * 0.65;\n" +
            "    float cs1 = fbm4(cq * 0.95 + vec2(11.3, 5.7));\n" +
            "    float cs2 = fbm3(vec2(cq.x * 2.7 - cq.y * 0.6, cq.y * 0.45 + cq.x * 0.30) * 0.85 + vec2(2.2, 7.1));\n" +
            "    float wisp = smoothstep(0.48, 0.76, cs1 * 0.70 + cs2 * 0.30) * smoothstep(0.05, 0.38, elev) * (1.0 - smoothstep(0.74, 1.0, elev));\n" +
            "    vec3 cirCol = mix(vec3(0.38, 0.44, 0.58), vec3(1.0, 0.998, 0.99), day01);\n" +
            "    cirCol = mix(cirCol, vec3(1.0, 0.78, 0.62), sunset * 0.50);\n" +
            "    float high = wisp * (0.48 - overcast * 0.20) * (0.65 + 0.35 * cloudAmt) * (0.42 + 0.29 * cloudQ);\n" +
            "    cloudCol = mix(cloudCol, cirCol, high * (1.0 - cloudAlpha) * 0.85);\n" +
            "    cloudAlpha = max(cloudAlpha, high * 0.42);\n" +
            "  }\n" +
            "  sky += vec3(0.62, 0.72, 0.95) * u_lightning * (0.25 + 0.5 * fbm3(dir.xz * 3.0 + vec2(u_time)));\n" +
            "  sky = mix(sky, cloudCol, cloudAlpha);\n" +
            // weather haze near horizon
            "  float fogW = clamp(u_fogAmt * 0.85 + u_precip * 0.16, 0.0, 0.92);\n" +
            "  vec3 fogLow = mix(vec3(0.10, 0.13, 0.20), vec3(0.70, 0.82, 0.94), day01);\n" +
            "  vec3 fogHigh = mix(vec3(0.22, 0.28, 0.42), vec3(0.60, 0.78, 0.96), day01);\n" +
            "  vec3 fogSky = mix(fogLow, fogHigh, smoothstep(0.0, 0.45, elev));\n" +
            "  sky = mix(sky, fogSky, fogW * (0.55 + 0.35 * (1.0 - smoothstep(0.0, 0.35, elev))));\n" +
            // clean horizon haze + soft aerial perspective (no ink-wash silhouettes: real open sky)
            "  vec3 hazeLow = mix(vec3(0.075, 0.11, 0.19), horD * 0.72 + vec3(0.28), day01);\n" +
            "  float horizonGlow = exp(-max(elev, 0.0) * 7.5);\n" +
            "  sky = mix(sky, hazeLow, horizonGlow * 0.26);\n" +
            "  sky += vec3(0.03, 0.035, 0.04) * day01 * exp(-abs(elev) * 4.0);\n" +
            "  // 1.10.14 地府赤霄与天庭金云：完全替换人间天空\n" +
            "  if (u_dim > 0.5) {\n" +
            "    vec3 rs;\n" +
            "    if (u_dim > 1.5) {\n" +
            "      vec3 hTop = vec3(0.26, 0.50, 0.92);\n" +
            "      vec3 hHor = vec3(1.00, 0.86, 0.64);\n" +
            "      rs = mix(hHor, hTop, smoothstep(-0.06, 0.62, elev));\n" +
            "      float band = fbm4(vec2(az * 2.2, elev * 5.0) + vec2(u_time * 0.012, 0.0));\n" +
            "      vec3 gold = vec3(1.08, 0.90, 0.60);\n" +
            "      float lowGlow = exp(-max(elev, 0.0) * 5.5);\n" +
            "      rs = mix(rs, gold, lowGlow * 0.55);\n" +
            "      float cl = smoothstep(0.46, 0.74, band) * smoothstep(-0.02, 0.22, elev);\n" +
            "      vec3 cloudC = mix(vec3(0.96, 0.92, 0.90), vec3(1.10, 0.92, 0.72), smoothstep(0.25, 0.8, elev));\n" +
            "      rs = mix(rs, cloudC, cl * 0.74);\n" +
            "      float beam = pow(max(dot(dir, sdir), 0.0), 18.0);\n" +
            "      rs += vec3(1.0, 0.86, 0.52) * beam * 0.75;\n" +
            "      rs += vec3(1.0, 0.95, 0.78) * pow(max(dot(dir, sdir), 0.0), 120.0) * 1.2;\n" +
            "    } else {\n" +
            "      float em = fbm4(vec2(az * 2.6, elev * 5.5) + vec2(u_time * 0.018, u_time * 0.007));\n" +
            "      rs = mix(vec3(0.11, 0.018, 0.022), vec3(0.46, 0.085, 0.045), smoothstep(-0.12, 0.70, elev));\n" +
            "      float ember = smoothstep(0.50, 0.82, em) * (0.5 + 0.5 * smoothstep(-0.2, 0.4, elev));\n" +
            "      rs += vec3(0.95, 0.28, 0.06) * ember * 0.42;\n" +
            "      float crack = smoothstep(0.62, 0.78, fbm3(dir.xz * 4.2 + vec2(u_time * 0.03, 0.0)));\n" +
            "      rs += vec3(0.80, 0.14, 0.04) * crack * 0.22;\n" +
            "      float bloodGlow = pow(max(dot(dir, mdir), 0.0), 22.0);\n" +
            "      rs += vec3(0.90, 0.12, 0.06) * bloodGlow * 0.38;\n" +
            "      float bDisc = smoothstep(1.0, 0.90, length(vec2(dot(dir, normalize(cross(mdir, vec3(0.0, 1.0, 0.0001)))), dot(dir, cross(mdir, normalize(cross(mdir, vec3(0.0, 1.0, 0.0001))))))) * 22.0) * step(0.0, dot(dir, mdir));\n" +
            "      rs = mix(rs, vec3(0.86, 0.16, 0.08), bDisc * 0.75);\n" +
            "    }\n" +
            "    gl_FragColor = vec4(clamp(rs, 0.0, 1.6), 1.0);\n" +
            "    return;\n" +
            "  }\n" +
            "  gl_FragColor = vec4(clamp(sky, 0.0, 1.6), 1.0);\n" +
            "}\n";

    public static final String POST_VERT =
            "attribute vec2 a_position;\n" +
            "varying vec2 v_uv;\n" +
            "void main() { v_uv = a_position * 0.5 + 0.5; gl_Position = vec4(a_position, 0.0, 1.0); }\n";

    public static final String POST_FRAG = PRECISION +
            "varying vec2 v_uv;\n" +
            "uniform sampler2D u_scene;\n" +
            "uniform sampler2D u_depth;\n" +
            "uniform vec2 u_texel;\n" +
            "uniform mat4 u_invProj;\n" +
            "uniform mat4 u_proj;\n" +
            "uniform vec3 u_sunView;\n" +
            "uniform vec2 u_sunUV;\n" +
            "uniform float u_sunVisible;\n" +
            "uniform float u_sunFactor;\n" +
            "uniform float u_rt;\n" +
            "uniform float u_rtStrength;\n" +
            "uniform float u_gpuRt;\n" +
            "uniform float u_ink;\n" +
            "uniform float u_time;\n" +
            "uniform float u_near;\n" +
            "uniform float u_far;\n" +
            "uniform vec3 u_fogColor;\n" +
            "uniform float u_bloom;\n" +
            "uniform float u_night;\n" +
            "uniform float u_dusk;\n" +
            "uniform float u_aa;\n" +
            "uniform float u_upscaler;\n" +
            "uniform float u_sharpen;\n" +
            "uniform vec3 u_seasonTint;\n" +
            "uniform float u_cloud;\n" +
            "uniform float u_precip;\n" +
            "uniform float u_snow;\n" +
            "uniform float u_thunder;\n" +
            "uniform float u_lightning;\n" +
            "uniform float u_fogAmt;\n" +
            "uniform float u_wet;\n" +
            "uniform float u_frameGen;\n" +
            "uniform vec2 u_fgShift;\n" +
            "uniform float u_shadow;\n" +
            "uniform float u_post;\n" +
            "uniform float u_motion;\n" +
            "uniform vec2 u_motionVec;\n" +
            "uniform vec4 u_packGrade;\n" +
            "uniform float u_packVignette;\n" +
            "float hash21(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }\n" +
            "float vnoise(vec2 p) {\n" +
            "  vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);\n" +
            "  return mix(mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x), mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), f.x), f.y);\n" +
            "}\n" +
            "float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }\n" +
            "float linZ(float d) { float z = d * 2.0 - 1.0; return 2.0 * u_near * u_far / (u_far + u_near - z * (u_far - u_near)); }\n" +
            "vec3 viewPos(vec2 uv, float d) { vec4 p = u_invProj * vec4(uv * 2.0 - 1.0, d * 2.0 - 1.0, 1.0); return p.xyz / p.w; }\n" +
            "float depthAt(vec2 uv) { return texture2D(u_depth, clamp(uv, vec2(0.001), vec2(0.999))).r; }\n" +
            "vec3 sceneAt(vec2 uv) { return texture2D(u_scene, clamp(uv, vec2(0.001), vec2(0.999))).rgb; }\n" +
            "vec3 inkRamp(float l) {\n" +
            "  vec3 c0 = vec3(0.050, 0.068, 0.078);\n" +
            "  vec3 c1 = vec3(0.215, 0.260, 0.270);\n" +
            "  vec3 c2 = vec3(0.560, 0.605, 0.590);\n" +
            "  vec3 c3 = vec3(0.965, 0.935, 0.865);\n" +
            "  vec3 c = mix(c0, c1, smoothstep(0.0, 0.30, l));\n" +
            "  c = mix(c, c2, smoothstep(0.24, 0.62, l));\n" +
            "  c = mix(c, c3, smoothstep(0.58, 0.94, l));\n" +
            "  return c;\n" +
            "}\n" +
            "vec3 fxaaPass(vec2 uv, vec3 col) {\n" +
            "  vec2 tx = u_texel;\n" +
            "  float lM = luma(col);\n" +
            "  float lN = luma(sceneAt(uv + vec2(0.0, tx.y)));\n" +
            "  float lS = luma(sceneAt(uv - vec2(0.0, tx.y)));\n" +
            "  float lE = luma(sceneAt(uv + vec2(tx.x, 0.0)));\n" +
            "  float lW = luma(sceneAt(uv - vec2(tx.x, 0.0)));\n" +
            "  float lMin = min(lM, min(min(lN, lS), min(lE, lW)));\n" +
            "  float lMax = max(lM, max(max(lN, lS), max(lE, lW)));\n" +
            "  if (lMax - lMin < max(0.035, lMax * 0.10)) return col;\n" +
            "  vec2 dir = vec2(-((lN + lS) - 2.0 * lM), ((lE + lW) - 2.0 * lM));\n" +
            "  float dirReduce = max((lN + lS + lE + lW) * 0.25 * 0.25, 0.0078125);\n" +
            "  float rcpDirMin = 1.0 / (min(abs(dir.x), abs(dir.y)) + dirReduce);\n" +
            "  dir = clamp(dir * rcpDirMin, vec2(-8.0), vec2(8.0)) * tx;\n" +
            "  vec3 rgbA = 0.5 * (sceneAt(uv + dir * (1.0 / 3.0 - 0.5)) + sceneAt(uv + dir * (2.0 / 3.0 - 0.5)));\n" +
            "  vec3 rgbB = rgbA * 0.5 + 0.25 * (sceneAt(uv + dir * -0.5) + sceneAt(uv + dir * 0.5));\n" +
            "  float lB = luma(rgbB);\n" +
            "  if (lB < lMin || lB > lMax) return rgbA;\n" +
            "  return rgbB;\n" +
            "}\n" +
            "void main() {\n" +
            "  vec2 uv = v_uv;\n" +
            "  vec3 col = sceneAt(uv);\n" +
            "  if (u_aa > 0.5) {\n" +
            "    col = fxaaPass(uv, col);\n" +
            "    if (u_aa > 1.5) col = fxaaPass(uv, col);\n" +
            "  }\n" +
            "  // ---- camera motion blur: blur along the frame's screen-space motion vector (动态模糊)\n" +
            "  if (u_motion > 0.5 && abs(u_motionVec.x) + abs(u_motionVec.y) > 0.00018) {\n" +
            "    vec3 mb = col; float mbW = 0.0;\n" +
            "    float taps = u_motion > 1.5 ? 6.0 : 3.0;\n" +
            "    for (int i = 1; i <= 6; i++) {\n" +
            "      if (float(i) > taps) break;\n" +
            "      float t = float(i) / taps;\n" +
            "      mb += sceneAt(uv - u_motionVec * t); mbW += 1.0;\n" +
            "    }\n" +
            "    col = mix(col, mb / (mbW + 1.0), u_motion > 1.5 ? 0.72 : 0.46);\n" +
            "  }\n" +
            "  // ---- vendor frame generation: blend a reprojected in-between frame for smoother camera motion\n" +
            "  if (u_frameGen > 0.5 && abs(u_fgShift.x) + abs(u_fgShift.y) > 0.00015) {\n" +
            "    vec3 genCol = sceneAt(uv - u_fgShift);\n" +
            "    float fgEdge = clamp(abs(luma(col) - luma(genCol)) * 2.0, 0.0, 1.0);\n" +
            "    col = mix(col, genCol, 0.42 * (1.0 - 0.55 * fgEdge));\n" +
            "  }\n" +
            "  float dC = depthAt(uv);\n" +
            "  float zC = linZ(dC);\n" +
            "  bool isSky = dC > 0.9995;\n" +
            "  vec2 tx = u_texel;\n" +
            "  float grain = vnoise(uv * vec2(420.0, 260.0));\n" +
            "  // ---- Soft lantern / sunlight bloom halo (cinematic 青绿氛围溢光)\n" +
            "  if (u_bloom > 0.5) {\n" +
            "    vec3 bl = vec3(0.0);\n" +
            "    for (int i = 0; i < 8; i++) {\n" +
            "      float a = float(i) * 0.785398 + 0.3;\n" +
            "      vec2 dir = vec2(cos(a), sin(a));\n" +
            "      vec3 s1 = sceneAt(uv + dir * tx * 5.0);\n" +
            "      vec3 s2 = sceneAt(uv + vec2(-dir.y, dir.x) * tx * 12.0);\n" +
            "      bl += max(s1 - vec3(0.82), 0.0) * 0.085;\n" +
            "      bl += max(s2 - vec3(0.78), 0.0) * 0.060;\n" +
            "    }\n" +
            "    vec3 bloomTint = mix(vec3(1.0, 0.88, 0.72), vec3(1.0, 0.72, 0.48), u_dusk * 0.7);\n" +
            "    float postK = u_post < 1.5 ? 0.50 : (u_post < 2.5 ? 1.0 : 1.32);\n" +
            "    col += bl * bloomTint * (0.34 + 0.30 * u_rtStrength) * (1.0 - 0.45 * u_precip) * postK;\n" +
            "  }\n" +
            "  // ---- Ray-traced lighting pass (screen-space rays against the depth buffer)\n" +
            "  float rtMask = step(0.5, u_rt);\n" +
            "  float sh = 1.0;\n" +
            "  float occ = 0.0;\n" +
            "  if (rtMask > 0.5 && !isSky) {\n" +
            "    vec3 vp = viewPos(uv, dC);\n" +
            "    vec3 sd = normalize(u_sunView);\n" +
            "    float jitter = hash21(gl_FragCoord.xy + fract(u_time) * 31.0);\n" +
            "    float rtK = clamp(u_rtStrength, 0.0, 2.0);\n" +
            "    float rtMix = clamp(u_rtStrength, 0.0, 1.0);\n" +
            "    float hi = u_gpuRt > 0.5 ? 1.0 : 0.0;\n" +
            "    float q = clamp(u_shadow, 0.0, 3.0);\n" +
            "    float steps = min(mix(6.0, 24.0, q / 3.0) + hi * 4.0, 28.0);\n" +
            "    float maxDist = mix(26.0, 40.0, hi) * mix(0.78, 1.0, q / 3.0);\n" +
            "    float vis = 1.0;\n" +
            "    for (int i = 0; i < 28; i++) {\n" +
            "      if (float(i) >= steps) break;\n" +
            "      float tt = (float(i) + jitter) * (maxDist / steps);\n" +
            "      vec3 p = vp + sd * tt;\n" +
            "      vec4 clip = u_proj * vec4(p, 1.0);\n" +
            "      if (clip.w <= 0.0) break;\n" +
            "      vec2 suv = clip.xy / clip.w * 0.5 + 0.5;\n" +
            "      if (suv.x < 0.0 || suv.x > 1.0 || suv.y < 0.0 || suv.y > 1.0) break;\n" +
            "      float sdep = depthAt(suv);\n" +
            "      if (sdep >= 0.9995) continue;\n" +
            "      float sz = linZ(sdep);\n" +
            "      float pz = -p.z; // positive distance in front of camera\n" +
            "      float diff = sz - pz;\n" +
            "      if (diff > 0.05 && diff < 2.5 + tt * 0.12) { vis = mix(0.28, 0.22, hi); break; }\n" +
            "    }\n" +
            "    sh = mix(1.0, vis, rtMix * u_sunFactor);\n" +
            "    vec3 lit = col * mix(vec3(0.68, 0.76, 0.88), vec3(1.15, 1.08, 0.96), sh);\n" +
            "    col = mix(col, lit, rtMix);\n" +
            "    // ray-marched depth AO\n" +
            "    float ao = 0.0;\n" +
            "    float aoN = min(mix(6.0, 16.0, q / 3.0) + hi * 2.0, 16.0);\n" +
            "    float aoR = mix(u_rt > 1.5 ? 10.0 : 7.0, 12.0, hi);\n" +
            "    for (int i = 0; i < 16; i++) {\n" +
            "      if (float(i) >= aoN) break;\n" +
            "      float ang = float(i) * 0.3927 + 0.45;\n" +
            "      float rad = aoR * (0.62 + 0.38 * hash21(floor(gl_FragCoord.xy) + float(i)));\n" +
            "      vec2 o = uv + vec2(cos(ang), sin(ang)) * tx * rad;\n" +
            "      float zn = linZ(depthAt(o));\n" +
            "      float diff = zC - zn;\n" +
            "      if (diff > 0.15 && diff < 3.6) ao += (1.0 - diff / 3.6);\n" +
            "    }\n" +
            "    occ = clamp(ao / aoN, 0.0, 1.0);\n" +
            "    col *= 1.0 - min(occ * 0.50 * rtK, 0.88);\n" +
            "    // volumetric sun shafts marching toward the sun\n" +
            "    if (u_sunVisible > 0.001) {\n" +
            "      vec2 delta = u_sunUV - uv;\n" +
            "      float god = 0.0;\n" +
            "      float rays = min(mix(10.0, 20.0, q / 3.0) * (hi > 0.5 ? 1.14 : 1.0), 20.0);\n" +
            "      for (int i = 0; i < 20; i++) {\n" +
            "        if (float(i) >= rays) break;\n" +
            "        float t = (float(i) + 0.5) / rays;\n" +
            "        vec2 suv = uv + delta * t * 0.9;\n" +
            "        float dg = depthAt(suv);\n" +
            "        god += (dg > 0.9995) ? (1.0 - t * 0.55) : 0.08;\n" +
            "      }\n" +
            "      god /= rays;\n" +
            "      float sunFall = smoothstep(0.95, 0.08, length(delta));\n" +
            "      vec3 shaftCol = mix(vec3(1.0, 0.84, 0.62), vec3(1.0, 0.58, 0.36), u_dusk);\n" +
            "      col += shaftCol * god * sunFall * mix(0.14 + 0.10 * u_dusk, 0.20, hi) * u_sunVisible * min(rtK * 1.30, 2.4);\n" +
            "    }\n" +
            "    if (hi > 0.5) {\n" +
            "      // GPU-RT extra: screen-space bounce fill & stronger sign contrast\n" +
            "      col += vec3(1.0, 0.86, 0.68) * 0.032 * u_sunVisible * u_sunFactor;\n" +
            "      col = mix(col, col * vec3(1.03, 1.015, 0.985), 0.55 * rtMix);\n" +
            "    }\n" +
            "    // ---- depth mist: far terrain fades into bright sky-blue aerial haze\n" +
            "    float haze = 1.0 - exp(-zC * 0.0011);\n" +
            "    col = mix(col, mix(u_fogColor, vec3(0.78, 0.88, 0.98), 0.40), haze * 0.085 * rtMix);\n" +
            "  }\n" +
            "  // ---- moonlit night lift: keep ink blacks readable after dusk\n" +
            "  col = mix(col, col * vec3(0.86, 0.94, 1.12) + vec3(0.012, 0.020, 0.034), u_night * 0.72);\n" +
            "  // weather ambient dimming (overcast / storm)\n" +
            "  col *= 1.0 - clamp(u_cloud * 0.10 + u_thunder * 0.08 + u_precip * 0.05, 0.0, 0.22);\n" +
            "  // ---- temporal spatial-upscaler sharpening (DLSS / FSR / XeSS style reconstruction pass)\n" +
            "  float sharpK = u_sharpen + u_upscaler * 0.035;\n" +
            "  if (sharpK > 0.001) {\n" +
            "    vec3 nS = sceneAt(uv + vec2(tx.x, 0.0));\n" +
            "    vec3 sS = sceneAt(uv - vec2(tx.x, 0.0));\n" +
            "    vec3 eS = sceneAt(uv + vec2(0.0, tx.y));\n" +
            "    vec3 wS = sceneAt(uv - vec2(0.0, tx.y));\n" +
            "    vec3 detail = sceneAt(uv) - (nS + sS + eS + wS) * 0.25;\n" +
            "    col += clamp(detail * sharpK * 1.35, vec3(-0.065), vec3(0.065));\n" +
            "  }\n" +
// ---- Photographic colour grade: natural saturation, gentle contrast, filmic shoulder (MC-like real world)
            "  float lum = clamp(luma(col), 0.0, 1.0);\n" +
            "  float inkK = clamp(u_ink, 0.3, 1.0);\n" +
            "  col = mix(vec3(lum), col, 0.98 + 0.20 * inkK);\n" +
            "  col = (col - 0.5) * (0.98 + 0.09 * inkK) + 0.5;\n" +
            "  col = max(col * 1.08, vec3(0.0));\n" +
            "  col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);\n" +
            "  col = clamp(col * 1.10, 0.0, 1.25);\n" +
            // subtle photographic lens vignette (no paper grain, no hand-drawn outlines in the real world)
            "  float vig = smoothstep(0.95, 0.30, length((uv - 0.5) * vec2(1.05, 1.0)));\n" +
            "  float vigK = u_post < 0.5 ? 0.0 : (u_post < 1.5 ? 0.04 : (u_post < 2.5 ? 0.08 : 0.12));\n" +
            "  col *= 1.0 - vigK + vigK * vig;\n" +
            // weather fog / cool atmospheric wash
            "  float wfog = clamp(u_fogAmt, 0.0, 1.0);\n" +
            "  if (wfog > 0.01) {\n" +
            "    vec3 fogTint = mix(vec3(0.08, 0.11, 0.17), vec3(0.72, 0.82, 0.94), 1.0 - u_night);\n" +
            "    col = mix(col, fogTint, wfog * 0.20);\n" +
            "  }\n" +
            "  float wetK = clamp(u_precip * 0.5 + u_wet * 0.25, 0.0, 0.75);\n" +
            "  col = mix(col, vec3(luma(col)) * vec3(0.95, 0.99, 1.04), wetK * 0.16);\n" +
            "  // ---- screen-space rain streaks\n" +
            "  if (u_precip > 0.01) {\n" +
            "    vec2 ruv = uv * vec2(90.0, 14.0) + vec2(u_time * 1.7, u_time * 8.5);\n" +
            "    float sh1 = smoothstep(0.86, 0.99, hash21(floor(ruv)) + 0.16 * sin(uv.x * 140.0 + floor(ruv.y) * 3.1));\n" +
            "    vec2 c1 = fract(ruv) - 0.5;\n" +
            "    float streak1 = smoothstep(0.13, 0.0, abs(c1.x)) * smoothstep(0.5, 0.05, abs(c1.y));\n" +
            "    vec2 ruv2 = uv * vec2(150.0, 22.0) + vec2(-u_time * 2.4, u_time * 12.5);\n" +
            "    float sh2 = smoothstep(0.88, 0.995, hash21(floor(ruv2) + 7.0));\n" +
            "    vec2 c2 = fract(ruv2) - 0.5;\n" +
            "    float streak2 = smoothstep(0.10, 0.0, abs(c2.x)) * smoothstep(0.5, 0.08, abs(c2.y));\n" +
            "    float rain = (sh1 * streak1 + sh2 * streak2 * 0.7) * u_precip;\n" +
            "    vec3 rainCol = mix(vec3(0.62, 0.74, 0.86), vec3(0.88, 0.92, 0.97), 0.5);\n" +
            "    col += rainCol * rain * 0.42;\n" +
            "    col = mix(col, col * vec3(0.88, 0.93, 1.0) + vec3(0.005, 0.01, 0.018), u_precip * 0.18);\n" +
            "  }\n" +
            "  // ---- screen-space drifting snowflakes\n" +
            "  if (u_snow > 0.01) {\n" +
            "    vec2 suv = vec2(uv.x, uv.y * 0.5625);\n" +
            "    vec2 fl = vec2(suv.x * 34.0 + sin(u_time * 0.8 + suv.y * 18.0) * 1.4 + u_time * 0.8, suv.y * 34.0 + u_time * 3.4);\n" +
            "    vec2 gi = floor(fl);\n" +
            "    vec2 gf = fract(fl) - 0.5;\n" +
            "    float h = hash21(gi);\n" +
            "    vec2 off = (vec2(hash21(gi + 3.1), hash21(gi + 7.7)) - 0.5) * 0.6;\n" +
            "    float flake = smoothstep(0.18, 0.02, length(gf - off)) * step(0.55, h);\n" +
            "    vec2 f2 = fract(fl * 2.13 + 0.37) - 0.5;\n" +
            "    float flake2 = smoothstep(0.12, 0.01, length(f2)) * step(0.72, hash21(gi + 13.0)) * 0.6;\n" +
            "    float snow = (flake + flake2) * u_snow;\n" +
            "    col = mix(col, vec3(0.95, 0.97, 1.0), clamp(snow * 0.85, 0.0, 0.85));\n" +
            "    col = mix(col, col * vec3(0.94, 0.97, 1.03) + vec3(0.02, 0.025, 0.035), u_snow * 0.16);\n" +
            "  }\n" +
            "  // ---- lightning flash\n" +
            "  col += vec3(0.58, 0.66, 0.86) * u_lightning * (0.12 + 0.28 * clamp(luma(col), 0.0, 1.0));\n" +
            "  // ---- custom shader/resource pack colour grade\n" +
            "  if (u_packGrade.x != 1.0 || u_packGrade.y != 1.0 || u_packGrade.z != 1.0 || u_packGrade.w != 0.0) {\n" +
            "    col = clamp(col * u_packGrade.z, 0.0, 2.0);\n" +
            "    float pk_ = dot(col, vec3(0.299, 0.587, 0.114));\n" +
            "    col = mix(vec3(pk_), col, u_packGrade.x);\n" +
            "    col = clamp((col - 0.5) * u_packGrade.y + 0.5, 0.0, 1.4);\n" +
            "    col += vec3(0.070, 0.030, -0.045) * u_packGrade.w;\n" +
            "  }\n" +
            "  if (u_packVignette > 0.001) { col *= clamp(1.0 - u_packVignette * dot(v_uv - 0.5, v_uv - 0.5) * 1.25, 0.35, 1.0); }\n" +
            "  gl_FragColor = vec4(clamp(col, 0.0, 1.25), 1.0);\n" +
            "}\n";

    /** 1.9.2 Android lightweight sky: gradient + sun/moon + 2-3 cheap noise samples (replaces the ~50-tap volumetric fbm stack). */
    public static final String SKY_FRAG_LITE = PRECISION +
            "varying vec2 v_ndc;\n" +
            "uniform mat4 u_invVP;\n" +
            "uniform vec3 u_camPos;\n" +
            "uniform vec3 u_sunDir;\n" +
            "uniform vec3 u_moonDir;\n" +
            "uniform float u_time;\n" +
            "uniform float u_day;\n" +
            "uniform vec2 u_wind;\n" +
            "uniform float u_cloud;\n" +
            "uniform float u_cloudDist;\n" +
            "uniform float u_cloudQ;\n" +
            "uniform float u_precip;\n" +
            "uniform float u_thunder;\n" +
            "uniform float u_fogAmt;\n" +
            "uniform float u_moonPhase;\n" +
            "uniform float u_moonBlood;\n" +
            "uniform sampler2D u_moonTex;\n" +
            "uniform float u_season;\n" +
            "uniform float u_lightning;\n" +
            "uniform float u_dim;\n" +
            "float hash21(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }\n" +
            "float hash31(vec3 p) { p = fract(p * vec3(0.1031, 0.1030, 0.0973)); p += dot(p, p.yzx + 33.33); return fract((p.x + p.y) * p.z); }\n" +
            "float noise2(vec2 p) {\n" +
            "  vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);\n" +
            "  float a = hash21(i), b = hash21(i + vec2(1.0, 0.0)), c = hash21(i + vec2(0.0, 1.0)), d = hash21(i + vec2(1.0, 1.0));\n" +
            "  return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);\n" +
            "}\n" +
            "void main() {\n" +
            "  vec4 far4 = u_invVP * vec4(v_ndc, 1.0, 1.0);\n" +
            "  vec3 dir = normalize(far4.xyz / far4.w - u_camPos);\n" +
            "  float elev = dir.y;\n" +
            "  vec3 sdir = normalize(u_sunDir);\n" +
            "  vec3 mdir = normalize(u_moonDir);\n" +
            "  float day01 = smoothstep(0.10, 0.42, u_day);\n" +
            "  float night = 1.0 - day01;\n" +
            "  float sunset = clamp(1.0 - abs(sdir.y) * 2.4, 0.0, 1.0) * smoothstep(-0.22, 0.05, sdir.y);\n" +
            "  float cloudAmt = clamp(u_cloud, 0.0, 1.0);\n" +
            "  float overcast = smoothstep(0.45, 0.95, cloudAmt);\n" +
            "  vec3 dayTop = vec3(0.13, 0.40, 0.86);\n" +
            "  vec3 dayHor = vec3(0.63, 0.83, 0.98);\n" +
            "  if (u_season > 2.5) { dayTop = vec3(0.20, 0.42, 0.76); dayHor = vec3(0.76, 0.86, 0.96); }\n" +
            "  else if (u_season > 1.5) { dayTop = vec3(0.16, 0.42, 0.82); dayHor = vec3(0.74, 0.85, 0.95); }\n" +
            "  else if (u_season > 0.5) { dayTop = vec3(0.09, 0.38, 0.90); dayHor = vec3(0.58, 0.84, 1.00); }\n" +
            "  vec3 duskTop = vec3(0.24, 0.34, 0.66);\n" +
            "  vec3 duskHor = vec3(1.16, 0.58, 0.25);\n" +
            "  vec2 horiz = normalize(vec2(dir.x, dir.z) + vec2(0.00001));\n" +
            "  vec2 sunAz = normalize(vec2(sdir.x, sdir.z) + vec2(0.00001));\n" +
            "  float sunSide = pow(max(dot(horiz, sunAz), 0.0001), 1.6);\n" +
            "  vec3 horD = mix(dayHor, duskHor, sunset * (0.14 + 0.66 * sunSide));\n" +
            "  vec3 topD = mix(dayTop, duskTop, sunset * (0.10 + 0.24 * sunSide));\n" +
            "  vec3 sky = mix(horD, topD, smoothstep(-0.01, 0.40, elev));\n" +
            "  vec3 nightSky = mix(vec3(0.060, 0.095, 0.170), vec3(0.012, 0.022, 0.055), smoothstep(-0.02, 0.70, elev));\n" +
            "  sky = mix(nightSky, sky, day01);\n" +
            "  vec3 greySky = mix(vec3(0.08, 0.11, 0.17), mix(vec3(0.66, 0.72, 0.80), vec3(0.42, 0.46, 0.53), u_thunder * 0.6), day01);\n" +
            "  sky = mix(sky, greySky, clamp(overcast * 0.82 + u_precip * 0.26, 0.0, 0.94));\n" +
            "  float starVis = night * smoothstep(-0.02, 0.16, elev) * (1.0 - clamp(cloudAmt * 0.92, 0.0, 0.96));\n" +
            "  if (starVis > 0.01) {\n" +
            "    float star = step(0.9965, hash31(floor(dir * 180.0)));\n" +
            "    sky += vec3(0.82, 0.88, 1.0) * star * starVis * 1.2;\n" +
            "  }\n" +
            "  float sd = max(dot(dir, sdir), 0.0001);\n" +
            "  float sunUp = smoothstep(-0.10, 0.03, sdir.y);\n" +
            "  vec3 sunHot = mix(vec3(1.0, 0.66, 0.38), vec3(1.0, 0.98, 0.93), smoothstep(0.0, 0.40, sdir.y));\n" +
            "  float sd2 = sd * sd; float sd4 = sd2 * sd2; float sd8 = sd4 * sd4; float sd16 = sd8 * sd8;\n" +
            "  float sd32 = sd16 * sd16; float sd64 = sd32 * sd32; float sd128 = sd64 * sd64;\n" +
            "  float corona = sd128 * sd32 * sd16 * sd4 * 0.58 + (sd16 * sd2) * 0.10 + sd4 * 0.025;\n" + // ^180, ^18, ^4

            "  float cloudNearSun = cloudAmt * (0.55 + 0.45 * smoothstep(0.3, 1.0, cloudAmt));\n" +
            "  sky += sunHot * corona * day01 * sunUp * (1.0 - cloudNearSun * 0.80) * (1.0 - u_precip * 0.35);\n" +
            "  sky = mix(sky, sunHot * 1.08, smoothstep(0.99955, 0.99985, sd) * day01 * sunUp * (1.0 - cloudNearSun * 0.85));\n" +
            "  float md = max(dot(dir, mdir), 0.0001);\n" +
            "  float moonUp = smoothstep(-0.04, 0.10, mdir.y);\n" +
            "  float moonIllum = 0.5 - 0.5 * cos(u_moonPhase * 6.2831853);\n" +
            "  float moonShow = smoothstep(0.0, 0.04, moonIllum);\n" +
            "  float md2 = md * md; float md4 = md2 * md2; float md8 = md4 * md4; float md16 = md8 * md8;\n" +
            "  float md32 = md16 * md16; float md64 = md32 * md32;\n" +
            "  float moonHalo = ((md64 * md32 * md16 * md8) * 0.36 + (md8 * md2) * 0.10) * moonShow;\n" + // ^120, ^10

            "  vec3 moonTint = mix(vec3(0.74, 0.83, 0.98), vec3(1.0, 0.30, 0.20), u_moonBlood);\n" +
            "  sky += moonTint * moonHalo * night * moonUp * (1.0 - cloudAmt * 0.85);\n" +
            "  if (md > 0.99935 && moonShow > 0.001) {\n" +
            "    vec3 mt1 = normalize(cross(mdir, vec3(0.0, 1.0, 0.0001)));\n" +
            "    vec3 mt2 = cross(mdir, mt1);\n" +
            "    vec2 mp = vec2(dot(dir, mt1), dot(dir, mt2)) * 34.0;\n" +
            "    float mr = length(mp);\n" +
            "    float disc = smoothstep(1.05, 0.95, mr) * moonUp * step(0.001, moonShow);\n" +
            "    float nz = sqrt(max(1.0 - mr * mr * 0.96, 0.0));\n" +
            "    float phaseAng = u_moonPhase * 6.2831853;\n" +
            "    vec3 lnorm = normalize(vec3(sin(phaseAng), 0.10, -cos(phaseAng)));\n" +
            "    float lit = smoothstep(-0.12, 0.22, dot(vec3(mp, nz), lnorm));\n" +
            "    vec4 rm = texture2D(u_moonTex, clamp(mp * 0.5 + 0.5, 0.002, 0.998));\n" +
            "    vec3 mcol = mix(vec3(0.82, 0.86, 0.92), rm.rgb * 1.08, step(0.55, rm.a));\n" +
            "    mcol = mix(mcol, mcol * vec3(1.42, 0.25, 0.14) + vec3(0.09, 0.006, 0.0), u_moonBlood);\n" +
            "    sky = mix(sky, mcol * (0.55 + 0.65 * night) * (1.0 + 0.28 * u_moonBlood), disc * lit * night * (1.0 - cloudAmt * 0.82));\n" +
            "  }\n" +
            "  float cloudAlpha = 0.0;\n" +
            "  vec3 cloudCol = vec3(0.0);\n" +
            "  if (elev > -0.01 && u_cloudQ > 0.5) {\n" +
            "    float inv = 1.0 / (max(elev, 0.0) + 0.10);\n" +
            "    vec2 cp = dir.xz * inv * 0.42 * (128.0 / max(u_cloudDist, 32.0));\n" +
            "    vec2 wind = u_wind * u_time * 0.012;\n" +
            "    float n1 = noise2(cp * 1.25 + wind + vec2(3.1, 7.7));\n" +
            "    float n2 = noise2(cp * 2.85 - wind * 0.6 + vec2(11.3, 2.4));\n" +
            "    float dens = n1 * 0.68 + n2 * 0.32;\n" +
            "    float thr = mix(0.72, 0.27, cloudAmt);\n" +
            "    float cl = smoothstep(thr, thr + 0.13, dens);\n" +
            "    float height = clamp((dens - thr) / 0.34, 0.0, 1.0);\n" +
            "    float sunFacing = clamp(dot(dir, sdir) * 0.5 + 0.5, 0.0, 1.0);\n" +
            "    vec3 litCol = mix(vec3(1.0, 0.995, 0.985), vec3(1.0, 0.82, 0.66), sunset * 0.55);\n" +
            "    vec3 midCol = mix(vec3(0.72, 0.79, 0.90), vec3(0.44, 0.48, 0.56), overcast * 0.65);\n" +
            "    vec3 darkCol = mix(vec3(0.50, 0.58, 0.72), vec3(0.16, 0.18, 0.22), clamp(u_thunder + overcast * 0.55, 0.0, 1.0));\n" +
            "    float lightSide = clamp(0.42 + sunFacing * 0.35 + (1.0 - height) * 0.30, 0.0, 1.0);\n" +
            "    vec3 dCloud = mix(darkCol, midCol, clamp(lightSide * 1.25, 0.0, 1.0));\n" +
            "    dCloud = mix(dCloud, litCol, smoothstep(0.38, 0.94, lightSide));\n" +
            "    dCloud = mix(dCloud * vec3(0.15, 0.19, 0.29), dCloud, day01);\n" +
            "    dCloud += vec3(0.72, 0.80, 0.98) * u_lightning * 0.90;\n" +
            "    cloudCol = dCloud;\n" +
            "    cloudAlpha = clamp(cl * (0.86 + 0.05 * cloudAmt), 0.0, 0.985) * smoothstep(0.004, 0.10, elev);\n" +
            "    if (u_cloudQ > 1.5) {\n" +
            "      vec2 cq = vec2(cp.x * 0.34 + cp.y * 0.12, cp.y * 0.90 - cp.x * 0.14) + wind * 0.6;\n" +
            "      float wisp = smoothstep(0.52, 0.78, noise2(cq * 1.1 + vec2(4.7, 8.3))) * smoothstep(0.05, 0.38, elev) * (1.0 - smoothstep(0.78, 1.0, elev));\n" +
            "      vec3 cirCol = mix(vec3(0.38, 0.44, 0.58), vec3(1.0, 0.998, 0.99), day01);\n" +
            "      cirCol = mix(cirCol, vec3(1.0, 0.78, 0.62), sunset * 0.50);\n" +
            "      cloudCol = mix(cloudCol, cirCol, wisp * (1.0 - cloudAlpha) * 0.80);\n" +
            "      cloudAlpha = max(cloudAlpha, wisp * 0.34);\n" +
            "    }\n" +
            "  }\n" +
            "  sky = mix(sky, cloudCol, cloudAlpha);\n" +
            "  float fogW = clamp(u_fogAmt * 0.85 + u_precip * 0.16, 0.0, 0.92);\n" +
            "  vec3 fogLow = mix(vec3(0.10, 0.13, 0.20), vec3(0.70, 0.82, 0.94), day01);\n" +
            "  vec3 fogHigh = mix(vec3(0.22, 0.28, 0.42), vec3(0.66, 0.78, 0.94), day01);\n" +
            "  vec3 fogSky = mix(fogLow, fogHigh, smoothstep(0.0, 0.45, elev));\n" +
            "  sky = mix(sky, fogSky, fogW * (0.55 + 0.35 * (1.0 - smoothstep(0.0, 0.35, elev))));\n" +
            "  sky += vec3(0.62, 0.72, 0.95) * u_lightning * 0.35;\n" +
            "  sky += vec3(0.03, 0.035, 0.04) * day01 * exp(-abs(elev) * 4.0);\n" +
            "  // 1.10.14 地府赤霄与天庭金云：完全替换人间天空\n" +
            "  if (u_dim > 0.5) {\n" +
            "    float az = atan(dir.x, dir.z);\n" +
            "    vec3 rs;\n" +
            "    if (u_dim > 1.5) {\n" +
            "      vec3 hTop = vec3(0.26, 0.50, 0.92);\n" +
            "      vec3 hHor = vec3(1.00, 0.86, 0.64);\n" +
            "      rs = mix(hHor, hTop, smoothstep(-0.06, 0.62, elev));\n" +
            "      float band = (noise2(vec2(az * 2.2, elev * 5.0) + vec2(u_time * 0.012, 0.0)) * 0.65 + noise2(vec2(az * 4.4, elev * 10.0) + vec2(u_time * 0.02, 1.3)) * 0.35);\n" +
            "      vec3 gold = vec3(1.08, 0.90, 0.60);\n" +
            "      float lowGlow = exp(-max(elev, 0.0) * 5.5);\n" +
            "      rs = mix(rs, gold, lowGlow * 0.55);\n" +
            "      float cl = smoothstep(0.46, 0.74, band) * smoothstep(-0.02, 0.22, elev);\n" +
            "      vec3 cloudC = mix(vec3(0.96, 0.92, 0.90), vec3(1.10, 0.92, 0.72), smoothstep(0.25, 0.8, elev));\n" +
            "      rs = mix(rs, cloudC, cl * 0.74);\n" +
            "      float beam = pow(max(dot(dir, sdir), 0.0), 18.0);\n" +
            "      rs += vec3(1.0, 0.86, 0.52) * beam * 0.75;\n" +
            "      rs += vec3(1.0, 0.95, 0.78) * pow(max(dot(dir, sdir), 0.0), 120.0) * 1.2;\n" +
            "    } else {\n" +
            "      float em = (noise2(vec2(az * 2.6, elev * 5.5) + vec2(u_time * 0.018, u_time * 0.007)) * 0.65 + noise2(vec2(az * 5.2, elev * 11.0) + vec2(u_time * 0.03, 2.1)) * 0.35);\n" +
            "      rs = mix(vec3(0.11, 0.018, 0.022), vec3(0.46, 0.085, 0.045), smoothstep(-0.12, 0.70, elev));\n" +
            "      float ember = smoothstep(0.50, 0.82, em) * (0.5 + 0.5 * smoothstep(-0.2, 0.4, elev));\n" +
            "      rs += vec3(0.95, 0.28, 0.06) * ember * 0.42;\n" +
            "      float crack = smoothstep(0.62, 0.78, noise2(dir.xz * 4.2 + vec2(u_time * 0.03, 0.0)));\n" +
            "      rs += vec3(0.80, 0.14, 0.04) * crack * 0.22;\n" +
            "      float bloodGlow = pow(max(dot(dir, mdir), 0.0), 22.0);\n" +
            "      rs += vec3(0.90, 0.12, 0.06) * bloodGlow * 0.38;\n" +
            "      float bDisc = smoothstep(1.0, 0.90, length(vec2(dot(dir, normalize(cross(mdir, vec3(0.0, 1.0, 0.0001)))), dot(dir, cross(mdir, normalize(cross(mdir, vec3(0.0, 1.0, 0.0001))))))) * 22.0) * step(0.0, dot(dir, mdir));\n" +
            "      rs = mix(rs, vec3(0.86, 0.16, 0.08), bDisc * 0.75);\n" +
            "    }\n" +
            "    gl_FragColor = vec4(clamp(rs, 0.0, 1.6), 1.0);\n" +
            "    return;\n" +
            "  }\n" +
            "  gl_FragColor = vec4(clamp(sky, 0.0, 1.6), 1.0);\n" +
            "}\n";

    /** 1.9.2 Android lightweight post pass: single scene tap + tone-map/grade; optional 4-tap AA/sharpen. No RT/AO/god-rays/bloom stack. */
    public static final String POST_FRAG_LITE = PRECISION +
            "varying vec2 v_uv;\n" +
            "uniform sampler2D u_scene;\n" +
            "uniform vec2 u_texel;\n" +
            "uniform float u_time;\n" +
            "uniform float u_ink;\n" +
            "uniform float u_post;\n" +
            "uniform float u_night;\n" +
            "uniform float u_dusk;\n" +
            "uniform float u_aa;\n" +
            "uniform float u_sharpen;\n" +
            "uniform vec3 u_seasonTint;\n" +
            "uniform float u_cloud;\n" +
            "uniform float u_precip;\n" +
            "uniform float u_snow;\n" +
            "uniform float u_thunder;\n" +
            "uniform float u_lightning;\n" +
            "uniform float u_fogAmt;\n" +
            "uniform float u_wet;\n" +
            "uniform vec4 u_packGrade;\n" +
            "uniform float u_packVignette;\n" +
            "float hash21(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }\n" +
            "float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }\n" +
            "vec3 sceneAt(vec2 uv) { return texture2D(u_scene, clamp(uv, vec2(0.001), vec2(0.999))).rgb; }\n" +
            "void main() {\n" +
            "  vec2 uv = v_uv;\n" +
            "  vec3 col = sceneAt(uv);\n" +
            "  // 1.9.9 Android: AA and sharpening share the SAME 4 neighbour texels; previously both branches sampled\n" +
            "  // them separately (9 texture taps/pixel on phones). Now 5 taps total, mathematically identical result.\n" +
            "  if (u_aa > 0.5 || u_sharpen > 0.001) {\n" +
            "    vec3 sN = sceneAt(uv + vec2(0.0, u_texel.y));\n" +
            "    vec3 sS = sceneAt(uv - vec2(0.0, u_texel.y));\n" +
            "    vec3 sE = sceneAt(uv + vec2(u_texel.x, 0.0));\n" +
            "    vec3 sW = sceneAt(uv - vec2(u_texel.x, 0.0));\n" +
            "    vec3 avg4 = (sN + sS + sE + sW) * 0.25;\n" +
            "    if (u_aa > 0.5) {\n" +
            "      float contrast = abs(luma(sN) + luma(sS) + luma(sE) + luma(sW) - 4.0 * luma(col));\n" +
            "      if (contrast > 0.10) col = mix(col, avg4, 0.42);\n" +
            "    }\n" +
            "    if (u_sharpen > 0.001) {\n" +
            "      vec3 detail = col - avg4;\n" +
            "      col += clamp(detail * u_sharpen * 1.25, vec3(-0.06), vec3(0.06));\n" +
            "    }\n" +
            "  }\n" +
            "  col = mix(col, col * vec3(0.86, 0.94, 1.12) + vec3(0.012, 0.020, 0.034), u_night * 0.72);\n" +
            "  col *= 1.0 - clamp(u_cloud * 0.10 + u_thunder * 0.08 + u_precip * 0.05, 0.0, 0.22);\n" +
            "  float lum = clamp(luma(col), 0.0, 1.0);\n" +
            "  float inkK = clamp(u_ink, 0.3, 1.0);\n" +
            "  col = mix(vec3(lum), col, 0.98 + 0.20 * inkK);\n" +
            "  col = (col - 0.5) * (0.98 + 0.09 * inkK) + 0.5;\n" +
            "  col = max(col * 1.08, vec3(0.0));\n" +
            "  col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);\n" +
            "  col = clamp(col * 1.10, 0.0, 1.25);\n" +
            "  float vig = 1.0 - smoothstep(0.30, 0.95, length((uv - 0.5) * vec2(1.05, 1.0)));\n" +
            "  float vigK = u_post < 0.5 ? 0.0 : 0.07;\n" +
            "  col *= 1.0 - vigK + vigK * vig;\n" +
            "  float wfog = clamp(u_fogAmt, 0.0, 1.0);\n" +
            "  if (wfog > 0.01) {\n" +
            "    vec3 fogTint = mix(vec3(0.08, 0.11, 0.17), vec3(0.72, 0.82, 0.94), 1.0 - u_night);\n" +
            "    col = mix(col, fogTint, wfog * 0.20);\n" +
            "  }\n" +
            "  float wetK = clamp(u_precip * 0.5 + u_wet * 0.25, 0.0, 0.75);\n" +
            "  col = mix(col, vec3(luma(col)) * vec3(0.95, 0.99, 1.04), wetK * 0.16);\n" +
            "  if (u_precip > 0.01) {\n" +
            "    vec2 ruv = uv * vec2(86.0, 13.0) + vec2(u_time * 1.7, u_time * 8.2);\n" +
            "    vec2 c1 = fract(ruv) - 0.5;\n" +
            "    float streak = smoothstep(0.14, 0.0, abs(c1.x)) * smoothstep(0.5, 0.06, abs(c1.y));\n" +
            "    float rain = step(0.84, hash21(floor(ruv))) * streak * u_precip;\n" +
            "    col += vec3(0.76, 0.84, 0.93) * rain * 0.36;\n" +
            "    col = mix(col, col * vec3(0.88, 0.93, 1.0) + vec3(0.005, 0.01, 0.018), u_precip * 0.18);\n" +
            "  }\n" +
            "  if (u_snow > 0.01) {\n" +
            "    vec2 suv = vec2(uv.x, uv.y * 0.5625);\n" +
            "    vec2 fl = vec2(suv.x * 30.0 + sin(u_time * 0.8 + suv.y * 16.0) * 1.2 + u_time * 0.8, suv.y * 30.0 + u_time * 3.1);\n" +
            "    vec2 gi = floor(fl);\n" +
            "    vec2 gf = fract(fl) - 0.5;\n" +
            "    float h = hash21(gi);\n" +
            "    vec2 off = (vec2(hash21(gi + 3.1), hash21(gi + 7.7)) - 0.5) * 0.55;\n" +
            "    float snow = smoothstep(0.17, 0.02, length(gf - off)) * step(0.58, h) * u_snow;\n" +
            "    col = mix(col, vec3(0.95, 0.97, 1.0), clamp(snow * 0.8, 0.0, 0.8));\n" +
            "    col = mix(col, col * vec3(0.94, 0.97, 1.03) + vec3(0.02, 0.025, 0.035), u_snow * 0.16);\n" +
            "  }\n" +
            "  col += vec3(0.58, 0.66, 0.86) * u_lightning * (0.12 + 0.28 * clamp(luma(col), 0.0, 1.0));\n" +
            "  // ---- custom shader/resource pack colour grade\n" +
            "  if (u_packGrade.x != 1.0 || u_packGrade.y != 1.0 || u_packGrade.z != 1.0 || u_packGrade.w != 0.0) {\n" +
            "    col = clamp(col * u_packGrade.z, 0.0, 2.0);\n" +
            "    float pk_ = dot(col, vec3(0.299, 0.587, 0.114));\n" +
            "    col = mix(vec3(pk_), col, u_packGrade.x);\n" +
            "    col = clamp((col - 0.5) * u_packGrade.y + 0.5, 0.0, 1.4);\n" +
            "    col += vec3(0.070, 0.030, -0.045) * u_packGrade.w;\n" +
            "  }\n" +
            "  if (u_packVignette > 0.001) { col *= clamp(1.0 - u_packVignette * dot(v_uv - 0.5, v_uv - 0.5) * 1.25, 0.35, 1.0); }\n" +
            "  gl_FragColor = vec4(clamp(col, 0.0, 1.25), 1.0);\n" +
            "}\n";

    private Shaders() {}

    /**
     * Desktop OpenGL drivers (notably Intel / AMD on Windows) reject shaders without an explicit
     * {@code #version} directive and treat the GLSL built-in names noise1..noise4 as reserved, so the
     * desktop build pins GLSL 1.20 (attribute/varying/texture2D stay valid) while Android keeps its
     * default GLSL ES 1.00 header.
     */
    private static String withVersion(String src) {
        if (src == null || src.startsWith("#version")) return src;
        boolean desktop = false;
        try { desktop = Gdx.app != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Desktop; } catch (Throwable ignored) {}
        // 1.10.20: ANGLE on desktop is an OpenGL ES 2.0 context (GL_VERSION starts with "OpenGL ES").
        // It must use GLSL ES 1.00 (no #version line), exactly like Android — prepending "#version 120"
        // made every custom shader fail on the DirectX/ANGLE backend and silently fell back to flat colours.
        boolean gles = false;
        try { gles = inkrealm.core.RenderBackend.isGles(); } catch (Throwable ignored) {}
        return (desktop && !gles) ? "#version 120\n" + src : src;
    }

    private static boolean isDesktop() {
        try {
            return Gdx.app != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Desktop;
        } catch (Throwable ignored) { return false; }
    }

    // Last-resort GLSL ES 1.00 programs used when a mobile GPU driver rejects the full shader:
    // the game stays playable (flat lighting, no post effects) instead of crashing on startup.
    private static final String FALLBACK_3D_VERT =
            "attribute vec3 a_position;\nattribute vec2 a_texCoord0;\nattribute vec4 a_color;\n" +
            "uniform mat4 u_projView;\nvarying vec2 v_uv;\nvarying vec4 v_color;\n" +
            "void main() { v_uv = a_texCoord0; v_color = a_color; gl_Position = u_projView * vec4(a_position, 1.0); }\n";
    private static final String FALLBACK_3D_FRAG =
            PRECISION + "uniform sampler2D u_tex;\nvarying vec2 v_uv;\nvarying vec4 v_color;\n" +
            "void main() { vec4 t = texture2D(u_tex, v_uv); gl_FragColor = vec4(t.rgb * v_color.rgb, t.a * v_color.a); }\n";
    private static final String FALLBACK_2D_VERT =
            "attribute vec2 a_position;\nvarying vec2 v_uv;\n" +
            "void main() { v_uv = a_position * 0.5 + 0.5; gl_Position = vec4(a_position, 0.0, 1.0); }\n";
    private static final String FALLBACK_2D_FRAG =
            PRECISION + "uniform sampler2D u_scene;\nvarying vec2 v_uv;\n" +
            "void main() { gl_FragColor = vec4(texture2D(u_scene, v_uv).rgb, 1.0); }\n";

    public static ShaderProgram compile(String vert, String frag, String name) {
        boolean desktop = isDesktop();
        ShaderProgram.pedantic = desktop; // desktop: fail fast in tests; mobile: never throw from the ShaderProgram constructor
        ShaderProgram p = null;
        try {
            p = new ShaderProgram(withVersion(vert), withVersion(frag));
        } catch (Throwable t) {
            System.err.println("[InkRealm] Shader compile exception (" + name + "): " + t);
        }
        if (p == null || !p.isCompiled()) {
            String log = p == null ? "(exception)" : p.getLog();
            System.err.println("[InkRealm] Shader compile failed (" + name + "): " + log);
            try { if (Gdx.app != null) Gdx.app.error("InkRealm", "Shader failed: " + name + "\n" + log); } catch (Throwable ignored) {}
            boolean quad = name != null && (name.startsWith("sky") || name.startsWith("post"));
            try {
                ShaderProgram fb = new ShaderProgram(quad ? FALLBACK_2D_VERT : FALLBACK_3D_VERT,
                        quad ? FALLBACK_2D_FRAG : FALLBACK_3D_FRAG);
                if (fb.isCompiled()) { ShaderProgram.pedantic = false; return fb; }
            } catch (Throwable ignored) {}
            ShaderProgram.pedantic = false;
            return p;
        }
        if (p.getLog() != null && p.getLog().length() > 0) {
            try { Gdx.app.log("InkRealm", "Shader " + name + ": " + p.getLog()); } catch (Throwable ignored) {}
        }
        // Drivers may optimize out declared-but-unused uniforms; never let a missing uniform crash the game.
        ShaderProgram.pedantic = false;
        return p;
    }
}