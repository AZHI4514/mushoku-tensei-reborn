#!/usr/bin/env python3
"""契约脚本：资源完整性对账。

不测游戏逻辑，只测「文件之间对不对得上」。
退出码 0=通过，1=有缺口（交付前必须为 0）。

用法: python tests/contracts.py [--root PATH]
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from zipfile import ZipFile
from pathlib import Path

MOD_ID = "mushoku_tensei_reborn"
PKG = "com/azhi/mushoku"

# 同时识别字面量，避免把字符串中的 // 或 /* 当成注释起点。
JAVA_NON_CODE = re.compile(
    r'//[^\n]*|/\*.*?\*/|"""(?:\\.|(?!""").)*"""|"(?:\\.|[^"\\])*"|'
    r"'(?:\\.|[^'\\])*'",
    re.DOTALL,
)
STORM_ART = ("gui/magic/cumulonimbus", "storm/cloud", "storm/rain", "storm/scorch")
GAME_PACKAGE = re.compile(r"(?<![\w$])net\s*\.\s*(minecraft|neoforged)\s*\.")


def validate_chant(rows, duration: int, count: int):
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
        if not re.search("[a-zA-Z]", row["stress"]) or not re.search("[一-鿿]", row["zh"]):
            raise ValueError(f"第 {i} 组缺英文重读或中文")
    if end != duration:
        raise ValueError("咒文未覆盖咏唱全程")


def check(root: Path) -> tuple[list[str], list[str]]:
    errors: list[str] = []
    notes: list[str] = []
    assets = root / "src/main/resources/assets" / MOD_ID
    data = root / "src/main/resources/data" / MOD_ID

    # 1. 目录骨架
    for d in ("docs", "docs/modules", "docs/setting-bible", "tests",
              "src/main/java", assets, data):
        if not (root / d).is_dir():
            errors.append(f"缺少目录: {d}")

    # 2. 必读文档齐备且非空
    for f in ("AGENTS.md",
              "docs/VISION.md", "docs/PRINCIPLES.md", "docs/ROADMAP.md",
              "docs/modules/magic.md"):
        p = root / f
        if not p.is_file():
            errors.append(f"缺少文档: {f}")
        elif p.stat().st_size < 200:
            errors.append(f"文档过短（可能被清空）: {f}")
    if not errors:
        notes.append("必读链文档齐备")

    # 3. 优先级声明必须存在于 PRINCIPLES
    principles = root / "docs/PRINCIPLES.md"
    if principles.is_file():
        text = principles.read_text(encoding="utf-8", errors="ignore")
        if "优先级" not in text or ">" not in text:
            errors.append("PRINCIPLES.md 缺少优先级声明")
        else:
            notes.append("优先级声明存在")

    # 4. 设定集不得出现在必读链（AGENTS.md 不应把它列为必读文档）
    agents = root / "AGENTS.md"
    if agents.is_file():
        text = agents.read_text(encoding="utf-8", errors="ignore")
        if re.search(r"必读[^\n]*setting-bible", text):
            errors.append("AGENTS.md 把 setting-bible 标为必读（违反分层规则）")
        if "已实现边界" not in text:
            errors.append("AGENTS.md 缺少「已实现边界」小节")
        else:
            notes.append("已实现边界小节存在")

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
    book_id = f"{MOD_ID}:spell_book_water"
    dye_tag = f"{MOD_ID}:water_book_dye"
    spell_dir = data / "spell"

    def resource(path: Path) -> dict:
        try:
            obj = json.loads(path.read_text(encoding="utf-8"))
            if not isinstance(obj, dict):
                raise ValueError("expected JSON object")
            return obj
        except (OSError, ValueError) as exc:
            errors.append(f"{path.relative_to(root)}: {exc}")
            return {}

    spell = resource(spell_dir / "water_waterball.json")
    for name, duration, count in (("water_waterball", 100, 3), ("water_cumulonimbus", 400, 8)):
        chant = assets / "chant" / f"{name}.json"
        try:
            validate_chant(json.loads(chant.read_text(encoding="utf-8")), duration, count)
        except (OSError, ValueError) as exc:
            errors.append(f"chant/{name}.json: {exc}")
        else:
            notes.append(f"{name} 双语咏唱 {count} 组，覆盖 {duration} tick")
    expected = dict(id=spell_id, name=f"spell.{MOD_ID}.water_waterball", school="water", rank="beginner",
                    mana=1, chant_ticks=100, recovery_ticks=0, activation="chant", effect=effect)
    for key, value in expected.items():
        if type(spell.get(key)) is not type(value) or spell.get(key) != value:
            errors.append(f"water_waterball.json 的 {key} 应为 {value}")
    source = root / "src/main/java" / PKG
    for path, references in [
        (root / "docs/modules/magic.md", ["| `water_waterball` |", "`spell_book_water`", spell_id, effect]),
        (source / "magic/core/Spell.java", [f'WATER = "{spell_id}"', f'WATER_EFFECT = "{effect}"']),
        (source / "registry/ModItems.java", ['registerItem("spell_book_water"', 'new SpellBook(properties, Spell.School.WATER)']),
        (source / "magic/runtime/SpellEffects.java", ['register(Spell.WATER_EFFECT, WaterBallEntity::launch)']),
    ]:
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        for ref in references:
            if ref not in text:
                errors.append(f"{path.relative_to(root)} 缺少对应引用 {ref}")
    model = resource(assets / "models/item/spell_book_water.json")
    if model.get("textures", {}).get("layer0") != f"{MOD_ID}:item/spell_book_water":
        errors.append("教科书模型应使用本模组的水属性封面")
    required_keys = {expected['name'], f"key.{MOD_ID}.next_spell", f"item.{MOD_ID}.spell_book_water", f"itemGroup.{MOD_ID}.main"}
    for definition in spell_dir.rglob("*.json"):
        if isinstance(key := resource(definition).get("name"), str):
            required_keys.add(key)
    for kind, names in [("school", "water fire wind earth healing detoxification divine barrier summoning"),
                        ("rank", "beginner intermediate advanced saint king emperor god")]:
        required_keys.update(f"magic.{MOD_ID}.{kind}.{key}" for key in names.split())
    required_keys.update(f"magic.{MOD_ID}.{key}" for key in
                         "title learned already_known practice_needed unavailable learn_first chanting invalid_selection mana recovering".split())
    required_keys.add(f"key.{MOD_ID}.magic_panel")
    ui_keys = ("empty_book catalog practice current none sync learn known unknown empty untitled count mana duration "
               "cast_hint panel_hint unavailable wrong_book insufficient chanting school_rank previous next schools "
               "total title selection").split()
    required_keys.update(f"ui.{MOD_ID}.{key}" for key in ui_keys)
    for loc in ("en_us", "zh_cn"):
        missing = required_keys.difference(resource(lang_dir / f"{loc}.json"))
        if missing:
            errors.append(f"{loc} 缺少魔术或书的语言键 {sorted(missing)}")
    recipe = resource(data / "recipe/spell_book_water.json")
    ingredients = recipe.get("ingredients", [])
    if (recipe.get("type") != "minecraft:crafting_shapeless" or not isinstance(ingredients, list)
            or len(ingredients) != 2 or {"item": "minecraft:book"} not in ingredients or {"tag": dye_tag} not in ingredients
            or recipe.get("result") != {"id": book_id, "count": 1}):
        errors.append("水属性魔术教科书无序配方应为原版书和一个水系染料，产出一本教科书")
    tag_path = Path("tags/item/water_book_dye.json")
    water_dye = "minecraft:light_blue_dye"
    if resource(data / tag_path).get("values") != [water_dye]:
        errors.append(f"正式水属性魔术教科书的染料标签须只含 {water_dye}")
    if (root / "src/gameTest/resources/data" / MOD_ID / tag_path).exists():
        errors.append("合成 GameTest 应直接使用正式的水系染料标签")
    module = root / "docs/modules/magic.md"
    lines = module.read_text(encoding="utf-8").splitlines() if module.is_file() else []
    if not any("| `water_book_dye` |" in line and f"`{water_dye}`" in line for line in lines):
        errors.append(f"魔术模块 §8 须在 water_book_dye 条目登记 {water_dye}")

    # 8b. 切片 2c：圣级水术「豪雷积雨云」、学习门槛与魔力上限。
    storm_id = f"{MOD_ID}:water_cumulonimbus"
    storm_effect = f"{MOD_ID}:cumulonimbus"
    storm = resource(spell_dir / "water_cumulonimbus.json")
    storm_expected = dict(id=storm_id, name=f"spell.{MOD_ID}.water_cumulonimbus", school="water", rank="saint",
                          mana=80, chant_ticks=400, recovery_ticks=100, activation="chant", effect=storm_effect)
    for key, value in storm_expected.items():
        if type(storm.get(key)) is not type(value) or storm.get(key) != value:
            errors.append(f"water_cumulonimbus.json 的 {key} 应为 {value}")
    threshold = resource(data / "spell_threshold/water.json")
    if threshold != {"saint": 100}:
        errors.append("spell_threshold/water.json 应只含 saint: 100")
    for path, references in [
        (root / "docs/modules/magic.md", ["| `water_cumulonimbus` |", "`cumulonimbus`", "`mana_max`", "`storm_strikes`"]),
        (source / "magic/core/Spell.java", [f'STORM = "{storm_id}"', f'STORM_EFFECT = "{storm_effect}"']),
        (source / "magic/runtime/SpellEffects.java", ["register(Spell.STORM_EFFECT, PlayerChants::activateStorm)"]),
        (source / "magic/runtime/StormStrikes.java", ['"storm_strikes"']),
        (source / "registry/ModEntities.java", ['CUMULONIMBUS_ID = "cumulonimbus"']),
        (source / "magic/runtime/PlayerMana.java", ['ATTACHMENTS.register("mana_max"', "copyOnDeath()"]),
        (source / "magic/runtime/ManaCommands.java", ['Commands.literal("max")', 'Commands.literal("fill")']),
        (source / "magic/runtime/SpellCommands.java", ['Commands.literal("spell")', 'Commands.literal("learn")', 'Commands.literal("all")']),
        (source / "Mushoku.java", ["SpellCommands::register", "StormStrikes::register"]),
    ]:
        text = path.read_text(encoding="utf-8") if path.is_file() else ""
        for ref in references:
            if ref not in text:
                errors.append(f"{path.relative_to(root)} 缺少豪雷积雨云引用 {ref}")
    storm_keys = {f"spell.{MOD_ID}.water_cumulonimbus", f"ui.{MOD_ID}.flashing", f"commands.{MOD_ID}.mana",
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
    for shader in ("shaders/core/cumulonimbus_cloud.json", "shaders/core/cumulonimbus_cloud.vsh",
                   "shaders/core/cumulonimbus_cloud.fsh"):
        if not (assets / shader).is_file():
            errors.append(f"缺少 2c 着色器 {shader}")
    cloud = resource(assets / "shaders/core/cumulonimbus_cloud.json")
    for group, required in (("samplers", {"Sampler0", "SceneDepth"}),
                            ("uniforms", {"ModelViewMat", "ProjMat", "CloudCenter", "CloudShape", "CloudMotion",
                                          "Light0", "Light1", "Light2", "Light3"})):
        missing = required.difference(entry["name"] for entry in cloud.get(group, []))
        if missing:
            errors.append(f"体积云着色器缺少 {group} {sorted(missing)}")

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
        prefix = f"data/{MOD_ID}/spell/"
        shipped = root / "src/main/resources"
        definitions = {p.relative_to(shipped).as_posix() for p in (shipped / prefix).rglob("*.json")}
        if {n for n in names if n.startswith(prefix) and n.endswith(".json")} != definitions:
            errors.append("正式 JAR 的法术目录与正式数据源不一致")
        for name in [f"data/{MOD_ID}/recipe/spell_book_water.json", f"data/{MOD_ID}/tags/item/water_book_dye.json",
                     f"data/{MOD_ID}/spell_threshold/water.json",
                     *sorted(definitions),
                     f"assets/{MOD_ID}/chant/water_waterball.json",
                     f"assets/{MOD_ID}/chant/water_cumulonimbus.json",
                     f"assets/{MOD_ID}/models/item/spell_book_water.json", f"assets/{MOD_ID}/lang/zh_cn.json",
                     f"assets/{MOD_ID}/lang/en_us.json"]:
            if name not in names or json.loads(archive.read(name)) != json.loads((shipped / name).read_text(encoding="utf-8")):
                errors.append(f"正式 JAR 缺少或未更新 {name}")
        for art in ("gui/magic/paper", "gui/magic/water_cube", "gui/magic/bookmark", "gui/magic/schools", "item/spell_book_water",
                    *STORM_ART):
            name = f"assets/{MOD_ID}/textures/{art}.png"
            if name not in names or archive.read(name) != (shipped / name).read_bytes():
                errors.append(f"正式 JAR 缺少或未更新 {name}")
        for suffix in ("json", "vsh", "fsh"):
            name = f"assets/{MOD_ID}/shaders/core/cumulonimbus_cloud.{suffix}"
            if name not in names or archive.read(name) != (shipped / name).read_bytes():
                errors.append(f"正式 JAR 缺少或未更新 {name}")
        if any(name.startswith(f"{PKG}/dev/") for name in names):
            errors.append("开发验收驱动混入正式 JAR")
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
