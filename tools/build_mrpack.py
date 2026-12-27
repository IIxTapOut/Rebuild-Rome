#!/usr/bin/env python3
"""
Builds the Rebuild Rome modpack as a Modrinth .mrpack (import in the Modrinth App: "Add instance" → "From file").

- Modrinth mods are referenced by download URL + hashes (versions from gradle.properties, list in pack/modlist.json).
- Domum Ornamentum (LDTTeam) is not on Modrinth for 1.21.1 → its jar goes into overrides/mods
  (taken from the Gradle cache / LDTTeam maven). PRIVATE USE ONLY – do not redistribute the .mrpack.
- Our own mod jar (build/libs) and pack/config/* go into overrides.

Usage:  ./gradlew build && python3 tools/build_mrpack.py   →  build/pack/RebuildRome-<version>.mrpack
"""
import glob
import hashlib
import json
import os
import re
import sys
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LDT = "https://ldtteam.jfrog.io/ldtteam/modding/com/ldtteam"


def props():
    out = {}
    for line in open(os.path.join(ROOT, "gradle.properties"), encoding="utf-8"):
        m = re.match(r"\s*([\w.]+)\s*=\s*(.*)", line)
        if m:
            out[m.group(1)] = m.group(2).strip()
    return out


def fetch_json(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "rebuild-rome-packbuilder"}), timeout=60) as r:
        return json.load(r)


def fetch_bytes(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "rebuild-rome-packbuilder"}), timeout=300) as r:
        return r.read()


def main():
    p = props()
    modlist = json.load(open(os.path.join(ROOT, "pack", "modlist.json"), encoding="utf-8"))
    files = []
    for mod in modlist["modrinth"]:
        vid = p[mod["version_property"]]
        v = fetch_json(f"https://api.modrinth.com/v2/version/{vid}")
        f = next(x for x in v["files"] if x["primary"]) if any(x["primary"] for x in v["files"]) else v["files"][0]
        files.append({
            "path": f"{mod.get('folder', 'mods')}/{f['filename']}",
            "hashes": {"sha1": f["hashes"]["sha1"], "sha512": f["hashes"]["sha512"]},
            "env": {"client": mod.get("client", "required"), "server": mod.get("server", "required")},
            "downloads": [f["url"]],
            "fileSize": f["size"],
        })
        print(f"  modrinth  {mod['slug']:45s} {v['version_number']}")

    version = p["mod_version"]
    out_dir = os.path.join(ROOT, "build", "pack")
    os.makedirs(out_dir, exist_ok=True)
    out = os.path.join(out_dir, f"RebuildRome-{version}.mrpack")
    index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": version,
        "name": "Rebuild Rome",
        "summary": "Baue ein römisches Dorf zum Imperium aus – Griechen, Barbaren, Handel und Krieg.",
        "files": files,
        "dependencies": {"minecraft": p["minecraft_version"], "neoforge": p["neo_version"]},
    }
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2, ensure_ascii=False))
        for art in modlist["ldtteam"]:
            ver = p[art["version_property"]]
            name = f"{art['artifact']}-{ver}.jar"
            cached = [c for c in glob.glob(os.path.expanduser(f"~/.gradle/caches/modules-2/files-2.1/com.ldtteam/{art['artifact']}/{ver}/*/{art['artifact']}-{ver}*.jar"))
                      if not re.search(r"-(sources|javadoc|api)\.jar$", c)]
            data = open(cached[0], "rb").read() if cached else fetch_bytes(f"{LDT}/{art['artifact']}/{ver}/{name}")
            z.writestr(f"overrides/mods/{name}", data)
            print(f"  override  {name}")
        jars = [j for j in glob.glob(os.path.join(ROOT, "build", "libs", f"rebuildrome-{version}*.jar")) if "sources" not in j]
        if not jars:
            sys.exit("build/libs/rebuildrome jar missing – run ./gradlew build first")
        z.write(jars[0], f"overrides/mods/{os.path.basename(jars[0])}")
        print(f"  override  {os.path.basename(jars[0])}")
        cfgroot = os.path.join(ROOT, "pack", "config")
        for cfg in sorted(glob.glob(os.path.join(cfgroot, "**", "*"), recursive=True)):
            if os.path.isdir(cfg): continue
            rel = os.path.relpath(cfg, cfgroot).replace(os.sep, "/")
            z.write(cfg, f"overrides/config/{rel}")
            print(f"  config    {rel}")
        # settings of the shader packs, one text file beside each pack
        for txt in sorted(glob.glob(os.path.join(ROOT, "pack", "shaderpacks", "*.txt"))):
            z.write(txt, f"overrides/shaderpacks/{os.path.basename(txt)}")
            print(f"  shader    {os.path.basename(txt)}")
    sha = hashlib.sha1(open(out, "rb").read()).hexdigest()[:10]
    print(f"\n{out}  ({os.path.getsize(out) // 1024} KiB, sha1 {sha})")


if __name__ == "__main__":
    main()
