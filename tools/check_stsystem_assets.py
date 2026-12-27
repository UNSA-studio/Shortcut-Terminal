#!/usr/bin/env python3
"""Verify STSystem resources in the source tree or an optional built mod jar; stdlib only."""
from pathlib import Path
import hashlib
import json
import re
import struct
import sys
import zipfile
import zlib

ROOT = Path(__file__).resolve().parents[1]
ARCHIVE = zipfile.ZipFile(sys.argv[1]) if len(sys.argv) > 1 else None
RES = ROOT / "src/main/resources"
MOD = "shortcutterminal"


def read(name):
    return ARCHIVE.read(name) if ARCHIVE else (RES / name).read_bytes()


def data(name):
    return json.loads(read(name))


def png(name, size):
    content = read(f"assets/{MOD}/textures/{name}.png")
    assert content[:8] == b"\x89PNG\r\n\x1a\n", name
    assert struct.unpack(">II", content[16:24]) == size, name
    blocks = []
    pos = 8
    while pos < len(content):
        length = struct.unpack(">I", content[pos:pos + 4])[0]
        kind = content[pos + 4:pos + 8]
        chunk = content[pos + 8:pos + 8 + length]
        if kind == b"IDAT":
            blocks.append(chunk)
        pos += length + 12
    pixels = zlib.decompress(b"".join(blocks))
    assert any(pixels), f"Empty sprite: {name}"
    return hashlib.sha256(pixels).digest()


def main():
    items = [f"os_code_{i:02}" for i in range(1, 61)] + ["gpu", "system_data_package"]
    blocks = ["system_compiler", "data_flasher", "server"]
    hashes = [png(f"item/{item}", (32, 32) if item == "gpu" else (16, 16)) for item in items]
    assert len(set(hashes)) == 62, "Duplicate sprites"
    for item in items:
        model = data(f"assets/{MOD}/models/item/{item}.json")
        assert model["textures"]["layer0"] == f"{MOD}:item/{item}", item
    for block in blocks:
        for face in ["front", "top", "side"]:
            png(f"block/{block}_{face}", (32, 32))
        states = data(f"assets/{MOD}/blockstates/{block}.json")
        assert states["variants"][""]["model"] == f"{MOD}:block/{block}", block
        model = data(f"assets/{MOD}/models/block/{block}.json")
        assert model["parent"] == "minecraft:block/cube", block
        for texture in model["textures"].values():
            namespace, path = texture.split(":", 1)
            read(f"assets/{namespace}/textures/{path}.png")
        assert data(f"assets/{MOD}/models/item/{block}.json")["parent"] == f"{MOD}:block/{block}"
        drops = data(f"data/{MOD}/loot_table/blocks/{block}.json")
        assert f"{MOD}:{block}" in json.dumps(drops), block
    server_parts = [f"server_os_code_{i:03d}" for i in range(1, 301)]
    server_items = server_parts + ["server_system_data_package"]
    server_hashes = [png(f"item/{item}", (16, 16)) for item in server_items]
    assert len(set(server_hashes)) == 301, "Duplicate Server OS sprites"
    for item in server_items:
        model = data(f"assets/{MOD}/models/item/{item}.json")
        assert model["textures"]["layer0"] == f"{MOD}:item/{item}", item
    labels = {}
    for locale in ["zh_cn", "en_us"]:
        lang = data(f"assets/{MOD}/lang/{locale}.json")
        for item in server_parts:
            assert lang[f"item.{MOD}.{item}"] == "SSCP", (locale, item)
        assert lang[f"item.{MOD}.server_system_data_package"] == "SSDP"
        for item in items:
            assert lang.get(f"item.{MOD}.{item}"), (locale, item)
        for block in blocks:
            assert lang.get(f"block.{MOD}.{block}"), (locale, block)
        labels[locale] = {k for k in lang if k.startswith("stsystem.")}
        assert len(labels[locale]) >= 31, f"Missing interface labels: {locale}"
        for source in (ROOT / "src/main/java/unsa/st/com").rglob("*.java"):
            for key in re.findall(r'"(stsystem\.[a-z_]+)"', source.read_text()):
                assert key in lang, (locale, source.name, key)
    assert labels["zh_cn"] == labels["en_us"], "Translation keys differ"
    for item in blocks + ["gpu"]:
        recipe = data(f"data/{MOD}/recipe/{item}.json")
        assert recipe["type"] == "minecraft:crafting_shaped"
        assert recipe["result"] == {"id": f"{MOD}:{item}", "count": 1}
        symbols = set("".join(recipe["pattern"])) - {" "}
        assert symbols == set(recipe["key"]), item
    modifiers = data("data/neoforge/loot_modifiers/global_loot_modifiers.json")
    assert f"{MOD}:os_fragments" in modifiers["entries"]
    assert data(f"data/{MOD}/loot_modifiers/os_fragments.json")["type"] == f"{MOD}:os_fragments"
    pickaxe = data("data/minecraft/tags/block/mineable/pickaxe.json")
    assert {f"{MOD}:{b}" for b in blocks} <= set(pickaxe["values"])
    if ARCHIVE:
        for cls in ["system/RackVM", "system/ServerJobs", "client/DesktopScreen", "client/StationScreen"]:
            read(f"unsa/st/com/{cls}.class")
    print("STSYSTEM ASSET PASS: 363 distinct per-family sprites, 9 block faces, 65 bilingual names, interface labels, models, drops, recipes and loot registration")


if __name__ == "__main__":
    try:
        main()
    finally:
        if ARCHIVE:
            ARCHIVE.close()
