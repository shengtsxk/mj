#!/usr/bin/env python3
"""Builds the bundled InkRealm data mods (pure .jar, no JVM code needed)."""
import json, os, sys, zipfile

OUT = sys.argv[1] if len(sys.argv) > 1 else "mods"
os.makedirs(OUT, exist_ok=True)

MODS = [
    {
        "file": "松风雅集.jar",
        "mod.json": {
            "id": "songfeng", "name": "松风雅集", "version": "1.2.0", "author": "绝世年华工作室",
            "description": "松间灯火、云纹木板、青玉砖与墨痕石：为山水添四件雅物，让松风灯在草甸与雪原间偶尔亮起。",
            "icon": "assets/icon.svg",
            "blocks": [
                {"key": "pine_lantern", "name": "松风灯", "tile": 28, "luminance": 0.95, "hardness": 0.5},
                {"key": "cloud_planks", "name": "云纹木板", "tile": 29, "hardness": 0.7},
                {"key": "jade_brick", "name": "青玉砖", "tile": 27, "hardness": 0.9},
                {"key": "ink_stone", "name": "墨痕石", "tile": 30, "hardness": 0.8}
            ],
            "populate": [
                {"block": "pine_lantern", "on": ["grass", "moss_stone", "snow"], "count": 1, "chance": 0.26, "minY": 30, "maxY": 66,
                 "worldTypes": ["shanshui", "snow", "islands"]}
            ]
        },
        "icon": "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'><rect width='64' height='64' rx='12' fill='#efe6d4'/><path d='M32 8 L44 28 H20 Z' fill='#2f4a3e'/><rect x='25' y='28' width='14' height='24' rx='3' fill='#d9a441'/><path d='M32 52 v8' stroke='#3a2b20' stroke-width='4'/></svg>"
    },
    {
        "file": "竹月园林.jar",
        "mod.json": {
            "id": "zhuyue", "name": "竹月园林", "version": "1.0.0", "author": "云昭·曦月模组工坊",
            "description": "竹编灯、竹节板与月白灯：把竹影月色搬进自己的庭院，适合与山水世界一同使用。",
            "icon": "assets/icon.svg",
            "blocks": [
                {"key": "bamboo_lantern", "name": "竹编灯", "tile": 24, "luminance": 0.9, "hardness": 0.45},
                {"key": "bamboo_plank", "name": "竹节板", "tile": 25, "hardness": 0.65},
                {"key": "moon_lantern", "name": "月白灯", "tile": 26, "luminance": 0.95, "hardness": 0.45}
            ],
            "populate": [
                {"block": "bamboo_lantern", "on": ["grass", "sand"], "count": 1, "chance": 0.24, "minY": 30, "maxY": 52,
                 "worldTypes": ["shanshui", "bamboo"]},
                {"block": "moon_lantern", "on": ["snow"], "count": 1, "chance": 0.3, "minY": 34, "maxY": 68,
                 "worldTypes": ["snow"]}
            ]
        },
        "icon": "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'><rect width='64' height='64' rx='12' fill='#e6efe9'/><circle cx='32' cy='24' r='13' fill='#f4efd9' stroke='#789388' stroke-width='3'/><path d='M22 44 h20 l4 12 h-28 z' fill='#6e9183'/></svg>"
    }
]

for m in MODS:
    path = os.path.join(OUT, m["file"])
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("mod.json", json.dumps(m["mod.json"], ensure_ascii=False, indent=2))
        z.writestr("assets/icon.svg", m["icon"])
        z.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nMod-Id: %s\r\nMod-Version: %s\r\n" % (m["mod.json"]["id"], m["mod.json"]["version"]))
    print("built", path, os.path.getsize(path))