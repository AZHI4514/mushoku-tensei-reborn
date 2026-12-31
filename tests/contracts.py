#!/usr/bin/env python3
"""契约脚本：资源完整性对账。

不测游戏逻辑，只测「文件之间对不对得上」。
退出码 0=通过，1=有缺口（交付前必须为 0）。

用法: python tests/contracts.py [--root PATH]
"""

from __future__ import annotations

import argparse
import gzip
import json
import math
import re
import struct
import sys
import zlib
from zipfile import ZipFile
from pathlib import Path

MOD_ID = "mushoku_tensei_reborn"
PKG = "com/azhi/mushoku"
EARTH_MIXINS = f"{MOD_ID}.earth.mixins.json"
STORM_MIXINS = f"{MOD_ID}.storm.mixins.json"
MOD_METADATA = "META-INF/neoforge.mods.toml"

# 同时识别字面量，避免把字符串中的 // 或 /* 当成注释起点。
JAVA_NON_CODE = re.compile(
    r'//[^\n]*|/\*.*?\*/|"""(?:\\.|(?!""").)*"""|"(?:\\.|[^"\\])*"|'
    r"'(?:\\.|[^'\\])*'",
    re.DOTALL,
)
STORM_ART = ("gui/magic/cumulonimbus", "storm/cloud", "storm/rain", "storm/scorch")
SHADERS = {
    "water_shield": (set(), {"Center", "Motion", "Shape", "Impact"}),
    "sonic_blast": ({"SceneDepth", "SceneColor", "Cover"}, {"Base", "Axis", "Right", "Motion"}),
    "fireball_burst": (set(), set()),
    "water_splash": (set(), set()),
    "flame_slice": (set(), {"Motion"}),
    "water_cannon": (set(), {"Motion"}),
    "confinement": ({"Sampler0"}, {"SealCenter", "SealPhase"}),
    "burning_place": ({"SceneDepth", "Profile"}, {"Base", "Flame", "Motion", "Trail"}),
    "exodus_flame": ({"SceneDepth", "Profile"}, {"Base", "Axis", "Motion"}),
    "cumulonimbus_cloud": ({"Sampler0", "SceneDepth", "Surface"},
                           {"CloudCenter", "CloudShape", "CloudMotion", "Wind", "Finale", "LightningCore", "SquallRain", "Gust", "Ground"}),
    "storm_weather": ({"Surface"}, {"Center", "Weather", "RainFall", "Squall"}),
    "storm_gust": ({"Surface"}, {"Center", "Gust", "Ground", "Layer"}),
    "tornado": ({"SceneDepth"}, {"Vortex", "Wind", "Opacity"}),
    "sandstorm": ({"SceneDepth"}, {"StormCenter", "StormShape", "StormMotion"}),
    "deep_mist": ({"SceneDepth"}, {"MistCenter", "MistPhase", "MistMotion"}),
    "earth_dust": ({"SceneDepth", "Terrain"}, {"Base", "Dust", "Motion"}),
}
GAME_PACKAGE = re.compile(r"(?<![\w$])net\s*\.\s*(minecraft|neoforged)\s*\.")


def validate_chant(rows, duration: int, count: int, *, spell: str = ""):
    if not isinstance(rows, list) or len(rows) != count:
        raise ValueError(f"应有 {count} 组双语咒文")
    end = 0
    for i, row in enumerate(rows, 1):
        if (not isinstance(row, dict) or type(row.get("start")) is not int
                or type(row.get("end")) is not int or row["start"] != end
                or not end < row["end"] <= duration):
            raise ValueError(f"第 {i} 组时间有空缺、重叠或越界")
        end = row["end"]
        if not all(isinstance(row.get(k), str) for k in ("lead", "stress", "tail", "zh")):
            raise ValueError(f"第 {i} 组缺少词段")
        # The source uses the Latin name, including the hyphen, in the Chinese closing line too.
        x_healing = (spell == "healing_ex_healing" and i == count
                     and row["stress"] == "X-Healing." and row["zh"] == "X-Healing。")
        if not re.search("[a-zA-Z]", row["stress"]) or not (x_healing or re.search("[一-鿿]", row["zh"])):
            raise ValueError(f"第 {i} 组缺英文重读或中文")
    if end != duration:
        raise ValueError("咒文未覆盖咏唱全程")


def check_water_test_lanes(root: Path) -> list[str]:
    """Compare the two southbound GameTests with their actual structure sizes before launch."""
    tests = root / "src/gameTest"
    try:
        java = (tests / "java" / PKG / "magic/runtime/PlayerSpellGameTests.java").read_text(encoding="utf-8")
        flight = (root / "src/main/java" / PKG / "magic/core/WaterBallFlight.java").read_text(encoding="utf-8")
    except OSError as exc:
        return [f"水弹场地检查缺少输入 {exc}"]
    # Keep template names while ignoring commented-out annotations.
    code = JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], java)
    code = re.sub(r"\s+", "", code)
    lane = code.partition("BlockPoswaterLane(")[2].partition("@GameTest")[0]
    start = re.search(r"absolutePos\(newBlockPos\((-?\d+),(-?\d+),(-?\d+)\)\)", lane)
    reach = re.search(r"\bRANGE\s*=\s*(\d+(?:\.\d+)?)\s*;", JAVA_NON_CODE.sub("", flight))
    if not start or not reach or "isPositionEntityTicking(" not in lane or "getBounds().contains(" not in lane:
        return ["水弹场地须保留实际起点、射程及模板内区块运行检查"]
    x, y, z = map(int, start.groups())
    # The hand can start one cell ahead of the caster. The server also checks the real endpoint.
    end = math.ceil(float(reach[1])) + 1
    errors = []
    for name, mob in (("hitMissAndWallEachSettleOnce", "pig"), ("shieldBlockCountsOnce", "target")):
        case = re.search(r'@GameTest\(template="(\w+)"\)publicstaticvoid' + name + r'\(', code)
        body = code[case.end():].partition("@GameTest")[0] if case else ""
        target = re.search(mob + r"\.setPos\(p\.position\(\)\.add\(0,\d+,(\d+)\)\)", body)
        if not target or "waterLane(h)" not in body or f"getEntity({mob}.getId())=={mob}" not in body:
            errors.append(f"水弹 {name} 须沿测试弹道放置并确认目标进入实体索引")
            continue
        path = tests / "resources/data" / MOD_ID / "structure" / f"{case[1]}.nbt"
        try:
            data = gzip.decompress(path.read_bytes())
            # Structure NBT stores size as a TAG_List of three TAG_Int values.
            tag = b"\x09\x00\x04size\x03\x00\x00\x00\x03"
            width, height, depth = struct.unpack_from(">iii", data, data.index(tag) + len(tag))
        except (OSError, EOFError, ValueError, struct.error, zlib.error) as exc:
            errors.append(f"水弹 {name} 无法读取 {path.name} 的模板尺寸 {exc}")
            continue
        # Only chunks intersecting the template are guaranteed to tick, even when neighbors load.
        def covered(distance):
            return sum(i // 16 <= (i + x) // 16 <= (i + width - 1) // 16
                       and j // 16 <= (j + z + distance) // 16 <= (j + depth - 1) // 16
                       for i in range(-16, 0) for j in range(16))

        counts = [covered(d) for d in (0, int(target[1]), end)]
        if min(counts) != 256 or not 0 <= y < height - 1:
            errors.append(f"水弹 {name} 的 {path.name} 未覆盖完整弹道，起点、目标、掌前射程端点"
                          f"覆盖偏移 {counts}（各需 256），起点高度 {y}，模板高 {height}")
    return errors


def check_shield_scenarios(root: Path) -> list[str]:
    """Keep the first water sample and both ends of the shield range test valid."""
    tests = root / "src/gameTest"
    errors = []
    try:
        source = (tests / "java" / PKG / "magic/runtime/PhysicalShieldGameTests.java").read_text(encoding="utf-8")
        code = re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], source))
        water = code.partition("voidbeginnerWaterHitsAcrossBothFacesWithoutOpening(")[2].partition("@GameTest")[0]
        if "advance(caster,ChantMode.SILENT.timing(Spell.Rank.BEGINNER).chantTicks());" not in water:
            errors.append("物理障壁水弹场须等到无咏唱实际完成再取样")
        match = re.search(r'@GameTest\(template="(\w+)"\)publicstaticvoidshippedBreakersAndOverlappingPrisonStayDistinct\(', code)
        lane = code[match.end():].partition("@GameTest")[0] if match else ""
        anchor = re.search(r'absolutePos\(newBlockPos\((\d+),(\d+),(\d+)\)\)', lane)
        offset = re.search(r'caster.setPos\(at.add\(0,0,-(\d+)\)\)', lane)
        if not anchor or not offset:
            return errors + ["无法确认物理障壁射程场地的阵心和起点"]
        raw = gzip.decompress((tests / "resources/data" / MOD_ID / "structure" / f"{match[1]}.nbt").read_bytes())
        tag = b"\x09\x00\x04size\x03\x00\x00\x00\x03"
        width, height, depth = struct.unpack_from(">iii", raw, raw.index(tag) + len(tag))
        x, y, z = map(int, anchor.groups())
        if not (0 <= x < width and 0 <= y < height - 1 and 0 <= z - int(offset[1]) < z < depth):
            errors.append("物理障壁真空波射程场起点或阵心超出模板")
    except (OSError, EOFError, ValueError, struct.error, zlib.error) as exc:
        errors.append(f"物理障壁测试场地无法核对 {exc}")
    return errors


def check_slice_recording(root: Path) -> list[str]:
    """Reject a probe reading another effect's flag even when individual stills succeed."""
    folder = root / "dev/flame-slice"
    try:
        driver = (folder / "java/SliceCheck.java").read_text(encoding="utf-8")
        settings = (folder / "check.gradle").read_text(encoding="utf-8")
    except OSError as exc:
        return [f"火断录制入口缺失 {exc}"]
    key = "mushoku.slice.record"
    if (f"systemProperty '{key}', project.hasProperty('recordSlice')" not in settings
            or f'Boolean.getBoolean("{key}")' not in driver):
        return ["火断 -PrecordSlice 未接通 mushoku.slice.record，截图通过也可能没有连续帧"]
    return []


def check_wind_blast(root: Path, source: Path, data: Path, assets: Path) -> list[str]:
    """Protect the independent mobility spell when merging other wind spells and their probes."""
    def compact(path):
        raw = path.read_text(encoding="utf-8")
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], raw))

    errors = []
    try:
        name = "wind_wind_blast"
        spell = json.loads((data / f"spell/{name}.json").read_text(encoding="utf-8"))
        if spell != dict(id=f"{MOD_ID}:{name}", name=f"spell.{MOD_ID}.{name}", school="wind",
                         rank="intermediate", mana=12, chant_ticks=160, recovery_ticks=10,
                         activation="chant", effect=f"{MOD_ID}:{name}"):
            errors.append("强风应为耗魔 12 的风系中级自用术")
        words = json.loads((assets / f"chant/{name}.json").read_text(encoding="utf-8"))
        if ("".join(line["zh"] for line in words) != "疾风啊，聚于吾身之后。送吾乘风而起。强风！"
                or words[-1]["stress"] != "Wind Blast!"):
            errors.append("强风须保留裁定的原创咒文和末句术名")
        paper = compact(source / "client/ui/PaperScreen.java")
        art = (assets / f"textures/gui/magic/{name}.png").read_bytes()
        if ('WIND_BLAST_ART=art("wind_wind_blast")' not in paper or "caseSpell.WIND_BLAST->WIND_BLAST_ART;" not in paper
                or art[16:24] != (96).to_bytes(4, "big") * 2):
            errors.append("强风书页、K 与 HUD 须绑定独立 96 像素插画")
        stats = compact(source / "client/ui/BookEffects.java").partition("caseSpell.WIND_BLAST->")[2].partition(";")[0]
        if not all(item in stats for item in ('blocks("dash_distance",WindBlast.DISTANCE)',
                                              'blocks("dash_height",WindBlast.HEIGHT)',
                                              'field("fall_from",text("last_launch"),RANGE)')):
            errors.append("强风悬停须有平冲、直上和最新跌落起点")
        cast = compact(source / "magic/runtime/WindBlastCast.java")
        if not all(key in cast for key in ("player.resetFallDistance();", "FLIGHTS.put(player,newLaunch(player.getY(),",
                                           "player.hurtMarked=true;", "WindGust.send(player,aim);",
                                           "event.setDistance(WindBlast.remainingFall(")):
            errors.append("强风须同步自身推力与背后阵风，最新施放替换起点并只减免实际升高")
        chants = compact(source / "magic/runtime/PlayerChants.java")
        abort = chants.partition("voidabortAll(ServerPlayerplayer){")[2].partition("}")[0]
        if "WindBlastCast.clear(" in abort or "WindBlastCast.clear(player);" not in chants:
            errors.append("离场时清理强风，后续咏唱被打断时须保留前次升空保护")
        probe = root / "dev/wind-blast"
        driver = compact(probe / "java/WindBlastCheck.java")
        # The client caches the last pitch sent. A forced teleport can reset only the server's
        # aim if the driver holds -90 without sending a fresh turn on the high platform.
        pitch = driver.partition("p.setXRot(")[2].partition("?")[0]
        windows = [(int(a), int(b)) for a, b in re.findall(r"world>=(\d+)&&world<(\d+)", pitch)]
        if (any(a <= 555 < b for a, b in windows) or not any(a <= 586 < 621 < b for a, b in windows)
                or "event.gust.axis().y>.999" not in driver):
            errors.append("强风救坠实机传送前须回正，再仰视并核对服务端发动方向")
        stage = driver.partition("case555->")[2].partition("stage(mc,16,")[0]
        if "if(!FOLLOW_UP){" not in stage or "lowerHealth==17" not in stage.partition("if(!FOLLOW_UP){")[2].partition("}")[0]:
            errors.append("强风定向救坠不能断言跳过的六格落差，完整验收仍须检查 17 血")
        hook = (probe / "check.gradle").read_text(encoding="utf-8")
        if (not (probe / "verify.py").is_file() or "file('dev/wind-blast/verify.py').absolutePath, run.absolutePath" not in hook
                or "pixels.result.get().exitValue != 0" not in hook):
            errors.append("强风 runClient 须对本次截图判图并传回失败")
    except (OSError, ValueError, KeyError, TypeError, IndexError) as exc:
        errors.append(f"无法核对强风 {exc}")
    return errors


def check_sonic_boom(source: Path, data: Path, assets: Path) -> list[str]:
    errors = []
    name = "wind_sonic_boom"
    spell = f"{MOD_ID}:{name}"
    try:
        definition = json.loads((data / "spell" / f"{name}.json").read_text(encoding="utf-8"))
        if definition != dict(id=spell, name=f"spell.{MOD_ID}.{name}", school="wind", rank="intermediate",
                              mana=15, chant_ticks=160, recovery_ticks=10, activation="chant", effect=spell):
            errors.append("真空波必须是风中级、耗魔 15、咏唱 160 刻、冷却 10 刻，按术式 ID 发动")
        words = json.loads((assets / "chant" / f"{name}.json").read_text(encoding="utf-8"))
        if ("".join(row["zh"] for row in words) != "疾风啊，凝成利刃。斩开前路，击退吾敌。真空波！"
                or " ".join(row[k] for row in words for k in ("lead", "stress", "tail") if row[k])
                != "Swift winds, form a blade! Clear my path and drive back my foes! Sonic Boom!"):
            errors.append("真空波须保留项目原创三段双语咒文")
        damage = json.loads((data / "damage_type/wind.json").read_text(encoding="utf-8"))
        if damage.get("message_id") != f"{MOD_ID}.wind":
            errors.append("真空波的风伤须使用对应的死亡提示键")
        for loc, label, action in (("zh_cn", "真空波", ("气浪", "击退", "不破墙")),
                                   ("en_us", "Sonic Boom", ("wave", "knock", "leaves walls intact"))):
            lang = json.loads((assets / "lang" / f"{loc}.json").read_text(encoding="utf-8"))
            hint = lang.get(f"ui.{MOD_ID}.sonic_boom_hint", "")
            if (any(lang.get(f"{prefix}.{MOD_ID}.{name}") != label for prefix in ("spell", "entity"))
                    or not all(part in hint for part in action)):
                errors.append(f"{loc} 真空波需正确术名、实体名与气浪击退且不破墙的介绍")
            for suffix in ("", ".player", ".item"):
                key = f"death.attack.{MOD_ID}.wind{suffix}"
                message = lang.get(key, "")
                if label not in message or sorted(re.findall(r"%(\d+)\$s", message)) != ["1", "2"]:
                    errors.append(f"{loc} {key} 须显示真空波术名并保留受击者和施法者")
            # At GUI widths 390 (book) and 320 (K), Minecraft wraps at the space after the key.
            # The narrower body line fits 16 full-width glyphs including the full stop.
            if loc == "zh_cn" and len(hint.partition("%s")[2].strip()) > 16:
                errors.append("真空波中文按键后超出窄版教科书 16 字行宽，须防止孤字和标点")
        for tag in ("no_knockback", "is_projectile"):
            path = data.parent / "minecraft/tags/damage_type" / f"{tag}.json"
            entry = json.loads(path.read_text(encoding="utf-8"))
            if entry.get("replace") or f"{MOD_ID}:wind" not in entry.get("values", []):
                errors.append(f"风伤必须追加到 {tag}，避免漏判投射物或叠加原版击退")
        art = (assets / "textures/gui/magic/wind_sonic_boom.png").read_bytes()
        if art[16:24] != (96).to_bytes(4, "big") * 2:
            errors.append("真空波需要 96×96 像素图")
        for path, needle in (
                ("client/ui/PaperScreen", 'BOOM_ART=art("wind_sonic_boom")'),
                ("client/ui/PaperScreen", "caseSpell.SONIC_BOOM->BOOM_ART"),
                ("client/vfx/ClientSonicBoom", "registerEntityRenderer(ModEntities.SONIC_BOOM.get(),"),
                ("client/vfx/ClientSonicBoom", "Math.min(SonicBoom.HALF_SPAN,SonicBlast.radius(distance))"),
                ("client/vfx/ClientSonicBoom", "view.from.lerp(view.to,partial)"),
                ("magic/runtime/SonicBoomEntity", "covered(level,edge,forward,target)"),
                ("magic/runtime/SonicBoomEntity", "drive(target,forward);")):
            java = (source / f"{path}.java").read_text(encoding="utf-8")
            code = JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], java)
            if needle not in re.sub(r"\s+", "", code):
                errors.append(f"真空波缺少 {path} 接线 {needle}")
        # A valid shader alone does not establish that both phases actually use it.
        def wind_code(name):
            raw = (source / f"client/vfx/{name}.java").read_text(encoding="utf-8")
            return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], raw))

        shared = wind_code("SonicWaveRenderer")
        if ("if(!ClientChant.sonicBlast(player)&&!ClientChant.sonicBoom(player)&&!ClientChant.windBlast(player))continue;" not in shared
                or "draw(mc,center,axis,radius,p*ClientChant.duration(player),smooth(p*3),first,0)" not in shared):
            errors.append("真空波、爆音冲击波和强风须共用掌前凝聚，均由本术咏唱触发")
        if ('fromNamespaceAndPath(Mushoku.MOD_ID,"sonic_blast")' not in shared
                or 'shader.setSampler("SceneDepth",' not in shared or 'shader.setSampler("Cover",' not in shared):
            errors.append("两种风术须共用带场景深度和遮挡的爆音冲击波着色器")
        for renderer in ("ClientSonicBoom", "ClientSonicBlast"):
            body = wind_code(renderer)
            if ("SonicWaveRenderer.draw(mc,center,axis," not in body or "SonicWaveRenderer.trail(" not in body
                    or ".cover.sample(" not in body or ".cover.close()" not in body or "WindBladeMesh" in body):
                errors.append(f"{renderer} 弹体须用共用折射波面、尾流和独立遮挡，退出追踪时释放纹理")
        if ((source / "client/vfx/WindBladeMesh.java").exists()
                or any((assets / "shaders/core").glob("sonic_boom.*"))):
            errors.append("真空波不应再保留旧弧刃渲染器或着色器")
    except (OSError, ValueError, TypeError, KeyError) as exc:
        errors.append(f"真空波资源不完整 {exc}")
    return errors


def check_blade_aim(source: Path) -> list[str]:
    """在启动游戏前拦住单边回退到腰间、丢失俯仰同步或渲染仍平飞。"""
    errors = []
    for name, entity, view in (("火断", "FlameSliceEntity", "ClientFlameSlice"),
                               ("冰霜刃", "IcicleEdgeEntity", "IcicleEdgeRenderer")):
        try:
            def code(path):
                java = (source / f"{path}.java").read_text(encoding="utf-8")
                return "".join(JAVA_NON_CODE.sub("", java).split())

            server = code("magic/runtime/" + entity)
            launch = server.partition("staticbooleanlaunch(")[2].partition("addFreshEntity(")[0]
            if ".setPos(caster.getEyePosition())" not in launch:
                errors.append(f"{name}发射起点须为施法者眼位")
            if (".set(YAW,caster.getYRot())" not in launch or ".set(PITCH,caster.getXRot())" not in launch
                    or "(entityData.get(YAW),entityData.get(PITCH))" not in server):
                errors.append(f"{name}须在发动时同步并使用准星偏航和俯仰")
            render = code("client/vfx/" + view)
            if ("blade.edge()" if name == "火断" else "edge.aim()") not in render:
                errors.append(f"{name}渲染须使用已同步的刃面方向")
        except OSError as exc:
            errors.append(f"{name}准星检查缺文件 {exc}")
    return errors


def check_flame_slice(source: Path, data: Path, assets: Path) -> list[str]:
    errors = []
    name = "fire_flame_slice"
    spell_id = f"{MOD_ID}:{name}"
    key = f"spell.{MOD_ID}.{name}"

    def load(file):
        return json.loads(file.read_text(encoding="utf-8"))

    try:
        if load(data / f"spell/{name}.json") != dict(
                id=spell_id, name=key, school="fire", rank="beginner", mana=4, chant_ticks=100,
                recovery_ticks=0, activation="chant", effect=spell_id):
            errors.append("火断应为火系初级，耗魔 4、咏唱 100、冷却 0 tick")
        lines = load(assets / f"chant/{name}.json")
        english = " ".join(row[part] for row in lines for part in ("lead", "stress", "tail") if row[part])
        if (english != "Take up thy burnt blade and pierce through thy enemy! Flame Slice!"
                or "".join(row["zh"] for row in lines) != "执起你的焦灼之刃，贯穿敌人。火断！"):
            errors.append("火断咒文与设定原文不符")
        for lang, label in (("zh_cn", "火断"), ("en_us", "Flame Slice")):
            if load(assets / f"lang/{lang}.json").get(key) != label:
                errors.append(f"{lang} 火断术名应为 {label}")
        image = (assets / f"textures/gui/magic/{name}.png").read_bytes()
        if image[16:24] != (96).to_bytes(4, "big") * 2:
            errors.append("火断图鉴应为 96×96")
        for file, token in (
            ("magic/runtime/SpellEffects", "register(Spell.FLAME_SLICE,FlameSliceEntity::launch)"),
            ("client/ui/PaperScreen", 'SLICE_ART=art("fire_flame_slice")'),
            ("client/ui/PaperScreen", "caseSpell.FLAME_SLICE->SLICE_ART"),
            ("client/vfx/ClientFlameSlice", "registerEntityRenderer(ModEntities.FLAME_SLICE.get(),"),
        ):
            code = (source / f"{file}.java").read_text(encoding="utf-8")
            if token not in "".join(code.split()):
                errors.append(f"{file} 火断未接入 {token}")
    except (OSError, ValueError, KeyError, TypeError) as exc:
        errors.append(f"火断资源异常 {exc}")
    return errors


def check_exodus(source: Path, data: Path, assets: Path, root: Path) -> list[str]:
    errors = []
    name = "fire_exodus_flame"
    spell_id = f"{MOD_ID}:{name}"

    def load(path):
        return json.loads(path.read_text(encoding="utf-8"))

    try:
        spell = load(data / "spell" / f"{name}.json")
        for key, value in dict(id=spell_id, name=f"spell.{MOD_ID}.{name}", school="fire", rank="advanced",
                               mana=32, chant_ticks=240, recovery_ticks=20, activation="chant", effect=spell_id).items():
            if spell.get(key) != value:
                errors.append(f"狱炎火弹 {key} 应为 {value}")
        if load(data / "spell_threshold/fire.json").get("advanced") != 50:
            errors.append("狱炎火弹应在火系成功 50 次后可学")
        lines = load(assets / "chant" / f"{name}.json")
        en = " ".join(row[k] for row in lines for k in ("lead", "stress", "tail") if row[k])
        zh = "".join(row["zh"] for row in lines)
        bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8")
        if not any(f'狱炎火弹 Exodus Flame："{en}"' in line and f"「{zh}」" in line for line in bible.splitlines()):
            errors.append("狱炎火弹完整双语咒文与设定不符")
        for lang, label in (("zh_cn", "狱炎火弹"), ("en_us", "Exodus Flame")):
            if load(assets / f"lang/{lang}.json").get(spell["name"]) != label:
                errors.append(f"狱炎火弹 {lang} 法术名不符")
        meltable = load(data / "tags" / "block" / "exodus_meltable.json")
        values = {entry["id"] if isinstance(entry, dict) else entry for entry in meltable["values"]}
        stone_values = {
            "#minecraft:base_stone_overworld", "#minecraft:base_stone_nether",
            "#minecraft:stone_bricks", "#minecraft:terracotta", "#c:stones", "#c:cobblestones",
            "#c:sandstone/blocks", "#c:end_stones",
            "minecraft:stone", "minecraft:granite", "minecraft:diorite", "minecraft:andesite",
            "minecraft:deepslate", "minecraft:tuff", "minecraft:cobblestone", "minecraft:mossy_cobblestone",
            "minecraft:cobbled_deepslate", "minecraft:netherrack", "minecraft:basalt", "minecraft:blackstone",
            "minecraft:sandstone", "minecraft:red_sandstone", "minecraft:terracotta", "minecraft:end_stone",
            "minecraft:calcite", "minecraft:dripstone_block", "minecraft:pointed_dripstone",
        }
        if not all(isinstance(v, str) for v in values):
            raise ValueError("熔穿白名单条目必须指向方块或标签")
        leaked = sorted(v for v in values if v in stone_values or v.endswith("_terracotta"))
        if leaked:
            errors.append(f"狱炎火弹熔穿白名单重新包含石头类方块: {', '.join(leaked)}")
        for required in ("#minecraft:logs", "#minecraft:leaves", "#minecraft:sand", "minecraft:dirt"):
            if required not in values:
                errors.append(f"狱炎火弹熔穿白名单意外失去可熔材料 {required}")
        terrain = (source / "magic/runtime/ExodusTerrain.java").read_text(encoding="utf-8")
        terrain_code = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", terrain))
        guards = ("BlockTags.BASE_STONE_OVERWORLD", "BlockTags.BASE_STONE_NETHER", "BlockTags.STONE_BRICKS",
                  "Tags.Blocks.STONES", "Tags.Blocks.COBBLESTONES", "Tags.Blocks.SANDSTONE_BLOCKS",
                  "BlockTags.TERRACOTTA", "Tags.Blocks.END_STONES", "Blocks.CALCITE",
                  "Blocks.DRIPSTONE_BLOCK", "Blocks.POINTED_DRIPSTONE")
        if "if(!meltable(state)" not in terrain_code or "state.is(MELTABLE)" not in terrain_code:
            errors.append("狱炎火弹熔穿入口未检查可熔白名单及石材")
        missing = [guard for guard in guards if f"!state.is({guard})" not in terrain_code]
        if missing:
            errors.append("狱炎火弹熔穿入口缺少石材挡停保护 " + ", ".join(missing))
        if re.search(r"BlockPos\.betweenClosed\(\s*\w+\s*\)", JAVA_NON_CODE.sub("", terrain)):
            errors.append("狱炎火弹扫掠边界错误，1.21.1 的 betweenClosed 需要最小和最大方块坐标")
        if "ExodusFlameEntity::launch" not in (source / "magic/runtime/SpellEffects.java").read_text(encoding="utf-8"):
            errors.append("狱炎火弹未接入服务端施法")
        if not (assets / "textures/gui/magic/fire_exodus_flame.png").is_file():
            errors.append("缺少狱炎火弹插画")
    except (OSError, KeyError, ValueError, TypeError) as exc:
        errors.append(f"狱炎火弹资源或接线错误 {exc}")
    return errors


def check_recast_views(source: Path) -> list[str]:
    """GameTest 覆盖服务端共存。这里核对客户端用每次施法的 UUID 区分同一人的多个效果。"""
    def java(name: str) -> str:
        path = source / f"{name}.java"
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", text))

    # 卸载世界或玩家离开时允许整组清理，接收单个快照时不允许。
    def receiver(code: str, packet: str) -> str:
        signature = re.search(rf"\((?:final)?{packet}\.Received\w+\)\{{", code)
        if signature:
            depth = 1
            for brace in re.compile(r"[{}]").finditer(code, signature.end()):
                depth += 1 if brace[0] == "{" else -1
                if depth == 0:
                    return code[signature.end():brace.start()]
        return ""

    errors = []
    mist = receiver(java("client/vfx/ClientDeepMist"), "DeepMistView")
    if "FIELDS.clear()" in mist or not re.search(r"FIELDS\.put\((\w+)\.id\(\),\1\)", mist):
        errors.append("ClientDeepMist 应按每片雾的 id 保存快照，按施法者保存会覆盖旧雾")

    fire = receiver(java("client/vfx/ClientBurningPlace"), "BurningPlaceView")
    if (not re.search(r"RINGS\.computeIfAbsent\(\w+\.caster\(\),", fire)
            or not re.search(r"\.starts\.put\((\w+)\.id\(\),\1\.started\(\)\)", fire)):
        errors.append("ClientBurningPlace 应为同一施法者按火环 id 分别保存起始时间")
    empty_group = r"if\(\w+\.starts\.isEmpty\(\)\)\{?RINGS\.remove\(\w+\.caster\(\)\);"
    if (not re.search(r"\.starts\.remove\(\w+\.id\(\)\)", fire)
            or "RINGS.remove(" in re.sub(empty_group, "", fire) or ".clear()" in fire):
        errors.append("ClientBurningPlace 结束一环时只能移除对应 id，其他火环应继续显示")

    clouds = java("magic/runtime/CumulonimbusEntity")
    storm = java("client/vfx/ClientStorm")
    for packet, index in (("StormView", r"views\.computeIfAbsent\(\w+\.id\(\),"),
                          ("StormStrikes", r"views\.get\(\w+\.cloud\(\)\)")):
        handler = receiver(storm, packet)
        if (not re.search(rf"new{packet}\([^,;]+,(?:this\.)?getUUID\(\),", clouds)
                or "views.clear()" in handler or not re.search(index, handler)):
            errors.append(f"{packet} 的发送和 ClientStorm 索引应使用云实体 UUID，以区分同一人的豪雷和雷光")
    return errors


def check_storm_formation(source: Path) -> list[str]:
    """逐帧曲线由单测覆盖，这里检查渲染、环境和电火花没有绕开同一份快照。"""
    def code(name: str) -> str:
        path = source / f"{name}.java"
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", text))

    errors = []
    view = code("magic/runtime/StormView")
    storm = code("client/vfx/ClientStorm")
    if "plan.activationFrame(" not in view or "plan.active(" in view:
        errors.append("豪雷和雷光的激活快照应从咏唱帧继续成形，不能直接切到整朵云")
    if ("view.state.frame(view.plan,view.clock.elapsed(partial),age,view.handoff)" not in storm
            or "view.handoff=view.clock.elapsed(partial)" not in storm or "view.clock.tick(" not in storm
            or "view.frame.rainRadius(" not in storm or "view.state.cloud(" in storm
            or "view.state.frame(view.plan,view.clock.elapsed(0),age,view.handoff)" not in storm):
        errors.append("云体、凝雨和雷光电火花应共用含收包延迟的连续形成过程")
    return errors


def check_stone_cannon(source: Path, assets: Path, data: Path) -> list[str]:
    errors = []
    name = "earth_stone_cannon"
    spell_id = f"{MOD_ID}:{name}"
    try:
        if json.loads((data / f"spell/{name}.json").read_text(encoding="utf-8")) != dict(
                id=spell_id, name=f"spell.{MOD_ID}.{name}", school="earth", rank="intermediate", mana=12,
                chant_ticks=160, recovery_ticks=10, activation="chant", effect=spell_id):
            errors.append("岩炮弹须绑定同名效果，中级土术 12 魔力、160 刻咏唱、10 刻冷却")
        lines = json.loads((assets / f"chant/{name}.json").read_text(encoding="utf-8"))
        en = " ".join(line[k] for line in lines for k in ("lead", "stress", "tail") if line[k])
        if (en != "Answer my call, God of Obscurities, and shatter my enemy! Stone Cannon!"
                or "".join(line["zh"] for line in lines) != "回应我的呼唤，幽冥之神，粉碎我的敌人。岩炮弹！"):
            errors.append("岩炮弹双语咒文须逐字匹配《魔术设定》")
        for locale, title, pierce, stop in (("zh_cn", "岩炮弹", "穿", "墙"),
                                             ("en_us", "Stone Cannon", "pierce", "wall")):
            lang = json.loads((assets / f"lang/{locale}.json").read_text(encoding="utf-8"))
            hint = lang.get(f"ui.{MOD_ID}.stone_cannon_hint", "")
            if (any(lang.get(f"{kind}.{MOD_ID}.{name}") != title for kind in ("spell", "entity"))
                    or pierce not in hint or stop not in hint):
                errors.append(f"{locale} 岩炮弹名称或贯穿、遇墙说明有误")
        for folder, size in (("gui/magic", 96), ("entity", 32)):
            image = (assets / f"textures/{folder}/{name}.png").read_bytes()
            if image[16:24] != size.to_bytes(4, "big") * 2:
                errors.append(f"岩炮弹 {folder} 尺寸应为 {size}×{size}")
        routes = {
            "client/ui/BookEffects": ["caseSpell.STONE_CANNON->List.of(pierce(StoneCannon.DAMAGE,StoneCannon.RANGE),"
                                      "projectile(StoneCannon.RADIUS,StoneCannon.SPEED))"],
            "client/ui/PaperScreen": ['CANNON_ART=art("earth_stone_cannon")', "caseSpell.STONE_CANNON->CANNON_ART;"],
            "client/vfx/StoneCannonRenderer": [
                "registerEntityRenderer(ModEntities.STONE_CANNON.get(),StoneCannonRenderer::new)",
                "ClientChant.stoneCannon(player)", "FirstPersonCastEffects.projectedWorldPalm(event,partial)",
                "CastAnchor.hand(", "ClientWater.budget("],
            "magic/runtime/StoneCannonEntity": [
                "super.writeSpawnData(buf)", "super.readSpawnData(buf)", "buf.writeVec3(direction)",
                "direction=buf.readVec3()", "t<stop&&struck.add(target.getUUID())"],
        }
        for path, tokens in routes.items():
            body = re.sub(r"\s+", "", (source / f"{path}.java").read_text(encoding="utf-8"))
            for token in tokens:
                if token not in body:
                    errors.append(f"岩炮弹 {path} 缺少 {token}")
    except (OSError, ValueError, TypeError, KeyError) as exc:
        errors.append(f"岩炮弹资源或接线缺失 {exc}")
    return errors


def check_pillar(source: Path, assets: Path, data: Path) -> list[str]:
    errors = []
    spell_id = f"{MOD_ID}:earth_pillar"
    try:
        spell = json.loads((data / "spell/earth_pillar.json").read_text(encoding="utf-8"))
        if spell != dict(id=spell_id, name=f"spell.{MOD_ID}.earth_pillar", school="earth", rank="intermediate",
                         mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=spell_id):
            errors.append("土落弹应为土中级，耗魔 12、咏唱 160、冷却 10 tick，效果同名")
        lines = json.loads((assets / "chant/earth_pillar.json").read_text(encoding="utf-8"))
        if ([line["zh"] for line in lines] != ["大地的碎片啊，聚于天际。", "化作巨岩，坠落吧。", "土落弹！"]
                or lines[-1]["stress"] != "Earth Pillar!"):
            errors.append("土落弹三段补写咏文或结尾术名不符")
        for folder, size in (("gui/magic", 96), ("entity", 64)):
            png = (assets / f"textures/{folder}/earth_pillar.png").read_bytes()
            if png[:8] != bytes.fromhex("89504e470d0a1a0a") or png[16:24] != size.to_bytes(4, "big") * 2:
                errors.append(f"土落弹 {folder} 贴图应为 {size}×{size} PNG")
    except (OSError, ValueError, TypeError, IndexError, KeyError) as exc:
        errors.append(f"土落弹资源缺失或无效 {exc}")

    for path, tokens in {
        "magic/runtime/SpellEffects": ["register(Spell.PILLAR,EarthPillarEntity::launch)"],
        "registry/ModEntities": ['TYPES.register("earth_pillar",', "EarthPillarEntity::new"],
        "client/ClientChant": ["ResourceLocation.parse(Spell.PILLAR)"],
        "client/ui/PaperScreen": ['PILLAR_ART=art("earth_pillar")', 'caseSpell.PILLAR->PILLAR_ART;'],
        "client/vfx/EarthPillarRenderer": ["registerEntityRenderer(ModEntities.EARTH_PILLAR.get(),EarthPillarRenderer::new)",
                                           "gather(pose,buffers,stone,lit,seed,age)", "StormRenderTypes.SHEET.apply(POWDER)"],
        "magic/runtime/EarthPillarEntity": ["getCollisionShape(level,pos,context)", "distance<block",
                                             "struck.add(mob.getUUID())", "PillarPlan.DAMAGE"],
    }.items():
        file = source / (path + ".java")
        code = file.read_text(encoding="utf-8") if file.exists() else ""
        code = JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], code)
        compact = re.sub(r"\s+", "", code)
        if path == "client/vfx/EarthPillarRenderer":
            # The impact wave is intentional. Only the pre-impact branch must be free of rings.
            before = compact.partition("if(rock.impactAge()<0){")[2].partition("}else{")[0]
            if re.search(r"\b(?:ring|impactRing)\(", before):
                errors.append("土落弹撞击前不应绘制瞄准环或聚合环")
        for token in tokens:
            if token not in compact:
                errors.append(f"土落弹 {path} 缺少 {token}")
    return errors


def check_lance_geometry(source: Path) -> list[str]:
    """Keep Earth Lance a rectangular prism instead of allowing a pointed outline back in."""
    path = source / "magic/core/earth/LancePlan.java"
    text = path.read_text(encoding="utf-8") if path.is_file() else ""
    code = re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], text))
    errors = []
    required = (
        "publicstaticfinalintHEIGHT=4",
        "for(intx=-1;x<=1;x++){",
        "for(intz=-1;z<=1;z++){",
        "columns.add(newColumn(x,z,0,HEIGHT,0,false));",
    )
    missing = [token for token in required if token not in code]
    if missing:
        errors.append(f"土枪必须由九列同高的 3×3×4 长方体组成，缺少 {missing}")
    if ("switch(Math.abs(x)+Math.abs(z))" in code or "Math.abs(x)+Math.abs(z)" in code
            or re.search(r"inttop=", code)):
        errors.append("土枪列高不能按中心、肩和角分级，否则会重新形成尖顶")
    return errors


def check_earth_placement(source: Path) -> list[str]:
    """在启动独立服前拦截逐列支撑、整砦拒绝和漏跳占用格三种回退。"""
    def runtime(name: str) -> str:
        path = source / "magic/runtime" / f"{name}.java"
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", text))

    errors = []
    lance = runtime("EarthLance")
    if ("hasSupport|=level.getBlockState(below).isFaceSturdy(level,below,Direction.UP)" not in lance
            or "returnhasSupport;" not in lance):
        errors.append("土枪应由底面任一格的坚固顶面支撑")
    fortress = runtime("EarthFortress")
    if ("clear(caster,rise)&&EarthPlacement.place(caster,rise)" not in fortress
            or "!EarthPlacement.open(level.getBlockState(pos))" in fortress):
        errors.append("土砦不能因单个方块占用而拒绝整座落块")
    placement = runtime("EarthPlacement")
    skip = "if(!rise.lance()&&(!open(level.getBlockState(pos))||level.getBlockEntity(pos)!=null))continue;"
    if skip not in placement.partition("level.setBlock(")[0] or "level.setBlock(" not in placement:
        errors.append("土砦必须在写入前跳过已占用格和方块实体，土枪仍需完整落块")
    return errors


def check_lance_text(locale: str, translations: dict) -> list[str]:
    # 只拦截旧连段提示，允许修改单次施法的具体措辞。
    hint = translations.get(f"ui.{MOD_ID}.lance_hint", "")
    cost = translations.get(f"ui.{MOD_ID}.lance_cost", translations.get(f"ui.{MOD_ID}.mana", ""))
    if (re.search(r"土柱连续升高|to\s+keep\s+lifting\b", str(hint), re.I)
            or re.search(r"每段\s*%s|per\s+2×2×2\s+section\b", str(cost), re.I)):
        return [f"{locale} 土枪提示仍指引长按连段或按段扣魔，应为每次按键只升起一段"]
    return []


DESCRIPTION_HINTS = {
    "WATERFALL": "waterfall_hint",
    "ROCK_BULLET": "rock_bullet_hint",
    "WATER_ARROW": "water_arrow_hint", "WATER_SHIELD": "water_shield_hint", "ICE_SMASH": "ice_smash_hint",
    "ICE_BLADE": "ice_blade_hint", "WATER": "water_hint", "STORM": "storm_hint",
    "LIGHTNING": "lightning_hint", "SQUALL": "squall_hint",
    "SONIC_BLAST": "sonic_hint",
    "WATER_CANNON": "water_cannon_hint", "ICICLE_BREAK": "icicle_hint", "ICICLE_EDGE": "edge_hint",
    "ICICLE_FIELD": "field_hint", "ABSOLUTE_ZERO": "absolute_zero_hint", "BLIZZARD": "blizzard_hint",
    "DEEP_MIST": "mist_hint", "FLOOD": "flood_hint", "BURNING_PLACE": "burning_hint",
    "ICE_FORTRESS": "ice_fortress_hint", "ICE_LANCE": "ice_lance_hint", "ICE_PILLAR": "ice_pillar_hint",
    "WATER_SPLASH": "splash_hint",
    "STONE_CANNON": "stone_cannon_hint",
    "PILLAR": "pillar_hint", "LANCE": "lance_hint", "FORTRESS": "earth_hint", "EX_FLAME": "ex_flame_hint",
    "SONIC_BOOM": "sonic_boom_hint",
    "WIND_BLAST": "wind_blast_hint",
    "EXODUS": "exodus_hint", "FLAME_SLICE": "flame_slice_hint", "HEAT_HAND": "heat_hand_hint", "FLAMETHROWER": "flamethrower_hint",
    "TORNADO": "tornado_hint", "SANDSTORM": "sandstorm_hint",
    "HEALING": "healing_hint", "EX_HEALING": "ex_healing_hint", "FIREBALL": "fireball_hint",
    "HEDGEHOG": "hedgehog_hint", "CONFINEMENT": "confinement_hint", "PHYSICAL_SHIELD": "physical_shield_hint",
}


def check_description_text(locale: str, translations: dict) -> list[str]:
    errors = []
    fields = (("介绍：%s", "魔力：%s 点", "咏唱：%s 秒", "冷却：%s 秒") if locale == "zh_cn"
              else ("Intro: %s", "Mana: %s", "Chant: %s s", "Cooldown: %s s"))
    for field, template in zip(("intro", "mana", "duration", "recovery"), fields):
        if translations.get(f"ui.{MOD_ID}.{field}") != template:
            errors.append(f"{locale} 书页与 K 面板 {field} 应为 {template}")
    hints = set()
    for spell, key in DESCRIPTION_HINTS.items():
        hint = translations.get(f"ui.{MOD_ID}.{key}", "")
        slots = 2 if spell in ("FORTRESS", "FIREBALL", "HEALING", "EX_HEALING", "TORNADO") else 1
        if (not isinstance(hint, str) or hint.count("%s") != slots or hint.count("%") != slots
                or not re.fullmatch(r"[^。.!?！？\n]+[。.!?！？]", hint)):
            errors.append(f"{locale} {key} 应为一句介绍，含 {slots} 个按键占位符")
        elif hint in hints or hint == translations.get(f"ui.{MOD_ID}.hold_hint"):
            errors.append(f"{locale} {key} 缺少该术专属介绍")
        else:
            hints.add(hint)
    if locale == "zh_cn" and "24秒" not in translations.get(f"ui.{MOD_ID}.waterfall_hint", ""):
        errors.append("水瀑中文介绍的 24秒 不得在 K 或书页拆行")
    # Measure the text after the key. For this hint the 390-wide book fits 16 full-width
    # glyphs, the 320-wide K panel fits 17, the wide book 22, and the 390 K / 320 book 23.
    if locale == "zh_cn":
        # The 640-wide textbook wraps after 22 full-width glyphs. Digits are 6 px, CJK 9 px.
        zero = translations.get(f"ui.{MOD_ID}.absolute_zero_hint", "").partition("%s")[2].strip()
        if re.fullmatch(r"[一-鿿，、。0-9]+", zero):
            widths = [6 if ch.isdigit() else 9 for ch in zero]
            if sum(widths[:-2]) <= 22 * 9 < sum(widths):
                errors.append("绝对零度中文 640 宽书页会留下孤字或句号")
            if any(ch in "，、。" and sum(widths[:i]) <= 17 * 9 < sum(widths[:i + 1])
                   for i, ch in enumerate(zero)):
                errors.append("绝对零度中文 320 宽 K 面板会把标点挤到行首")
        arrow = translations.get(f"ui.{MOD_ID}.water_arrow_hint", "").partition("%s")[2].strip()
        if re.fullmatch(r"[一-鿿，、。]+", arrow):
            for surface, width in (("K 面板 320", 17), ("书页 390", 16), ("书页 640", 22), ("书页 320", 23)):
                tail = arrow[(len(arrow) - 1) // width * width:]
                if len(tail) <= 2 or any(arrow[i] in "，、。" for i in range(width, len(arrow), width)):
                    errors.append(f"水矢中文{surface} 可能出现孤字或标点，末行「{tail}」")
        suffix = translations.get(f"ui.{MOD_ID}.heat_hand_hint", "").partition("%s")[2].strip()
        if re.fullmatch(r"[一-鿿，、。]+", suffix) and any(
                len(suffix) % width in (1, 2) or any(c in "，、。" for c in suffix[width::width])
                for width in (16, 17, 22, 23)):
            errors.append("灼热手中文 K 面板或书页可能遗留孤字或标点，请检查改键后的换行")
        # Measured with R and F8 in the real client. Catch a lone last glyph and a comma at line start.
        rock = str(translations.get(f"ui.{MOD_ID}.rock_bullet_hint", "")).partition("%s")[2].strip()
        if re.fullmatch(r"[一-鿿，、。]+", rock):
            for surface, width in (("书页 390", 16), ("K 面板 320", 17), ("书页 640", 22)):
                if len(rock) % width == 1 or any(rock[i] in "，、。" for i in range(width, len(rock), width)):
                    errors.append(f"石弹中文{surface} 宽有孤字或行首标点")
        lance = str(translations.get(f"ui.{MOD_ID}.ice_lance_hint", "")).partition("%s")[2].strip()
        if re.fullmatch(r"[一-鿿，、。]+", lance):
            for width, where in ((16, "390 书页"), (17, "320 K 面板"), (22, "640 书页"), (23, "390 K 面板及 320 书页")):
                if len(lance) % width in (1, 2) or any(mark in "，、。" for mark in lance[width::width]):
                    errors.append(f"冰枪中文{where}可能留下孤字或标点")
        # The longer combo text wraps after the key. Measured at 640 (22/30), 390
        # (16/24) and 320 (24/17) in the book and K panel, both R and F8.
        for key, name in (("splash_hint", "水蒸"), ("edge_hint", "冰霜刃")):
            suffix = translations.get(f"ui.{MOD_ID}.{key}", "").partition("%s")[2].strip()
            if re.fullmatch(r"[一-鿿，、。]+", suffix):
                for width in (16, 17, 22, 23, 24, 30):
                    if len(suffix) % width in (1, 2) or any(c in "，、。" for c in suffix[width::width]):
                        errors.append(f"{name}中文介绍在每行 {width} 字时有孤字或行首标点")
        # On the 320-wide K panel 17 CJK glyphs fit after the key moves to its own line.
        icicles = translations.get(f"ui.{MOD_ID}.icicle_hint", "").partition("%s")[2].strip()
        if re.fullmatch(r"[一-鿿，、。]+", icicles) and len(icicles) % 17 in (1, 2):
            errors.append("冰霜击中文 K 面板 320 宽可能留下孤字或标点")
    # These descriptions are shared by the catalog and the book. Older versions
    # have valid key slots but omit what happens on partial support or obstruction.
    if locale == "zh_cn":
        support = r"(?:一|1)格.*坚固顶面"
        skip = r"(?:跳过|绕过|避开).*(?:占用|已有)"
    else:
        support = r"\b(?:one|1) sturdy top face\b"
        skip = r"\b(?:around|skip\w*) (?:existing blocks|occupied spaces)\b"
    if not re.search(support, str(translations.get(f"ui.{MOD_ID}.lance_hint", "")), re.I):
        errors.append(f"{locale} 土枪的书页与 K 面板须说明一格坚固顶面即可支撑")
    if not re.search(skip, str(translations.get(f"ui.{MOD_ID}.earth_hint", "")), re.I):
        errors.append(f"{locale} 土砦的书页与 K 面板须说明跳过占用格")
    # Both pages use the rebindable hint. Catch the former close-range text even when the key is valid.
    blade = str(translations.get(f"ui.{MOD_ID}.flame_slice_hint", ""))
    passage = (r"准星.*\b24\s*格.*非整块.*(?<!\d)1×1\s*洞口" if locale == "zh_cn"
               else r"\b24 blocks\b.*\bcrosshair\b.*\bpartial blocks\b.*\b1×1 openings\b")
    if not re.search(passage, blade, re.I):
        errors.append(f"{locale} 火断介绍须保留准星方向、24 格、非整块和 1×1 洞口")
    # Lightning has its own post-strike fade. The archived king-rank timer is not a player hint.
    fade = r"(?<![\d.])(?:3|三)\s*秒" if locale == "zh_cn" else r"(?<![\d.])3\s*s(?:econds?)?\b"
    if not re.search(fade, str(translations.get(f"ui.{MOD_ID}.lightning_hint", "")), re.I):
        errors.append(f"{locale} 雷光的书页与 K 面板须注明雷后 3 秒退场")
    return errors


def check_description_sources(panel: str, primer: str, paper: str, ui: str) -> list[str]:
    """快速拦截单边漏接、按键遗漏和误用熟练度时长。实测文字与换行由 dev/panel 覆盖。"""
    def compact(java: str) -> str:
        uncommented = JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], java)
        return re.sub(r"\s+", "", uncommented)

    errors = []
    for name, screen in (("K 面板", panel), ("教科书", primer)):
        code = compact(screen)
        if "spellArt(entry.id())" not in code:
            errors.append(f"{name} 缩略图入口缺失")
        if code.count("description(g,entry,") != 1:
            errors.append(f"{name} 未使用统一四项法术描述")
    paper, ui = compact(paper), compact(ui)
    if "full=ChantMode.FULL.timing(entry.rank())" not in paper:
        errors.append("法术描述未按术阶取完整咏唱和冷却")
    fields = ("MagicUi.introduction(entry)", "wrap(g,intro,", 'text("mana",entry.mana())',
              'text("duration",seconds(full.chantTicks()))', 'text("recovery",seconds(full.recoveryTicks()))')
    positions = [paper.find(field) for field in fields]
    if -1 in positions or positions != sorted(positions):
        errors.append("统一描述应依次显示介绍、单次魔力、完整咏唱、完整冷却，不得使用熟练度自动档时间")
    if f'chant=Component.keybind("key.{MOD_ID}.chant")' not in ui or 'text("intro",hint)' not in ui:
        errors.append("统一介绍未使用介绍标签或可重绑的咏唱键")
    for spell, key in DESCRIPTION_HINTS.items():
        mode = f'Component.keybind("key.{MOD_ID}.fortress_mode"),' if spell in ("FORTRESS", "FIREBALL", "HEALING", "EX_HEALING", "TORNADO") else ""
        if f'caseSpell.{spell}->text("{key}",{mode}chant)' not in ui:
            errors.append(f"{spell} 的介绍未接入 {key} 和对应按键")
    return errors


def check_mist_lifetime(root: Path) -> list[str]:
    """Compare the current rules table with the server lifetime."""
    try:
        rules = (root / "RULES.md").read_text(encoding="utf-8")
        core = (root / "src/main/java" / PKG / "magic/core/DeepMist.java").read_text(encoding="utf-8")
    except OSError as exc:
        return [f"无法核对浓雾现行时长 {exc}"]
    durations = re.findall(r"^\|\s*`water_deep_mist`[^\n]*?持续\s*(\d+(?:\.\d+)?)\s*秒", rules, re.M)
    ticks = re.search(r"\bLIFETIME\s*=\s*(\d+)\s*;", JAVA_NON_CODE.sub("", core))
    if len(durations) != 1 or not ticks:
        return ["无法唯一定位 RULES.md 正式法术基线中的浓雾时长或 DeepMist.LIFETIME"]
    if float(durations[0]) * 20 != int(ticks[1]):
        return [f"浓雾现行时长不符，RULES.md 写 {durations[0]} 秒，DeepMist.LIFETIME 为 {ticks[1]} tick"]
    return []


def check_deep_mist_hostile_detection(root: Path, source: Path) -> list[str]:
    """Guard the server-side Deep Mist stealth path before a runtime handoff.

    The GameTest proves the behavior in NeoForge, while this fast contract
    catches a partial merge that keeps the lifetime or client packet but drops
    one of the server event and stale-target paths.
    """
    runtime_path = source / "magic/runtime/DeepMistField.java"
    test_path = root / "src/gameTest/java/com/azhi/mushoku/magic/runtime/DeepMistGameTests.java"
    if not runtime_path.is_file():
        return ["DeepMistField.java 缺失，无法检查雾内敌对生物索敌限制"]
    runtime = runtime_path.read_text(encoding="utf-8")
    test = test_path.read_text(encoding="utf-8") if test_path.is_file() else ""

    def compact(text: str) -> str:
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], text))

    code = compact(runtime)
    game_test = compact(test)
    required_runtime = {
        "LivingVisibilityEvent": "缺少可见性事件路径",
        "LivingChangeTargetEvent": "缺少换目标事件路径",
        "instanceofEnemy": "未限制为 Enemy 敌对生物",
        "DETECTION_DISTANCE=1.0": "索敌距离常量不是 1 格",
        "distanceToSqr(player)>DETECTION_DISTANCE*DETECTION_DISTANCE": "缺少 1 格距离判定",
        "getEntitiesOfClass(Mob.class": "缺少逐 tick 的既有目标扫描",
        "hostile.setTarget(null)": "缺少逐 tick 清除远距离目标",
        "clearDistantTargets(level,views)": "LevelTick 未调用既有目标清理",
    }
    errors = [f"Deep Mist 服务端索敌契约 {message}" for token, message in required_runtime.items()
              if token not in code]
    required_test = {
        "hostileMobInMistOnlyDetectsPlayersWithinOneBlock": "缺少一格索敌 GameTest",
        "DeepMistField.visibility(farVisibility)": "GameTest 未验证远距离可见性",
        "DeepMistField.visibility(nearVisibility)": "GameTest 未验证一格内可见性",
        "getVisibilityModifier()==0": "GameTest 未断言远距离不可见",
        "getVisibilityModifier()==1": "GameTest 未断言近距离可见",
    }
    errors.extend(f"Deep Mist 索敌 GameTest {message}" for token, message in required_test.items()
                  if token not in game_test)
    return errors


FULL_RANK_NAMES = {
    "初级": "BEGINNER", "中级": "INTERMEDIATE", "上级": "ADVANCED",
    "圣级": "SAINT", "王级": "KING", "帝级": "EMPEROR", "神级": "GOD",
}
# Preserve the original migration table separately from the live catalog.
MIGRATION_SPELLS = (
    "water_waterball", "water_deep_mist", "water_blizzard_storm",
    "water_cumulonimbus", "water_lightning", "fire_burning_place", "fire_ex_flame",
    "fire_exodus_flame", "fire_flame_slice", "fire_fireball", "barrier_confinement_barrier",
    "earth_lance", "earth_pillar", "earth_fortress", "earth_hedgehog",
)
FORMAL_DESCRIPTION_SPELLS = MIGRATION_SPELLS + (
    "barrier_physical_shield",
    "earth_stone_cannon",
    "earth_sandstorm",
    "fire_flamethrower",
    "fire_heat_hand",
    "healing_healing", "healing_ex_healing",
    "water_flood_flush",
    "water_water_shield",
    "water_waterfall",
    "water_ice_smash",
    "water_ice_lance",
    "water_water_arrow",
    "water_icicle_break",
    "water_water_cannon",
    "wind_sonic_boom",
    "wind_wind_blast",
    "wind_sonic_blast",
    "wind_tornado",
    "earth_rock_bullet",
    "water_ice_pillar",
    "water_icicle_edge",
    "water_absolute_zero",
    "water_icicle_field",
    "water_ice_blade",
    "water_ice_fortress",
    "water_squall",
    "water_splash",
)


def check_squall(root: Path) -> list[str]:
    """Check both resource tracks, live registration and per-cloud switches before launching."""
    errors = []
    assets = root / "src/main/resources/assets" / MOD_ID
    src = root / "src/main/java" / PKG
    try:
        definition = root / f"src/main/resources/data/{MOD_ID}/spell/water_squall.json"
        key = f"{MOD_ID}:water_squall"
        if json.loads(definition.read_text(encoding="utf-8")) != dict(id=key, name=f"spell.{MOD_ID}.water_squall",
                school="water", rank="advanced", mana=25, chant_ticks=240, recovery_ticks=20, activation="chant", effect=key):
            errors.append("大雨应为水上级、25 魔、240/20 刻，绑定独立同名效果")
        # The client breaks at spaces. Keep the unit with 36 before the font-based
        # checks in -PsquallPages exercise both screens and catch orphaned glyphs.
        for lang, duration_word in (("zh_cn", "36秒"), ("en_us", "36-second")):
            labels = json.loads((assets / "lang" / f"{lang}.json").read_text(encoding="utf-8"))
            if duration_word not in labels[f"ui.{MOD_ID}.squall_hint"]:
                errors.append(f"大雨 {lang} 介绍的时长须连写 {duration_word}，防止数字与单位拆行")
        for folder, duration, count, zh, en in (
                ("", 240, 7, "游于天际的水之精灵啊，听从我的呼唤，聚四方之云，化作万千雨滴，浸透干渴的大地。大雨！",
                 "Spirits of water who roam the skies, heed my call. Gather the clouds from every horizon. "
                 "Fall in countless drops and drench the thirsty earth. Squall!"),
                ("shortened", 100, 3, "聚四方之云，浸透干渴的大地。大雨！",
                 "Gather the clouds from every horizon. Drench the thirsty earth. Squall!")):
            rows = json.loads((assets / "chant" / folder / "water_squall.json").read_text(encoding="utf-8"))
            validate_chant(rows, duration, count)
            if zh != "".join(row["zh"] for row in rows) or en != " ".join(
                    row[k] for row in rows for k in ("lead", "stress", "tail") if row[k]):
                errors.append(f"大雨 {duration} 刻项目原创咒文与确认稿不符")
        for item, edge in (("gui/magic/water_squall", 96), ("item/spell_book_water_squall", 64)):
            path = assets / f"textures/{item}.png"
            data = path.read_bytes()
            if data[16:24] != edge.to_bytes(4, "big") * 2 or any(
                    q != path and q.read_bytes() == data for q in path.parent.glob("*.png")):
                errors.append(f"大雨应有独立 {edge} 像素图 {item}")
        for path, parts in (
                ("client/ChantResources", ['"chant/shortened/"', "newChantWords(text,verse)"]),
                ("client/ClientChant", ["Set.of(STORM_EFFECT,LIGHTNING_EFFECT,ResourceLocation.parse(Spell.SQUALL))"]),
                ("client/ui/PaperScreen", ['SQUALL_ART=art("water_squall")', "caseSpell.SQUALL->SQUALL_ART;"]),
                ("magic/runtime/PlayerChants", ["CumulonimbusEntity.beginSquall(player,duration)"]),
                ("magic/runtime/StormView", ["SQUALL(StormParams.SQUALL)", "buf.writeEnum(kind)", "buf.readEnum(Kind.class)"]),
                ("magic/runtime/CumulonimbusEntity", ["aim(caster,StormParams.SQUALL)", "buf.writeEnum(kind)",
                    "buf.readEnum(StormView.Kind.class)", "!plan.at(age).isEmpty()", "SquallFire.extinguish("]),
                ("magic/runtime/StormRain", ["rain==Exposure.SQUALL", "living.clearFire()", "!living.isSpectator()"]),
                ("magic/runtime/SquallFire", ["getChunkNow(", "state.is(Blocks.FIRE)", "BlockEvent.BreakEvent(",
                    "caster.mayInteract(level,pos)", "Heightmap.Types.MOTION_BLOCKING"]),
                ("client/vfx/ClientStorm", ["snapshot.kind().params", "if(plan.params().rainOnly()||lightning!=null"]),
                ("client/vfx/StormRenderTypes", ['safeGetUniform("SquallRain")', 'safeGetUniform("Squall")',
                                                 'floatflash=intensity>0?'])):
            raw = (src / (path + ".java")).read_text(encoding="utf-8")
            body = re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], raw))
            for part in parts:
                if part not in body:
                    errors.append(f"大雨接线缺失 {path} {part}")
            if "setWeatherParameters(" in body or "setRaining(" in body:
                errors.append(f"大雨不可改写原版天气 {path}")
        probe = (root / "dev/squall/java/SquallCheck.java").read_text(encoding="utf-8")
        if "server(ServerTickEvent.Post event)" not in probe or "rain.ageTicks() != 0" not in probe:
            errors.append("大雨首刻记录必须在连接处理后的完整服务器刻末核对发动与扣魔")
        driver = (root / "dev/squall/check.gradle").read_text(encoding="utf-8")
        if not all(key in driver for key in ("doLast { verifyCapture(run) }", "dev/squall/verify_squall.py",
                                             "pixels.result.get().exitValue != 0", "Squall pixel check failed")):
            errors.append("大雨实机应回传当次判图失败")
        shader = assets / "shaders/core"
        for name, pattern in (("storm_weather.vsh", "min(lean, p.y - floorY)"),
                              ("cumulonimbus_cloud.fsh", "depth += SquallRain * edge")):
            if pattern not in (shader / name).read_text(encoding="utf-8"):
                errors.append(f"大雨缺少限高雨滴或局部远景雨幕 {name}")
    except (ValueError, KeyError, OSError, TypeError) as exc:
        errors.append(f"大雨资源或运行检查失败 {exc}")
    return errors


def check_tornado(root: Path) -> list[str]:
    """A working weather flag alone neither overrides dry biomes nor makes warm snow settle."""
    errors = []
    source = root / "src/main/java" / PKG
    resources = root / "src/main/resources"
    assets = resources / "assets" / MOD_ID

    def code(path):
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(
            lambda m: "" if m[0].startswith("/") else m[0], path.read_text(encoding="utf-8")))

    try:
        spell = json.loads((resources / "data" / MOD_ID / "spell/wind_tornado.json").read_text(encoding="utf-8"))
        key = f"{MOD_ID}:wind_tornado"
        if spell != dict(id=key, name=f"spell.{MOD_ID}.wind_tornado", school="wind", rank="saint",
                         mana=50, chant_ticks=400, recovery_ticks=60, activation="chant", effect=key):
            errors.append("龙卷须为风圣级，耗魔 50，完整咏唱 400、冷却 60 刻")
        for name, size in (("wind_tornado", (96, 96)), ("tornado_modes", (72, 36))):
            png = (assets / f"textures/gui/magic/{name}.png").read_bytes()
            if png[16:24] != struct.pack(">II", *size):
                errors.append(f"龙卷插画或四档图集尺寸有误 {name}")
        for loc, title in (("zh_cn", "龙卷"), ("en_us", "Tornado")):
            lang = json.loads((assets / f"lang/{loc}.json").read_text(encoding="utf-8"))
            modes = [lang.get(f"magic.{MOD_ID}.tornado_{m}") for m in ("rain", "clear", "thunder", "snow")]
            if lang.get(spell["name"]) != title or not all(modes) or len(set(modes)) != 4:
                errors.append(f"{loc} 龙卷术名或四档天候缺失")
        config = f"{MOD_ID}.tornado.mixins.json"
        hooks = json.loads((resources / config).read_text(encoding="utf-8"))
        client = json.loads((resources / f"{MOD_ID}.mixins.json").read_text(encoding="utf-8"))
        if (config not in (resources / MOD_METADATA).read_text(encoding="utf-8")
                or not {"TornadoLevelMixin", "TornadoSnowMixin", "TornadoPrecipitationMixin"} <= set(hooks["mixins"])
                or "TornadoRendererMixin" not in client["client"]):
            errors.append("龙卷须同时接入原版积雪、降水、湿身和客户端天气")
        weather = code(source / "magic/runtime/TornadoWeather.java")
        if ("if(!weather.view.active())weather.original=Weather.capture(level);" not in weather
                or "original.apply(level,view);" not in weather or 'getInt("ThunderTime")' not in weather):
            errors.append("龙卷覆盖或重载必须保留第一场之前的天气和独立雷暴计时")
        renderer = code(source / "client/mixin/TornadoRendererMixin.java")
        if "hasPrecipitation()Z" not in renderer or '"tickRain"' not in renderer or '"renderSnowAndRain"' not in renderer:
            errors.append("龙卷须在干区渲染降水并同步原版雨声")
        snow = code(source / "mixin/TornadoSnowMixin.java")
        if "caseSNOW->false;" not in snow or "warmEnoughToRain" not in snow:
            errors.append("暖区降雪须覆盖温度判定并保留原版积雪规则")
        for suffix in ("vsh", "fsh"):
            shader = code(assets / f"shaders/core/tornado.{suffix}")
            if "uniformvec4Wind;" not in shader or "uniformvec4Vortex;" not in shader:
                errors.append(f"龙卷 {suffix} 缺少四分量风柱参数")
            if suffix == "fsh" and ("texture(SceneDepth,uv).r" not in shader or "Opacity" not in shader):
                errors.append("龙卷风柱必须保留场景遮挡与渐隐")
        driver = (root / "dev/tornado/check.gradle").read_text(encoding="utf-8")
        if ("dev/tornado/verify_tornado.py" not in driver or "pixels.result.get().exitValue" not in driver
                or not (root / "dev/tornado/verify_tornado.py").is_file()):
            errors.append("龙卷实机驱动须执行判图并传递失败")
    except (KeyError, ValueError, OSError) as exc:
        errors.append(f"龙卷注册或资源不完整 {exc}")
    return errors


def check_sandstorm(root: Path) -> list[str]:
    errors = []
    src = root / "src/main/java" / PKG
    res = root / "src/main/resources"
    assets = res / "assets" / MOD_ID
    name = "earth_sandstorm"
    spell_id = f"{MOD_ID}:{name}"
    try:
        rules = (root / "RULES.md").read_text(encoding="utf-8").splitlines()
        shelf = next((row for row in rules if row.startswith("| 物品 / 物品标签 / 创造页 |")), "")
        earth = next((row for row in rules if row.startswith("| 土系法术 → 效果 |")), "")
        count = sum(1 for path in (res / "data" / MOD_ID / "spell").glob("earth_*.json"))
        if f"土 {count}、" not in shelf or "`earth_sandstorm`" not in earth:
            errors.append("沙暴须加入 RULES 正式土系注册清单并同步土书数量")
        spell = json.loads((res / "data" / MOD_ID / "spell" / f"{name}.json").read_text(encoding="utf-8"))
        if spell != dict(id=spell_id, name=f"spell.{MOD_ID}.{name}", school="earth", rank="saint",
                         mana=63, chant_ticks=400, recovery_ticks=60, activation="chant", effect=spell_id):
            errors.append("沙暴须为土圣级，63 魔力、400/60 tick，绑定同名效果")
        verse = json.loads((assets / f"chant/{name}.json").read_text(encoding="utf-8"))
        if verse[-1]["stress"] != "Sandstorm!" or verse[-1]["zh"] != "沙暴！":
            errors.append("沙暴咒文应以中英术名收尾")
        for loc, title, safety in (("zh_cn", "沙暴", "露天"), ("en_us", "Sandstorm", "in the open")):
            lang = json.loads((assets / f"lang/{loc}.json").read_text(encoding="utf-8"))
            if (lang.get(spell["name"]) != title or safety not in lang.get(f"ui.{MOD_ID}.sandstorm_hint", "")
                    or "48" not in lang.get(f"magic.{MOD_ID}.sandstorm_aim", "")):
                errors.append(f"{loc} 沙暴须显示正确术名、露天提示及 48 格瞄准反馈")
        art = (assets / "textures/gui/magic/earth_sandstorm.png").read_bytes()
        if art[16:24] != (96).to_bytes(4, "big") * 2:
            errors.append("沙暴的书页、面板和 HUD 插画必须为 96×96")
        for path, terms in {
            "client/ui/PaperScreen": ['SANDSTORM_ART=art("earth_sandstorm")', "caseSpell.SANDSTORM->SANDSTORM_ART;"],
            "client/vfx/ClientSandstorm": ["FIELDS.put(view.id(),view)", "Sandstorm.radius(age)", "view.expired(",
                    "FirstPersonCastEffects.projectedWorldPalm(", "CastAnchor.hand(", "ClientChant.sandstormProgress("],
            "magic/runtime/SandstormField": ["EarthTarget.acquire(caster,Sandstorm.RANGE)",
                    "Heightmap.Types.MOTION_BLOCKING,", "entity.hurt(", "mob.setTarget(null)",
                    "event.modifyVisibility(0)", "event.setNewAboutToBeSetTarget(null)"],
            "magic/runtime/EarthTarget": ["range+1e-7", "mob.getBoundingBox().clip(eye,limit)"],
        }.items():
            java = (src / (path + ".java")).read_text(encoding="utf-8")
            compact = re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], java))
            for term in terms:
                if term not in compact:
                    errors.append(f"沙暴接线缺失 {path} {term}")
            if path == "client/vfx/ClientSandstorm":
                if any(term in compact for term in ("WaterCanvas", ".drop(", ".line(", "debugQuads(", "addParticle(")):
                    errors.append("沙暴掌前不能恢复方片、线条或离散粒子")
                if (compact.count("clouds.add(newCloud(") != 2 or "volume(mc,eye,cloud)" not in compact
                        or 'safeGetUniform("StormShape").set((float)cloud.height(),spread,scale)' not in compact):
                    errors.append("沙暴掌前和场地须共用同一体积沙尘材质")
        program = assets / "shaders/core/sandstorm.json"
        spec = json.loads(program.read_text(encoding="utf-8"))
        shape = next((u for u in spec["uniforms"] if u["name"] == "StormShape"), {})
        # The name union across stages also accepts an old full-screen vertex pass.
        vertex = program.with_suffix(".vsh").read_text(encoding="utf-8")
        vertex = re.sub(r"\s+", "", JAVA_NON_CODE.sub("", vertex))
        if (any(spec.get(stage) != f"{MOD_ID}:sandstorm" for stage in ("vertex", "fragment"))
                or shape.get("type") != "float" or shape.get("count") != 3 or len(shape.get("values", [])) != 3
                or "uniformvec3StormShape;" not in vertex or "uniformvec4StormCenter;" not in vertex
                or "if(StormShape.z>1.0)" not in vertex or "gl_Position=vec4(corner," not in vertex
                or "uv=corner*" not in vertex or "corner*=max(" not in vertex):
            errors.append("沙暴顶点阶段须绑定三分量 StormShape 并按掌前范围裁剪投影与采样坐标")
        shader = program.with_suffix(".fsh").read_text(encoding="utf-8")
        shader = re.sub(r"\s+", "", JAVA_NON_CODE.sub("", shader))
        if "floatstreak=" in shader or "drift(total," in shader or "plane+=sign(ray.z)" in shader:
            errors.append("沙暴体积着色器不得恢复带状或晶格线条")
        if any(term in shader for term in ("grains(", "floatfleck=", "length(offset)")):
            errors.append("沙暴内外禁止叠加圆点飞砂")
        if ("uniformvec3StormShape;" not in shader or "p*=StormShape.z;" not in shader
                or "density*StormShape.z" not in shader or "vec4dust=sand(" not in shader
                or "texture(SceneDepth,uv).r" not in shader):
            errors.append("沙暴材质须按体积比例采样流动沙尘和光学厚度，保留场景深度遮挡")
        driver = (root / "dev/sandstorm/check.gradle").read_text(encoding="utf-8")
        if ("dev/sandstorm/verify_sandstorm.py" not in driver or "pixels.result.get().exitValue" not in driver
                or 'throw new GradleException("Sandstorm pixel check failed' not in driver):
            errors.append("沙暴实机须自动检查画面并把失败传给 runClient")
    except (OSError, KeyError, IndexError, ValueError, TypeError) as exc:
        errors.append(f"沙暴资源或注册缺失 {exc}")
    return errors


def check_ice_fortress(root: Path) -> list[str]:
    """Protect the actual placement, replacement and expiry paths before launching either JVM."""
    errors = []
    src = root / "src/main/java" / PKG
    assets = root / f"src/main/resources/assets/{MOD_ID}"
    key = "water_ice_fortress"

    def code(path):
        raw = path.read_text(encoding="utf-8")
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], raw))

    try:
        data = json.loads((root / f"src/main/resources/data/{MOD_ID}/spell/{key}.json").read_text(encoding="utf-8"))
        if data != dict(id=f"{MOD_ID}:{key}", name=f"spell.{MOD_ID}.{key}", school="water", rank="intermediate",
                        mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=f"{MOD_ID}:{key}"):
            errors.append("冰砦须为水中级 12 魔、160/10 tick、同名咏唱效果")
        for locale, name, words in (("zh_cn", "冰砦", ("冰墙", "掩体", "已有方块或实体")),
                                    ("en_us", "Ice Fortress", ("ice wall", "cover", "occupied"))):
            lang = json.loads((assets / f"lang/{locale}.json").read_text(encoding="utf-8"))
            intro = lang.get(f"ui.{MOD_ID}.ice_fortress_hint", "")
            if lang.get(f"spell.{MOD_ID}.{key}") != name or not all(term in intro for term in words):
                errors.append(f"{locale} 冰砦须说明掩体和占位留空")
        cast = code(src / "magic/runtime/IceFortressCast.java")
        storage = code(src / "magic/runtime/IceFortressData.java")
        hook = code(src / "mixin/TreeBlockMixin.java")
        if ("IceFortress.column(caster.getYRot(),x)" not in cast or "caster.getBoundingBox().intersects(cell)" not in cast
                or "level.getEntities(caster,cell," not in cast or "!state.isAir()" not in cast):
            errors.append("冰砦须按水平偏航逐格避开已有方块、施法者本人及其他实体")
        if ("level.hasChunksAt(Math.min(from.getX(),to.getX()),Math.min(from.getZ(),to.getZ()),"
                "Math.max(from.getX(),to.getX()),Math.max(from.getZ(),to.getZ()))" not in cast):
            errors.append("冰砦沿射线核对有序水平区块，俯视不能因远端低于世界下限而拒绝脚下目标")
        if ("BlockPlacement.commit(caster," not in cast or "Blocks.ICE.defaultBlockState()" not in cast
                or any(token in cast + storage for token in ("FIELD_ICE", "FieldFreeze", "FieldIceData", ".hurt("))):
            errors.append("冰砦仅放置有碰撞的普通冰，禁止套用领域冰、定身或冻伤")
        if ("previous.is(Blocks.ICE)" not in hook or "IceFortressData.removed(level,pos)" not in hook
                or "BlockEvent.BreakEvent" in storage):
            errors.append("冰砦须在区块实际换掉冰后撤销归属，避免无邻居通知的补冰被误删或否决挖掘漏清")
        if ("level.getGameTime()+IceFortress.DURATION" not in cast
                or "IceFortressData.get(level).add(UUID.randomUUID(),until,positions)" not in cast
                or not all(item in storage for item in ('"_ice_fortresses"', 'getLong("Until")', 'putLong("Until",lease.until)',
                    "tick(LevelTickEvent.Postevent)", "lease.until>now", "List.copyOf(lease.blocks)",
                    "level.hasChunkAt(pos)", "level.getBlockState(pos).is(Blocks.ICE)"))):
            errors.append("冰砦独立存档和到期清理必须避开未载入区块与已替换方块，按快照处理同步回调")
        effects = code(src / "client/ui/BookEffects.java").partition("caseSpell.ICE_FORTRESS->")[2].split("caseSpell.", 1)[0]
        if re.findall(r"IceFortress\.(\w+)", effects) != ["WIDTH", "HEIGHT", "THICKNESS", "RANGE", "DURATION"]:
            errors.append("冰砦悬停须读取实际宽、高、厚、射程和时长")
        dev = root / "dev/ice-fortress"
        probe = code(dev / "java/IceFortressCheck.java")
        launch = (dev / "check.gradle").read_text(encoding="utf-8")
        if ("IceFortressBloom::register" not in code(src / "Mushoku.java")
                or "IceFortressBloom.send(level,target,side,tops)" not in cast
                or "IceCrystal.draw(" not in code(src / "client/vfx/ClientIceFortress.java")
                or "check(Spell.ICE_FORTRESS,null,1,160)" not in code(root / "dev/panel/java/PanelChants.java")
                or "Map.entry(Spell.ICE_FORTRESS,10)" not in code(root / "dev/panel/java/PanelCheckBar.java")):
            errors.append("冰砦咏文、HUD 冷却和冰晶生长接线不完整")
        if not all(x in probe for x in ("EntityType.ARROW.create", "ModEntities.WATER_BALL.get().create",
                "WaterImpact.Hit", "settled>=20", "now-later==480", "event.getPartialTick()")) or not all(
                x in launch for x in ("build/iceFortressCheck", "runs/iceFortressCheck", "dev/ice-fortress/verify.py",
                                      "check.waitFor() != 0")):
            errors.append("冰砦实机须检查箭、水弹、两墙到期和刷新后画面，并把判图失败传回 Gradle")
    except (OSError, ValueError) as exc:
        errors.append(f"无法检查冰砦 {exc}")
    return errors


def check_water_splash(root: Path) -> list[str]:
    """Keep the short cast, combo routes and actual-client fixtures in step."""
    errors = []
    src = root / "src/main/java" / PKG
    assets = root / "src/main/resources/assets" / MOD_ID

    def code(path):
        return "".join(JAVA_NON_CODE.sub(" ", path.read_text(encoding="utf-8")).split())

    try:
        key = f"{MOD_ID}:water_splash"
        data = json.loads((root / f"src/main/resources/data/{MOD_ID}/spell/water_splash.json").read_text("utf-8"))
        if data != dict(id=key, name=f"spell.{MOD_ID}.water_splash", school="water", rank="intermediate",
                        mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=key):
            errors.append("水蒸应为水中级，12 魔、160/10 刻、同名效果")
        art = (assets / "textures/gui/magic/water_splash.png").read_bytes()
        if art[16:24] != (96).to_bytes(4, "big") * 2:
            errors.append("水蒸插图须为 96×96")
        effects = (src / "client/ui/BookEffects.java").read_text("utf-8")
        detail = "".join(effects.split()).partition("caseSpell.WATER_SPLASH->")[2].partition(";")[0]
        if not all(token in detail for token in ('blocks("range",WaterSplash.RANGE)', 'blocks("radius",WaterSplash.RADIUS)',
                'time("water_film",WaterSplash.DURATION)', 'time("wet_freeze",WaterSplash.FREEZE)')):
            errors.append("水蒸悬停须区分射程、半径、水膜时长和冰术定身时长")
        for owner in ("IceSmashEntity", "IcicleEdgeEntity"):
            route = code(src / f"magic/runtime/{owner}.java")
            if not re.search(r"target[.]hurt[(][^;]+[)][)]WaterFilm[.]freezeWet[(]target[)];", route):
                errors.append(f"{owner} 应仅在伤害被接受后触发水膜定身")
        if "WaterFilm::wet" not in code(src / "magic/runtime/IcicleFieldCast.java"):
            errors.append("冰结领域缺少水膜优先冻结入口")
        # A normal NeoForge FakePlayer always denies PvP, so the positive sample would
        # silently exercise only the no-hit branch. Keep the denial as a separate control.
        probe = code(root / "dev/splash/java/SplashCheck.java")
        if not all(part in probe for part in ("booleancanHarmPlayer(Playertarget){returntarget==p;}",
                "other.canHarmPlayer(p)&&IceSmashEntity.launch(other)", "&&denied&&permitted&&sawBind&&released")):
            errors.append("水蒸实机缺少允许攻击本机玩家的测试施法者或拒绝对照")
        tests = code(root / "src/gameTest/java" / PKG / "magic/runtime/WaterSplashGameTests.java")
        bind = tests.partition("voidsplashSmashBindsExactlyFortyTicks(")[2].partition("@GameTest")[0]
        if bind.count("wet.move(MoverType.SELF,") != 2 or "wet.distanceToSqr(anchor)>.001" not in bind:
            errors.append("禁 AI 的村民不按速度行走，须在定身中和解冻后实际移动并核对位置")
    except (OSError, ValueError) as exc:
        errors.append(f"水蒸资源或实机检查缺失 {exc}")
    return errors


def check_icicle_field(root: Path) -> list[str]:
    """Verify the one documented verse and the live field/book bindings before Gradle."""
    errors = []
    assets = root / "src/main/resources/assets" / MOD_ID
    src = root / "src/main/java" / PKG
    spell = "water_icicle_field"
    key = f"{MOD_ID}:{spell}"
    try:
        data = json.loads((root / f"src/main/resources/data/{MOD_ID}/spell/{spell}.json").read_text(encoding="utf-8"))
        if data != dict(id=key, name=f"spell.{MOD_ID}.{spell}", school="water", rank="intermediate",
                        mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=key):
            errors.append("冰结领域水中级数据或效果错误")
        verse = json.loads((assets / f"chant/{spell}.json").read_text(encoding="utf-8"))
        en = " ".join(row[k] for row in verse for k in ("lead", "stress", "tail") if row[k])
        zh = "".join(row["zh"] for row in verse)
        bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8").replace("\xa0", " ")
        if f'冰结领域 Icicle Field（截短）："{en}" →「{zh}」' not in bible:
            errors.append("冰结领域须保留中英截短咒文原文")
        for locale, title, terms in (
                ("zh_cn", "冰结领域", ("立即", "冻伤", "每秒", "保暖", "挖")),
                ("en_us", "Icicle Field", ("now", "damage", "every second", "warm", "dug"))):
            lang = json.loads((assets / f"lang/{locale}.json").read_text(encoding="utf-8"))
            hint = lang.get(f"ui.{MOD_ID}.field_hint", "")
            if lang.get(data["name"]) != title or not all(term in hint for term in terms):
                errors.append(f"{locale} 冰结领域须说明立即冻伤、每秒伤害、保暖和挖冰救援")
            # A breakable space after the number separates the unit on the 390-wide book.
            if locale == "zh_cn" and (hint.count("1点") != 2 or "1 点" in hint):
                errors.append("冰结领域中文介绍的初次和每秒伤害均须保留 1点，避免窄屏拆开数字与单位")
        art = (assets / f"textures/gui/magic/{spell}.png").read_bytes()
        if art[16:24] != (96).to_bytes(4, "big") * 2:
            errors.append("冰结领域共用插画应为 96×96")
        effects = re.sub(r"\s+", "", (src / "client/ui/BookEffects.java").read_text(encoding="utf-8"))
        detail = effects.partition("caseSpell.ICICLE_FIELD->")[2].split("caseSpell.", 1)[0]
        if not detail.endswith(";") or not all(token in detail for token in (
                'value("freeze_damage",IcicleField.DAMAGE,DAMAGE)', 'time("hit_interval",IcicleField.DAMAGE_INTERVAL)',
                'blocks("range",IcicleField.RANGE)', 'blocks("radius",IcicleField.RADIUS)',
                'blocks("field_height",IcicleField.HEIGHT)', 'time("duration",IcicleField.DURATION)')):
            errors.append("冰结领域悬停须显示冻伤、间隔、射程、半径、高度和持续时间")
        freeze = (src / "magic/runtime/FieldFreeze.java").read_text(encoding="utf-8")
        freeze = re.sub(r"\s+", "", JAVA_NON_CODE.sub("", freeze))
        pulse = freeze.partition("voiddamageTick(")[2].partition("@SubscribeEvent")[0]
        if not 0 <= pulse.find("living.invulnerableTime--") < pulse.find("if(now<entry.getValue())"):
            errors.append("冰结领域暂停生物的无敌帧须每刻递减，不能等到伤害刻才递减")
        occupied = freeze.partition("booleanencased(Entityentity){")[2].partition("@SubscribeEvent")[0]
        if (not all(token in occupied for token in ("entity.getBoundingBox().deflate(", "BlockPos.betweenClosed(",
                "level.hasChunkAt(pos)", "level.getBlockState(pos).is(ModBlocks.FIELD_ICE.get())"))
                or "directUntil" in occupied or "trapped(" in occupied or "trapped(" in pulse):
            errors.append("领域冻伤必须只检查目标实际占据的领域冰，不能把绝对零度计入")
        if not all(token in pulse for token in ("!encased(living)", "!living.isAlive()", "living.isSpectator()",
                "HeatHandCast.isWarm(player)",
                "damageSources().freeze()", "IcicleField.DAMAGE", "now+IcicleField.DAMAGE_INTERVAL")):
            errors.append("冰结领域伤害须核对真实占位、灼热手保暖与原版冰冻伤害间隔")
        # Paused entities do not advance their own clock. Damage must see this tick's
        # new fronts and thawed cells before it decides whether a target is still trapped.
        data_tick = (src / "magic/runtime/FieldIceData.java").read_text(encoding="utf-8")
        data_tick = "".join(JAVA_NON_CODE.sub("", data_tick).split())
        post = data_tick.partition("@SubscribeEventpublicstaticvoidtick(LevelTickEvent.Post")[2].partition("voidthaw(")[0]
        if not (0 <= post.find("cast.advance(now)") < post.find("data.thaw(level,now)")
                < post.find("data.freeze.damageTick(level,now)") and post.count(".damageTick(") == 1):
            errors.append("冰结领域须在关卡 Post 更新冰层和消融后结算一次冻伤")
        for path, needle in (("client/ui/PaperScreen.java", "caseSpell.ICICLE_FIELD->FIELD_ART;"),
                             ("Mushoku.java", "FieldBloom::register"),
                             ("magic/runtime/HeatHandCast.java", "FieldIceData.get(level).thawed(pos,evaporates)")):
            if needle not in re.sub(r"\s+", "", (src / path).read_text(encoding="utf-8")):
                errors.append(f"冰结领域接线缺失 {path}")
    except (OSError, KeyError, TypeError, ValueError) as exc:
        errors.append(f"冰结领域资源不完整 {exc}")
    return errors


def check_flood(root: Path) -> list[str]:
    src = root / "src/main/java" / PKG
    res = root / "src/main/resources"
    assets = res / "assets" / MOD_ID
    name = "water_flood_flush"
    spell = f"{MOD_ID}:{name}"
    errors = []
    try:
        data = json.loads((res / "data" / MOD_ID / "spell" / f"{name}.json").read_text(encoding="utf-8"))
        if data != dict(id=spell, name=f"spell.{MOD_ID}.{name}", school="water", rank="intermediate",
                        mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=spell):
            errors.append("水流必须是水中级，耗魔 12，咏唱 160、冷却 10 tick，绑定同名效果")
        words = json.loads((assets / "chant" / f"{name}.json").read_text(encoding="utf-8"))
        en = " ".join(row[k] for row in words for k in ("lead", "stress", "tail") if row[k])
        zh = "".join(row["zh"] for row in words)
        bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8").replace("\xa0", " ")
        if f'水流 Flood Flush（截短）："{en}" →「{zh}」' not in bible:
            errors.append("水流的中英咒文与设定档截短原文不符")
        for loc, title in (("zh_cn", "水流"), ("en_us", "Flood Flush")):
            lang = json.loads((assets / f"lang/{loc}.json").read_text(encoding="utf-8"))
            if lang.get(data["name"]) != title:
                errors.append(f"{loc} 水流术名须为 {title}")
            hint = lang.get(f"ui.{MOD_ID}.flood_hint", "")
            if ("身前一格" if loc == "zh_cn" else "one block ahead") not in hint:
                errors.append(f"{loc} 水流介绍须说明从身前第 1 格起浪")
        config = f"{MOD_ID}.flood.mixins.json"
        metadata = (res / "META-INF/neoforge.mods.toml").read_text(encoding="utf-8")
        mixins = json.loads((res / config).read_text(encoding="utf-8"))
        if (mixins.get("package") != "com.azhi.mushoku.mixin" or "FloodSpreadMixin" not in mixins.get("mixins", [])
                or not re.search(r'\[\[mixins\]\]\s*config\s*=\s*"' + re.escape(config) + '"', metadata)):
            errors.append("水流缺少站位防回流加载声明")
        png = (assets / "textures/gui/magic/flood_flush.png").read_bytes()
        if png[16:24] != (96).to_bytes(4, "big") * 2:
            errors.append("水流的共用缩略图必须是 96×96")
        routes = {"magic/runtime/SpellEffects.java": "register(Spell.FLOOD,FloodFlush::launch);",
                  "Mushoku.java": "FloodFront::register",
                  "client/ui/PaperScreen.java": "caseSpell.FLOOD->FLOOD_ART;",
                  "client/ui/BookEffects.java": 'row(blocks("depth",Flood.DEPTH),time("hold",Flood.HOLD)));'}
        for path, token in routes.items():
            code = re.sub(r"\s+", "", (src / path).read_text(encoding="utf-8"))
            if token not in code:
                errors.append(f"水流接线缺失或悬停行未正确结束 {path}")
    except (OSError, KeyError, ValueError, TypeError) as exc:
        errors.append(f"水流资源不完整 {exc}")
    return errors


def check_rock_bullet(root: Path) -> list[str]:
    src = root / "src/main/java" / PKG
    res = root / "src/main/resources"
    assets = res / "assets" / MOD_ID
    name = "earth_rock_bullet"
    spell_id = f"{MOD_ID}:{name}"
    errors = []
    try:
        data = json.loads((res / "data" / MOD_ID / f"spell/{name}.json").read_text(encoding="utf-8"))
        if data != dict(id=spell_id, name=f"spell.{MOD_ID}.{name}", school="earth", rank="beginner",
                        mana=4, chant_ticks=100, recovery_ticks=0, activation="chant", effect=spell_id):
            errors.append("石弹应为土系初级，4 魔、100 tick、冷却 0，绑定同名效果")
        for loc, title in (("zh_cn", "石弹"), ("en_us", "Rock Bullet")):
            lang = json.loads((assets / f"lang/{loc}.json").read_text(encoding="utf-8"))
            if any(lang.get(f"{kind}.{MOD_ID}.{name}") != title for kind in ("entity", "spell")):
                errors.append(f"{loc} 石弹术名或实体名不一致")
        for folder, size in (("gui/magic", 96), ("entity", 32)):
            png = (assets / f"textures/{folder}/{name}.png").read_bytes()
            if png[16:24] != size.to_bytes(4, "big") * 2:
                errors.append(f"石弹图像尺寸错误 {folder}")
        for path, fragments in {
                "client/ui/PaperScreen": ('ROCK_BULLET_ART = art("earth_rock_bullet")', 'case Spell.ROCK_BULLET -> ROCK_BULLET_ART;'),
                "client/ChantResources": ("Spell.ROCK_BULLET",),
                "client/vfx/RockBulletRenderer": ("registerEntityRenderer(ModEntities.ROCK_BULLET.get()",
                                                  "ClientChant.rockBulletProgress(", "textures/entity/earth_rock_bullet.png"),
                "registry/ModEntities": ('register("earth_rock_bullet",', "RockBulletEntity::new",
                                         ".sized(RockBullet.DIAMETER, RockBullet.DIAMETER)")}.items():
            body = (src / f"{path}.java").read_text(encoding="utf-8")
            if any(fragment not in body for fragment in fragments):
                errors.append(f"石弹注册、掌前或图像接线缺失 {path}")
    except (OSError, ValueError, TypeError) as exc:
        errors.append(f"石弹资源或接线缺失 {exc}")
    return errors


def check_water_shield(root: Path) -> list[str]:
    """A clean merge can keep the shield and silently bypass it in one fire spell."""
    errors = []
    src = root / "src/main/java" / PKG
    res = root / "src/main/resources"
    assets = res / "assets" / MOD_ID

    def code(name):
        path = src / (name + ".java")
        if not path.is_file():
            return ""
        java = path.read_text(encoding="utf-8")
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], java))

    try:
        name = "water_water_shield"
        ident = f"{MOD_ID}:{name}"
        data = json.loads((res / "data" / MOD_ID / "spell" / f"{name}.json").read_text(encoding="utf-8"))
        if data != dict(id=ident, name=f"spell.{MOD_ID}.{name}", school="water", rank="beginner",
                        mana=4, chant_ticks=100, recovery_ticks=0, activation="chant", effect=ident):
            errors.append("水盾必须绑定水初级同名效果、耗魔 4、咏唱 100 刻")
        chant = json.loads((assets / "chant" / f"{name}.json").read_text(encoding="utf-8"))
        if ("".join(row["zh"] for row in chant) != "大地深处的清泉啊，喷涌成墙，挡住烈焰。水盾！"
                or "".join(row["zh"] for row in chant[-2:]) != "喷涌成墙，挡住烈焰。水盾！"
                or " ".join(row[k] for row in chant for k in ("lead", "stress", "tail") if row[k]) !=
                "O clear spring from the depths of the earth, rise in a wall and hold back the flames. Water Shield!"):
            errors.append("水盾双语补写或截短末句有误")
        for loc, title in (("zh_cn", "水盾"), ("en_us", "Water Shield")):
            lang = json.loads((assets / "lang" / f"{loc}.json").read_text(encoding="utf-8"))
            if (any(lang.get(f"{kind}.{MOD_ID}.{name}") != title for kind in ("entity", "spell"))
                    or not lang.get(f"magic.{MOD_ID}.shield_ground")):
                errors.append(f"{loc} 水盾名称或落地提示错误")
        art = (assets / "textures/gui/magic" / f"{name}.png").read_bytes()
        paper = code("client/ui/PaperScreen")
        if (art[16:24] != (96).to_bytes(4, "big") * 2 or 'WATER_SHIELD_ART=art("water_water_shield");' not in paper
                or "caseSpell.WATER_SHIELD->WATER_SHIELD_ART;" not in paper):
            errors.append("水盾须接入独立 96×96 面板、书页和 HUD 插画")
    except (OSError, ValueError, KeyError, TypeError) as exc:
        errors.append(f"水盾资源缺失或无效 {exc}")
    shield = code("magic/core/WaterShield")
    if not all(k in shield for k in ("OFFSET=2;", "WIDTH=7;", "HEIGHT=4;", "DURATION=240;")):
        errors.append("水盾须在前方 2 格形成宽 7 高 4 的球面并持续 240 刻")
    row = code("client/ui/BookEffects").partition("caseSpell.WATER_SHIELD->")[2].partition(";")[0]
    if not all(k in row for k in ('blocks("shield_offset",WaterShield.OFFSET)', 'blocks("wall_width",WaterShield.WIDTH)',
                                   'blocks("shield_height",WaterShield.HEIGHT)', 'time("duration",WaterShield.DURATION)')):
        errors.append("水盾悬停须随真实距离、尺寸与持续时间更新")
    for site, token in (("FireballEntity", "shield.stopsBefore(trace.time)"),
                        ("ExFlameEntity", "shield.stopsBefore(hit.time())"),
                        ("ExodusFlameEntity", "ExodusTerrain.carve(owner,start,bounds,sweep,shield.time())"),
                        ("FlameSliceEntity", "WaterShieldEntity.slice("),
                        ("FlamethrowerEntity", "WaterShieldEntity.obstruction("),
                        ("BurningPlace", "WaterShieldEntity.blocks("),
                        ("ExFlameImpact", "WaterShieldEntity.blocks(level,from,to)"),
                        ("ExodusTerrain", "WaterShieldEntity.blocks(level,stop,to)"),
                        ("FlameExplosion", "WaterShieldEntity.blocks("),
                        ("HeatHandCast", "WaterShieldEntity.blocks(level,eye,hit.getLocation())")):
        if token not in code("magic/runtime/" + site):
            errors.append(f"{site} 遗漏水盾拦截")
    hover = (root / "dev/textbooks/java/TooltipCheck.java").read_text(encoding="utf-8")
    pixels = (root / "dev/textbooks/verify_tooltips.py").read_text(encoding="utf-8")
    exempt = re.search(r"if\s*\(\s*!Set\.of\(([^)]+)\)\.contains\(entry\.id", hover)
    if not exempt or "Spell.WATER_SHIELD" not in exempt[1]:
        errors.append("水盾悬停 Java 驱动误要求红色伤害")
    if not re.search(r'damaging\s*=\s*not spell.endswith\(\([^)]*"_water_shield"', pixels):
        errors.append("水盾悬停判图误要求红色伤害")
    exodus = code("magic/runtime/ExodusFlameEntity")
    if not 0 < exodus.find("if(shield.stopsBefore(stop)){shield.extinguish();discard();return;}") < exodus.find("FlameExplosion.detonate("):
        errors.append("狱炎撞水盾必须先熄灭，禁止进入爆炸与铺火分支")
    driver = root / "dev/water-shield"
    config = (driver / "check.gradle").read_text(encoding="utf-8") if (driver / "check.gradle").is_file() else ""
    if (not (driver / "pixels.py").is_file() or "commandLine 'python', 'dev/water-shield/pixels.py'" not in config
            or "pixels.standardOutput.asText.get()" not in config):
        errors.append("水盾实机必须执行判图并向 Gradle 传回失败")
    render = code("client/vfx/ClientWaterShield")
    if not all(k in render for k in ("registerEntityRenderer(ModEntities.WATER_SHIELD.get()", "ClientChant.waterShieldProgress(",
                                     "LEQUAL_DEPTH_TEST", 'safeGetUniform("Impact")', 'safeGetUniform("Shape")')):
        errors.append("水盾缺少实体、掌心、深度遮挡或撞击渲染接线")
    return errors


def check_ice_smash(root: Path) -> list[str]:
    errors = []
    assets = root / f"src/main/resources/assets/{MOD_ID}"
    source = root / "src/main/java" / PKG
    spell_id = f"{MOD_ID}:water_ice_smash"
    try:
        data = root / f"src/main/resources/data/{MOD_ID}/spell/water_ice_smash.json"
        if json.loads(data.read_text(encoding="utf-8")) != dict(
                id=spell_id, name=f"spell.{MOD_ID}.water_ice_smash", school="water", rank="beginner",
                mana=4, chant_ticks=100, recovery_ticks=0, activation="chant", effect=spell_id):
            errors.append("冰击须为水系初级，耗魔 4，完整咏唱 100 tick，无硬直，绑定冰击效果")
        lines = json.loads((assets / "chant/water_ice_smash.json").read_text(encoding="utf-8"))
        english = " ".join(row[key] for row in lines for key in ("lead", "stress", "tail") if row[key])
        chinese = "".join(row["zh"] for row in lines)
        bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8")
        if f'冰击 Ice Smash："{english}" →「{chinese}」' not in bible.replace(chr(160), " "):
            errors.append("冰击双语咒文与设定存档不符")
        if (lines[-2]["lead"], lines[-2]["zh"], lines[-1]["stress"], lines[-1]["zh"]) != (
                "now relinquish thy", "如今释放你的冰河之流。", "Ice Smash!", "冰击！"):
            errors.append("冰击截短须保留末句与术名")
        for locale, title in (("zh_cn", "冰击"), ("en_us", "Ice Smash")):
            lang = json.loads((assets / f"lang/{locale}.json").read_text(encoding="utf-8"))
            if any(lang.get(f"{kind}.{MOD_ID}.water_ice_smash") != title for kind in ("entity", "spell")):
                errors.append(f"{locale} 冰击术名与实体须为 {title}")
        image = (assets / "textures/gui/magic/water_ice_smash.png").read_bytes()
        paper = (source / "client/ui/PaperScreen.java").read_text(encoding="utf-8")
        if (image[16:24] != (96).to_bytes(4, "big") * 2 or 'ICE_SMASH_ART = art("water_ice_smash")' not in paper
                or "case Spell.ICE_SMASH -> ICE_SMASH_ART;" not in paper):
            errors.append("冰击 K 面板、书页和 HUD 必须接入独立的 96×96 图标")
        tabs = (source / "registry/ModCreativeTabs.java").read_text(encoding="utf-8")
        if "spellId().equals(Spell.WATER)" not in tabs:
            errors.append("加入冰击后创造栏图标仍须按水弹 ID 取书")
        renderer = (source / "client/vfx/ClientIceSmash.java").read_text(encoding="utf-8")
        if ("registerEntityRenderer(ModEntities.ICE_SMASH.get()" not in renderer
                or "ClientChant.iceSmashProgress(" not in renderer or "IceMesh.spike(" not in renderer):
            errors.append("冰击须接入掌前凝冰、弹体和首碰冰刺")
        palm = JAVA_NON_CODE.sub(" ", renderer).partition("void gather(")[2].partition("void flight(")[0]
        if "IceMesh.chip(" not in palm or ".line(" in palm or ".drop(" in palm:
            errors.append("冰击掌前必须由立体碎冰凝聚，禁止退回水线或平面水滴")
        burst = (source / "client/vfx/IcicleBreakRenderer.java").read_text(encoding="utf-8")
        burst = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", burst))
        if (".line(" in burst or "IcicleBreak.length(i)" not in burst
                or "IceCrystal.draw(canvas,tip,axis,length," not in burst):
            errors.append("冰霜击必须绘制大冰锥，蓄力、飞行及爆裂均不得画线")
    except (ValueError, KeyError, TypeError, OSError, IndexError) as exc:
        errors.append(f"冰击资源或接线缺失 {exc}")
    return errors


def check_ice_blade(root: Path) -> list[str]:
    """Keep Ice Blade's virtual lifecycle, melee replacement, UI and art wired together."""
    errors = []
    source = root / "src/main/java" / PKG
    resources = root / "src/main/resources"
    assets = resources / "assets" / MOD_ID
    spell_id = f"{MOD_ID}:water_ice_blade"
    try:
        definition = json.loads((resources / f"data/{MOD_ID}/spell/water_ice_blade.json").read_text(encoding="utf-8"))
        expected = dict(id=spell_id, name=f"spell.{MOD_ID}.water_ice_blade", school="water", rank="beginner",
                        mana=4, chant_ticks=100, recovery_ticks=0, activation="chant", effect=spell_id)
        if definition != expected:
            errors.append("冰刃须为水系初级，耗魔 4、完整咏唱 100 tick、冷却 0 tick")
        chant = json.loads((assets / "chant/water_ice_blade.json").read_text(encoding="utf-8"))
        english = " ".join(row[key] for row in chant for key in ("lead", "stress", "tail") if row[key])
        chinese = "".join(row["zh"] for row in chant)
        if "项目原创" not in chant[0].get("source", ""):
            errors.append("冰刃咒文资源必须注明项目原创")
        if english != "Majestic blade of ice, gather in my hand. Freeze the edge that follows my swing. Ice Blade!" \
                or chinese != "威严的冰之刃，汇聚于我掌。凝结随挥斩而行的寒锋。冰刃！":
            errors.append("冰刃须保留用户确认的项目原创中英咒文")
        if not chant or chant[-1].get("end") != 100 or chant[0].get("start") != 0:
            errors.append("冰刃咒文须覆盖完整 100 tick")
        for locale, title, terms in (
                ("zh_cn", "冰刃", ("掌心", "近战", "每个目标", "切换物品")),
                ("en_us", "Ice Blade", ("palm", "melee", "each target", "switching items"))):
            lang = json.loads((assets / f"lang/{locale}.json").read_text(encoding="utf-8"))
            if lang.get(f"spell.{MOD_ID}.water_ice_blade") != title:
                errors.append(f"{locale} 冰刃术名错误")
            hint = lang.get(f"ui.{MOD_ID}.ice_blade_hint", "")
            haystack = hint if locale == "zh_cn" else hint.lower()
            if not all(term in haystack for term in terms):
                errors.append(f"{locale} 冰刃介绍须说明掌心、近战、同目标一次和切槽收剑")
        for path, size in ((assets / "textures/gui/magic/water_ice_blade.png", 96),
                           (assets / "textures/item/spell_book_water_ice_blade.png", None)):
            image = path.read_bytes()
            if image[:8] != b"\x89PNG\r\n\x1a\n" or (size and image[16:24] != size.to_bytes(4, "big") * 2):
                errors.append(f"冰刃贴图尺寸或 PNG 头错误 {path.name}")
        art = assets / "textures/gui/magic/water_ice_blade.png"
        pixels = art.read_bytes()
        for other in art.parent.glob("*.png"):
            if other != art and pixels == other.read_bytes():
                errors.append(f"冰刃插图复用了 {other.name}，须使用独立冰剑插画")
        model = assets / "models/item/spell_book_water_ice_blade.json"
        if json.loads(model.read_text(encoding="utf-8")).get("textures", {}).get("layer0") != f"{MOD_ID}:item/spell_book_water_ice_blade":
            errors.append("冰刃教科书模型未指向独立封面")
    except (OSError, ValueError, TypeError, KeyError, IndexError) as exc:
        errors.append(f"冰刃数据或双语资源缺失 {exc}")

    def code(path):
        file = source / f"{path}.java"
        # Keep string literals because UI and packet registrations are part of this seam.
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: " " if m[0].startswith("/") else m[0],
                                                       file.read_text(encoding="utf-8"))) if file.is_file() else ""

    checks = {
        "magic/core/Spell": ("ICE_BLADE=",),
        "magic/core/IceBlade": ("DURATION_TICKS=12*20", "DAMAGE=6", "firstHit", "sameSlot"),
        "magic/runtime/SpellEffects": ("register(Spell.ICE_BLADE,IceBladeCast::activate)",),
        "magic/runtime/IceBladeCast": ("AttackEntityEvent", "event.setCanceled(true)", "IceBlade.firstHit", "getInventory().selected",
                                        "heldStack", "heldCount", "getInventory().getItem(slot)==heldStack",
                                        "heldStack.getCount()==heldCount",
                                        "PlayerLoggedOutEvent", "PlayerChangedDimensionEvent", "LivingDeathEvent"),
        "magic/runtime/IceBladeView": ("playToClient(TYPE,CODEC",),
        "client/ClientChant": ("ICE_BLADE=ResourceLocation.parse(Spell.ICE_BLADE)", "iceBladeProgress"),
        "client/vfx/ClientIceBlade": ("ClientChant.iceBladeProgress", "RenderLevelStageEvent.Stage.AFTER_PARTICLES", "IceBladeMesh.draw", "getAttackAnim", "projectedWorldPalm"),
        "client/vfx/IceBladeMesh": ("IceCrystal.draw", "c.line("),
        "client/ui/MagicUi": ("caseSpell.ICE_BLADE->text(\"ice_blade_hint\",chant)",),
        "client/ui/PaperScreen": ("ICE_BLADE_ART=art(\"water_ice_blade\")", "caseSpell.ICE_BLADE->ICE_BLADE_ART"),
        "client/ui/BookEffects": ("caseSpell.ICE_BLADE->List.of(", "IceBlade.DAMAGE", "IceBlade.DURATION_TICKS"),
        "registry/ModItems": ("book(Spell.School.WATER,Spell.ICE_BLADE)",),
        "client/ChantResources": ("Spell.ICE_BLADE",),
    }
    for path, fragments in checks.items():
        body = code(path)
        for fragment in fragments:
            if fragment not in body:
                errors.append(f"冰刃回退检查缺少 {path} 的 {fragment}")
    driver = root / "dev/ice-blade/java/IceBladeCheck.java"
    probe = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", driver.read_text(encoding="utf-8"))) if driver.is_file() else ""
    if "mc.gameMode.attack(" in probe or not all(part in probe for part in (
            "instanceofEntityHitResult", "KeyMapping.click(mc.options.keyAttack.getKey())",
            "KeyMapping.click(mc.options.keyDrop.getKey())", "original.getCount()!=2",
            "getItem().getCount()==1", "mc.player.respawn()", "mc.level.disconnect()", ".openWorld(")):
        errors.append("冰刃实机须用准星和攻击键、Q 单丢 2+1、重生及同档重进，不能直调攻击")
    game_test = root / "src/gameTest/java" / PKG / "magic/runtime/IceBladeGameTests.java"
    game_body = re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: " " if m[0].startswith("/") else m[0],
                                                        game_test.read_text(encoding="utf-8"))) if game_test.is_file() else ""
    for method in ("chantModesAndVanillaWeaponAttack", "virtualBladeHitsEachTargetOnceAndPreservesStack", "slotReplacementAndDropSheathBlade",
                   "deathLogoutDimensionAndRelogClearBlade", "bladeExpiresAtTwelveSeconds"):
        if f"void{method}(GameTestHelperh)" not in game_body:
            errors.append(f"冰刃 GameTest 缺少 {method} 生命周期断言")
    if "original.shrink(1)" not in game_body or "original.getCount()==2" not in game_body:
        errors.append("冰刃须实测原栈单件丢弃后收剑并保留两件物品")
    expiry = re.search(r"@GameTest\(([^)]*)\)publicstaticvoidbladeExpiresAtTwelveSeconds", game_body)
    if not expiry or "timeoutTicks=IceBlade.DURATION_TICKS+" not in expiry.group(1):
        errors.append("冰刃 12 秒到期 GameTest 须把 timeoutTicks 绑定到 DURATION_TICKS 之后")
    return errors


def check_fireball(root: Path) -> list[str]:
    resources = root / "src/main/resources"
    assets = resources / "assets" / MOD_ID
    spell_id = f"{MOD_ID}:fire_fireball"
    key = f"spell.{MOD_ID}.fire_fireball"
    errors = []

    def load(path):
        return json.loads(path.read_text(encoding="utf-8"))

    def phrases(rows):
        english = " ".join(row[k] for row in rows for k in ("lead", "stress", "tail") if row[k])
        return english, "".join(row["zh"] for row in rows)

    try:
        # The two sky shots hold R for the shortened chant. A fixed practice count breaks that
        # timing when the shared requirement changes, even if the driver still compiles.
        probe = (root / "dev/fireball/java/FireballCheck.java").read_text(encoding="utf-8")
        probe = re.sub(r"\s+", "", JAVA_NON_CODE.sub("", probe))
        if not re.search(r"newChantMastery\((?:ChantMastery\.)?THRESHOLD,(?:ChantMastery\.)?THRESHOLD,0\)", probe):
            errors.append("火球弹烟花实机检查的截短样本必须使用当前咏唱门槛")
        spell = load(resources / f"data/{MOD_ID}/spell/fire_fireball.json")
        if spell != dict(id=spell_id, name=key, school="fire", rank="beginner", mana=5,
                         chant_ticks=100, recovery_ticks=0, activation="chant", effect=spell_id):
            errors.append("火球弹应为火系初级，耗魔 5、咏唱 100、冷却 0 tick")
        for lang, name in (("zh_cn", "火球弹"), ("en_us", "Fireball")):
            if load(assets / f"lang/{lang}.json").get(key) != name:
                errors.append(f"{lang} 火球弹名称错误")
        lines = load(assets / "chant/fire_fireball.json")
        en, zh = phrases(lines)
        bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8")
        if f'火球弹 Fireball："{en}" →「{zh}」' not in bible.replace("\xa0", " "):
            errors.append("火球弹中英文咒文与设定存档不符")
        # ChantWords keeps the last 40% of beats. Valid full text can still split a sentence.
        shortened = lines[-max(1, round(len(lines) * .4)):]
        if phrases(shortened) != (en.partition(". ")[2], zh.partition("。")[2]):
            errors.append("火球弹截短咏文应从完整的第二句开始，并保留术名")
        geo = load(assets / "geo/fire_fireball.geo.json")["minecraft:geometry"][0]
        moving = {b["name"] for b in geo["bones"] if b.get("cubes")}
        anim = load(assets / "animations/fire_fireball.animation.json")["animations"]["animation.fire_fireball.flight"]
        if not anim["loop"] or moving != set(anim["bones"]) or not {"heart", "curl", "wisp"} <= moving:
            errors.append("火球弹三层模型与循环动画不匹配")
        for bone in geo["bones"]:
            for cube in bone.get("cubes", []):
                if len(cube["size"]) != 3 or min(cube["size"]) <= 0:
                    errors.append("火球弹需要立体几何体")
        for stem, size in (("entity", (geo["description"]["texture_width"], geo["description"]["texture_height"])),
                           ("gui/magic", (96, 96))):
            png = (assets / f"textures/{stem}/fire_fireball.png").read_bytes()
            if png[:8] != b"\x89PNG\r\n\x1a\n" or tuple(int.from_bytes(png[i:i+4], "big") for i in (16, 20)) != size:
                errors.append(f"火球弹 {stem} 贴图尺寸不匹配")
    except (OSError, TypeError, ValueError, KeyError, IndexError, AttributeError) as exc:
        errors.append(f"火球弹资源不完整 {exc}")
    return errors


def check_ex_flame(root: Path) -> list[str]:
    """Keep the authoring assets, bilingual text, client and server entry points together."""
    java = root / "src/main/java" / PKG
    resources = root / "src/main/resources"
    assets = resources / "assets" / MOD_ID
    data = resources / "data" / MOD_ID
    errors = []

    def load(file):
        return json.loads(file.read_text(encoding="utf-8"))

    try:
        spell = load(data / "spell/fire_ex_flame.json")
        key = f"spell.{MOD_ID}.fire_ex_flame"
        spell_id = f"{MOD_ID}:fire_ex_flame"
        if spell != dict(id=spell_id, name=key, school="fire", rank="intermediate", mana=15,
                         chant_ticks=160, recovery_ticks=10, activation="chant", effect=spell_id):
            errors.append("大火球应为火系中级，耗魔 15、咏唱 160、冷却 10 tick")
        if load(data / "spell_threshold/fire.json").get("intermediate") != 20:
            errors.append("保留火系中级的历史门槛数据 20")
        for lang, name in (("zh_cn", "大火球"), ("en_us", "Ex-Flame")):
            if load(assets / f"lang/{lang}.json").get(key) != name:
                errors.append(f"{lang} 大火球名称错误")
        lines = load(assets / "chant/fire_ex_flame.json")
        zh = "".join(line["zh"] for line in lines)
        en = " ".join(line[k] for line in lines for k in ("lead", "stress", "tail") if line[k])
        bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8")
        if f'大火球 Ex-Flame："{en}" →「{zh}」' not in bible.replace("\xa0", " "):
            errors.append("大火球中英文咒文与设定存档不符")
        model = load(assets / "geo/fire_ex_flame.geo.json")["minecraft:geometry"][0]
        cubes = model["bones"][0]["cubes"]
        for i in range(3):
            span = max(c["origin"][i] + c["size"][i] for c in cubes) - min(c["origin"][i] for c in cubes)
            if not 30 <= span <= 34:
                errors.append(f"大火球模型第 {i} 轴直径应约为 32 像素")
        anim = load(assets / "animations/fire_ex_flame.animation.json")["animations"]["animation.fire_ex_flame.flight"]
        if not anim["loop"] or {b["name"] for b in model["bones"]} != set(anim["bones"]):
            errors.append("大火球模型骨骼与循环动画不匹配")
        for stem, size in (("entity", (model["description"]["texture_width"], model["description"]["texture_height"])),
                           ("gui/magic", (96, 96))):
            png = (assets / f"textures/{stem}/fire_ex_flame.png").read_bytes()
            if png[:8] != b"\x89PNG\r\n\x1a\n" or tuple(int.from_bytes(png[i:i+4], "big") for i in (16, 20)) != size:
                errors.append(f"大火球 {stem} 贴图尺寸不匹配")
    except (OSError, TypeError, ValueError, KeyError, IndexError) as exc:
        errors.append(f"大火球资源不完整 {exc}")

    for path, tokens in {
        "magic/runtime/SpellEffects": ("register(Spell.EX_FLAME_EFFECT,ExFlameEntity::launch)",),
        "magic/runtime/ExFlameEntity": ("ExFlameImpact.apply(", "ExFlame.contact("),
        "magic/runtime/ExFlameImpact": ("target.hurt(fire,ExFlame.DAMAGE)", "target.igniteForSeconds(ExFlame.BURN_SECONDS)",
                                       "BaseFireBlock.getState(", "BlockPlacement.commit(", "GameRules.RULE_DOFIRETICK"),
        "client/vfx/FlameProjection": ("PALM_RADIUS",),
        "client/ExFlameRenderer": ("registerEntityRenderer(ModEntities.EX_FLAME.get(),ExFlameRenderer::new)",
                                   "ClientExFlame.view(ball,partial).centre()", "ClientExFlame.view(ball,partialTick).radius()"),
        "client/vfx/ClientExFlame": ("FlameProjection.at(distance)", "FireVolume.orb(mc,view.centre().subtract(eye),view.radius()", "FireVolume.plume("),
    }.items():
        file = java / f"{path}.java"
        code = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", file.read_text(encoding="utf-8"))) if file.exists() else ""
        for token in tokens:
            if token not in code:
                errors.append(f"大火球接线缺失 {path} {token}")
    return errors


def check_flame_explosions(source: Path) -> list[str]:
    """Catch a missing terminal blast before starting the GameTest server."""
    def java(name):
        path = source / "magic" / f"{name}.java"
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", text))

    errors = []
    for spell, site, power in (("ExFlame", "ExFlameImpact", 2), ("ExodusFlame", "ExodusFlameEntity", 5)):
        code = java(f"runtime/{site}")
        if code.count("FlameExplosion.detonate(") != 1 or f"{spell}.EXPLOSION_POWER" not in code:
            errors.append(f"{spell} 缺少唯一的落点爆炸调用")
        if f"EXPLOSION_POWER={power};" not in java(f"core/fire/{spell}"):
            errors.append(f"{spell} 爆炸威力应为 {power}")
    blast = java("runtime/FlameExplosion")
    if ".explode(" not in blast or "Level.ExplosionInteraction.BLOCK" not in blast:
        errors.append("两门火弹缺少原版方块爆炸")
    # A fire-free sample on one random surface cannot prove that ignition is disabled.
    ice = java("runtime/IcicleBreakEntity")
    if ("point,power,false,Level.ExplosionInteraction.BLOCK" not in blast
            or "super(true,false,Optional.of(0f),Optional.empty())" not in blast
            or "FlameExplosion.detonate(caster,this,point,IcicleBreak.POWER);" not in ice
            or ice.count("FlameExplosion.detonate(") != 1 or ".explode(" in ice
            or any(token in ice for token in ("igniteFor", "setRemainingFireTicks", "Blocks.FIRE", "BaseFireBlock"))):
        errors.append("冰霜击必须仅齐射命中触发无火方块爆炸，禁用额外伤害与击退")
    return errors


def archived_spell_ranks(archive: str) -> dict[str, str | None]:
    """Read named spells, including unranked entries, from the reference tree."""
    # The elements inherit a heading, later schools give the rank on each line.
    # Only named entries count. A combo is two casts and an alias has no price of its own.
    catalog = archive.partition("├─ 攻击魔术")[2].partition("公开原文咏唱")[0]
    names = {}
    rank = None
    for line in catalog.splitlines():
        if "未标级的土系辅助术" in line:
            rank = None
        if "另有幻影结界" in line:
            names["幻影结界"] = None
        item = re.search(r"[├└]─ (.+)", line.replace("**", ""))
        if not item:
            continue
        entry = item[1]
        if entry in FULL_RANK_NAMES:
            rank = entry
            continue
        # Named entries have either a description after a dash or an English name in parentheses.
        # Section captions such as 神击魔术（对幽灵系/不死系） have neither.
        if "——" not in entry and not re.search(r"（[A-Za-z]", entry):
            continue
        label, value = entry.split("：", 1) if entry[:2] in FULL_RANK_NAMES and "：" in entry else (rank, entry)
        name = re.split("（|——|/", value)[0].strip().lstrip("☆")
        if name not in {"冰枪暴风雪", "溶岩"}:
            names[name] = label
    return names


def check_spell_balance(text: str, root: Path, spell_dir: Path) -> list[str]:
    """Use the archived names for coverage and the project rules for numeric checks."""
    design, _, archive = text.partition("## 设定资料原文")
    intro, _, tables = design.partition("## 分级数值表")
    tables, _, details = tables.partition("## 多段与时序")
    if not tables or not archive:
        return ["魔术设定缺少分级数值表或原始资料分区"]

    names = archived_spell_ranks(archive)
    errors = []
    if "神击魔术" in names or names.get("Exorcist Ray") != "初级":
        errors.append("神击目录应排除带括注的系名，保留初级 Exorcist Ray")
    if len(names) != 116 or list(names.values()).count(None) != 28 or "### 冰枪暴风雪" not in details:
        errors.append("请重新核对原目录的 116 项、28 个等效等级和冰枪暴风雪连续用法")
    rows = {}
    special_times = {"火球弹": "点燃 3 秒", "大火球": "点燃 6 秒", "燃烧领域": "环 9 秒，点燃 3 秒",
                     "冰结领域": "区域 24 秒，冻结 1 或 2 秒", "城塞结界": "供能期间无限",
                     "吹雪": "1 秒", "冰霜击": "1 秒", "火焰放射": "2 秒"}
    levels = zip(FULL_RANK_NAMES, (4, 12, 25, 50, 80, 150, 300), (6, 14, 26, 50, 80, 140, 240),
                 (12, 24, 36, 48, 60, 90, 120), (1, 2, 3, 4, 5, 6, 8))
    for tier, base, hit, field, control in levels:
        extra, area = (5 * base + 3) // 4, (3 * hit + 3) // 4
        if (f"| {tier} | {base} | {extra} | {hit} | {area} | {field} 秒 | {control} 秒 | "
                f"{10 // base} | {100 // base} |") not in intro:
            errors.append(f"{tier} 耗魔、伤害、时长或可放次数不符合分级基准")
        section = tables.partition(f"### {tier}\n")[2].split("\n### ", 1)[0]
        for line in section.splitlines():
            if not line.startswith("| ") or line.startswith(("| 系别 ", "| ---")):
                continue
            cells = [c.strip() for c in line.strip("|").split("|")]
            if len(cells) != 6 or not all(cells):
                errors.append(f"{tier} 魔术数值缺列 {line}")
                continue
            school, spells, cost, damage, duration, _ = cells
            if spells in special_times:
                if duration != special_times[spells]:
                    errors.append(f"{spells} 时长应为 {special_times[spells]}")
            elif duration not in {"—", "无限", f"{field} 秒", f"{control} 秒"}:
                errors.append(f"{spells} 时长不符合{tier}场地或强控档")
            if cost not in (str(base), str(extra)) or ("无限" in duration and cost != str(extra)):
                errors.append(f"{tier} {spells} 耗魔不符合分级规则")
            multi = re.fullmatch(r"(\d+(?:\.\d+)?) × ([2-9]|[1-9]\d+)", damage)
            if multi:
                if float(multi[1]) * int(multi[2]) != hit or duration == "—":
                    errors.append(f"{spells} 多段合计应为 {hit} 点，且须有时限")
            elif damage not in ("—", str(hit), str(area)) and spells != "电击":
                errors.append(f"{tier} {spells} 伤害不符合分级规则")
            if school in {"治愈", "解毒", "结界", "召唤", "特殊"} and damage != "—":
                errors.append(f"{spells} 不应增加伤害")
            for alias in spells.split("、"):
                key = alias.rstrip("†").split("/")[0].strip()
                if key in rows or key not in names:
                    errors.append(f"重复或未知魔术 {key}")
                elif (names[key] is None) != alias.endswith("†") or names[key] not in (None, tier):
                    errors.append(f"{key} 原术阶或等效等级标识不符")
                rows[key] = (cost, damage, duration)
    for name in sorted(names.keys() - rows.keys()):
        errors.append(f"数值表漏列 {name}")
    # This checks the archived balance table. Lightning now clears at S+140 (see StormPlanTest).
    for name, expected in {"雷光": ("80", "60", "60 秒"), "电击": ("100", "40", "5 秒"),
                           "豪雷积雨云": ("63", "38", "48 秒"), "浓雾": ("15", "—", "24 秒"),
                           "土枪": ("15", "—", "无限"), "土砦": ("32", "—", "无限"),
                           "封锁结界": ("100", "—", "无限")}.items():
        if rows.get(name) != expected:
            errors.append(f"{name} 目标耗魔、伤害、持续应为 {expected}")
    # Read the approved side, not the previous cost. IDs must bind the same name in the game.
    resources = root / "src/main/resources"
    try:
        chinese = json.loads((resources / f"assets/{MOD_ID}/lang/zh_cn.json").read_text(encoding="utf-8"))
        rules = (root / "RULES.md").read_text(encoding="utf-8")
    except (ValueError, OSError) as exc:
        return errors + [f"无法核对正式术式与书页 {exc}"]
    published = dict(re.findall(r"^\| `(\w+)` [^|]+ \| [^|]+ \| (\d+) \|", rules, re.M))
    migration = details.partition("## 现有法术对照")[2]
    shipped = re.findall(r"^\| ([^|]+) \| `(\w+)` \| ([^|]+) \| ([^|]+) \| ([^|]+) \|$", migration, re.M)
    if sorted(row[1] for row in shipped) != sorted(MIGRATION_SPELLS):
        errors.append("魔术数值对照应保留原迁移清单")
    if rows.get("冰击") != ("4", "6", "—") or published.get("water_ice_smash") != "4":
        errors.append("冰击须遵循初级表和登记数值")
    if rows.get("冰霜击") != ("12", "7 × 2", "1 秒"):
        errors.append("冰霜击历史设定应为 12 魔、两轮各 7 点；现行齐射按 RULES 另验")
    shipped.append(("龙卷", "wind_tornado", "50", "—", "48"))
    shipped.append(("水矢", "water_water_arrow", "4", "6", "—"))
    shipped.append(("真空波", "wind_sonic_boom", "15", "11", "—"))
    shipped.append(("强风", "wind_wind_blast", "12", "—", "—"))
    # This table checks the archived design. The current 15-point override is tested in SonicBlastTest.
    shipped.append(("爆音冲击波", "wind_sonic_blast", "32", "20", "—"))
    shipped.append(("冰霜击", "water_icicle_break", "12", "7 × 2", "1"))
    shipped.append(("石弹", "earth_rock_bullet", "4", "6", "—"))
    shipped.append(("绝对零度", "water_absolute_zero", "150", "—", "6"))
    shipped.append(("冰刃", "water_ice_blade", "4", "6", "12"))
    shipped.append(("冰枪", "water_ice_lance", "12", "14", "—"))
    shipped.append(("冰柱", "water_ice_pillar", "12", "—", "24"))
    shipped.append(("冰霜刃", "water_icicle_edge", "12", "11", "—"))
    shipped.append(("冰砦", "water_ice_fortress", "12", "—", "24"))
    shipped.append(("冰结领域", "water_icicle_field", "12", "—", "区域 24，冻结 1 或 2"))
    shipped.append(("大雨", "water_squall", "25", "—", "36"))
    shipped.append(("水炮", "water_water_cannon", "12", "14", "—"))
    shipped.append(("水蒸", "water_splash", "12", "—", "24"))
    shipped.append(("水瀑", "water_waterfall", "12", "—", "24"))
    shipped.append(("水流", "water_flood_flush", "12", "—", "—"))
    shipped.append(("灼热手", "fire_heat_hand", "4", "—", "12"))
    for name, spell_id, cost, damage, duration in shipped:
        final = (cost.split(" → ")[-1], damage.split(" → ")[-1], re.sub(r"\d+ → ", "", duration))
        if name not in rows or final != tuple(v.replace(" 秒", "") for v in rows[name]):
            errors.append(f"{name} 对照表目标与分级数值不同 {spell_id}")
        try:
            definition = json.loads((spell_dir / f"{spell_id}.json").read_text(encoding="utf-8"))
        except (ValueError, OSError) as exc:
            errors.append(f"{spell_id} 无法读取正式数值 {exc}")
            continue
        if not isinstance(definition, dict) or chinese.get(definition.get("name")) != name:
            errors.append(f"{spell_id} 对照表与正式术名 {name} 不一致")
            continue
        actual = definition.get("mana")
        if str(actual) != final[0] or published.get(spell_id) != final[0]:
            errors.append(f"{spell_id} 新表耗魔 {final[0]}，正式数据 {actual}，规则表 {published.get(spell_id)}")
    return errors


def check_full_timing_sources(root: Path, spell_dir: Path) -> list[str]:
    """Check all three modes against the archive, then the full-mode fields of shipped spells."""
    errors: list[str] = []
    bible = root / "docs/setting-bible/魔术设定.md"
    mode_path = root / "src/main/java" / PKG / "magic/core/ChantMode.java"
    if not bible.is_file():
        return ["设定存档缺少三种模式施法参数表"]
    if not mode_path.is_file():
        return ["ChantMode.java 缺失，无法核对完整咏唱表"]

    bible_text = bible.read_text(encoding="utf-8")
    errors.extend(check_spell_balance(bible_text, root, spell_dir))
    marker = "三种模式的施法参数"
    start = bible_text.find(marker)
    lines = bible_text[start:].splitlines() if start >= 0 else []
    table_rows = lines[2:9] if len(lines) >= 9 else []
    if len(table_rows) != 7:
        return ["设定存档缺少可解析的七阶完整咏唱/CD表"]
    bible_rows: dict[str, tuple[int, int]] = {}
    mode = JAVA_NON_CODE.sub("", mode_path.read_text(encoding="utf-8"))
    row_pattern = re.compile(r"(\d+(?:\.\d+)?)s\s*/\s*CD\s*(\d+(?:\.\d+)?)s")
    for line in table_rows:
        columns = line.strip().split("\t")
        rank = FULL_RANK_NAMES.get(columns[0])
        if len(columns) != 4 or not rank or rank in bible_rows:
            errors.append(f"施法表术阶重复或行格式错误 {line}")
            continue
        fields = columns[1:]
        if rank == "GOD":
            if fields[1:] != ["不可用", "不可用"] or " + 魔法阵" not in fields[0]:
                errors.append("神级须保留完整咏唱加魔法阵，截短与无咏唱不可用")
            fields = [fields[0].replace(" + 魔法阵", "")]
            source = re.search(r"case\s+GOD\b.*?new\s+Timing\(([^)]+)\)", mode, re.S)
        else:
            source = re.search(rf"case\s+{rank}\s*->\s*row\(([^)]+)\)", mode)
        pairs = [row_pattern.fullmatch(field) for field in fields]
        if not all(pairs) or not source or not re.fullmatch(r"[\d,\s]+", source[1]):
            errors.append(f"{rank} 咏唱/CD 或 ChantMode 定义无法解析")
            continue
        ticks = [float(v) * 20 for pair in pairs for v in pair.groups()]
        actual = [int(v) for v in re.findall(r"\d+", source[1])]
        if actual != ticks:
            errors.append(f"{rank} 咏唱/CD 不符，ChantMode 为 {actual}，设定存档为 {ticks} tick")
        bible_rows[rank] = (int(ticks[0]), int(ticks[1]))
    expected_ranks = set(FULL_RANK_NAMES.values())
    if set(bible_rows) != expected_ranks:
        errors.append(f"设定存档施法表缺少阶位 {sorted(expected_ranks - set(bible_rows))}")
        return errors

    for spell_name in FORMAL_DESCRIPTION_SPELLS:
        path = spell_dir / f"{spell_name}.json"
        try:
            spell = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            errors.append(f"正式法术缺少可解析定义 {spell_name}.json")
            continue
        rank = str(spell.get("rank", "")).upper()
        if rank not in expected_ranks:
            errors.append(f"{spell_name}.json 的术阶无法映射到完整咏唱表: {rank}")
            continue
        expected = bible_rows[rank]
        actual = (spell.get("chant_ticks"), spell.get("recovery_ticks"))
        if actual != expected:
            errors.append(f"{spell_name}.json 完整咏唱/CD 为 {actual}，设定存档应为 {expected}")
    return errors


def check_chant_reload(source: Path, expected: set[str], timings: dict) -> list[str]:
    """Only the reload loop reads the files. The timing switches also mention the spell IDs."""
    try:
        spell = (source / "magic/core/Spell.java").read_text(encoding="utf-8")
        loader = (source / "client/ChantResources.java").read_text(encoding="utf-8")
    except OSError as exc:
        return [f"无法核对客户端咏文载入清单 {exc}"]
    spell = JAVA_NON_CODE.sub(lambda m: " " if m[0].startswith("/") else m[0], spell)
    ids = dict(re.findall(r'\bString\s+(\w+)\s*=\s*"([\w:./-]+)"', spell))
    loop = re.search(r"\bfor\s*\(\s*(?:String|var)\s+\w+\s*:\s*List\s*\.\s*of\s*\(([^()]*)\)\s*\)",
                     JAVA_NON_CODE.sub(" ", loader))
    if not loop:
        return ["无法解析 ChantResources 的客户端咏文载入清单"]
    loaded = {ids.get(key) for key in re.findall(r"\bSpell\s*\.\s*(\w+)", loop[1])}
    errors = [f"客户端咏文载入清单缺少 {name}" for name in sorted(expected - loaded)]
    # Already-shortened source verses are played intact at both speeds.
    compact = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", loader))
    if ("if(id.equals(Spell.ICE_LANCE))" not in compact
            or "loaded.put(spell,newChantWords(text,verse));" not in compact
            or '"chant/shortened/"' not in loader):
        errors.append("冰枪须加载独立的双语截短咒文")
    choice = compact.rpartition("loaded.put(spell,")[2].partition("?newChantWords(text,text):ChantWords.of(text)")[0]
    intact = set(re.findall(r"id\.equals\(Spell\.(\w+)\)", choice))
    required = {"FLOOD", "ICICLE_EDGE", "ICICLE_FIELD", "ICE_FORTRESS", "WATER_SPLASH"}
    if intact != required or "?newChantWords(text,text):ChantWords.of(text)" not in compact:
        errors.append(f"两档共用截短咒文应为 {sorted(required)}，实际 {sorted(intact)}")
    # A listed spell can still be skipped at reload if its line count or clock fell back to default.
    for field, index in (("duration", 0), ("expectedLines", 1)):
        switch = re.search(rf"int\s+{field}\s*=\s*switch\s*\(id\)\s*\{{([^}}]+)\}}", JAVA_NON_CODE.sub(" ", loader))
        fallback = switch and re.search(r"default\s*->\s*(\d+)", switch[1])
        if not fallback:
            errors.append(f"无法核对客户端咏文 {field}")
            continue
        cases = {ids.get(key): int(value)
                 for keys, value in re.findall(r"case\s+([\w\s.,]+)->\s*(\d+)", switch[1])
                 for key in re.findall(r"Spell\.(\w+)", keys)}
        for name in sorted(expected):
            actual = cases.get(name, int(fallback[1]))
            target = timings.get(name, (None, None))[index]
            if actual != target:
                errors.append(f"客户端咏文 {name} {field} 应为 {target}，实际 {actual}")
    return errors


def check_book_counts(root: Path, definitions: dict, chinese: dict) -> list[str]:
    """Catch an outdated shelf in the registration notes or player guide before launching Minecraft."""
    try:
        rules = (root / "RULES.md").read_text(encoding="utf-8")
        guide = (root / "README.md").read_text(encoding="utf-8")
    except OSError as exc:
        return [f"无法核对教科书数量 {exc}"]
    entry = next((line for line in rules.splitlines() if line.startswith("| 物品 / 物品标签 / 创造页 |")), "")
    counts = {}
    for spell in definitions.values():
        school = spell.get("school")
        label = chinese.get(f"magic.{MOD_ID}.school.{school}", school)
        counts[label] = counts.get(label, 0) + 1
    errors = []
    for label, total in counts.items():
        if not re.search(rf"{re.escape(str(label))}\s*{total}\b", entry):
            errors.append(f"RULES 注册清单与正式教科书数量不符，应为{label} {total}")
    earth = next((row for row in rules.splitlines() if row.startswith("| 土系法术 → 效果 |")), "")
    for key, spell in definitions.items():
        if spell.get("school") == "earth" and f"`{key}`" not in earth:
            errors.append(f"RULES 土系注册清单缺少 {key}")
    if not re.search(rf"新玩家未学任何术。{len(definitions)} 本教科书", rules):
        errors.append("RULES 新玩家说明中的教科书数量已过期")
    for unit in ("本教科书", "门魔术"):
        if not re.search(rf"(?<!\d){len(definitions)}\s*{unit}", guide):
            errors.append(f"README 与正式清单不符，应为 {len(definitions)} {unit}")
    # The server probe used to pin the previous shelf and affordable count. Flag a
    # reintroduced literal before starting a server, even when the guide is current.
    test = root / "src/gameTest/java" / PKG / "magic/runtime/MergedSpellBookGameTests.java"
    body = test.read_text(encoding="utf-8") if test.is_file() else ""
    prices = body.partition("void bookPricesSurviveOwnerSyncAndMatchCastingAtEveryMastery(")[2].partition("@GameTest")[0]
    if not prices or re.search(r"(?:TEXTBOOKS\.size\(\)|affordable)\s*==\s*\d+", prices):
        errors.append("教材价格 GameTest 应按正式目录比较书架和可用术式，不能写死旧数量")
    # The in-game creative tab probe must not freeze a second copy of the current shelf.
    probe = test.with_name("PlayerSpellGameTests.java")
    code = JAVA_NON_CODE.sub(" ", probe.read_text(encoding="utf-8")) if probe.is_file() else ""
    order = code.partition("void creativeBooksMatchShippedCatalogInOrder(")[2].partition("@GameTest")[0]
    if not re.search(r"expected\s*=\s*SpellData\.catalog\(\)\.all\(\)\.stream\(\)\.map\(Spell::id\)", order):
        errors.append("创造栏顺序 GameTest 必须按正式目录取书，禁止写死旧书架")
    # A surviving row from just one sister branch may still display a correct headline count.
    live = guide.partition("## 已实装的 ")[2].partition("## 未来的魔术")[0]
    visible = {}
    for school, *cells in (row.strip("|").split("|") for row in live.splitlines() if row.startswith("| ")):
        if school.strip() not in counts:
            continue
        for rank, cell in zip(FULL_RANK_NAMES, cells):
            for title in cell.strip().split("、"):
                if title != "—":
                    name = title.partition("（")[0]
                    if name in visible:
                        errors.append(f"README 实装表重复列出 {name}")
                    visible[name] = school.strip(), FULL_RANK_NAMES[rank].lower()
    expected = {chinese.get(data.get("name")):
                (chinese.get(f"magic.{MOD_ID}.school.{data.get('school')}"), data.get("rank"))
                for data in definitions.values()}
    future = guide.partition("## 未来的魔术")[2].partition("</details>")[0]
    pending = [name.strip() for row in future.splitlines() if row.startswith("| ")
               and not row.startswith(("| 系别 ", "| ---")) for name in row.split("|")[2].split("、")]
    overlap = set(pending).intersection(expected)
    if overlap:
        errors.append(f"README 未来清单重复列出已实装魔术 {sorted(overlap)}")
    if not pending or f"尚未实装的 {len(pending)} 项" not in future:
        errors.append(f"README 尚未实装的数量应为 {len(pending)}")
    if "岩炮弹" in future.partition("<details>")[0]:
        errors.append("README 展望仍把岩炮弹列为未来魔术")
    cannon = live.partition("**岩炮弹（Stone Cannon）**")[2].partition("\n")[0]
    if not all(part in cannon for part in ("earth_stone_cannon", "`K`", "加入栏", "`V`", "`R`")):
        errors.append("README 岩炮弹应区分 K 装栏、V 换术和 R 施法")
    water_row = next((line for line in rules.splitlines() if line.startswith("| 水系法术 → 效果 |")), "")
    if "`water_water_cannon`" not in water_row:
        errors.append("RULES 水系注册清单缺少 water_water_cannon")
    water = live.partition("**水炮（Water Cannon）**")[2].partition("**水流（Flood Flush）**")[0]
    if not all(x in water for x in ("water_water_cannon", "12 点魔力", "32 格", "14 点伤害", "威力 2", "遇石墙停下")):
        errors.append("README 水炮须列出独立授术、魔力、射程、单体伤害与破墙边界")
    if visible != expected:
        errors.append(f"README 实装表的术名、系别或等级与正式数据不同 {set(visible.items()) ^ set(expected.items())}")
    return errors


def check_sibling_clients(root: Path, source: Path) -> list[str]:
    """Follow a spell through its selector and art. Two compiling branches can share the wrong ID."""
    errors = []
    try:
        client = source / "client"
        rock = (root / "dev/rock-bullet/java/RockBulletCheck.java").read_text(encoding="utf-8")
        wind = (root / "dev/sonic-boom/java/SonicBoomCheck.java").read_text(encoding="utf-8")
        wind_pixels = (root / "dev/sonic-boom/verify.py").read_text(encoding="utf-8")
        wind_launch = (root / "dev/sonic-boom/check.gradle").read_text(encoding="utf-8")
        falls_launch = (root / "dev/waterfall/check.gradle").read_text(encoding="utf-8")
        raw = (client / "ui/PaperScreen.java").read_text(encoding="utf-8")
        paper = JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], raw)
        chant = JAVA_NON_CODE.sub(" ", (client / "ClientChant.java").read_text(encoding="utf-8"))
        bindings = dict(re.findall(r'\b(\w+)\s*=\s*ResourceLocation\.parse\(Spell\.(\w+)\)', chant))
        images = dict(re.findall(r'\b(\w+)\s*=\s*art\("(\w+)"\)', paper))
        routes = dict(re.findall(r'case\s+Spell\.(\w+)\s*->\s*(\w+);', paper))
        for key, image, method, renderer in (
                ("SONIC_BOOM", "wind_sonic_boom", "sonicBoom", "SonicWaveRenderer"),
                ("SONIC_BLAST", "wind_sonic_blast", "sonicBlast", "SonicWaveRenderer"),
                ("ROCK_BULLET", "earth_rock_bullet", "rockBulletProgress", "RockBulletRenderer"),
                ("STONE_CANNON", "earth_stone_cannon", "stoneCannon", "StoneCannonRenderer"),
                ("TORNADO", "wind_tornado", "tornadoProgress", "ClientTornado"),
                ("SANDSTORM", "earth_sandstorm", "sandstormProgress", "ClientSandstorm"),
                ("ICE_LANCE", "water_ice_lance", "iceLanceProgress", "IceLanceRenderer"),
                ("ICE_PILLAR", "water_ice_pillar", "icePillarProgress", "ClientField"),
                ("WATER_CANNON", "water_water_cannon", "waterCannonProgress", "ClientWaterCannon"),
                ("ICICLE_EDGE", "water_icicle_edge", "edgeProgress", "IcicleEdgeRenderer"),
                ("ABSOLUTE_ZERO", "water_absolute_zero", "absoluteZeroProgress", "ClientAbsoluteZero"),
                ("ICE_FORTRESS", "water_ice_fortress", "iceFortressProgress", "ClientIceFortress"),
                ("WATER_SPLASH", "water_splash", "splashProgress", "ClientWaterSplash"),
                ("WATERFALL", "water_waterfall", "waterfallProgress", "ClientWaterfall"),
                ("ICICLE_FIELD", "water_icicle_field", "fieldProgress", "ClientField")):
            body = chant.partition(f" {method}(")[2].partition("}")[0]
            selectors = re.findall(r"(\w+)\.equals\(motion\.effect\(\)\)", body)
            vfx = JAVA_NON_CODE.sub(" ", (client / f"vfx/{renderer}.java").read_text(encoding="utf-8"))
            if [bindings.get(s) for s in selectors] != [key] or f"ClientChant.{method}(" not in vfx:
                errors.append(f"施法动作串术 {key} 应由 {renderer} 读取 {method} 对应的独立效果")
            if images.get(routes.get(key)) != image:
                errors.append(f"K 与教材插画串术 {key} 应显示 {image}")
    except OSError as exc:
        return [*errors, f"无法核对施法动作和插画 {exc}"]

    lance_verifier = root / "dev/ice-lance/verify_frames.py"
    lance_pixels = lance_verifier.read_text(encoding="utf-8") if lance_verifier.is_file() else ""
    if ("pitch = math.atan2(1.62, 8) if roof else math.radians(5)" not in lance_pixels
            or "check_tips(path, measurements)" not in lance_pixels.partition("def verify(path):")[2]):
        errors.append("冰枪判图须按地面和生物各自的俯角校对同帧枪尖投影")
    falls = (root / "dev/waterfall/java/WaterfallCheck.java").read_text(encoding="utf-8")
    if ("START[count] = data.startedAt(mouth(count));" not in falls or "age == 479 || age == 480" not in falls
            or "data.wet(mouth(i), tick)" not in falls or "data.wet(mouth(i).below(), tick)" not in falls):
        errors.append("水瀑实机须以真实出水刻查 479、480 和下游余水，不能从观察到的下一刻起算")

    # The observer on the bank is inside the water path but over 96 blocks from the outlet.
    service = (source / "magic/runtime/Waterfalls.java").read_text(encoding="utf-8")
    delivery = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", service)).partition("newWaterfallView(")[2].partition("extinguish(")[0]
    if ("flow.bounds().inflate(" not in delivery or "PacketDistributor.sendToPlayer(" not in delivery
            or "PacketDistributor.sendToPlayersNear(" in delivery):
        errors.append("水瀑高落差必须向水路附近的玩家同步，不能只按出水口距离发包")

    falls_vfx = (source / "client/vfx/ClientWaterfall.java").read_text(encoding="utf-8")
    if ("cell.sheet()" not in falls_vfx or "flow.at(below).sheet()" not in falls_vfx
            or "getFluidState(below).getHeight" not in falls_vfx):
        errors.append("水瀑末格须画到原池或熔岩液面，不能悬空断流")
    # Snapshot positions and rendered positions can differ by a full simulation step.
    if "shot.xOld + partial * (shot.getX() - shot.xOld)" not in rock or "Math.abs(renderedX -" not in rock:
        errors.append("石弹侧视取样须按画面插值位置判断，不能使用下一刻的坐标")
    # The first matching frame owns the PNG. A tick-based camera switch can be later than release.
    camera = re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], rock))
    if ('CAPTURES.contains("third"))mc.options.setCameraType(CameraType.FIRST_PERSON);' not in camera
            or 'getCameraType()==CameraType.THIRD_PERSON_BACK)picture="third";' not in camera
            or 'getCameraType()==CameraType.FIRST_PERSON)picture="shortened";' not in camera):
        errors.append("石弹截短取帧须在第三人称蓄力留帧后切回第一人称，并按实际视角选帧")
    if 'if (front) frame.writeToFile(REPORT.resolveSibling("front-" + index' not in wind:
        errors.append("真空波正面波形需保留同一刻内的连续帧，不能只拍每刻第一帧")

    if not all(token in wind_pixels for token in ('4 <= distance <= 6 and row.endswith(" flight")',
            'frames["flight"], coverage = flight(root)', 'near.append((ring(mask),',
            '(coverage, count, radius), _, selected = max(near)', 'return read(selected), coverage')):
        errors.append("真空波的环形波面、亮度与 HUD 须取自首发 4 至 6 格的同一帧")

    if ("file('dev/sonic-boom/verify.py').absolutePath, run.absolutePath" not in wind_launch
            or not re.search(r"if\s*\(pixels\.result\.get\(\)\.exitValue != 0\)\s*\{[^}]*throw new GradleException",
                             wind_launch)):
        errors.append("真空波实机须对本轮截图执行像素检查，并将失败传回 runClient")

    # A generic Python exit code hides which waterfall frame failed.
    if (not all(part in falls_launch for part in ("reopen ? [] : ['--bank']", "ignoreExitValue = true",
            "file('dev/waterfall/verify.py').absolutePath] + flags + [run.absolutePath]"))
            or not re.search(r"if\s*\(pixels\.result\.get\(\)\.exitValue != 0\)\s*\{[^}]*"
                             r"println pixels\.standardError\.asText\.get\(\)[^}]*throw new GradleException",
                             falls_launch)):
        errors.append("水瀑重进与池岸判图必须把具体失败原因和失败状态传回 runClient")

    # Independent init scripts may use the same output even when Git reports no shared files.
    outputs = {}
    for path in sorted((root / "dev").glob("*/check.gradle")):
        gradle = path.read_text(encoding="utf-8")
        for folder in re.findall(r"""(?m)^\s*layout\.buildDirectory\.set\(file\(['"]([^'"]+)['"]\)\)""", gradle):
            key = folder.rstrip("/").casefold()
            other = outputs.setdefault(key, path.parent.name)
            if other != path.parent.name:
                errors.append(f"实机驱动共用构建目录 {folder} 影响 {other} 和 {path.parent.name}")
    return errors


def check_textbook_probes(root: Path, definitions: dict) -> list[str]:
    """Dev clients run outside the ordinary build. Catch stale book/character setup before launch."""
    errors = []
    dev = root / "dev"
    hover = (dev / "textbooks/java/TooltipCheck.java").read_text(encoding="utf-8")
    if ("int expectedSamples = 2 * EFFECTS.size() + 1;" not in hover
            or "require(samples == expectedSamples," not in hover):
        errors.append("悬停样本数须随书目变化，双语各一次加生存背包一次")
    shelf = (dev / "textbooks/java/TextbookCheck.java").read_text(encoding="utf-8")
    non_damage = hover.partition("if (!Set.of(")[2].partition(").contains(entry.id())")[0]
    pixels = (dev / "textbooks/verify_tooltips.py").read_text(encoding="utf-8")
    damage = pixels.partition("damaging = not spell.endswith(")[2].partition("))")[0]
    if not all(suffix in damage for suffix in ('"_physical_shield"', '"_confinement_barrier"')):
        errors.append("两种结界教材的悬停判图均不应要求伤害色")
    if '"_lance"' in damage or '":earth_lance"' not in damage or 'Spell.ICE_LANCE' in non_damage:
        errors.append("悬停判图只应排除无伤害的土枪，不能把水系冰枪按 _lance 后缀排除")
    if "Spell.ICICLE_FIELD" in non_damage or '"_icicle_field"' in damage:
        errors.append("冰结领域已有持续冰冻伤害，悬停与像素检查不能再排除伤害色")
    if "Spell.ICE_PILLAR" not in non_damage or '"_ice_pillar"' not in damage:
        errors.append("冰柱为无伤害掩体，悬停和像素检查须同步")
    # Check the actual inventory command and the received item, independently of shelf order.
    probe = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", shelf))
    if "super.render(g,-1,-1,partial);" not in probe:
        errors.append("书架封面取证时须移开指针，避免第三排悬停框遮住其他教材")
    if (re.search(r"(?:ModItems\.TEXTBOOKS|shelf)\.get\(\d+\)", probe)
            or "item.get().spellId().equals(Spell.LIGHTNING)" not in probe
            or "!book.spellId().equals(Spell.LIGHTNING)" not in probe):
        errors.append("生存悬停取书和到手校验都须按雷光 ID 定位，不能写死教材格号")
    # Check exact identities, since dropping a case and adding a duplicate can preserve the total.
    constants = (root / "src/main/java" / PKG / "magic/core/Spell.java").read_text(encoding="utf-8")
    ids = dict(re.findall(r'\bString\s+(\w+)\s*=\s*"' + MOD_ID + r':(\w+)"', constants))
    stats = re.findall(r"Map\.entry\(\s*Spell\.(\w+)", JAVA_NON_CODE.sub(" ", hover))
    if sorted(ids.get(key, key) for key in stats) != sorted(definitions):
        errors.append("中英文悬停样本必须一一覆盖正式术式")
    # Adjacent entries can merge cleanly by ID while one keeps an old set of numbers.
    # Ignore commented-out samples. The live client also checks labels for equal values.
    samples = JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], hover)
    samples = dict(re.findall(r'Map\.entry\(\s*Spell\.(\w+)\s*,\s*"([\d. ]+)"\s*\)', samples))
    for spell, name, expected in (
            ("ICE_FORTRESS", "冰砦", "7 4 1 24 24"),
            ("WATER_CANNON", "水炮", "14 32 1 40 4 2"),
            ("WATER_SPLASH", "水蒸", "32 6 24 2"),
            ("ICICLE_FIELD", "冰结领域", "1 1 32 6 5 24"),
            ("ABSOLUTE_ZERO", "绝对零度", "16 6"),
            ("SONIC_BLAST", "爆音冲击波", "15 32 15 40 3 7"),
            ("SONIC_BOOM", "真空波", "11 32 4 40 4"),
            ("ICE_LANCE", "冰枪", "14 32 4 0.4"),
            ("ICE_PILLAR", "冰柱", "2 2 4 32 0.2 24"),
            ("WIND_BLAST", "强风", "8 8"),
            ("ICICLE_EDGE", "冰霜刃", "11 32 5 32"),
            ("FLAME_SLICE", "火断", "5 24 4 25"),
            ("SQUALL", "大雨", "64 48 36 50"),
            ("TORNADO", "龙卷", "48 48"),
            ("SANDSTORM", "沙暴", "2 23 46 3 2 48 24 12 3 2 48")):
        if samples.get(spell) != expected:
            errors.append(f"{name}悬停样本应按显示顺序核对 {expected}，实际为 {samples.get(spell)}")
    # ModDevGradle's RunModel.systemProperty needs a String value, even for boolean switches.
    launch = dev / "textbooks/check.gradle"
    if not launch.is_file() or not re.search(
            r"^\s*systemProperty 'mushoku\.textbooks\.tooltips', tooltips\.toString\(\)\s*$",
            launch.read_text(encoding="utf-8"), re.M):
        errors.append("悬停实机开关必须以字符串传给 RunModel.systemProperty")
    stale = re.compile(r"ModItems\.[A-Z_]+_BOOK\b|SpellUiPackets\.(?:Learn|Outcome|Result)\b"
                       r"|:spell_book_(?:water|fire|wind|earth|healing|detoxification|barrier)\b")
    for path in dev.rglob("*"):
        if path.suffix in (".java", ".txt") and stale.search(path.read_text(encoding="utf-8")):
            errors.append(f"开发检查仍引用旧教材或学习协议 {path.relative_to(root)}")
    # The barrier check uses the same setup for a fresh pool and a reopened one.
    path = dev / "confinement/java/ConfinementCheck.java"
    setup = path.read_text(encoding="utf-8") if path.is_file() else ""
    shared = setup.partition("void setup(ServerPlayer p)")[2].partition("if (REOPEN)")[0]
    if not re.search(r"PlayerMana\.setCap\(p, 100\);\s*PlayerMana\.fill\(p\);", shared):
        errors.append("结界首次与重启实机检查都需预设 100 点施法魔力")
    # Slice 2c drains one full pool before the storm. Count the actual inputs, not its log label.
    script = dev / "storm2c/scripts/acceptA.txt"
    steps = script.read_text(encoding="utf-8") if script.is_file() else ""
    practice, marker, rest = steps.partition("expectwater 100\n")
    pool = re.search(r"^cmd mushoku mana max @s (\d+)\ncmd mushoku mana fill @s$", practice, re.M)
    cost = definitions.get("water_waterball", {}).get("mana")
    casts = practice.splitlines().count("keydown r")
    if (not marker or casts != 100 or not pool or type(cost) is not int or int(pool[1]) != casts * cost
            or "cmd mushoku mana max @s 100\ncmd mushoku mana fill @s" not in rest.partition("addstorm")[0]):
        errors.append(f"豪雷实机练习需按水弹实际耗魔供魔，100 发 × {cost} 点，"
                      f"当前准备 {pool[1] if pool else '未知'} 点，完成后应恢复 100 点上限")
    return errors


def check_textbook_tooltips(code, ids, definitions, assets, resource):
    """Every registered book needs a live hover route, its own stats and both localizations."""
    errors = []
    tip = code("client/ui/TextbookTooltip.java")
    effects = code("client/ui/BookEffects.java")
    if not all(token in tip for token in ("value=Dist.CLIENT", "@SubscribeEventpublicstaticvoidhover(ItemTooltipEvent",
            "instanceofSpellBook", "view.find(book.spellId())", "spell.school()==book.school()",
            "event.getToolTip().addAll(", "entry.mana()", "BookEffects.rows(entry)", "ChantMode.values()",
            "timing.chantTicks()", "timing.recoveryTicks()")):
        errors.append("教科书悬停必须绑定本书术式，直接显示耗魔、专属效果与三档咏唱及冷却")
    cases = {ids.get(key, key) for group in re.findall(r"case(Spell\.\w+(?:,Spell\.\w+)*)->", effects)
             for key in re.findall(r"Spell\.(\w+)", group)}
    if cases != set(definitions):
        errors.append(f"悬停效果与正式术式不符 {sorted(cases ^ set(definitions))}")
    spray = effects.partition("caseSpell.FLAMETHROWER->")[2].partition("caseSpell.")[0]
    if not (spray.endswith(");") and all(term in spray for term in (
            "area(Flamethrower.DAMAGE,Flamethrower.RANGE)", 'field("angle",text("degrees",Flamethrower.ANGLE)',
            'time("flight",Flamethrower.FLIGHT)', 'blocks("end_height",Flamethrower.HEIGHT)'))):
        errors.append("火焰放射悬停分支须完整结束并绑定范围伤害、射程、扇角、飞行时间和末端高度")
    boom = effects.partition("caseSpell.SONIC_BOOM->")[2].partition(";")[0]
    if not all(field in boom for field in ("pierce(SonicBoom.DAMAGE,SonicBoom.RANGE)",
            'blocks("wave_width",2*SonicBoom.HALF_SPAN)', 'speed(SonicBoom.SPEED)', 'blocks("wind_push",SonicBoom.PUSH_BLOCKS)')):
        errors.append("真空波悬停须显示本术的伤害、射程、波宽、速度与击退，不能借用破墙数值")
    sonic = effects.partition("caseSpell.SONIC_BLAST->")[2].partition(";")[0]
    if not all(field in sonic for field in ("area(SonicBlast.DAMAGE,SonicBlast.RANGE)",
            'blocks("max_width",SonicBlast.WIDTH)', 'speed(SonicBlast.SPEED)',
            'value("wall_layers",SonicBlast.LAYERS,DETAIL)', 'blocks("blast_lift",SonicBlast.LIFT_BLOCKS)')):
        errors.append("爆音冲击波悬停须绑定伤害、射程、宽度、速度、层数和平射高度")
    water = effects.partition("caseSpell.WATER_CANNON->")[2].partition(";")[0]
    if not all(token in water for token in ("hit(WaterCannon.DAMAGE,WaterCannon.RANGE)",
            "projectile(WaterCannon.RADIUS,WaterCannon.SPEED)",
            'blocks("wind_push",WaterCannon.PUSH_BLOCKS)', "power(WaterCannon.POWER)")):
        errors.append("水炮悬停需取实际伤害、射程、直径、速度、推距和爆炸威力")
    burst = effects.partition("caseSpell.ICICLE_BREAK->")[2].partition(";")[0]
    if not all(field in burst for field in (
            "hit(IcicleBreak.DAMAGE,IcicleBreak.RANGE)", 'value("icicles",IcicleBreak.SHARDS,DETAIL)',
            "speed(IcicleBreak.SPEED)", "power(IcicleBreak.POWER)")):
        errors.append("冰霜击悬停须显示一次伤害、射程、冰锥数、速度、爆炸威力")
    lance = effects.partition("caseSpell.ICE_LANCE->")[2].partition(";")[0]
    if not all(field in lance for field in ("hit(IceLance.DAMAGE,IceLance.RANGE)",
                                             'blocks("field_height",IceLance.HEIGHT)',
                                             'time("lance_frost",IceLance.FROST_TICKS)')):
        errors.append("冰枪悬停须显示单次直击伤害、射程、最大高度和结霜时间")
    edge = effects.partition("caseSpell.ICICLE_EDGE->")[2].partition(";")[0]
    if not all(field in edge for field in ("pierce(IcicleEdge.DAMAGE,IcicleEdge.RANGE)",
                                            'blocks("blade",IcicleEdge.WIDTH)', "speed(IcicleEdge.SPEED)")):
        errors.append("冰霜刃悬停须显示伤害、射程、刃宽与速度")
    warmth = effects.partition("caseSpell.HEAT_HAND->")[2].partition(";")[0]
    if not all(field in warmth for field in (
            'blocks("melt_range",HeatHand.RANGE)', 'blocks("melt_radius",HeatHand.MELT_RADIUS)',
            'blocks("warm_radius",HeatHand.RADIUS)', 'time("warm_duration",HeatHand.DURATION)')):
        errors.append("灼热手悬停须区分瞄准距离、冰雪半径、取暖半径和防冻时长")
    # Shape 4 is the separate Flamethrower fan. A clean Java merge can still
    # route a warm hand through its spray shader if both branches claim that ID.
    volume = code("client/vfx/FireVolume.java").partition("staticvoidwarmth(")[2].partition("}")[0]
    shader = (assets / "shaders/core/burning_place.fsh").read_text(encoding="utf-8")
    if (",null,5,Vec3.ZERO)" not in volume or not re.search(
            r"if\s*\(Motion\.y\s*==\s*5\.0\)\s*return warmth\(p\);", shader)):
        errors.append("灼热手体积形态必须在 Java 和着色器同时使用 5，避让火焰放射的 4")
    rock = effects.partition("caseSpell.ROCK_BULLET->")[2].partition("caseSpell.")[0]
    if rock != ("List.of(hit(RockBullet.DAMAGE,RockBullet.RANGE),"
                "projectile(RockBullet.RADIUS,RockBullet.SPEED));"):
        errors.append("石弹悬停分支应独立结束，按实装列出直击、射程、直径和射速")
    arrow = effects.partition("caseSpell.WATER_ARROW->")[2].partition("caseSpell.")[0]
    if arrow != ('List.of(hit(WaterArrow.DAMAGE,WaterArrow.RANGE),'
                 'row(blocks("arrow_length",WaterArrow.LENGTH),speed(WaterArrow.SPEED)));'):
        errors.append("水矢悬停应绑定直击伤害、射程、矢长和速度")
    ice = effects.partition("caseSpell.ICE_SMASH->")[2]
    ice = re.split(r"caseSpell\.|default->", ice, maxsplit=1)[0]
    if not all(field in ice for field in ("hit(IceSmash.DAMAGE,IceSmash.RANGE)",
            "projectile(IceSmash.RADIUS,IceSmash.SPEED)", 'time("ice_fade",IceSmash.BLOOM_TICKS)')):
        errors.append("冰击悬停应分别绑定直击伤害、射程、直径、速度及冰晶消散时间")
    # Placement clearance and the invisible barrier height are independent. A valid translation
    # and a complete catalog alone let the old volume-only tooltip survive a clean merge.
    seal = effects.partition("caseSpell.PHYSICAL_SHIELD,Spell.CONFINEMENT->")[2]
    seal = re.split(r"caseSpell\.|default->", seal, maxsplit=1)[0]
    geometry = code("magic/core/Confinement.java")
    cast = code("magic/runtime/ConfinementCast.java")
    if ("intCLEARANCE=1;" not in geometry or "intHEIGHT=4;" not in geometry
            or "origin.y+Confinement.CLEARANCE" not in cast or "y<HEIGHT" not in geometry):
        errors.append("封锁结界应以 1 格净空布阵，保留 4 格封锁高度")
    if ('blocks("clearance",Confinement.CLEARANCE)' not in seal
            or 'blocks("seal_height",Confinement.HEIGHT)' not in seal or '"volume"' in seal):
        errors.append("封锁结界悬停须分别显示布阵净空 1 格和封锁高度 4 格，不能沿用旧体积")
    if ("caseSpell.LIGHTNING->storm(StormParams.LIGHTNING,true)" not in effects
            or "caseSpell.STORM->storm(StormParams.DEFAULT,false)" not in effects
            or 'time("clear",p.clearEnd())' not in effects):
        errors.append("雷光与豪雷的书籍悬停应分别使用各自的云散时刻")
    # Resolve field identifiers at their call sites. Compound values need their format arguments too.
    keys = set(re.findall(r'(?<!\.)(?:text|field|value|blocks|time)\("([a-z_]+)"', tip + effects))
    keys.update(("on_release", "read"))
    formats = {"minutes": 1, "seconds": 1, "distance": 1, "velocity": 1, "percent": 1,
               "prism": 3, "hits": 2, "degrees": 1}
    prefix = f"tooltip.{MOD_ID}."
    for loc in ("zh_cn", "en_us"):
        lang = resource(assets / "lang" / f"{loc}.json")
        clearance, height = ("净空", "封锁") if loc == "zh_cn" else ("clearance", "seal")
        if (clearance not in str(lang.get(prefix + "clearance", "")).lower()
                or height not in str(lang.get(prefix + "seal_height", "")).lower()):
            errors.append(f"{loc} 结界书需区分净空和封锁高度两项标签")
        for key in sorted(keys):
            label = lang.get(prefix + key, "")
            if (not label.strip() or "\n" in label or "§" in label
                    or label.replace("%%", "").count("%s") != formats.get(key, 0)):
                errors.append(f"教科书悬停 {loc} 的 {key} 缺失或格式错误")
    return errors


def check_textbooks(root, source, assets, data, definitions, resource):
    """Derive the shelf independently from shipped spell metadata. Test content is deliberately absent."""
    errors = []
    schools = "water fire wind earth healing detoxification divine barrier summoning".split()
    ranks = "beginner intermediate advanced saint king emperor god".split()

    def code(path):
        path = source / path
        java = path.read_text(encoding="utf-8") if path.is_file() else ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], java))

    def position(keys, value):
        return keys.index(value) if value in keys else len(keys)

    def sort_key(name):
        spell = definitions[name]
        return position(schools, spell.get("school")), position(ranks, spell.get("rank")), name

    ids = dict(re.findall(r'staticfinalString(\w+)="' + MOD_ID + r':(\w+)";', code("magic/core/Spell.java")))
    items = code("registry/ModItems.java")
    errors.extend(check_textbook_tooltips(code, ids, definitions, assets, resource))
    # The K panel includes unknown spells. Even a previously unlearned new page
    # changes which icon a single click must open in the client regression.
    paging = root / "dev/panel/java/PanelCheckRow.java"
    row = paging.read_text(encoding="utf-8") if paging.is_file() else ""
    order = re.search(r"var\s+beginners\s*=\s*List\.of\(([^)]+)\)", JAVA_NON_CODE.sub("", row))
    water = sorted(n for n, spell in definitions.items()
                   if spell.get("school") == "water" and spell.get("rank") == "beginner")
    if not order or [ids.get(key) for key in re.findall(r"Spell\.(\w+)", order[1])] != water:
        errors.append(f"K 面板水系初级翻页检查与当前目录不符，应依次覆盖 {water}")
    actual = [(school.lower(), ids.get(key)) for school, key in
              re.findall(r"book\(Spell\.School\.(\w+),Spell\.(\w+)\)", items)]
    expected = [(definitions[name].get("school"), name) for name in sorted(definitions, key=sort_key)]
    if not expected or actual != expected:
        errors.append(f"创造栏教科书必须逐术按系别、等级和 ID 排列，实际 {actual}")
    # A stale test catalog previously reached the independent server even with a correct creative tab.
    game = root / "src/gameTest/java" / PKG / "magic/runtime/PlayerSpellGameTests.java"
    fixture = re.sub(r"//[^\n]*|/\*.*?\*/", " ", game.read_text(encoding="utf-8"), flags=re.S) if game.is_file() else ""
    shelf = fixture.partition("void creativeBooksMatchShippedCatalogInOrder(")[2].partition("var expected")[2].partition(";")[0]
    if not all(term in shelf for term in ("SpellData.catalog().all().stream().map(Spell::id)",
            "!id.equals(SpellTestContent.WIND)", '!id.equals("mushoku_tensei_reborn:waterball_test_chapter")')):
        errors.append("独立服创造栏书序样本与正式目录不一致，请按系别、等级、ID 同步 PlayerSpellGameTests")
    if "ModItems.TEXTBOOKS.forEach(" not in code("registry/ModCreativeTabs.java"):
        errors.append("创造栏未使用有序的单术教材清单")
    reader = code("client/ui/PrimerScreen.java")
    if "view.find(book.spellId())" not in reader or "view.inSchool(" in reader or "book.school()" not in reader:
        errors.append("书页必须只取本书绑定的术式与系别")
    packets = code("magic/runtime/SpellUiPackets.java")
    player = code("magic/runtime/PlayerSpells.java")
    if ("learn_from_book" in packets or "book_result" in packets or "learnFromBook(" in player
            or "SpellProgress.LEGACY" in player or "SpellUiPackets.Learn" in reader
            or "SpellProgresslearn(" in code("magic/core/SpellProgress.java")):
        errors.append("魔术只能通过指令授予，禁止恢复读书学习或缺档自动授术")
    if "publicstaticfinalintMAX=10;" not in code("magic/core/Mana.java"):
        errors.append("新玩家的默认魔力上限必须是 10")

    # Full prices must reach the book even for a new reader whose cap is only 10.
    view = code("magic/core/SpellView.java")
    if ("newEntry(spell.id(),spell.name(),school,rank,spell.mana()," not in view
            or "b.writeVarInt(entry.mana())" not in packets
            or "Mana.spend(mana,spell.mana(),PlayerMana.cap(owner))" not in code("magic/runtime/PlayerChants.java")):
        errors.append("教科书和 K 面板必须同步术式原价，成功施法按同一额度扣魔")
    names = {"spell_book_" + name for name in definitions}
    for folder, ext in (("models/item", "json"), ("textures/item", "png")):
        found = {p.stem for p in (assets / folder).glob(f"spell_book_*.{ext}")}
        if names != found:
            errors.append(f"术式与 {folder} 教科书清单不一致 {sorted(names ^ found)}")
    for recipe in (data / "recipe").rglob("*.json"):
        if recipe.name.startswith("spell_book_") or f"{MOD_ID}:spell_book_" in recipe.read_text(encoding="utf-8"):
            errors.append(f"教科书只可通过创造栏或命令取得，发现配方 {recipe.name}")
    if any((data / "tags/item").glob("*_book_dye.json")):
        errors.append("仍存在已取消配方的教科书染料标签")
    covers = set()
    for item in sorted(names):
        model = resource(assets / "models/item" / f"{item}.json")
        if model != {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD_ID}:item/{item}"}}:
            errors.append(f"单术书模型未引用自己的封面 {item}")
        path = assets / "textures/item" / f"{item}.png"
        png = path.read_bytes() if path.is_file() else b""
        if png[:8] != b"\x89PNG\r\n\x1a\n" or png[16:24] != (64).to_bytes(4, "big") * 2 or png in covers:
            errors.append(f"教材应具有独立的 64×64 封面 {item}")
        covers.add(png)
    for loc in ("zh_cn", "en_us"):
        lang = resource(assets / "lang" / f"{loc}.json")
        prefix = f"item.{MOD_ID}."
        if {key.removeprefix(prefix) for key in lang if key.startswith(prefix + "spell_book_")} != names:
            errors.append(f"{loc} 的教科书物品名清单不符")
        for school, name in expected:
            title = lang.get(f"{prefix}spell_book_{name}", "")
            spell = lang.get(definitions[name].get("name"))
            label = lang.get(f"magic.{MOD_ID}.school.{school}")
            if not spell or not label or not title.endswith(" · " + spell) or not title.startswith(label):
                errors.append(f"{loc} 教科书名缺少对应系别或术名 {name}")
    return errors


def check_combined_spells(root: Path, source: Path, data: Path, definitions: dict[str, dict]) -> list[str]:
    """Check dispatch and study routes shared by the new chapters before starting Minecraft."""
    errors = []

    def code(path):
        try:
            java = path.read_text(encoding="utf-8")
        except OSError as exc:
            errors.append(f"无法核对组合施法入口 {exc}")
            return ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", java))

    probe = code(root / "dev/absolute-zero/java/AbsoluteZeroCheck.java")
    if ("voidcast(PlayerTickEvent.Postevent)" not in probe or "born=owner.level().getGameTime();" not in probe
            or "flash==born" not in probe or "s==119" not in probe or "s==120" not in probe):
        errors.append("绝对零度实机须从玩家发动刻和表现包共同计时，检查第 119、120 刻")
    zero = definitions.get("water_absolute_zero")
    zero_id = f"{MOD_ID}:water_absolute_zero"
    if zero != dict(id=zero_id, name=f"spell.{MOD_ID}.water_absolute_zero", school="water", rank="emperor",
                    mana=150, chant_ticks=900, recovery_ticks=160, activation="chant", effect=zero_id):
        errors.append("绝对零度必须是耗魔 150 的水系帝级，完整 900 刻、冷却 160 刻且动作同名")
    client = code(source / "client/vfx/ClientAbsoluteZero.java")
    if not (0 <= client.find("FieldFreeze.receiveClientDirect(") < client.find("if(age>=LIFE)return;")
            and "FieldFreeze.clearClient();" in client and "AbsoluteZeroBurst::register" in code(source / "Mushoku.java")):
        errors.append("绝对零度的客户端冻结应独立于闪光寿命，卸载时须清理")
    arrow = definitions.get("water_water_arrow", {})
    if arrow != dict(id=f"{MOD_ID}:water_water_arrow", name=f"spell.{MOD_ID}.water_water_arrow",
                     school="water", rank="beginner", mana=4, chant_ticks=100, recovery_ticks=0,
                     activation="chant", effect=f"{MOD_ID}:water_water_arrow"):
        errors.append("水矢须为水系初级，4 魔、100/0 tick、同名效果")
    if "caseSpell.WATER_ARROW->WaterArrow.RANGE;" not in code(source / "magic/core/Confinement.java"):
        errors.append("封锁结界缺水矢射程")
    arrow_art = root / "src/main/resources/assets" / MOD_ID / "textures/gui/magic/water_water_arrow.png"
    if (not arrow_art.is_file() or arrow_art.read_bytes()[16:24] != (96).to_bytes(4, "big") * 2
            or "caseSpell.WATER_ARROW->WATER_ARROW_ART;" not in code(source / "client/ui/PaperScreen.java")):
        errors.append("水矢缺少独立的 96×96 书页、K 面板和 HUD 插画")
    registry = code(source / "magic/runtime/SpellEffects.java")
    # An existing key can execute another spell if a conflict swapped only the method reference.
    for name, key, action in (
            ("water_ice_lance", "ICE_LANCE", "IceLanceEntity::launch"),
            ("water_squall", "SQUALL", "PlayerChants::activateStorm"),
            ("water_water_arrow", "WATER_ARROW", "WaterArrowEntity::launch"),
            ("water_water_shield", "WATER_SHIELD", "WaterShieldEntity::raise"),
            ("water_ice_smash", "ICE_SMASH", "IceSmashEntity::launch"),
            ("water_ice_blade", "ICE_BLADE", "IceBladeCast::activate"),
            ("water_ice_fortress", "ICE_FORTRESS", "IceFortressCast::activate"),
            ("water_splash", "WATER_SPLASH", "WaterSplashCast::activate"),
            ("water_icicle_field", "ICICLE_FIELD", "IcicleFieldCast::activate"),
            ("water_absolute_zero", "ABSOLUTE_ZERO", "AbsoluteZeroCast::activate"),
            ("water_waterfall", "WATERFALL", "Waterfalls::activate"),
            ("water_flood_flush", "FLOOD", "FloodFlush::launch"),
            ("fire_fireball", "FIREBALL_EFFECT", "FireballEntity::launch"),
            ("fire_heat_hand", "HEAT_HAND", "HeatHandCast::activate"),
            ("healing_healing", "HEALING", "PlayerChants::activateHealing"),
            ("healing_ex_healing", "EX_HEALING", "PlayerChants::activateHealing"),
            ("wind_sonic_boom", "SONIC_BOOM", "SonicBoomEntity::launch"),
            ("wind_wind_blast", "WIND_BLAST", "WindBlastCast::activate"),
            ("fire_flame_slice", "FLAME_SLICE", "FlameSliceEntity::launch"),
            ("fire_flamethrower", "FLAMETHROWER", "FlamethrowerEntity::launch"),
            ("wind_sonic_blast", "SONIC_BLAST", "SonicBlastEntity::launch"),
            ("water_water_cannon", "WATER_CANNON", "WaterCannonEntity::launch"),
            ("water_icicle_break", "ICICLE_BREAK", "IcicleBreakEntity::launch"),
            ("earth_rock_bullet", "ROCK_BULLET", "RockBulletEntity::launch"),
            ("earth_stone_cannon", "STONE_CANNON", "StoneCannonEntity::launch"),
            ("wind_tornado", "TORNADO", "PlayerChants::activateTornado"),
            ("earth_sandstorm", "SANDSTORM", "SandstormField::activate"),
            ("water_ice_pillar", "ICE_PILLAR", "IcePillarData::activate"),
            ("water_icicle_edge", "ICICLE_EDGE", "IcicleEdgeEntity::launch"),
            ("earth_pillar", "PILLAR", "EarthPillarEntity::launch"),
            ("earth_hedgehog", "HEDGEHOG", "EarthHedgehogEntity::launch"),
            ("barrier_physical_shield", "PHYSICAL_SHIELD", "PlayerChants::activateConfinement"),
            ("barrier_confinement_barrier", "CONFINEMENT", "PlayerChants::activateConfinement")):
        if registry.count(f"register(Spell.{key},") != 1 or f"register(Spell.{key},{action});" not in registry:
            errors.append(f"组合施法注册错误 {name} 应唯一指向 {action}")

    # A branch-local projectile still compiles with setOwner(), but will hit the near wall.
    # Check the object actually spawned, before even the first aiming ray for a locked shot.
    runtime = source / "magic/runtime"
    first_query = {"WaterCannon": ".focus(", "IceLance": ".aim(", "WaterBall": ".nearestHit(", "IcicleBreak": ".trace(", "EarthPillar": ".firstBlock("}
    for name in ("WaterBall", "WaterCannon", "IceLance", "IceSmash", "IcicleBreak", "IcicleEdge", "SonicBoom", "Fireball", "FlameSlice", "Flamethrower",
                 "ExFlame", "EarthHedgehog", "EarthPillar", "SonicBlast", "RockBullet", "StoneCannon"):
        entity = name + "Entity"
        body = code(runtime / (entity + ".java"))
        launch = body.partition("booleanlaunch(ServerPlayercaster){")[2]
        before = launch.partition(".addFreshEntity(")[0]
        if name in first_query:
            before = before.partition(first_query[name])[0]
        shot = re.search(r"\.addFreshEntity\((\w+)\)", launch)
        if (f"class{entity}extendsSpellProjectile" not in body or not shot
                or f"{shot[1]}.attackFrom(caster);" not in before):
            errors.append(f"穿界 {entity} 须在首次碰撞与生成前记录施法者发动位置")
        if name == "Fireball" and not re.search(
                r"if\((\w+)\.fireworks\)\1\.setOwner\(caster\);else\1\.attackFrom\(caster\);", before):
            errors.append("穿界 火球弹仅攻击模式记录发动位置，烟花仍应碰壁")

    lance = code(runtime / "IceLanceEntity.java")
    if any(word in lance for word in ("BlizzardStorm", ".setBlock(", ".setBlockAndUpdate(", ".explode(")):
        errors.append("冰枪不能接吹雪、放冰柱或爆炸")
    if ("if(!struck&&tip>swept)strike(level,owner,tip);" not in lance
            or "struck=true;" not in lance.partition("privatevoidstrike(")[2].partition("chosen.hurt(")[0]):
        errors.append("冰枪须在首次枪尖命中时封住后续伤害")
    blade = code(runtime / "IcicleEdgeEntity.java")
    if ("!state.requiresCorrectToolForDrops()" not in blade or "state.getDestroySpeed(level,pos)>=0" not in blade
            or "getMainHandItem()" in blade or "owner.isCreative()" in blade):
        errors.append("冰霜刃须按生存徒手采收判断，手持工具和创造模式不能放行石材")
    if ("backingLayer(" in blade or "CUTTABLE" in blade or (data / "tags/block/icicle_edge_cuttable.json").exists()):
        errors.append("冰霜刃应连续切开可采方块，禁止旧后排判厚或软材白名单")
    if not all(token in blade for token in ("!state.hasBlockEntity()", "owner.mayInteract(level,pos)",
            "BlockEvent.BreakEvent(", "level.getBlockState(hit.pos)!=hit.state", "level.destroyBlock(hit.pos,true,owner)")):
        errors.append("冰霜刃须保留容器、逐格保护、事件后复核和原版空手掉落")

    # Rechecking only the harvestable cells leaves the old stop distance on a retracted iron bar.
    sweep = blade.partition("while(!pending.isEmpty())")[2]
    if ("doubledistance=contact(level,sweep,context,cell.pos,current);" not in sweep
            or "stop=Math.min(stop,cell.distance)" not in sweep):
        errors.append("冰霜刃须在邻块破坏后按新形状复查不可采障碍的停点")
    before_break = sweep.partition("level.destroyBlock(")[0]
    if ("for(varpeer:pending)" not in before_break or "peer.distance>hit.distance+EPS" not in before_break
            or "BlockEvent.BreakEvent(level,peer.pos,peer.state,owner)" not in before_break):
        errors.append("冰霜刃须在切开任一端前检查同一接触面两端的保护否决")
    cases = root / "src/gameTest/java" / PKG / "magic/runtime"
    lance_tests = code(cases / "IceLanceGameTests.java")
    if ("crosshair(p,base(h).y+.5)" not in lance_tests or "varray=p.getLookAngle();" not in lance_tests
            or "mastery(Spell.School.WATER).equals(before)" not in lance_tests):
        errors.append("冰枪实测须按实际视线求落点，并与施法前水系熟练度比较")
    edge_tests = code(cases / "IcicleEdgeGameTests.java")
    if (not all(token in edge_tests for token in ("Blocks.IRON_BARS", "5.9375", "vetoAtTip(h,-2)", "vetoAtTip(h,2)"))
            or "sameWallKeepsSandstormAnchorAndDistinctCutLimits(" not in code(cases / "MergedSpellBookGameTests.java")):
        errors.append("须保留冰霜刃铁栏杆、双端保护和沙暴三术同墙实服回归")

    breach = code(runtime / "SonicBreach.java")
    if ("row==destination||row==last" not in breach or "last=row;" not in breach
            or "++count>=SonicBlast.LAYERS" not in breach or "spent(wave.position(),center)" not in breach):
        errors.append("爆音冲击波斜射须按已破墙层去重，不能一排两格消耗两层")
    candidates = breach.partition("cells.add(")[0]
    if ("state.requiresCorrectToolForDrops()" not in candidates or "state.getDestroySpeed(level,pos)<0" not in candidates
            or "BREAKABLE" in breach or (data / "tags/block/sonic_breakable.json").exists()):
        errors.append("爆音冲击波须在破坏前按徒手采收判定，禁止旧白名单或仅在掉落时排除工具方块")
    if ("Block.dropResources(cell.state,level,pos,null,owner,ItemStack.EMPTY)" not in breach
            or "isCreative()" in breach or "getMainHandItem()" in breach):
        errors.append("爆音冲击波生存和创造均按空手战利品表掉落")
    if ("BlockEvent.BreakEvent(" not in breach or "level.getBlockState(pos)!=cell.state)continue;" not in breach
            or "owner.mayInteract(level,pos)" not in breach or "state.hasBlockEntity()" not in breach):
        errors.append("爆音冲击波须逐格验权、跳过容器并复核方块状态")
    sonic = code(runtime / "SonicBlastEntity.java")
    front = code(source / "client/vfx/ClientSonicBlast.java")
    if ("entityData.set(IMPACT_TICK,tick);" not in sonic or "entityData.set(MATERIAL,contact.state());" not in sonic
            or sonic.count("entityData.set(MATERIAL,") != 1 or "debrisTick=wave.impactTick();" not in front):
        errors.append("爆音冲击波须保留最近破口材质，掉帧时按命中刻去重")
    if "levelEvent(2001" in breach or "ClientWater.budget(" not in front:
        errors.append("爆音冲击波碎屑必须受预算约束，不能给每块墙播放破碎事件")
    projectile = code(runtime / "SpellProjectile.java")
    if not all(token in projectile for token in (
            "attackOrigin=caster.getBoundingBox().getCenter();", "attackOrigin!=null&&!seal.contains(attackOrigin)",
            "buf.writeVec3(attackOrigin)", "buf.readBoolean()?buf.readVec3():null")):
        errors.append("穿界 应同步发动时的身体中心，逐阵判断并保留无来源时的碰撞")

    # A fresh write/read with a renamed key passes round-trip tests but loses existing worlds.
    for owner, storage, column, read, write in (
            ("GrownTrees", 'ATTACHMENTS.register("grown_trees",', "trees", "getList", "put"),
            ("TreeHistory", 'ATTACHMENTS.register("tree_cuts",', "cuts", "getList", "put"),
            ("Waterfalls", 'computeIfAbsent(FACTORY,Mushoku.MOD_ID+"_waterfalls")',
             "Outlets", "getLongArray", "putLongArray"),
            ("FloodWater", 'computeIfAbsent(FACTORY,Mushoku.MOD_ID+"_flood_water")',
             "Sources", "getLongArray", "putLongArray"),
            ("IcePillarData", 'computeIfAbsent(FACTORY,Mushoku.MOD_ID+"_ice_pillars")',
             "Cells", "getList", "put"),
            ("FieldIceData", 'computeIfAbsent(FACTORY,Mushoku.MOD_ID+"_icicle_fields")',
             "Ice", "getLongArray", "putLongArray"),
            ("FloodWater", "newFloodOrigin(", "Origins", "getList", "put"),
            ("FloodOrigin", "LongOpenHashSet", "Water", "getLongArray", "putLongArray"),
            ("SpellProjectile", "attackOrigin", "AttackOrigin", "getList", "put")):
        path = source / f"magic/runtime/{owner}.java"
        java = path.read_text(encoding="utf-8") if path.is_file() else ""
        # Keep string literals in this check since these are the on-disk identifiers.
        java = re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], java))
        if (storage not in java or f'.{read}("{column}"' not in java or f'.{write}("{column}",' not in java):
            errors.append(f"跨重启存档标识或读写不匹配 {owner} / {column}")

    # An effect can be bound to a higher rank by a data pack. Do not relax the shipped rank gate.
    seal = code(source / "magic/core/Confinement.java")
    ranges = seal.partition("doubleaimedRange(Spellspell)")[2].partition("}")[0]
    for effect, owner in (("SONIC_BOOM", "SonicBoom"), ("ROCK_BULLET", "RockBullet"),
                          ("SANDSTORM", "Sandstorm"), ("STONE_CANNON", "StoneCannon"), ("ICICLE_FIELD", "IcicleField"),
                          ("ICE_FORTRESS", "IceFortress"), ("TORNADO", "Tornado"), ("WATERFALL", "Waterfall"),
                          ("WATER_SPLASH", "WaterSplash"), ("ICE_LANCE", "IceLance"), ("ICE_SMASH", "IceSmash"),
                          ("ICICLE_BREAK", "IcicleBreak"), ("ICICLE_EDGE", "IcicleEdge"), ("ICE_PILLAR", "IcePillar"),
                          ("WATER_CANNON", "WaterCannon"),
                          ("SONIC_BLAST", "SonicBlast"), ("FLAMETHROWER", "Flamethrower"), ("FLAME_SLICE", "FlameSlice")):
        if f"caseSpell.{effect}->{owner}.RANGE;" not in ranges or "returnbreakingAttack(spell)?aimedRange(spell):0;" not in seal:
            errors.append(f"阵外破界缺少等级限制或攻击效果射程 {effect}")

    # Placement reach is not permission to break a physical shield. The active effect,
    # not the school or a display label, decides which path a cast follows.
    breakers = seal.partition("booleanbreaksShield(Spellspell){")[2].partition("privatestaticboolean")[0]
    attacks = set(re.findall(r"Spell\.(\w+)", breakers.partition("switch(spell.effect()){")[2].partition("->true;")[0]))
    if ("aimedRange(" in breakers or "default->false;" not in breakers
            or attacks & {"SQUALL", "TORNADO", "WATERFALL", "WATER_SPLASH", "ICE_FORTRESS", "ICE_PILLAR"}
            or not {"ICE_LANCE", "WATER_CANNON"} <= attacks):
        errors.append("物理障壁破界资格不可由射程推断，须区分冰枪、水炮与天气、造物和辅助术")
    if "if(Spell.ABSOLUTE_ZERO.equals(spell.effect()))returnbreakingAttack(spell);" not in breakers:
        errors.append("绝对零度破两类结界仍须先过王级门槛")
    blade = code(runtime / "IceBladeCast.java")
    if ("ConfinementData.shieldBetween(target,player.getBoundingBox().getCenter())" not in
            blade.partition("booleanvalidTarget(")[2].partition("}")[0]
            or not 0 <= blade.find("!validTarget(player,target)") < blade.find("!IceBlade.firstHit(")):
        errors.append("冰刃必须在登记一次命中前拦截隔障挥剑")
    for owner, rays in (("Waterfalls", 1), ("IcePillarData", 1), ("TornadoWeather", 1),
                        ("WaterSplashCast", 1), ("WaterShieldEntity", 2)):
        body = code(runtime / (owner + ".java"))
        if body.count("ClipContext.Fluid.NONE,BarrierRay.spell(caster)") != rays:
            errors.append(f"{owner} 魔术射线须穿过物理障壁并保留实墙碰撞，共 {rays} 段")
    shield_tests = code(cases / "PhysicalShieldGameTests.java")
    for test in ("iceBladeCannotCutAcrossEitherFace", "supportRaysSeeGroundBeyondShield",
                 "splashCrossesShieldButStopsAtStone", "absoluteZeroLocksOnlyTheNearestOfBothKinds",
                 "waterShieldCanRiseAcrossPhysicalShield", "clearTornadoLeavesLocalSquallAndHealingModesAlone"):
        if f"void{test}(GameTestHelperh)" not in shield_tests:
            errors.append(f"缺少物理障壁组合独立服用例 {test}")
    blade_driver = (root / "dev/ice-blade/check.gradle").read_text(encoding="utf-8")
    if "'build/iceBladeCheck'" not in blade_driver or '"runs/iceBladeCheck/' not in blade_driver:
        errors.append("冰刃实机默认构建和运行目录必须属于当前工作树")

    lock = code(runtime / "ConfinementCast.java").partition("UUIDattackTarget(")[2].partition("staticConfinementCastbegin")[0]
    if ("caseSpell.ABSOLUTE_ZERO->AbsoluteZero.RADIUS;" not in seal
            or not 0 <= lock.find("if(range<=0") < lock.find("if(Spell.ABSOLUTE_ZERO.equals(spell.effect()))")
            < lock.find("centre.distanceToSqr(seal.origin())<=range*range") < lock.find(".min(") < lock.find("aim(player,range,false)")):
        errors.append("绝对零度须先过王级门槛，再穿墙锁定范围内最近阵心")
    # Key-down targeting, followed by successful activation. Neither key-up nor a turn can retarget.
    session = code(source / "magic/runtime/PlayerChants.java")
    resolved = session.partition("privatevoidresolve(")[2].partition("privateChantPackets.State")[0]
    if ("session.attackTarget=ConfinementCast.attackTarget(player,spell);" not in session
            or "result!=Chant.Result.COMPLETED||!SpellEffects.cast(spell,owner)" not in resolved
            or "if(Confinement.breakingAttack(spell)||Confinement.breaksShield(spell))ConfinementCast.breakSeal(owner,attackTarget,spell);"
            not in resolved.partition("finish(Phase.INTERRUPTED);return;}")[2]):
        errors.append("阵外破界必须在起手锁定并在成功发动后解除原目标")

    sight = code(source / "mixin/ConfinementSightMixin.java")
    data_code = code(runtime / "ConfinementData.java")
    if ("BarrierRay.sight(" not in sight or "contextinstanceofBarrierRayray&&ray.sight()" not in data_code
            or "instanceofLivingEntityliving&&!seal.contains(" not in data_code):
        errors.append("两种阵纹应保留身体阻挡并单独放行生物视线")
    if ("spell.rank().compareTo(Spell.Rank.INTERMEDIATE)>=0" not in seal
            or "returnbreaksShield(spell)?aimedRange(spell):0;" not in seal
            or "seal.physical()?Confinement.breaksShield(spell):Confinement.breakingAttack(spell)" not in code(runtime / "ConfinementCast.java")):
        errors.append("物理障壁和封锁结界的破界资格须独立按中级与王级判断")
    if ("seal!=null&&!seal.physical()" not in data_code
            or "seal.physical()&&(contextinstanceofBarrierRay||actor.getEntity()instanceofSpellProjectile)" not in data_code):
        errors.append("物理障壁不得禁魔或拦截魔术弹体")

    # The 12-second timer is for freeze protection only. A merge can reintroduce either
    # the old pose or the glow independently of the other, even if the spell still hits once.
    heat = code(runtime / "HeatHandCast.java")
    chant = code(source / "client/ClientChant.java")
    glow = code(source / "client/vfx/ClientHeatHand.java")
    if "if(state.is(BlockTags.SNOW))returnBlocks.AIR.defaultBlockState();" not in heat:
        errors.append("灼热手须将整类雪直接汽化，不能让细雪或雪块产水")
    if ("if(state.phase()==ChantPackets.Phase.COMPLETED&&HEAT_EFFECT.equals(state.effect()))"
            "CASTERS.remove(state.casterId());" not in chant):
        errors.append("灼热手完成后应立即清掉手势，未击中也不能等待蒸汽包")
    if "HeatHand.hold(" in chant or "ClientHeatHand.age(" in chant or "HeatHand.DURATION" in glow:
        errors.append("灼热手收手后不得用防冻计时维持手势或掌光")

    # Both shapes pass through the same sampler. Valid uniforms alone cannot catch a swapped dispatch.
    volume = code(source / "client/vfx/FireVolume.java").partition("staticvoidfan(")[2].partition("}")[0]
    fragment = root / "src/main/resources/assets" / MOD_ID / "shaders/core/burning_place.fsh"
    shader = code(fragment)
    if (",distances,4,axes.right())" not in volume or "boolfan=Motion.y==4.0;" not in shader
            or "fan?spray(origin+t*ray):sampleFire(origin+t*ray)" not in shader):
        errors.append("火焰放射必须用形态 4 进入扇形采样，不能与灼热手共用形态")

    # Keep legacy progression data intact while grants are command-only.
    catalog = code(source / "magic/core/SpellCatalog.java")
    if "spell.directStudy()" not in catalog:
        errors.append("SpellCatalog 未读取土针鼠的 direct_study 单术学习设置")
    for name, definition in definitions.items():
        if name != "earth_hedgehog" and definition.get("direct_study"):
            errors.append(f"{name} 不应继承土针鼠的直学设置")
    earth = data / "spell_threshold/earth.json"
    if earth.is_file():
        try:
            thresholds = json.loads(earth.read_text(encoding="utf-8"))
            if not isinstance(thresholds, dict) or {"intermediate", "advanced"} & thresholds.keys():
                errors.append("历史土系门槛数据不应增加中级或上级整阶")
        except (OSError, ValueError) as exc:
            errors.append(f"土书门槛无法读取 {exc}")

    # One spread per book. The old chapter index would skip the entire narrow book.
    probe = code(root / "dev/hedgehog/java/HedgehogCheck.java")
    if not all(token in probe for token in (
            "book.spellId().equals(Spell.HEDGEHOG)", "narrow=mc.screen.width<390",
            "narrow!=click(mc,", "PlayerSpells.current(player).known().isEmpty()", "performPrefixedCommand(")):
        errors.append("土针鼠实机检查必须验证单术、窄屏翻页、只读和命令授术")
    return errors


def check_entity_names(source: Path, languages: dict[str, dict]) -> list[str]:
    """Two language files can agree with each other and still omit the same entity."""
    registry = source / "registry/ModEntities.java"
    if not registry.is_file():
        return ["缺少实体注册表 ModEntities.java"]
    java = JAVA_NON_CODE.sub(lambda m: " " if m[0].startswith("/") else m[0], registry.read_text(encoding="utf-8"))
    constants = dict(re.findall(r'\bString\s+(\w+)\s*=\s*"([a-z0-9_/]+)"', java))
    ids = set()
    errors = []
    for arg in re.findall(r'\bTYPES\s*\.\s*register\s*\(\s*([^,]+),', java):
        token = arg.strip()
        name = constants.get(token, token.strip('"'))
        if not re.fullmatch(r"[a-z0-9_/]+", name):
            errors.append(f"无法解析实体注册 ID {token}")
        else:
            ids.add(name)
    fire_shots = {"fire_fireball", "fire_ex_flame", "fire_exodus_flame", "fire_flame_slice", "fire_flamethrower"}
    for name in sorted(fire_shots - ids):
        errors.append(f"火术缺少注册实体 {name}")
    for locale, translations in languages.items():
        for name in sorted(ids):
            key = f"entity.{MOD_ID}.{name}"
            label = translations.get(key)
            if not isinstance(label, str) or not label.strip():
                errors.append(f"{locale} 缺少注册实体名 {key}")
            elif name in fire_shots and label != translations.get(f"spell.{MOD_ID}.{name}"):
                errors.append(f"{locale} 火术实体与对应法术名称不符 {key}")
    return errors


def check_merged_feature_wiring(root: Path, source: Path) -> list[str]:
    """Guard the player-visible path shared by the three newly merged features.

    Individual branch contracts can all pass while a merge drops the hand-off
    between the bar selection, the server cast, the per-spell recovery packet,
    and the HUD.  This small check keeps that path together and also verifies
    that Earth Lance still pays and refunds through the same server-owned
    lifecycle used by the merged spell entry point.
    """
    def compact(path: Path) -> str:
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], text))

    def load_json(path: Path) -> dict:
        try:
            value = json.loads(path.read_text(encoding="utf-8"))
            return value if isinstance(value, dict) else {}
        except (OSError, ValueError):
            return {}

    errors: list[str] = []
    progress = compact(source / "magic/core/SpellProgress.java")
    spells = compact(source / "magic/runtime/PlayerSpells.java")
    chants = compact(source / "magic/runtime/PlayerChants.java")
    hud = compact(source / "client/ui/SpellBarHud.java")
    ui = compact(source / "client/ui/MagicUi.java")
    lance = compact(source / "magic/runtime/EarthLance.java")

    required = {
        "快捷栏必须是十格并保存法术 ID": (progress, ("List<String>bar", "BAR_SIZE=10", "bar.stream().filter")),
        "V 循环必须只从快捷栏选择并由服务端复核": (spells, (
            "previous.next(catalog)", "previous.bar().contains(requested.get().toString())",
            "previous.knows(catalog.find(requested.get().toString()))")),
        "施法入口必须读取已选法术并按术 ID 检查独立冷却": (chants, (
            "progress.selected()", "progress.knows(spell)", "cooldowns.getOrDefault(spell.id(),0L)")),
        "成功施法必须写入对应术 ID 并同步冷却 HUD": (chants, (
            "cooldowns.put(spell.id(),now+ticks)",
            "newSpellUiPackets.Cooldown(ResourceLocation.parse(spell.id()),now+ticks,ticks)")),
        "快捷栏 HUD 必须按法术 ID 读取计时并标出当前术": (hud, (
            "cooldowns.put(cooldown.spell().toString(),cooldown)", "cooldowns.get(id)",
            "id.equals(view.selected().orElse(null))")),
        "客户端必须接收冷却消息并在断线时清空": (ui, (
            "caseSpellUiPackets.Cooldowncooldown->SpellBarHud.receive(cooldown)",
            "SpellBarHud.clear()")),
        "土枪必须在服务端扣魔、落块并在受阻时精确退款": (lance, (
            "PlayerMana.spend(owner,spell.mana())", "EarthPlacement.place(owner,rise)",
            "Mana.restore(owner.getData(PlayerMana.MANA),spell.mana(),PlayerMana.cap(owner))")),
    }
    for message, (code, tokens) in required.items():
        missing = [token for token in tokens if token not in code]
        if missing:
            errors.append(f"合并接线 {message} 缺少 {missing}")

    if "recover();if(lance.moving())LANDING.computeIfAbsent" not in chants:
        errors.append("土枪松键必须先按独立术冷却结算，再把仍在抬升的柱体交给落地队列")
    return errors


def check_healing(root: Path, source: Path, assets: Path, data: Path) -> list[str]:
    """Pin Healing to its own source verse and the three distinct control paths."""
    errors = []
    name = "healing_healing"
    try:
        bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8").splitlines()
        for stem, verse, rank, cost, ticks, recovery in (
                (name, "Healing", "beginner", 4, 100, 0),
                ("healing_ex_healing", "X-Healing", "intermediate", 12, 160, 10)):
            key = f"{MOD_ID}:{stem}"
            definition = json.loads((data / f"spell/{stem}.json").read_text(encoding="utf-8"))
            if definition != dict(id=key, name=f"spell.{MOD_ID}.{stem}", school="healing", rank=rank, mana=cost,
                                  chant_ticks=ticks, recovery_ticks=recovery, activation="chant", effect=key):
                errors.append(f"{verse} 须为 {rank}、{cost} 魔、完整 {ticks}/{recovery} tick，与治愈效果同名")
            rows = json.loads((assets / f"chant/{stem}.json").read_text(encoding="utf-8"))
            line = next(s for s in bible if s.startswith(f"- {verse}："))
            english = " ".join(row[field] for row in rows for field in ("lead", "stress", "tail") if row[field])
            chinese = "".join(row["zh"] for row in rows)
            if english != line.split('"')[1] or chinese != line.split("「")[1].split("」")[0]:
                errors.append(f"治愈双语咒文必须逐字遵循 {verse} 原文")
            if verse == "X-Healing" and (rows[-1]["stress"], rows[-1]["zh"]) != ("X-Healing.", "X-Healing。"):
                errors.append("中级治愈截短咒文须保留独立末句 X-Healing")
        for locale, label, modes in [("zh_cn", "治愈", ("自己", "他人", "植物")),
                                     ("en_us", "Healing", ("Self", "Other", "Tree"))]:
            lang = json.loads((assets / f"lang/{locale}.json").read_text(encoding="utf-8"))
            if lang.get(f"spell.{MOD_ID}.{name}") != label or not all(lang.get(f"magic.{MOD_ID}.{k}") for k in
                    ("heal_full", "heal_aim", "tree_aim", "tree_untracked", "tree_no_damage", "tree_blocked")):
                errors.append(f"{locale} 治愈术名或失败提示缺失")
            hint = lang.get(f"ui.{MOD_ID}.healing_hint", "")
            parts = ("树叶", "树干") if locale == "zh_cn" else ("leaves", "logs")
            if not all(word in hint for word in (*modes, *parts)):
                errors.append(f"{locale} 治愈共用介绍须包含三个 HUD 模式及树叶、树干")
            for mode, expected in zip(("heal_self", "heal_other", "heal_tree"), modes):
                actual = lang.get(f"magic.{MOD_ID}.{mode}")
                if actual != expected:
                    errors.append(f"{locale} 治愈 Alt 标签 {mode} 应为「{expected}」，实际「{actual}」")
            ex_label, full, action = (("中级治愈", "回满", "回满生命") if locale == "zh_cn"
                                      else ("Ex Healing", "Full", "fully heal"))
            ex_hint = lang.get(f"ui.{MOD_ID}.ex_healing_hint", "")
            if (lang.get(f"spell.{MOD_ID}.healing_ex_healing") != ex_label
                    or lang.get(f"tooltip.{MOD_ID}.full_health") != full
                    or not all(word in ex_hint for word in (*modes, *parts, action))):
                errors.append(f"{locale} 中级治愈须说明回满、三模式和接树")
        for stem, size in [(name, (96, 96)), ("healing_ex_healing", (96, 96)), ("healing_modes", (54, 36))]:
            png = (assets / f"textures/gui/magic/{stem}.png").read_bytes()
            if png[16:24] != b"".join(n.to_bytes(4, "big") for n in size):
                errors.append(f"治愈图集大小不符 {stem}")
        mixins = json.loads((assets.parents[1] / f"{MOD_ID}.healing.mixins.json").read_text(encoding="utf-8"))
        if set(mixins["mixins"]) != {"TreeFeatureMixin", "TreeBlockMixin"} or (
                f"{MOD_ID}.healing.mixins.json" not in (assets.parents[1] / "META-INF/neoforge.mods.toml").read_text(encoding="utf-8")):
            errors.append("接树缺少生成和实际移除钩子")
    except (OSError, KeyError, ValueError, TypeError, IndexError, StopIteration) as exc:
        errors.append(f"治愈资源缺失或不可读 {exc}")

    for path, tokens in {
        "Mushoku": ["GrownTrees.register(NeoForge.EVENT_BUS)"],
        "magic/runtime/GrownTrees": ["publicstaticvoidregister(IEventBus", "BlockPlacement.commit(caster,",
                                      "memory.owner(pos)", "caster.mayInteract(level,pos)"],
        "magic/runtime/HealingCast": ["maximum=target.getMaxHealth()", "target.heal(fullHeal?Healing.toFull(before,maximum):Healing.HEALTH)",
                                      "getHealth()<=before", "GrownTrees.restore(caster,hit)"],
        "magic/runtime/PlayerChants": ["HealingCast.cast(player,session.mode,Spell.EX_HEALING.equals(session.spell.effect()))"],
        "client/ChantResources": ["Spell.HEALING", "Spell.EX_HEALING"],
        "client/ClientChant": ["(HEALING_EFFECT.equals(motion.effect())||EX_HEALING_EFFECT.equals(motion.effect()))"],
        "client/ui/PaperScreen": ['HEALING_ART=art("healing_healing")', "caseSpell.HEALING->HEALING_ART",
                                  'EX_HEALING_ART=art("healing_ex_healing")', "caseSpell.EX_HEALING->EX_HEALING_ART"],
        "client/ui/BookEffects": ['value("healed",Healing.HEALTH,RANGE)', 'text("minutes",Healing.MINUTES)',
                                  'caseSpell.EX_HEALING->healing(field("healed",text("full_health"),RANGE))'],
        "client/ModeHud": ['caseSELF->"heal_self"', 'caseOTHER->"heal_other"', 'caseTREE->"heal_tree"',
                           "healing_modes.png"],
        "client/vfx/ClientHealing": ["ClientChant.healing(player)", "ClientChant.exHealing(player)",
                                     "hit.fullHeal()", "HealingBloom.Received", "LEQUAL_DEPTH_TEST"],
    }.items():
        file = source / f"{path}.java"
        code = re.sub(r"\s+", "", file.read_text(encoding="utf-8")) if file.is_file() else ""
        for token in tokens:
            if token not in code:
                errors.append(f"治愈接线丢失 {path} {token}")
        if path == "magic/runtime/GrownTrees":
            # Opening a window must not require a player event or a log. The GameTests
            # exercise actual removals, the first snapshot and the full chant/payment path.
            removal = code.partition("voidremoved(")[2].partition("privatestaticvoidsnapshot")[0]
            if ("!part(previous)" not in removal or "snapshot(level,root," not in removal
                    or "wood(previous)" in removal or "BlockEvent.BreakEvent" in code):
                errors.append("植物模式必须按树叶或树干实际损失记录首伤，不能要求玩家砍木")
            if "current.is(BlockTags.FIRE)" not in code:
                errors.append("植物模式须允许原树缺口里的火被替换")
    # The forest restart driver is compiled only by its own runClient. Catch stale
    # two-argument tree casts before a build that compiles production sources alone.
    forest = root / "dev/healing/java/ForestCheck.java"
    driver = re.sub(r"\s+", "", forest.read_text(encoding="utf-8")) if forest.is_file() else ""
    if "repaired=HealingCast.cast(p,SpellMode.TREE,false);" not in driver:
        errors.append("ForestCheck 接树驱动须按当前签名调用初级治愈")
    task = (root / "dev/healing/check.gradle").read_text(encoding="utf-8")
    if not all(term in task for term in ("'exHealing'", "'mushoku.healing.ex'", "dev/healing/verify.py",
                                         "pixels.result.get().exitValue", "Ex Healing pixel check failed")):
        errors.append("中级治愈实拍须自动检查目标表面亮度并传递失败")
    return errors


def check_spell_modes(root: Path, source: Path, assets: Path) -> list[str]:
    """Catch a lost HUD, mode input or server handoff before launching the game."""
    def code(path: Path) -> str:
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], text))

    errors = []
    art = "textures/gui/magic/spell_modes.png"
    atlas = assets / art
    header = atlas.read_bytes()[:24] if atlas.is_file() else b""
    if not header.startswith(b"\x89PNG\r\n\x1a\n") or header[16:24] != (96).to_bytes(4, "big") * 2:
        errors.append("Alt 模式图集缺失或不是 96×96 PNG")
    hud = code(source / "client/ManaHud.java")
    if "ModeHud.draw(" not in hud or art not in code(source / "client/ModeHud.java"):
        errors.append("魔力槽上方缺少 Alt 模式栏或图集接线")
    control = code(source / "client/ClientChant.java")
    if not all(token in control for token in ("MODE.consumeClick()", "MODES.toggle(", "newChantPackets.Start(mode)",
                                               "MODE.getTranslatedKeyMessage()", "MODES.reset()")):
        errors.append("Alt 切换、改键、换世界重置或起手请求丢失")
    packets = code(source / "magic/runtime/ChantPackets.java")
    chants = code(source / "magic/runtime/PlayerChants.java")
    entity = code(source / "magic/runtime/FireballEntity.java")
    if ('versioned("6").playToServer(Start.TYPE' not in packets or "packet.mode()" not in packets
            or "!mode.matches(spell.id())" not in chants or "session.mode==SpellMode.FIREWORKS" not in chants
            or "ball.fireworks=PlayerChants.fireworks(caster)" not in entity):
        errors.append("起手模式必须经服务端校验并随火球弹锁定")
    if ("fireworks||Fireball.straightUp(" not in entity
            or "if(fireworks){FireballBurst.send(level,getUUID(),point);discard();return;}" not in entity):
        errors.append("烟花档必须在射空或接触时绽放，接触后跳过火伤")
    probe = code(root / "dev/mana/java/ManaHudCheck.java")
    if "newChantMastery(THRESHOLD,THRESHOLD,THRESHOLD)" not in probe:
        errors.append("魔力槽实机检查的无咏唱样本必须使用当前练习门槛")
    return errors


def check_three_branch_merge(root: Path, source: Path, assets: Path) -> list[str]:
    """Keep the chant-count, Alt-mode and underwater-render seams together."""
    def code(path: Path) -> str:
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], text))

    errors: list[str] = []
    mastery = code(source / "magic/core/ChantMastery.java")
    if "returnwithCount(actual,add(count(actual),1));" not in mastery:
        errors.append("三支合并丢失咏唱实际档位计数，可能把完整咏唱误记到训练档")

    client = code(source / "client/ClientChant.java")
    packets = code(source / "magic/runtime/ChantPackets.java")
    chants = code(source / "magic/runtime/PlayerChants.java")
    if not all(token in client for token in ("MODES.toggle(", "newChantPackets.Start(mode)", "MODES.reset()")):
        errors.append("三支合并丢失 Alt 模式切换、起手请求或换世界清理")
    if not all(token in packets for token in ('versioned("6").playToServer(Start.TYPE', "packet.mode()")):
        errors.append("三支合并丢失带模式的 start_chant 服务端协议")
    if not all(token in chants for token in ("!mode.matches(spell.id())", "this.mode=mode", "recordCast(spell,chant.mode())")):
        errors.append("三支合并丢失模式服务端校验、会话锁定或实际咏唱计数回写")

    confinement = code(source / "client/vfx/ClientConfinement.java")
    if not all(token in confinement for token in (
            "Stage.AFTER_BLOCK_ENTITIES", "Stage.AFTER_WEATHER", "booleanpalmPass",
            "if(palmPass&&!casting)continue;", "if(palmPass){", "palm(event,")):
        errors.append("三支合并丢失水下结界的实体深度阶段或手部前景阶段")

    chant_test = code(root / "src/gameTest/java/com/azhi/mushoku/magic/runtime/ChantWindowGameTests.java")
    mode_test = code(root / "src/test/java/com/azhi/mushoku/client/ModeHudTest.java")
    if not all(token in chant_test for token in ("fullCastAfterFirstShorteningOnlyTrainsFull", "shortenedCastAfterFirstSilentCastOnlyTrainsShortening")):
        errors.append("三支合并丢失实际档位咏唱 GameTest")
    if "onlyTheSelectedSpellAcceptsItsOwnModes" not in mode_test:
        errors.append("三支合并丢失 Alt 模式按法术隔离的单测")
    return errors


def check_optimization_merge(root: Path, source: Path, data: Path, assets: Path) -> list[str]:
    """Keep the seven optimization branches connected after a textual merge.

    Each branch has a focused check, but a merge can retain those files while
    dropping one shared hand-off.  This gate checks the shared product seams
    and the files that are easy to replace accidentally during conflict
    resolution.
    """
    errors: list[str] = []

    def compact(path: Path) -> str:
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        return re.sub(r"\s+", "", JAVA_NON_CODE.sub(lambda m: "" if m[0].startswith("/") else m[0], text))

    def load_json(path: Path) -> dict:
        try:
            value = json.loads(path.read_text(encoding="utf-8"))
            return value if isinstance(value, dict) else {}
        except (OSError, ValueError):
            return {}

    mastery = compact(source / "magic/core/ChantMastery.java")
    if "THRESHOLD=365" not in mastery:
        errors.append("七支整合丢失咏唱每阶段 365 次门槛")

    exodus = compact(source / "magic/runtime/ExodusTerrain.java")
    exodus_tag = load_json(data / "tags/block/exodus_meltable.json")
    if "if(!meltable(state)" not in exodus or "BlockTags.BASE_STONE_OVERWORLD" not in exodus:
        errors.append("七支整合丢失狱炎火弹石材挡停入口")
    melt_values = set(exodus_tag.get("values", [])) if isinstance(exodus_tag, dict) else set()
    if any(value in melt_values for value in ("#minecraft:base_stone_overworld", "#minecraft:base_stone_nether", "minecraft:stone")):
        errors.append("七支整合把石材重新放回狱炎熔穿白名单")

    pillar = compact(source / "client/vfx/EarthPillarRenderer.java")
    if not all(token in pillar for token in ("POWDER", "gather(", "FRAGMENTS=32")):
        errors.append("七支整合丢失土落弹碎岩沙尘聚合表现")

    water = assets / "textures/gui/magic/water_cube.png"
    header = water.read_bytes()[:24] if water.is_file() else b""
    if not header.startswith(b"\x89PNG\r\n\x1a\n") or tuple(int.from_bytes(header[i:i + 4], "big") for i in (16, 20)) != (96, 96):
        errors.append("七支整合丢失水弹 96×96 缩略图")

    mana = compact(source / "client/ManaHud.java")
    gauge = compact(source / "client/ManaGauge.java")
    if not all(token in mana for token in ("ClientMana.current()", "ManaGauge.layout", "gauge.filled(value,cap)")) or "staticfinalintWIDTH=85" not in gauge:
        errors.append("七支整合丢失魔力槽 HUD 与窄屏布局接线")

    fireball = compact(source / "magic/runtime/FireballEntity.java")
    burst = compact(source / "magic/runtime/FireballBurst.java")
    bloom = compact(source / "magic/core/fire/Fireball.java")
    if not all(token in fireball for token in ("FireballBurst.send(level,getUUID(),end)", "Fireball.straightUp")) or "straightUp" not in bloom or "playToClient" not in burst:
        errors.append("七支整合丢失火球弹射空烟花的服务端到客户端路径")

    confinement = compact(source / "magic/runtime/ConfinementCast.java")
    movement = compact(source / "magic/runtime/ConfinementData.java")
    mixins = load_json(root / "src/main/resources/mushoku_tensei_reborn.confinement.mixins.json")
    if not all(token in confinement for token in ("spaceAvailable", "reachable", "Confinement.breakingAttack(spell)")) or "limitMovement" not in movement or "ConfinementMovementMixin" not in mixins.get("mixins", []):
        errors.append("七支整合丢失封锁结界固定落点、破界或双端移动路径")
    return errors


def check(root: Path) -> tuple[list[str], list[str]]:
    errors: list[str] = []
    notes: list[str] = []
    assets = root / "src/main/resources/assets" / MOD_ID
    data = root / "src/main/resources/data" / MOD_ID

    # 1. 目录骨架
    for d in ("docs/specs", "docs/plans", "docs/setting-bible", "tests",
              "src/main/java", assets, data):
        if not (root / d).is_dir():
            errors.append(f"缺少目录: {d}")

    # 5. lang 文件 key 数一致
    lang_dir = assets / "lang"
    counts: dict[str, int] = {}
    if lang_dir.is_dir():
        for f in sorted(lang_dir.glob("*.json")):
            try:
                counts[f.name] = len(json.loads(f.read_text(encoding="utf-8")))
            except Exception as e:
                errors.append(f"lang/{f.name} 解析失败: {e}")
        if len(set(counts.values())) > 1:
            errors.append(f"lang 文件 key 数不一致: {counts}")
        elif counts:
            notes.append(f"lang key 数一致 {counts}")

    # 6. 模型引用的贴图存在
    tex = assets / "textures"
    mana_art = "textures/gui/magic/mana.png"
    mana_file = assets / mana_art
    hud = root / "src/main/java" / PKG / "client/ManaHud.java"
    if not hud.is_file() or mana_art not in hud.read_text(encoding="utf-8"):
        errors.append("魔力槽未接入星盘图集，检查是否回退到旧十字与单色条")
    header = mana_file.read_bytes()[:24] if mana_file.is_file() else b""
    if not header.startswith(b"\x89PNG\r\n\x1a\n") or tuple(int.from_bytes(header[i:i + 4], "big") for i in (16, 20)) != (96, 96):
        errors.append("魔力槽星盘图集缺失或不是 96×96 PNG")
    models = list((assets / "models").rglob("*.json")) if (assets / "models").is_dir() else []
    for m in models:
        try:
            body = json.loads(m.read_text(encoding="utf-8"))
        except Exception as e:
            errors.append(f"模型解析失败 {m.name}: {e}")
            continue
        for ref in (body.get("textures") or {}).values():
            if not isinstance(ref, str) or ref.startswith("#"):
                continue
            namespace, _, path = ref.partition(":")
            if not path:
                path, namespace = namespace, MOD_ID
            if namespace == MOD_ID and not (tex / f"{path}.png").is_file():
                errors.append(f"{m.name} 贴图缺失: textures/{path}.png")

    # 7. 注册 id ↔ 模型 / lang 对账
    item_registry = root / "src/main/java" / PKG / "registry/ModItems.java"
    if item_registry.is_file():
        ids = set(re.findall(r'\bITEMS\.register\w*\(\s*"([a-z0-9_]+)"', item_registry.read_text(encoding="utf-8")))
        lang_all: dict[str, set[str]] = {}
        if lang_dir.is_dir():
            for lf in lang_dir.glob("*.json"):
                lang_all[lf.name] = set(json.loads(lf.read_text(encoding="utf-8")).keys())
        for i in sorted(ids):
            if not (assets / "models/item" / f"{i}.json").is_file():
                errors.append(f"注册物品缺模型: models/item/{i}.json")
            for name, keys in lang_all.items():
                if f"item.{MOD_ID}.{i}" not in keys:
                    errors.append(f"注册物品缺 lang: item.{MOD_ID}.{i} ({name})")
        if ids:
            notes.append(f"对账 {len(ids)} 个注册物品")

    # 8. 水术目录、教科书与执行能力对账。
    spell_id = f"{MOD_ID}:water_waterball"
    effect = f"{MOD_ID}:water_ball"
    spell_dir = data / "spell"
    errors.extend(check_water_test_lanes(root))
    errors.extend(check_shield_scenarios(root))
    errors.extend(check_full_timing_sources(root, spell_dir))
    errors.extend(check_ex_flame(root))
    errors.extend(check_rock_bullet(root))
    errors.extend(check_ice_fortress(root))
    errors.extend(check_water_splash(root))
    errors.extend(check_icicle_field(root))
    errors.extend(check_water_shield(root))
    errors.extend(check_ice_smash(root))
    errors.extend(check_ice_blade(root))
    errors.extend(check_fireball(root))

    def resource(path: Path) -> dict:
        try:
            obj = json.loads(path.read_text(encoding="utf-8"))
            if not isinstance(obj, dict):
                raise ValueError("expected JSON object")
            return obj
        except (OSError, ValueError) as exc:
            errors.append(f"{path.relative_to(root)}: {exc}")
            return {}

    sonic = "wind_sonic_blast"
    if resource(spell_dir / f"{sonic}.json") != dict(
            id=f"{MOD_ID}:{sonic}", name=f"spell.{MOD_ID}.{sonic}", school="wind", rank="advanced",
            mana=32, chant_ticks=240, recovery_ticks=20, activation="chant", effect=f"{MOD_ID}:{sonic}"):
        errors.append("爆音冲击波须为风上级，耗魔 32，完整咏唱 240、冷却 20，效果与术同名")
    for loc, label, terms in (("zh_cn", "爆音冲击波", ("徒手", "掀飞")), ("en_us", "Sonic Blast", ("by hand", "launch"))):
        lang = resource(lang_dir / f"{loc}.json")
        if (lang.get(f"spell.{MOD_ID}.{sonic}") != label or lang.get(f"entity.{MOD_ID}.{sonic}") != label
                or not all(term in lang.get(f"ui.{MOD_ID}.sonic_hint", "") for term in terms)):
            errors.append(f"{loc} 爆音冲击波须保留双语术名、徒手采收和击飞说明")
    art = assets / "textures/gui/magic/wind_sonic_blast.png"
    if not art.is_file() or art.read_bytes()[16:24] != (96).to_bytes(4, "big") * 2:
        errors.append("缺少爆音冲击波 96×96 插图")
    spray = "fire_flamethrower"
    if resource(spell_dir / f"{spray}.json") != dict(
            id=f"{MOD_ID}:{spray}", name=f"spell.{MOD_ID}.{spray}", school="fire", rank="intermediate",
            mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=f"{MOD_ID}:{spray}"):
        errors.append("火焰放射应为火中级、耗魔 12、咏唱 160、冷却 10 tick，效果须与术同名")
    for loc, label, terms in (("zh_cn", "火焰放射", ("扇形", "一次")), ("en_us", "Flamethrower", ("cone", "once"))):
        lang = resource(lang_dir / f"{loc}.json")
        hint = lang.get(f"ui.{MOD_ID}.flamethrower_hint", "")
        if lang.get(f"spell.{MOD_ID}.{spray}") != label or not all(word in hint for word in terms):
            errors.append(f"{loc} 火焰放射须用原名，并说明扇面单次伤害")
    lance = "water_ice_lance"
    if resource(spell_dir / f"{lance}.json") != dict(id=f"{MOD_ID}:{lance}", name=f"spell.{MOD_ID}.{lance}",
                                      school="water", rank="intermediate", mana=12, chant_ticks=160,
                                      recovery_ticks=10, activation="chant", effect=f"{MOD_ID}:{lance}"):
        errors.append("冰枪须为水中级，12 魔力、160/10 刻、仅指令授术，绑定独立效果")
    icon = assets / "textures/gui/magic/water_ice_lance.png"
    lance_pixels = icon.read_bytes() if icon.is_file() else b""
    if lance_pixels[16:24] != (96).to_bytes(4, "big") * 2:
        errors.append("冰枪缺少 96×96 的 K 面板、教材与 HUD 插画")
    elif any(other != icon and other.read_bytes() == lance_pixels for other in icon.parent.glob("*.png")):
        errors.append("冰枪插画不得冒用其他术式")
    for locale, title in (("zh_cn", "冰枪"), ("en_us", "Ice Lance")):
        lang = resource(lang_dir / f"{locale}.json")
        if any(lang.get(f"{kind}.{MOD_ID}.{lance}") != title for kind in ("spell", "entity")):
            errors.append(f"冰枪术式和实体名须为 {title}")
        if lang.get(f"magic.{MOD_ID}.ice_lance_aim", "").count("%s") != 1:
            errors.append(f"{locale} 冰枪无落点时应按射程提示重新瞄准")

    pillar_runtime = root / "src/main/java" / PKG / "magic/runtime/IcePillarData.java"
    lift = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", pillar_runtime.read_text(encoding="utf-8"))) if pillar_runtime.is_file() else ""
    if "player.teleportTo(player.getX(),y,player.getZ());player.connection.resetPosition();" not in lift:
        errors.append("冰柱顶升玩家后须刷新连接位置，防止 doTick 结束后脚底退回地面")
    pillar = "water_ice_pillar"
    if resource(spell_dir / f"{pillar}.json") != dict(
            id=f"{MOD_ID}:{pillar}", name=f"spell.{MOD_ID}.{pillar}", school="water", rank="intermediate",
            mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=f"{MOD_ID}:{pillar}"):
        errors.append("冰柱应为水中级，耗魔 12，咏唱 160、冷却 10 tick，效果同名")
    if (resource(assets / "models/block/ice_pillar.json") != resource(assets / "models/block/field_ice.json")
            or resource(assets / "blockstates/ice_pillar.json") != {"variants": {"": {"model": f"{MOD_ID}:block/ice_pillar"}}}):
        errors.append("冰柱须有独立方块模型并沿用冰结领域冰材质")
    art = assets / "textures/gui/magic/water_ice_pillar.png"
    if not art.is_file() or art.read_bytes()[16:24] != (96).to_bytes(4, "big") * 2:
        errors.append("冰柱插画须为 96×96")
    hint_zh = resource(lang_dir / "zh_cn.json").get(f"ui.{MOD_ID}.ice_pillar_hint", "")
    if re.search(r"\d\s+[秒格]", hint_zh):
        errors.append("冰柱中文介绍的数字与单位之间不能留换行空格，390 宽书页会孤行")
    for loc, title, lift in (("zh_cn", "冰柱", "托起"), ("en_us", "Ice Pillar", "lifting")):
        lang = resource(lang_dir / f"{loc}.json")
        hint = lang.get(f"ui.{MOD_ID}.ice_pillar_hint", "")
        if lang.get(f"spell.{MOD_ID}.{pillar}") != title or not all(term in hint for term in ("2×2", "4", "24", lift)):
            errors.append(f"{loc} 冰柱标题、底面、高度、顶升或持续时间缺失")
    edge = "water_icicle_edge"
    if resource(spell_dir / f"{edge}.json") != dict(
            id=f"{MOD_ID}:{edge}", name=f"spell.{MOD_ID}.{edge}", school="water", rank="intermediate",
            mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=f"{MOD_ID}:{edge}"):
        errors.append("冰霜刃应为水中级，耗魔 12、咏唱 160、冷却 10 tick")
    for loc, title, terms in (("zh_cn", "冰霜刃", ("准星", "旋", "连续", "徒手可采", "碎裂")),
                              ("en_us", "Icicle Edge", ("crosshair", "spinning", "cuts through", "harvest by hand", "shatters"))):
        lang = resource(lang_dir / f"{loc}.json")
        if (lang.get(f"spell.{MOD_ID}.{edge}") != title or lang.get(f"entity.{MOD_ID}.{edge}") != title
                or not all(x in lang.get(f"ui.{MOD_ID}.edge_hint", "") for x in terms)):
            errors.append(f"{loc} 冰霜刃名称、准星方向、旋转、徒手连续切割或遇阻碎裂介绍缺失")
    renderer = root / "src/main/java" / PKG / "client/vfx/IcicleEdgeRenderer.java"
    render = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", renderer.read_text(encoding="utf-8"))) if renderer.is_file() else ""
    if "doubleturn=rotation(edge,partial);" not in render or "returnIcicleEdge.spin(edge.tickCount+partial);" not in render:
        errors.append("冰霜刃旋转须走客户端连续时钟，重复距离包不得倒转")
    edge_run = (root / "dev/edge/check.gradle").read_text(encoding="utf-8")
    if ("dev/edge/verify_frames.py" not in edge_run or "run.absolutePath" not in edge_run
            or "pixels.result.get().exitValue" not in edge_run
            or 'throw new GradleException("Edge pixel check failed' not in edge_run):
        errors.append("冰霜刃实机须自动检查当次破口、旋转和 HUD 并把失败传给 runClient")
    cannon = "water_water_cannon"
    if resource(spell_dir / f"{cannon}.json") != dict(
            id=f"{MOD_ID}:{cannon}", name=f"spell.{MOD_ID}.{cannon}", school="water", rank="intermediate",
            mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=f"{MOD_ID}:{cannon}"):
        errors.append("水炮须为水中级，耗魔 12，完整咏唱 160、冷却 10 刻，指令授术")
    for tag in ("is_projectile", "no_knockback"):
        if f"{MOD_ID}:water_cannon" not in resource(data.parent / f"minecraft/tags/damage_type/{tag}.json").get("values", []):
            errors.append(f"水炮伤害缺少 {tag}，需保留投射物格挡且只结算一次定向击退")
    for loc, title in (("zh_cn", "水炮"), ("en_us", "Water Cannon")):
        lang = resource(lang_dir / f"{loc}.json")
        if any(lang.get(f"{key}.{MOD_ID}.{cannon}") != title for key in ("spell", "entity")):
            errors.append(f"{loc} 水炮术名与实体名错误")
    illustration = tex / f"gui/magic/{cannon}.png"
    if not illustration.is_file() or illustration.read_bytes()[16:24] != (96).to_bytes(4, "big") * 2:
        errors.append("缺少水炮 96×96 独立插画")
    program = resource(assets / "shaders/core/water_cannon.json")
    if any(program.get(stage) != f"{MOD_ID}:water_cannon" for stage in ("vertex", "fragment")):
        errors.append("水炮着色器须加载水柱自己的顶点与片元程序")
    if "Water Cannon adapts ts_ripple, ts_web and ts_lace" not in (
            root / "src/main/resources/META-INF/licenses/orbital-laser.txt").read_text(encoding="utf-8"):
        errors.append("水炮水面须标注 Orbital Laser 来源与许可")
    ice = "water_icicle_break"
    if resource(spell_dir / f"{ice}.json") != dict(
            id=f"{MOD_ID}:{ice}", name=f"spell.{MOD_ID}.{ice}", school="water", rank="intermediate",
            mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=f"{MOD_ID}:{ice}"):
        errors.append("冰霜击应为水中级，耗魔 12、咏唱 160、冷却 10 tick")
    for loc, title, detail in (("zh_cn", "冰霜击", ("齐射七枚大冰锥", "爆炸破块", "不生火")),
                               ("en_us", "Icicle Break", ("seven large icicles at once", "blast blocks", "without fire"))):
        lang = resource(lang_dir / f"{loc}.json")
        if any(lang.get(f"{kind}.{MOD_ID}.{ice}") != title for kind in ("spell", "entity")):
            errors.append(f"{loc} 冰霜击名称须与设定一致")
        if not all(word in lang.get(f"ui.{MOD_ID}.icicle_hint", "") for word in detail):
            errors.append(f"{loc} 冰霜击介绍缺少七枚齐射、破块或无火说明")
    art = tex / f"gui/magic/{ice}.png"
    if not art.is_file() or art.read_bytes()[16:24] != (96).to_bytes(4, "big") * 2:
        errors.append("缺少冰霜击 96×96 插图")
    runtime = root / "src/main/java" / PKG / "magic/runtime"
    collision = re.sub(r"\s+", "", (runtime / "ConfinementData.java").read_text(encoding="utf-8"))
    if not re.search(r"instanceofSpellProjectile(\w+)&&\1\.crosses\(seal\)\)continue;", collision):
        errors.append("封锁结界须按每座阵放行阵外攻击，保留方块与升起的土术碰撞")
    shield = "barrier_physical_shield"
    if resource(spell_dir / f"{shield}.json") != dict(
            id=f"{MOD_ID}:{shield}", name=f"spell.{MOD_ID}.{shield}", school="barrier", rank="intermediate",
            mana=12, chant_ticks=160, recovery_ticks=10, activation="chant", effect=f"{MOD_ID}:{shield}"):
        errors.append("物理障壁须为结界中级，耗魔 12，完整咏唱 160 tick、冷却 10 tick")
    barrier = "barrier_confinement_barrier"
    if resource(spell_dir / f"{barrier}.json") != dict(
            id=f"{MOD_ID}:{barrier}", name=f"spell.{MOD_ID}.{barrier}", school="barrier", rank="king",
            mana=100, chant_ticks=600, recovery_ticks=100, activation="chant", effect=f"{MOD_ID}:{barrier}"):
        errors.append("封锁结界的术阶、消耗、时长或效果与登记不一致")
    if resource(data / "spell_threshold/barrier.json").get("king") != 0:
        errors.append("保留结界王级的历史门槛数据 0，当前仅指令授术")
    for loc, name in (("zh_cn", "封锁结界"), ("en_us", "Confinement Barrier")):
        translations = resource(lang_dir / f"{loc}.json")
        shield_name = "物理障壁" if loc == "zh_cn" else "Physical Shield"
        if translations.get(f"spell.{MOD_ID}.{shield}") != shield_name:
            errors.append(f"{loc} 缺少设定原名 {shield_name}")
        shield_hint = translations.get(f"ui.{MOD_ID}.physical_shield_hint", "").lower()
        details = (("只进不出", "永久", "箭", "施法", "中级及以上攻击魔术", "解界") if loc == "zh_cn"
                   else ("trap", "lasting", "arrows", "spells", "intermediate+ attack", "recast"))
        if not all(term in shield_hint for term in details):
            errors.append(f"{loc} 物理障壁介绍缺少永久、单向、物理防御、施法或解界规则")
        if translations.get(f"spell.{MOD_ID}.{barrier}") != name:
            errors.append(f"{loc} 缺少设定原名 {name}")
        hint = re.sub(r"\s+", "", str(translations.get(f"ui.{MOD_ID}.confinement_hint", ""))).lower()
        details = (("地面圆阵", "半径4格", "1格净空", "封锁上方4格", "再施可解界") if loc == "zh_cn"
                   else ("seal4blocksaboveagroundcircle", "4-blockradius", "1blockofclearance", "recast"))
        if not all(part in hint for part in details) or re.search(r"圆柱|cylinder|201", hint):
            errors.append(f"{loc} 封锁结界介绍应说明半径 4 格的地面圆阵、一格净空、向上封锁 4 格和再施解界")
        attack = ("阵外", "瞄准", "王级及以上攻击魔术", "破界") if loc == "zh_cn" else ("aim", "king+attack", "fromoutside", "break")
        if not all(part in hint for part in attack):
            errors.append(f"{loc} 封锁结界共用介绍缺少阵外瞄准并以王级及以上攻击魔术破界")
        crossing = "阵外攻击魔术可穿过全阵" if loc == "zh_cn" else "outsideattackspellspass"
        if crossing not in hint:
            errors.append(f"{loc} 封锁结界介绍应区分穿过两侧与破界")
        aim = str(translations.get(f"magic.{MOD_ID}.barrier_aim", ""))
        if "24" not in aim or re.search(r"水|water", aim, re.I):
            errors.append(f"{loc} 封锁结界落点提示应保留 24 格射程，去掉水的提示")
        for key in ("sealed", "barrier_aim", "barrier_lost"):
            if not translations.get(f"magic.{MOD_ID}.{key}"):
                errors.append(f"{loc} 缺少封锁结界提示 {key}")
    spell = resource(spell_dir / "water_waterball.json")
    timings = {}
    for name, duration, count in (("water_water_arrow", 100, 3), ("water_ice_smash", 100, 4), ("water_waterball", 100, 3),
                                  ("water_cumulonimbus", 400, 8), ("water_water_cannon", 160, 4), ("water_water_shield", 100, 4),
                                  ("fire_exodus_flame", 240, 8), ("fire_flame_slice", 100, 3), ("fire_heat_hand", 100, 3),
                                  ("fire_fireball", 100, 7), ("barrier_confinement_barrier", 600, 8),
                                  ("barrier_physical_shield", 160, 3),
                                  ("healing_healing", 100, 4), ("healing_ex_healing", 160, 4),
                                  ("water_lightning", 600, 8), ("water_absolute_zero", 900, 5), ("water_deep_mist", 160, 4),
                                  ("water_splash", 160, 3), ("water_flood_flush", 160, 3), ("water_icicle_field", 160, 4),
                                  ("water_ice_fortress", 160, 1), ("wind_sonic_boom", 160, 3), ("water_waterfall", 160, 6),
                                  ("wind_wind_blast", 160, 3), ("water_icicle_edge", 160, 3), ("water_icicle_break", 160, 4),
                                  ("water_ice_blade", 100, 3), ("water_blizzard_storm", 240, 8), ("fire_burning_place", 100, 3),
                                  ("fire_ex_flame", 160, 5), ("water_ice_lance", 160, 4), ("water_ice_pillar", 160, 3),
                                  ("water_squall", 240, 7),
                                  ("wind_sonic_blast", 240, 5), ("wind_tornado", 400, 8),
                                  ("earth_rock_bullet", 100, 3), ("earth_sandstorm", 400, 8),
                                  ("earth_hedgehog", 240, 5), ("fire_flamethrower", 160, 3),
                                  ("earth_fortress", 240, 3), ("earth_lance", 160, 3), ("earth_pillar", 160, 3),
                                  ("earth_stone_cannon", 160, 3)):
        timings[f"{MOD_ID}:{name}"] = duration, count
        chant = assets / "chant" / f"{name}.json"
        try:
            rows = json.loads(chant.read_text(encoding="utf-8"))
            validate_chant(rows, duration, count, spell=name)
            if name == "water_absolute_zero":
                en = " ".join(row[k] for row in rows for k in ("lead", "stress", "tail") if row[k])
                zh = "".join(row["zh"] for row in rows)
                if (zh != "寂静深渊的君王啊，令万物之息归于停滞。无风而降的霜寒，将世界冻结于一瞬。绝对零度！"
                        or en != ("O sovereign of the silent deep, still the breath of every living thing. "
                                  "Let frost descend without wind, and bind the world in a single instant. Absolute Zero!")
                        or rows[-2]["start"] != 540 or rows[-1]["stress"] != "Absolute Zero!"):
                    errors.append("绝对零度须保留已确认的中英原创稿与末两组 360 刻截短")
            if name == "water_ice_fortress" and rows != [
                    dict(start=0, end=160, lead="", stress="Ice Fortress, Rise!", tail="", zh="冰砦，起！")]:
                errors.append("冰砦两档咏唱应仅使用已确认的项目原创中英文短句")
            if name == "water_water_cannon":
                verse = next(line for line in (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8").splitlines()
                             if line.startswith("- 水炮 Water Cannon："))
                en = " ".join(row[k] for row in rows for k in ("lead", "stress", "tail") if row[k])
                zh = "".join(row["zh"] for row in rows)
                if f'"{en}"' not in verse or f"「{zh}」" not in verse or rows[-2]["start"] != 100:
                    errors.append("水炮须使用设定中的中英文水炮原句，截短取末 60 刻")
            if name == spray:
                en = " ".join(row[k] for row in rows for k in ("lead", "stress", "tail") if row[k])
                zh = "".join(row["zh"] for row in rows)
                if (en != "May this small, smoldering fire call forth a great and searing blessing! Flamethrower!"
                        or zh != "愿这微小的残火，唤来盛大灼热的祝福。火焰放射！"
                        or rows[-1]["stress"] != "Flamethrower!" or rows[-1]["zh"] != "火焰放射！"):
                    errors.append("火焰放射双语原文或截短术名错误")
            if name == "water_water_arrow":
                en = " ".join(line[k] for line in rows for k in ("lead", "stress", "tail") if line[k])
                if ("".join(line["zh"] for line in rows) != "清泉啊，汇于我手。凝作利矢，飞向彼方。水矢！"
                        or en != "Clear spring, gather in my hand. Take the shape of an arrow and fly true. Water Arrow!"
                        or (rows[-1]["stress"], rows[-1]["zh"]) != ("Water Arrow!", "水矢！")):
                    errors.append("水矢须保留已确认的项目原创双语咒文，截短只喊术名")
            if name == "water_waterfall":
                short = json.loads((assets / "chant/short/water_waterfall.json").read_text(encoding="utf-8"))
                validate_chant(short, 60, 3)
                for verse, zh, en in (
                        (rows, "深藏于大地的清泉啊，听从我的呼唤，在此涌出，沿岩壁奔流而下。水瀑！",
                         "Clear spring hidden deep within the earth, heed my call. Rise here and cascade down the cliffs. Waterfall!"),
                        (short, "清泉啊，自此奔流而下。水瀑！", "Clear spring, cascade from here. Waterfall!")):
                    if ("".join(line["zh"] for line in verse) != zh
                            or " ".join(line[k] for line in verse for k in ("lead", "stress", "tail") if line[k]) != en):
                        errors.append("水瀑两档项目原创中英咒文不符")
            if name == "earth_rock_bullet":
                zh = "".join(line["zh"] for line in rows)
                en = " ".join(line[k] for line in rows for k in ("lead", "stress", "tail") if line[k])
                if (zh != "大地的碎石啊，凝于我掌。疾驰如箭，击中目标。石弹！"
                        or en != "Pebbles of the earth, gather in my palm. Fly swift as an arrow and strike my mark. Rock Bullet!"
                        or (rows[-1]["stress"], rows[-1]["zh"]) != ("Rock Bullet!", "石弹！")):
                    errors.append("石弹须使用已选定的项目原创双语咒文，截短保留术名")
            if name == "fire_heat_hand":
                zh = "".join(line["zh"] for line in rows)
                en = " ".join(line[k] for line in rows for k in ("lead", "stress", "tail") if line[k])
                if (zh != "微火啊，聚于掌心。融去积雪，驱散寒意。灼热手！"
                        or en != "Little flame, gather in my palm. Melt the snow and banish the chill. Heat Hand!"):
                    errors.append("灼热手应使用项目补写的三句双语咒文")
            if name == "water_ice_lance":
                short = json.loads((assets / "chant/shortened/water_ice_lance.json").read_text(encoding="utf-8"))
                validate_chant(short, 60, 3)
                for verse, chinese, english in (
                        (rows, "沉眠于大地的水啊，凝霜为锋，破土而出，贯穿吾敌。冰枪！",
                         "Waters sleeping beneath the earth, gather the frost into a point. "
                         "Pierce the ground and run my foe through! Ice Lance!"),
                        (short, "凝霜为锋，破土贯敌。冰枪！", "Frost, take shape and pierce my foe from below! Ice Lance!")):
                    if ("".join(line["zh"] for line in verse) != chinese or
                            " ".join(line[k] for line in verse for k in ("lead", "stress", "tail") if line[k]) != english):
                        errors.append("冰枪完整和截短两档须分别使用已确认的项目原创中英咒文")
            if name == "water_ice_pillar":
                approved = [("Clear water beneath the earth,", "gather in stillness.", "大地之下的清水啊，静谧地汇聚。"),
                            ("Rise as a wall of", "living ice.", "化作冰之壁，拔地而起。"),
                            ("", "Ice Pillar!", "冰柱！")]
                if [(line.get("lead"), line.get("stress"), line.get("zh")) for line in rows] != approved or any(
                        line.get("tail") for line in rows):
                    errors.append("冰柱必须使用已确认的项目原创中英文咒文")
            if name == "water_splash":
                en = " ".join(row[k] for row in rows for k in ("lead", "stress", "tail") if row[k])
                zh = "".join(row["zh"] for row in rows)
                bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8").replace(chr(160), " ")
                if f'水蒸 Water Splash（截短咏唱）："{en}" →「{zh}」' not in bible:
                    errors.append("水蒸双语咏文须与设定原文一致")
            if name == "water_icicle_edge":
                en = " ".join(row[k] for row in rows for k in ("lead", "stress", "tail") if row[k])
                zh = "".join(row["zh"] for row in rows)
                bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8").replace(chr(160), " ")
                if f'冰霜刃 Icicle Edge（截短）："{en}" →「{zh}」' not in bible:
                    errors.append("冰霜刃双语咏文须与设定原文一致")
            if name == ice:
                en = " ".join(row[k] for row in rows for k in ("lead", "stress", "tail") if row[k])
                zh = "".join(row["zh"] for row in rows)
                bible = (root / "docs/setting-bible/魔术设定.md").read_text(encoding="utf-8").replace(chr(160), " ")
                if f'冰霜击 Icicle Break："{en}" →「{zh}」' not in bible:
                    errors.append("冰霜击中英咒文与设定存档不符")
                if rows[2]["start"] != 100 or not rows[2]["lead"].startswith("Strike down") or rows[3]["zh"] != "冰霜击！":
                    errors.append("冰霜击截短须保留最后 60 tick 的命令与术名")
            if name == "wind_tornado" and (rows[-1]["stress"], rows[-1]["zh"]) != ("Tornado!", "龙卷！"):
                errors.append("龙卷原创双语咒文必须以术名收尾")
            if name == sonic and (rows[-1]["stress"], rows[-1]["zh"]) != ("Sonic Blast!", "爆音冲击波！"):
                errors.append("爆音冲击波原创咒文须以双语原名结尾")
            if name == shield and (rows[-1]["stress"], rows[-1]["zh"]) != ("Physical Shield!", "物理障壁！"):
                errors.append("物理障壁咏文应以中英术名收尾")
            if name == barrier and (rows[-1]["stress"], rows[-1]["zh"]) != ("Confinement Barrier!", "封锁结界！"):
                errors.append("封锁结界的双语咏文应以设定原名收尾")
        except (OSError, ValueError) as exc:
            errors.append(f"chant/{name}.json: {exc}")
        else:
            notes.append(f"{name} 双语咏唱 {count} 组，覆盖 {duration} tick")
    expected = dict(id=spell_id, name=f"spell.{MOD_ID}.water_waterball", school="water", rank="beginner",
                    mana=4, chant_ticks=100, recovery_ticks=0, activation="chant", effect=effect)
    for key, value in expected.items():
        if type(spell.get(key)) is not type(value) or spell.get(key) != value:
            errors.append(f"water_waterball.json 的 {key} 应为 {value}")
    source = root / "src/main/java" / PKG
    errors.extend(check_squall(root))
    errors.extend(check_tornado(root))
    errors.extend(check_sandstorm(root))
    errors.extend(check_flood(root))
    errors.extend(check_mist_lifetime(root))
    errors.extend(check_deep_mist_hostile_detection(root, source))
    errors.extend(check_recast_views(source))
    errors.extend(check_storm_formation(source))
    # Fast guard for the water depth regression. The client probe also checks the actual pixels.
    renderer = source / "client/vfx/ClientConfinement.java"
    java = renderer.read_text(encoding="utf-8") if renderer.is_file() else ""
    code = JAVA_NON_CODE.sub("", java)
    if "Stage.AFTER_BLOCK_ENTITIES" not in code or "NO_DEPTH_TEST" in code:
        errors.append("封锁结界应在水面写入深度前绘制，并保留实体方块遮挡")
    # Preview, active and fading seals share one horizontal quad. Palm vertices are separate.
    ground = code.partition("public static void render(")[2].partition("buffers.endBatch(")[0]
    heights = re.findall(r"out\.addVertex\([^,]+,\s*([^,]+),", ground)
    if heights != ["GROUND_Y"] * 4 or "Confinement.HEIGHT" in code:
        errors.append("封锁结界只能提交地面一张四边形，不能画顶盖或立壁")
    engravings = set()
    for sigil in ("textures/effect/confinement.png", "textures/effect/physical_shield.png"):
        image = assets / sigil
        data_bytes = image.read_bytes() if image.is_file() else b""
        if (sigil not in java or "TextureStateShard(texture," not in code or data_bytes in engravings
                or not data_bytes.startswith(b"\x89PNG\r\n\x1a\n") or data_bytes[16:24] != (512).to_bytes(4, "big") * 2):
            errors.append(f"缺少独立绑定的 512×512 地面阵纹 {sigil}")
        engravings.add(data_bytes)
    if not all(part in re.sub(r"\s+", "", java) for part in (
            'surface("confinement",SIGIL)', 'surface("physical_shield",', 'view.physical()?SHIELD:SURFACE')):
        errors.append("两种结界须按已同步类型绘制各自的阵纹")
    errors.extend(check_lance_geometry(source))
    errors.extend(check_earth_placement(source))
    errors.extend(check_pillar(source, assets, data))
    errors.extend(check_stone_cannon(source, assets, data))
    errors.extend(check_merged_feature_wiring(root, source))
    errors.extend(check_optimization_merge(root, source, data, assets))
    errors.extend(check_spell_modes(root, source, assets))
    errors.extend(check_healing(root, source, assets, data))
    errors.extend(check_three_branch_merge(root, source, assets))
    errors.extend(check_flame_explosions(source))
    definitions = {p.stem: resource(p) for p in spell_dir.glob("*.json")}
    errors.extend(check_combined_spells(root, source, data, definitions))
    heat = f"{MOD_ID}:fire_heat_hand"
    if definitions.get("fire_heat_hand") != dict(id=heat, name=f"spell.{MOD_ID}.fire_heat_hand",
            school="fire", rank="beginner", mana=4, chant_ticks=100, recovery_ticks=0,
            activation="chant", effect=heat):
        errors.append("灼热手须为火初级，耗魔 4、咏唱 100、冷却 0 tick，绑定自身效果")
    icon = assets / "textures/gui/magic/fire_heat_hand.png"
    if not icon.is_file() or icon.read_bytes()[16:24] != (96).to_bytes(4, "big") * 2:
        errors.append("灼热手需要 96×96 插画")
    for lang, name in (("zh_cn", "灼热手"), ("en_us", "Heat Hand")):
        labels = resource(lang_dir / f"{lang}.json")
        if labels.get(f"spell.{MOD_ID}.fire_heat_hand") != name:
            errors.append(f"{lang} 灼热手术名应为 {name}")
        heat_hint = labels.get(f"ui.{MOD_ID}.heat_hand_hint", "")
        terms = (("雪汽化", "冰融成水", "收手", "驱寒") if lang == "zh_cn"
                 else ("vaporize snow", "melt ice", "one burst", "warm"))
        if not all(word in heat_hint for word in terms):
            errors.append(f"{lang} 灼热手介绍应区分雪汽化、融冰和持续驱寒")
    chants = {f"{MOD_ID}:{name}" for name, spell_data in definitions.items() if spell_data.get("activation") == "chant"}
    errors.extend(check_chant_reload(source, chants, timings))
    errors.extend(check_entity_names(source, {loc: resource(lang_dir / f"{loc}.json") for loc in ("zh_cn", "en_us")}))
    for path, references in [
        (source / "magic/core/Spell.java", [f'WATER = "{spell_id}"', f'WATER_EFFECT = "{effect}"']),
        (source / "magic/runtime/SpellEffects.java", ['register(Spell.WATER_EFFECT, WaterBallEntity::launch)']),
    ]:
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        for ref in references:
            if ref not in text:
                errors.append(f"{path.relative_to(root)} 缺少对应引用 {ref}")
    required_keys = {f"magic.{MOD_ID}.empty_bar", expected['name'], f"key.{MOD_ID}.next_spell", f"itemGroup.{MOD_ID}.main"}
    errors.extend(check_exodus(source, data, assets, root))
    errors.extend(check_wind_blast(root, source, data, assets))
    errors.extend(check_sonic_boom(source, data, assets))
    errors.extend(check_flame_slice(source, data, assets))
    errors.extend(check_blade_aim(source))
    errors.extend(check_slice_recording(root))
    fire_id = f"{MOD_ID}:fire_burning_place"
    fire = resource(spell_dir / "fire_burning_place.json")
    for key, value in dict(id=fire_id, name=f"spell.{MOD_ID}.fire_burning_place", school="fire", rank="beginner",
                           mana=5, chant_ticks=100, recovery_ticks=0, activation="chant", effect=fire_id).items():
        if type(fire.get(key)) is not type(value) or fire.get(key) != value:
            errors.append(f"fire_burning_place.json 的 {key} 应为 {value}")
    if not (assets / "textures/gui/magic/fire_burning_place.png").is_file():
        errors.append("燃烧领域缺少书页及面板共用插图")
    resources = root / "src/main/resources"
    metadata = (resources / MOD_METADATA).read_text(encoding="utf-8")
    confinement_config = f"{MOD_ID}.confinement.mixins.json"
    confinement_mixins = resource(resources / confinement_config)
    if (confinement_mixins.get("package") != "com.azhi.mushoku.mixin"
            or not {"ConfinementSpellMixin", "ConfinementMovementMixin", "ConfinementSightMixin"}.issubset(confinement_mixins.get("mixins", []))
            or not re.search(r'\[\[mixins\]\]\s*config\s*=\s*"' + re.escape(confinement_config) + '"', metadata)):
        errors.append("封锁结界缺少双端单向移动或禁魔 Mixin 注册")
    storm_mixins = resource(resources / STORM_MIXINS)
    if (storm_mixins.get("package") != "com.azhi.mushoku.mixin"
            or "StormMobMixin" not in storm_mixins.get("mixins", [])
            or not re.search(r'\[\[mixins\]\]\s*config\s*=\s*"' + re.escape(STORM_MIXINS) + '"', metadata)):
        errors.append("暴雨缺少地面生物步速修正，移动输入和移速会重复减半")
    # 服务端和客户端都需要碰撞。仅放在 client 列表或漏注册配置都会使一端穿墙。
    mixins = resource(resources / EARTH_MIXINS)
    if (mixins.get("package") != "com.azhi.mushoku.mixin"
            or "EarthCollisionMixin" not in mixins.get("mixins", [])):
        errors.append("土砦碰撞 Mixin 未注册到双端共用列表")
    if not re.search(r'\[\[mixins\]\]\s*config\s*=\s*"' + re.escape(EARTH_MIXINS) + '"', metadata):
        errors.append(f"{MOD_METADATA} 未加载 {EARTH_MIXINS}")
    # FortressFootingTest 覆盖插值时序。这里核对客户端是否接入同一显示判定，避免退回碰撞时钟。
    fortress = source / "client/vfx/ClientFortress.java"
    text = fortress.read_text(encoding="utf-8") if fortress.is_file() else ""
    code = re.sub(r"\s+", "", JAVA_NON_CODE.sub(" ", text))
    if ("FortressFooting.afterCompletion(now-received)==Support.VIRTUAL" not in code
            or "FortressFooting.afterCompletion(now-received)==Support.EXPIRED" not in code
            or "->view.drawsBlocks(now)||" not in code or "visible=view.drawsBlocks(" not in code):
        errors.append("ClientFortress 土砦绘制、脚底支撑和视图清理未共同使用完成后的显示时序")
    # 完成包可能早于客户端的第 20 刻。dev/lance 另用真实玩家检查托举和顶层碰撞。
    finish = code.partition("voidfinish(EarthRise")[2].partition("doubleage(")[0]
    completed = code.partition("if(rise.lance()&&rise.phase()==Phase.COMPLETED")[2]
    completed = completed.partition("if(rise.phase()!=Phase.CHANTING)")[0]
    if ("barrier.update(rise.motionTicks())" not in finish.partition("if(rise.lance())")[0]
            or "view.barrier.update(now-rise.born())" in completed):
        errors.append("土枪完成包必须立即顶升至终帧，不能按落后的客户端时钟回退")
    skip_matching = "if(missingOnly&&mc.level.getBlockState(rise.position(c,y)).is(material.getBlock()))"
    if (not re.search(r"if\(visible\)\{?drawBlocks\([^;]+,!view\.solid\(\w+\)\);", code)
            or not re.search(re.escape(skip_matching) + r"\{?continue;", code)):
        errors.append("ClientFortress 土砦补帧缺少同位置同材质的跳过判定，可能与真实墙块重绘")
    mist_id = f"{MOD_ID}:water_deep_mist"
    mist = resource(spell_dir / "water_deep_mist.json")
    for key, value in dict(id=mist_id, name=f"spell.{MOD_ID}.water_deep_mist", school="water", rank="intermediate",
                           mana=15, chant_ticks=160, recovery_ticks=10, activation="chant", effect=mist_id).items():
        if type(mist.get(key)) is not type(value) or mist.get(key) != value:
            errors.append(f"water_deep_mist.json 的 {key} 应为 {value}")
    if not (tex / "gui/magic/deep_mist.png").is_file():
        errors.append("缺少浓雾图鉴插图")
    hedgehog = resource(spell_dir / "earth_hedgehog.json")
    hedgehog_id = f"{MOD_ID}:earth_hedgehog"
    expected_hedgehog = dict(id=hedgehog_id, name=f"spell.{MOD_ID}.earth_hedgehog", school="earth", rank="advanced",
                             mana=25, chant_ticks=240, recovery_ticks=20, activation="chant", effect=hedgehog_id,
                             direct_study=True)
    for key, value in expected_hedgehog.items():
        if type(hedgehog.get(key)) is not type(value) or hedgehog.get(key) != value:
            errors.append(f"earth_hedgehog.json 的 {key} 应为 {value}")
    for name in ("gui/magic/earth_hedgehog", "entity/earth_hedgehog"):
        if not (assets / "textures" / f"{name}.png").is_file():
            errors.append(f"土针鼠缺少贴图 {name}")
    earth = resource(spell_dir / "earth_fortress.json")
    earth_id = f"{MOD_ID}:earth_fortress"
    earth_expected = dict(id=earth_id, name=f"spell.{MOD_ID}.earth_fortress", school="earth", rank="advanced",
                          mana=32, chant_ticks=240, recovery_ticks=20, activation="chant", effect=earth_id)
    for key, value in earth_expected.items():
        if type(earth.get(key)) is not type(value) or earth.get(key) != value:
            errors.append(f"earth_fortress.json 的 {key} 应为 {value}")
    required_keys.update({f"magic.{MOD_ID}.fire_attack", f"magic.{MOD_ID}.fire_fireworks"})
    required_keys.update({f"key.{MOD_ID}.fortress_mode", f"magic.{MOD_ID}.earth_wall", f"magic.{MOD_ID}.earth_dome",
                          f"magic.{MOD_ID}.earth_blocked"})
    lance_id = f"{MOD_ID}:earth_lance"
    lance = resource(spell_dir / "earth_lance.json")
    for key, value in dict(id=lance_id, name=f"spell.{MOD_ID}.earth_lance", school="earth", rank="intermediate",
                           mana=15, chant_ticks=160, recovery_ticks=10, activation="chant", effect=lance_id).items():
        if type(lance.get(key)) is not type(value) or lance.get(key) != value:
            errors.append(f"earth_lance.json 的 {key} 应为 {value}")
    required_keys.update({f"magic.{MOD_ID}.lance_blocked", f"magic.{MOD_ID}.pillar_blocked"})
    blizzard_id = f"{MOD_ID}:water_blizzard_storm"
    blizzard = resource(spell_dir / "water_blizzard_storm.json")
    for key, value in dict(id=blizzard_id, name=f"spell.{MOD_ID}.water_blizzard_storm", school="water", rank="advanced",
                           mana=25, chant_ticks=240, recovery_ticks=20, activation="chant", effect=blizzard_id).items():
        if type(blizzard.get(key)) is not type(value) or blizzard.get(key) != value:
            errors.append(f"water_blizzard_storm.json 的 {key} 应为 {value}")
    for texture in ("gui/magic/blizzard_storm", "blizzard/powder"):
        if not (assets / "textures" / f"{texture}.png").is_file():
            errors.append(f"缺少吹雪贴图 textures/{texture}.png")
    for definition in spell_dir.rglob("*.json"):
        if isinstance(key := resource(definition).get("name"), str):
            required_keys.add(key)
    for kind, names in [("school", "water fire wind earth healing detoxification divine barrier summoning"),
                        ("rank", "beginner intermediate advanced saint king emperor god")]:
        required_keys.update(f"magic.{MOD_ID}.{kind}.{key}" for key in names.split())
    required_keys.update(f"magic.{MOD_ID}.{key}" for key in
                         "title learn_first chanting invalid_selection mana recovering".split())
    required_keys.update({f"key.{MOD_ID}.magic_panel", f"key.{MOD_ID}.chant"})
    required_keys.update(f"commands.{MOD_ID}.mastery.{key}" for key in ("busy", "report"))
    required_keys.update(f"magic.{MOD_ID}.chantmode.{key}" for key in ("full", "shortened", "silent"))
    ui_keys = ("empty_book catalog practice current none sync textbook command_only known unknown empty untitled count hold_hint "
               "panel_hint school_rank previous next schools "
               "total title selection").split()
    required_keys.update(f"ui.{MOD_ID}.{key}" for key in ui_keys)
    for loc in ("en_us", "zh_cn"):
        translations = resource(lang_dir / f"{loc}.json")
        title = "土落弹" if loc == "zh_cn" else "Earth Pillar"
        for kind in ("spell", "entity"):
            if translations.get(f"{kind}.{MOD_ID}.earth_pillar") != title:
                errors.append(f"{loc} {kind} 土落弹名称应为 {title}")
        errors.extend(check_lance_text(loc, translations))
        errors.extend(check_description_text(loc, translations))
        missing = required_keys.difference(translations)
        if missing:
            errors.append(f"{loc} 缺少魔术或书的语言键 {sorted(missing)}")

    errors.extend(check_textbooks(root, source, assets, data, definitions, resource))
    errors.extend(check_book_counts(root, definitions, resource(lang_dir / "zh_cn.json")))
    errors.extend(check_sibling_clients(root, source))
    errors.extend(check_textbook_probes(root, definitions))

    # 8c. K 面板研习册控件必须使用独立样式，不能把教科书按钮一并染色。
    # 这项源码契约用于在合并前尽早发现布局回退、漏翻译或误删描述/缩略图入口。
    magic_panel = source / "client/ui/MagicPanel.java"
    paper_screen = source / "client/ui/PaperScreen.java"
    primer_screen = source / "client/ui/PrimerScreen.java"
    panel_code = magic_panel.read_text(encoding="utf-8") if magic_panel.is_file() else ""
    paper_code = paper_screen.read_text(encoding="utf-8") if paper_screen.is_file() else ""
    primer_code = primer_screen.read_text(encoding="utf-8") if primer_screen.is_file() else ""
    if "academyButton(" not in panel_code or "button.academyStyle = true;" not in panel_code:
        errors.append("K 面板缺少 academyButton 独立控件入口")
    style_sites = []
    for ui_source in sorted((source / "client/ui").glob("*.java")):
        ui_code = ui_source.read_text(encoding="utf-8")
        if ".academyStyle = true" in ui_code:
            style_sites.append(ui_source.name)
    if style_sites != ["MagicPanel.java"]:
        errors.append(f"academyStyle 只能由 MagicPanel 启用，实际位置 {style_sites}")
    if "boolean academyStyle;" not in paper_code or "academyStyle = true" in paper_code:
        errors.append("PaperScreen 的 academyStyle 默认值或隔离边界异常")
    if "academyStyle" in primer_code:
        errors.append("PrimerScreen 不应引用 K 面板 academyStyle")
    if panel_code.count("button(") != 1:
        errors.append("K 面板存在绕过 academyButton 的普通按钮调用")
    # Geometry and selection are exercised in PanelLayoutTest. Check the live screen uses both.
    for call in ("PanelLayout.currentStart(", "PanelLayout.pageIndex(", "PanelLayout.scale("):
        if call not in panel_code:
            errors.append(f"K 面板缺少标题、详情或缩放布局接线 {call}")
    background = "textures/gui/magic/astrolabe.png"
    png = (assets / background).read_bytes() if (assets / background).is_file() else b""
    if (background not in panel_code or png[:8] != b"\x89PNG\r\n\x1a\n"
            or int.from_bytes(png[16:20], "big") != 494 or int.from_bytes(png[20:24], "big") != 232):
        errors.append("K 面板星仪背景缺失、未接入或不是 494×232 PNG")
    magic_ui = source / "client/ui/MagicUi.java"
    ui_code = magic_ui.read_text(encoding="utf-8") if magic_ui.is_file() else ""
    errors.extend(check_description_sources(panel_code, primer_code, paper_code, ui_code))
    for spell_key in DESCRIPTION_HINTS:
        ref = f"case Spell.{spell_key}"
        if ref not in paper_code:
            errors.append(f"PaperScreen 法术缩略图入口缺失 {ref}")
    falls = source / "magic/runtime/Waterfalls.java"
    if falls.exists():
        service = JAVA_NON_CODE.sub(" ", falls.read_text(encoding="utf-8"))
        if ("Blocks.WATER" in service or "Blocks.LAVA" in service or ".hurt(" in service
                or "BlockTags.FIRE" not in service or "BlockEvent.BreakEvent" not in service):
            errors.append("水瀑只能经保护检查扑灭火焰，不能改水源、熔岩或直接伤害")
    # The former player-wide timer compiled and passed every same-spell boundary test.
    # Guard the start, completion and personal HUD paths, plus the real cross-spell GameTest.
    checks = {
        source / "magic/runtime/PlayerChants.java": (
            "cooldowns.getOrDefault(spell.id(), 0L)", "cooldowns.put(spell.id(), now + ticks)",
            "sendToPlayer(owner, new SpellUiPackets.Cooldown("),
        source / "client/ui/MagicUi.java": ("case SpellUiPackets.Cooldown", "SpellBarHud.clear()"),
        source / "client/ui/SpellBarHud.java": ("PaperScreen.spellArt(id)", "cooldowns.get(id)", "timer.fraction(now)"),
        source / "client/ui/MagicPanel.java": ("new SpellUiPackets.EditBar(", "SpellBarHud.drawSlot(", "paintBar(g)"),
        root / "src/gameTest/java/com/azhi/mushoku/magic/runtime/SpellCooldownGameTests.java":
            ("switchingSpellsDoesNotShareOrResetCooldown", "Mist cooldown blocked immediate water ball"),
    }
    for path, calls in checks.items():
        content = path.read_text(encoding="utf-8") if path.is_file() else ""
        for call in calls:
            if call not in content:
                errors.append(f"独立冷却或快捷栏路径缺失 {path.name} {call}")
    panel_keys = ("academy_title", "panel_catalog", "panel_practice", "panel_school_index", "panel_rank_tabs",
                  "bar_view", "bar_add", "bar_remove", "bar_full", "bar_count", "bar_add_tip", "bar_remove_tip", "bar_full_tip")
    for loc in ("en_us", "zh_cn"):
        lang = resource(lang_dir / f"{loc}.json")
        for key in panel_keys:
            full = f"ui.{MOD_ID}.{key}"
            if not isinstance(lang.get(full), str) or not lang[full].strip():
                errors.append(f"{loc} 缺少 K 面板语言键 {full}")
    # 8b. 切片 2c：圣级水术「豪雷积雨云」、学习门槛与魔力上限。
    storm_id = f"{MOD_ID}:water_cumulonimbus"
    storm_effect = f"{MOD_ID}:cumulonimbus"
    storm = resource(spell_dir / "water_cumulonimbus.json")
    storm_expected = dict(id=storm_id, name=f"spell.{MOD_ID}.water_cumulonimbus", school="water", rank="saint",
                          mana=63, chant_ticks=400, recovery_ticks=60, activation="chant", effect=storm_effect)
    for key, value in storm_expected.items():
        if type(storm.get(key)) is not type(value) or storm.get(key) != value:
            errors.append(f"water_cumulonimbus.json 的 {key} 应为 {value}")
    lightning = resource(spell_dir / "water_lightning.json")
    lightning_expected = dict(id=f"{MOD_ID}:water_lightning", name=f"spell.{MOD_ID}.water_lightning",
                              school="water", rank="king", mana=80, chant_ticks=600, recovery_ticks=100,
                              activation="chant", effect=f"{MOD_ID}:lightning")
    for key, value in lightning_expected.items():
        if type(lightning.get(key)) is not type(value) or lightning.get(key) != value:
            errors.append(f"water_lightning.json 的 {key} 应为 {value}")
    threshold = resource(data / "spell_threshold/water.json")
    for rank, required in {"intermediate": 20, "advanced": 50, "saint": 100, "king": 200}.items():
        if type(threshold.get(rank)) is not int or threshold[rank] != required:
            errors.append(f"spell_threshold/water.json 的 {rank} 应为 {required}")
    for path, references in [
        (source / "magic/core/Spell.java", [f'STORM = "{storm_id}"', f'STORM_EFFECT = "{storm_effect}"']),
        (source / "magic/runtime/SpellEffects.java", ["register(Spell.STORM_EFFECT, PlayerChants::activateStorm)"]),
        (source / "magic/core/Spell.java", [f'LIGHTNING = "{MOD_ID}:water_lightning"', f'LIGHTNING_EFFECT = "{MOD_ID}:lightning"']),
        (source / "magic/runtime/SpellEffects.java", ["register(Spell.LIGHTNING_EFFECT, PlayerChants::activateLightning)"]),
        (source / "magic/runtime/PlayerChants.java", ["CumulonimbusEntity.beginLightning(player, duration)"]),
        (source / "client/vfx/StormRenderTypes.java", ['safeGetUniform("LightningCore")']),
        (source / "magic/runtime/StormStrikes.java", ['"storm_strikes"']),
        (source / "magic/runtime/StormView.java", ['"storm_view"']),
        (source / "registry/ModEntities.java", ['CUMULONIMBUS_ID = "cumulonimbus"']),
        (source / "magic/runtime/PlayerMana.java", ['ATTACHMENTS.register("mana_max"', "copyOnDeath()"]),
        (source / "magic/runtime/ManaCommands.java", ['Commands.literal("max")', 'Commands.literal("fill")']),
        (source / "magic/runtime/SpellCommands.java", ['Commands.literal("spell")', 'Commands.literal("learn")', 'Commands.literal("all")']),
        (source / "Mushoku.java", ["SpellCommands::register", "StormStrikes::register", "StormView::register"]),
    ]:
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        for ref in references:
            if ref not in text:
                errors.append(f"{path.relative_to(root)} 缺少豪雷积雨云引用 {ref}")
    storm_keys = {f"spell.{MOD_ID}.water_cumulonimbus", f"spell.{MOD_ID}.water_lightning",
                  f"ui.{MOD_ID}.flashing",
                  f"commands.{MOD_ID}.mana",
                  *(f"commands.{MOD_ID}.spell.{k}" for k in ("learned", "already", "all", "unknown")),
                  f"entity.{MOD_ID}.cumulonimbus"}
    storm_keys.update(f"vfx.{MOD_ID}.scene.storm_{s}" for s in "form flurry converge finale clear".split())
    for loc in ("en_us", "zh_cn"):
        missing = storm_keys.difference(resource(lang_dir / f"{loc}.json"))
        if missing:
            errors.append(f"{loc} 缺少 2c 语言键 {sorted(missing)}")
    for art in STORM_ART:
        if not (assets / "textures" / f"{art}.png").is_file():
            errors.append(f"缺少 2c 贴图 textures/{art}.png")
    for shader, (samplers, uniforms) in SHADERS.items():
        folder = assets / "shaders/core"
        declared = {"samplers": set(), "uniforms": set()}
        for suffix in ("vsh", "fsh"):
            stage = folder / f"{shader}.{suffix}"
            if not stage.is_file():
                errors.append(f"缺少着色器 {shader}.{suffix}")
                continue
            code = JAVA_NON_CODE.sub(" ", stage.read_text(encoding="utf-8"))
            for kind, names in re.findall(r"\buniform\s+(\w+)\s+([^;]+);", code):
                group = "samplers" if kind.startswith("sampler") else "uniforms"
                declared[group].update(name.strip() for name in names.split(","))
        program = resource(folder / f"{shader}.json")
        for group, required in (("samplers", samplers), ("uniforms", uniforms | {"ModelViewMat", "ProjMat"})):
            exported = {entry["name"] for entry in program.get(group, [])}
            missing = required - exported
            if missing:
                errors.append(f"着色器 {shader} 缺少 {group} {sorted(missing)}")
            if exported != declared[group]:
                errors.append(f"着色器 {shader} 的 JSON 与 GLSL 声明不一致 {group} {sorted(exported ^ declared[group])}")

    # 9. 魔术 core 必须保持纯 Java，包含子包。
    core = root / "src/main/java" / PKG / "magic/core"
    for source in sorted(core.rglob("*.java")):
        code = JAVA_NON_CODE.sub(
            lambda token: " " + "\n" * token[0].count("\n"),
            source.read_text(encoding="utf-8"),
        )
        for match in GAME_PACKAGE.finditer(code):
            line = code.count("\n", 0, match.start()) + 1
            errors.append(f"{source.relative_to(root).as_posix()}:{line}: "
                          f"magic/core 禁止引用 net.{match[1]}.")

    return errors, notes


def check_jar(root: Path, jar: Path) -> list[str]:
    """Check the distributable itself, including isolation of the GameTest mod resources."""
    errors = []
    with ZipFile(jar) as archive:
        names = set(archive.namelist())
        if f"data/{MOD_ID}/tags/block/icicle_edge_cuttable.json" in names or f"{PKG}/magic/core/IcicleEdge$Offset.class" in names:
            errors.append("正式 JAR 残留冰霜刃单层切割白名单或后排类")
        if f"data/{MOD_ID}/tags/block/sonic_breakable.json" in names:
            errors.append("正式 JAR 残留爆音冲击波旧破墙白名单")
        # A pre-merge class can keep its name and all resources yet lose the attack origin.
        # Compare the Wrapper output when available, retaining standalone archive checks.
        classes = root / "build/classes/java/main"
        if (classes / PKG / "Mushoku.class").is_file():
            for path in sorted((classes / PKG).rglob("*.class")):
                entry = path.relative_to(classes).as_posix()
                if entry not in names or archive.read(entry) != path.read_bytes():
                    errors.append(f"正式 JAR 与本树编译结果不一致 {entry}")
        prefix = f"data/{MOD_ID}/spell/"
        shipped = root / "src/main/resources"
        definitions = {p.relative_to(shipped).as_posix() for p in (shipped / prefix).rglob("*.json")}
        if {n for n in names if n.startswith(prefix) and n.endswith(".json")} != definitions:
            errors.append("正式 JAR 的法术目录与正式数据源不一致")
        textbook_ids = sorted(Path(spell).stem for spell in definitions)
        textbook_resources = [f"assets/{MOD_ID}/models/item/spell_book_{spell}.json" for spell in textbook_ids]
        if {n for n in names if n.startswith(f"assets/{MOD_ID}/models/item/spell_book_")} != set(textbook_resources):
            errors.append("正式 JAR 的教科书清单与术式不符")
        for name in names:
            if (name.startswith(f"data/{MOD_ID}/recipe/spell_book_") or name.endswith("_book_dye.json")
                    or name.endswith(("SpellUiPackets$Learn.class", "SpellUiPackets$Result.class"))):
                errors.append(f"正式 JAR 混入旧教材或学习协议 {name}")
        for name in [f"data/{MOD_ID}/spell_threshold/water.json",
                     f"data/{MOD_ID}/spell_threshold/fire.json",
                     f"assets/{MOD_ID}/chant/wind_sonic_boom.json",
                     f"data/{MOD_ID}/damage_type/water_cannon.json",
                     f"assets/{MOD_ID}/chant/wind_wind_blast.json",
                     f"data/{MOD_ID}/damage_type/wind.json",
                     "data/minecraft/tags/damage_type/no_knockback.json",
                     "data/minecraft/tags/damage_type/is_projectile.json",
                     f"assets/{MOD_ID}/chant/fire_heat_hand.json",
                     f"assets/{MOD_ID}/chant/healing_healing.json",
                     f"assets/{MOD_ID}/chant/healing_ex_healing.json",
                     f"assets/{MOD_ID}/shaders/core/healing.json",
                     f"{MOD_ID}.healing.mixins.json",
                     f"assets/{MOD_ID}/chant/fire_flame_slice.json",
                     f"assets/{MOD_ID}/chant/fire_flamethrower.json",
                     f"assets/{MOD_ID}/chant/fire_fireball.json",
                     f"assets/{MOD_ID}/geo/fire_fireball.geo.json",
                     f"assets/{MOD_ID}/animations/fire_fireball.animation.json",
                     f"assets/{MOD_ID}/chant/fire_ex_flame.json",
                     f"assets/{MOD_ID}/geo/fire_ex_flame.geo.json",
                     f"assets/{MOD_ID}/animations/fire_ex_flame.animation.json",
                     f"data/{MOD_ID}/tags/block/exodus_meltable.json",
                     f"assets/{MOD_ID}/chant/fire_exodus_flame.json",
                     f"data/{MOD_ID}/spell_threshold/barrier.json",
                     f"assets/{MOD_ID}/chant/barrier_confinement_barrier.json",
                     f"assets/{MOD_ID}/chant/barrier_physical_shield.json",
                     *textbook_resources,
                     f"assets/{MOD_ID}/chant/fire_burning_place.json",
                     *sorted(definitions),
                     f"assets/{MOD_ID}/chant/wind_tornado.json",
                     f"{MOD_ID}.tornado.mixins.json",
                     f"assets/{MOD_ID}/chant/wind_sonic_blast.json",
                     f"assets/{MOD_ID}/chant/water_absolute_zero.json",
                     f"assets/{MOD_ID}/chant/water_water_cannon.json",
                     f"assets/{MOD_ID}/chant/water_icicle_break.json",
                     f"assets/{MOD_ID}/chant/water_ice_pillar.json",
                     f"assets/{MOD_ID}/blockstates/ice_pillar.json",
                     f"assets/{MOD_ID}/models/block/ice_pillar.json",
                     f"assets/{MOD_ID}/chant/water_icicle_edge.json",
                     f"assets/{MOD_ID}/chant/water_splash.json",
                     f"assets/{MOD_ID}/chant/water_icicle_field.json",
                     f"assets/{MOD_ID}/chant/water_ice_fortress.json",
                     f"assets/{MOD_ID}/blockstates/field_ice.json",
                     f"assets/{MOD_ID}/models/block/field_ice.json",
                     f"assets/{MOD_ID}/chant/water_deep_mist.json",
                     f"assets/{MOD_ID}/chant/water_flood_flush.json",
                     f"assets/{MOD_ID}/chant/water_waterfall.json",
                     f"assets/{MOD_ID}/chant/short/water_waterfall.json",
                     f"assets/{MOD_ID}/chant/earth_fortress.json",
                     f"assets/{MOD_ID}/chant/earth_lance.json",
                     f"assets/{MOD_ID}/chant/earth_rock_bullet.json",
                     f"assets/{MOD_ID}/chant/earth_stone_cannon.json",
                     f"assets/{MOD_ID}/chant/earth_pillar.json",
                     f"assets/{MOD_ID}/chant/earth_sandstorm.json",
                     f"assets/{MOD_ID}/chant/earth_hedgehog.json",
                     f"assets/{MOD_ID}/chant/water_ice_lance.json",
                     f"assets/{MOD_ID}/chant/shortened/water_ice_lance.json",
                     f"assets/{MOD_ID}/chant/water_water_shield.json",
                     f"assets/{MOD_ID}/chant/water_ice_smash.json",
                     f"assets/{MOD_ID}/chant/water_ice_blade.json",
                     f"assets/{MOD_ID}/chant/water_water_arrow.json",
                     f"assets/{MOD_ID}/chant/water_waterball.json",
                     f"assets/{MOD_ID}/chant/water_blizzard_storm.json",
                     f"assets/{MOD_ID}/chant/water_squall.json",
                     f"assets/{MOD_ID}/chant/shortened/water_squall.json",
                     f"assets/{MOD_ID}/chant/water_cumulonimbus.json",
                     f"assets/{MOD_ID}/chant/water_lightning.json",
                     f"assets/{MOD_ID}/lang/zh_cn.json",
                     f"assets/{MOD_ID}/lang/en_us.json"]:
            if not name.endswith(".json"):
                errors.append(f"非 JSON 资源不能交给 JSON 校验 {name}")
                continue
            if name not in names or json.loads(archive.read(name)) != json.loads((shipped / name).read_text(encoding="utf-8")):
                errors.append(f"正式 JAR 缺少或未更新 {name}")
        for cls in ("magic/core/AbsoluteZero", "magic/runtime/AbsoluteZeroCast", "magic/runtime/AbsoluteZeroBurst",
                    "magic/runtime/FieldFreeze", "client/vfx/ClientAbsoluteZero"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少绝对零度实现 {cls}")
        for cls in ("magic/core/IceBlade", "magic/runtime/IceBladeCast", "magic/runtime/IceBladeView",
                    "client/vfx/ClientIceBlade", "client/vfx/IceBladeMesh"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少冰刃实现 {cls}")
        for cls in ("magic/core/IceFortress", "magic/runtime/IceFortressCast", "magic/runtime/IceFortressData",
                    "magic/runtime/IceFortressBloom", "client/vfx/ClientIceFortress"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少冰砦实现 {cls}")
        for cls in ("magic/core/WaterArrow", "magic/runtime/WaterArrowEntity", "client/vfx/WaterArrowMesh"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少水矢实现 {cls}")
        for cls in ("magic/core/Healing", "magic/runtime/HealingCast", "magic/runtime/HealingBloom",
                    "magic/runtime/GrownTrees", "magic/runtime/TreeHistory", "client/vfx/ClientHealing",
                    "mixin/TreeFeatureMixin", "mixin/TreeBlockMixin"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少治愈实现 {cls}")
        shader = f"assets/{MOD_ID}/shaders/core/healing.fsh"
        if shader not in names or archive.read(shader) != (shipped / shader).read_bytes():
            errors.append(f"正式 JAR 缺少或未更新 {shader}")
        textbook_art = tuple(f"item/spell_book_{spell}" for spell in textbook_ids)
        for art in ("gui/magic/healing_healing", "gui/magic/healing_ex_healing", "gui/magic/healing_modes", "gui/magic/spell_modes", "gui/magic/mana", "gui/magic/astrolabe", "gui/magic/paper", "gui/magic/water_cube", "gui/magic/lightning", "gui/magic/bookmark", "gui/magic/schools",
                    "gui/magic/wind_sonic_boom", "gui/magic/wind_sonic_blast",
                    "gui/magic/wind_tornado", "gui/magic/tornado_modes",
                    "gui/magic/water_water_arrow",
                    "gui/magic/wind_wind_blast",
                    "gui/magic/fire_flame_slice", "gui/magic/fire_flamethrower", "gui/magic/fire_heat_hand", "gui/magic/water_ice_smash", "gui/magic/water_water_shield",
                    "gui/magic/water_ice_blade",
                    "gui/magic/fire_fireball", "entity/fire_fireball",
                    "gui/magic/fire_ex_flame", "entity/fire_ex_flame",
                    "gui/magic/fire_exodus_flame", "entity/exodus_core", "gui/magic/barrier_confinement_barrier",
                    "effect/confinement", "effect/physical_shield", "gui/magic/barrier_physical_shield",
                    "gui/magic/fire_burning_place", "gui/magic/deep_mist", "gui/magic/flood_flush",
                    "gui/magic/water_water_cannon", "gui/magic/water_icicle_break", "gui/magic/water_waterfall",
                    "gui/magic/water_icicle_edge", "gui/magic/water_icicle_field", "gui/magic/water_absolute_zero",
                    "gui/magic/blizzard_storm", "blizzard/powder", "gui/magic/water_ice_fortress",
                    "gui/magic/water_ice_lance", "gui/magic/water_ice_pillar", "gui/magic/water_squall",
                    "gui/magic/water_splash",
                    "gui/magic/earth_rock_bullet", "entity/earth_rock_bullet",
                    "gui/magic/earth_stone_cannon", "entity/earth_stone_cannon",
                    "gui/magic/earth_pillar", "entity/earth_pillar",
                    "gui/magic/earth_sandstorm",
                    "gui/magic/earth_hedgehog", "entity/earth_hedgehog",
                    "gui/magic/earth_lance", "gui/magic/earth_fortress", *textbook_art, *STORM_ART):
            name = f"assets/{MOD_ID}/textures/{art}.png"
            if name not in names or not (shipped / name).is_file() or archive.read(name) != (shipped / name).read_bytes():
                errors.append(f"正式 JAR 缺少或未更新 {name}")
        for cls in ("client/ModeHud", "client/ModeLayout", "client/ModeSelection", "magic/core/SpellMode"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少 Alt 模式实现 {cls}")
        for cls in ("registry/ModItems", "registry/ModCreativeTabs", "magic/runtime/SpellBook",
                    "client/ui/MagicPanel", "client/ui/MagicPanel$SpellSlot", "client/ui/PaperScreen",
                    "client/ui/PanelLayout", "client/ui/PanelLayout$Row",
                    "client/ui/MagicUi", "client/ui/PrimerScreen", "client/ui/SpellBarHud",
                    "client/ui/TextbookTooltip", "client/ui/BookEffects",
                    "magic/runtime/SpellUiPackets$EditBar", "magic/runtime/SpellUiPackets$Cooldown"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少书页或 K 面板实现 {cls}")
        for cls in ("magic/core/SonicBlast", "magic/runtime/SonicBlastEntity",
                    "magic/runtime/SonicBreach", "client/vfx/ClientSonicBlast"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少爆音冲击波实现 {cls}")
        for cls in ("magic/core/earth/RockBullet", "magic/runtime/RockBulletEntity", "client/vfx/RockBulletRenderer"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少石弹实现 {cls}")
        for cls in ("magic/core/WaterShield", "magic/runtime/WaterShieldEntity", "client/vfx/ClientWaterShield"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少水盾实现 {cls}")
        for cls in ("magic/core/IceLance", "magic/runtime/IceLanceEntity", "client/vfx/IceLanceRenderer",
                    "client/vfx/IceLanceMesh", "magic/core/IcicleEdge", "magic/runtime/IcicleEdgeEntity", "client/vfx/IcicleEdgeRenderer",
                    "magic/core/WaterCannon", "magic/runtime/WaterCannonEntity", "client/vfx/ClientWaterCannon", "client/vfx/WaterJetMesh",
                    "magic/core/IcicleBreak", "magic/runtime/IcicleBreakEntity",
                    "client/vfx/IcicleBreakRenderer", "client/vfx/IceCrystal"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少冰枪、冰霜刃或冰霜击实现 {cls}")
        for cls in ("magic/core/earth/HedgehogPlan", "magic/core/vfx/CrystalGrowth", "magic/core/SphereSweep",
                    "magic/runtime/EarthHedgehogEntity", "magic/runtime/HedgehogField",
                    "client/vfx/HedgehogRenderer", "client/vfx/HedgehogMesh"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少土针鼠实现 {cls}")
        for cls in ("registry/ModEntities", "magic/runtime/SpellEffects", "client/ChantResources",
                    "magic/core/ChantMode", "magic/core/ChantPlan", "magic/core/ChantMastery",
                    "magic/core/SpellProgress", "magic/core/SpellView", "magic/runtime/MasteryCommands",
                    "magic/runtime/PlayerChants", "magic/runtime/ChantPackets", "magic/runtime/PlayerSpells",
                    "client/ChantGauge", "client/ChantOverlay", "client/ChantInput", "client/ChantWords",
                    "client/ChantVerse", "client/ChantVerse$Glyph", "client/ChantVerse$Track"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少属性咏唱实现 {cls}")
        for cls in ("magic/core/storm/StormPlan$Frame", "magic/runtime/StormView",
                    "client/vfx/ClientStorm", "client/vfx/StormClock", "client/vfx/StormRenderTypes"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少豪雷与雷光的渐进成形实现 {cls}")
        for cls in ("magic/runtime/StormRain", "magic/runtime/CumulonimbusEntity", "magic/core/storm/StormPlan"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少魔术暴雨减速实现 {cls}")
        if (MOD_METADATA not in names or STORM_MIXINS.encode() not in archive.read(MOD_METADATA)
                or STORM_MIXINS not in names or archive.read(STORM_MIXINS) != (shipped / STORM_MIXINS).read_bytes()
                or f"{PKG}/mixin/StormMobMixin.class" not in names):
            errors.append("正式 JAR 缺少暴雨地面生物步速修正、配置或加载声明")
        config = f"{MOD_ID}.confinement.mixins.json"
        if (MOD_METADATA not in names or config.encode() not in archive.read(MOD_METADATA)
                or config not in names or archive.read(config) != (shipped / config).read_bytes()):
            errors.append("正式 JAR 缺少原版施法禁用配置或加载声明")
        for cls in ("magic/core/Confinement", "magic/runtime/ConfinementData", "magic/runtime/ConfinementTravel",
                    "magic/runtime/ConfinementShell", "magic/runtime/ConfinementView", "magic/runtime/ConfinementCast",
                    "magic/runtime/SpellProjectile",
                    "client/vfx/ClientConfinement", "mixin/ConfinementSpellMixin", "mixin/ConfinementMovementMixin"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少封锁结界实现 {cls}")
        config = f"{MOD_ID}.flood.mixins.json"
        if (MOD_METADATA not in names or config.encode() not in archive.read(MOD_METADATA)
                or config not in names or archive.read(config) != (shipped / config).read_bytes()):
            errors.append("正式 JAR 缺少水流防回流配置或加载声明")
        for cls in ("magic/core/Flood", "magic/runtime/FloodWater", "magic/runtime/FloodFlush",
                    "magic/runtime/FloodFront", "magic/runtime/FloodOrigin", "mixin/FloodSpreadMixin", "client/vfx/ClientFlood"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少水流类 {cls}")
        for cls in ("magic/core/Waterfall", "magic/runtime/WaterfallFlow", "magic/runtime/Waterfalls",
                    "magic/runtime/WaterfallView", "client/vfx/ClientWaterfall"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少水瀑实现 {cls}")
        for cls in ("magic/core/DeepMist", "magic/runtime/DeepMistField", "magic/runtime/DeepMistView",
                    "client/vfx/ClientDeepMist"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少浓雾类 {cls}")
        if (MOD_METADATA not in names or EARTH_MIXINS.encode() not in archive.read(MOD_METADATA)
                or EARTH_MIXINS not in names or archive.read(EARTH_MIXINS) != (shipped / EARTH_MIXINS).read_bytes()
                or f"{PKG}/mixin/EarthCollisionMixin.class" not in names):
            errors.append("正式 JAR 缺少土砦双端碰撞类、配置或加载声明")
        for cls in ("magic/runtime/BlizzardStorm", "magic/runtime/BlizzardBurst", "client/vfx/ClientBlizzard"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少吹雪类 {cls}")
        for cls in ("magic/runtime/HeatHandCast", "magic/runtime/HeatHandView", "magic/core/fire/HeatHand",
                    "client/vfx/ClientHeatHand"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少灼热手实现 {cls}")
        if (f"{PKG}/client/vfx/WindBladeMesh.class" in names
                or any(n.startswith(f"assets/{MOD_ID}/shaders/core/sonic_boom.") for n in names)):
            errors.append("正式 JAR 残留真空波旧弧刃资源")
        for cls in ("magic/core/WindBlast", "magic/runtime/WindBlastCast", "magic/runtime/WindGust",
                    "client/vfx/ClientWindBlast"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少强风 {cls}")
        for cls in ("magic/runtime/SonicBoomEntity", "magic/core/SonicBoom",
                    "client/vfx/ClientSonicBoom", "client/vfx/SonicWaveRenderer", "client/vfx/SonicWaveRenderer$Cover"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少真空波实现 {cls}")
        for cls in ("magic/runtime/FlameSliceEntity", "magic/core/fire/FlameSlice", "magic/core/fire/FlameSlice$Sweep",
                    "client/vfx/ClientFlameSlice", "client/vfx/SliceMesh"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少火断实现 {cls}")
        for cls in ("magic/runtime/ExodusFlameEntity", "magic/runtime/ExodusTerrain", "magic/core/fire/ExodusFlame",
                    "client/ExodusFlameModel", "client/ExodusFlameRenderer", "client/vfx/ClientExodus", "client/vfx/ExodusVolume"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少狱炎火弹实现 {cls}")
        for cls in ("magic/runtime/BurningPlace", "magic/runtime/BurningPlaceView", "magic/core/fire/FireRing",
                    "client/vfx/ClientBurningPlace", "client/vfx/FireVolume"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少燃烧领域实现 {cls}")
        for cls in ("magic/core/fire/Fireball", "magic/runtime/FireballEntity", "magic/runtime/FireballEntity$Trace",
                    "client/FireballRenderer", "client/FireballRenderer$Model", "client/vfx/ClientFireball",
                    "client/vfx/ClientFireball$Launch", "magic/runtime/FireballBurst", "magic/runtime/FireballBurst$Received",
                    "magic/core/fire/FireballBloom", "magic/core/fire/FireballBloom$Spark",
                    "client/vfx/ClientFireworks", "client/vfx/ClientFireworks$Bloom", "client/vfx/ClientFireworks$Brush"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少火球弹实现 {cls}")
        for cls in ("magic/core/earth/Sandstorm", "magic/runtime/SandstormField", "magic/runtime/SandstormView",
                    "magic/runtime/EarthTarget", "client/vfx/ClientSandstorm"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少沙暴实现 {cls}")
        for cls in ("magic/core/earth/PillarPlan", "magic/runtime/EarthPillarEntity",
                    "client/vfx/EarthPillarRenderer", "client/vfx/PillarMesh", "client/vfx/PillarMesh$Facet"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少土落弹实现 {cls}")
        for cls in ("magic/core/fire/Flamethrower", "magic/runtime/FlamethrowerEntity", "client/vfx/ClientFlamethrower"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少火焰放射实现 {cls}")
        for cls in ("magic/core/fire/ExFlame", "magic/runtime/ExFlameEntity", "magic/runtime/ExFlameImpact",
                    "magic/runtime/BlockPlacement", "client/ExFlameRenderer", "client/ExFlameRenderer$Model",
                    "client/vfx/ClientExFlame", "client/vfx/FlameProjection"):
            if f"{PKG}/{cls}.class" not in names:
                errors.append(f"正式 JAR 缺少大火球实现 {cls}")
        if f"{PKG}/magic/runtime/FlameExplosion.class" not in names:
            errors.append("正式 JAR 缺少双火术爆炸实现")
        license_path = "META-INF/licenses/orbital-laser.txt"
        if license_path not in names or archive.read(license_path) != (shipped / license_path).read_bytes():
            errors.append("正式 JAR 未包含与源码一致的 Orbital Laser 许可")
        elif any(term not in archive.read(license_path) for term in (b"Ice Lance", b"cb_piece_at",
                b"cb_piece_scale", b"MIT License", b"Copyright (c) 2026 Stink-O")):
            errors.append("冰枪须保留 Orbital Laser 的 MIT 授权和碎冰算法来源")
        for name in names:
            if name.startswith((f"assets/{MOD_ID}/blockstates/", "data/minecraft/tags/block/")) and name.endswith(".json"):
                if not (shipped / name).is_file():
                    errors.append(f"正式 JAR 包含源码外的方块状态或标签 {name}")
        for shader in SHADERS:
            for suffix in ("json", "vsh", "fsh"):
                name = f"assets/{MOD_ID}/shaders/core/{shader}.{suffix}"
                if name not in names or archive.read(name) != (shipped / name).read_bytes():
                    errors.append(f"正式 JAR 缺少或未更新 {name}")
        # Some probes use production packages to exercise package-private methods.
        # dev/ folder paths do not necessarily match the declared Java package.
        probes = set()
        for path in (root / "dev").rglob("*.java"):
            java = JAVA_NON_CODE.sub(" ", path.read_text(encoding="utf-8"))
            package = re.search(r"\bpackage\s+([\w.]+)\s*;", java)
            prefix = package[1].replace(".", "/") + "/" if package else ""
            probes.add(prefix + path.stem)
        for name in sorted(names):
            if name.endswith(".class") and (name.startswith((
                    f"{PKG}/dev/", f"{PKG}/client/ui/PanelCheck", f"{PKG}/magic/runtime/LanceLandingCheck"))
                    or name.removesuffix(".class").split("$")[0] in probes):
                errors.append(f"开发验收驱动混入正式 JAR: {name}")
        tests = root / "src/gameTest"
        test_resources = {p.relative_to(tests / "resources").as_posix() for p in (tests / "resources").rglob("*")
                          if p.is_file() and not (shipped / p.relative_to(tests / "resources")).is_file()}
        test_classes = {p.relative_to(tests / "java").with_suffix("").as_posix() for p in (tests / "java").rglob("*.java")}
        for name in names:
            if name in test_resources or name.removesuffix(".class").split("$")[0] in test_classes:
                errors.append(f"测试内容混入正式 JAR: {name}")
    return errors


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    ap.add_argument("--jar", type=Path, help="同时检查 Gradle Wrapper 构建的正式 JAR")
    args = ap.parse_args()
    root = Path(args.root).resolve()
    print(f"契约检查 mod={MOD_ID} root={root}")
    errors, notes = check(root)
    if args.jar:
        errors.extend(check_jar(root, args.jar))
        if not errors:
            notes.append(f"正式 JAR 内容与测试隔离通过 {args.jar.name}")
    for n in notes:
        print(f"  [OK] {n}")
    if errors:
        print(f"\n{len(errors)} 个缺口:")
        for e in errors:
            print(f"  [FAIL] {e}")
        return 1
    print("\n全部通过。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
