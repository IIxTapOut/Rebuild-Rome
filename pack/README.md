# Modpack-Definition (packwiz)

Wird in M1 initialisiert:
```bash
packwiz init --name "Rebuild Rome" --mc-version 1.21.1 --modloader neoforge
packwiz modrinth add villager-recruits
packwiz modrinth add epic-knights-shields-armor-and-weapons
packwiz modrinth add epic-knights-antique-legacy
packwiz curseforge add minecolonies   # nur CurseForge
# … weitere laut docs/MODPACK.md
```
Export für die Modrinth App: `packwiz modrinth export` → `.mrpack`.
CurseForge-only-Jars (MineColonies & Abhängigkeiten) kommen für den privaten Gebrauch als `overrides` hinein.
Die eigene Mod-Jar (`build/libs/rebuildrome-*.jar`) ebenfalls als Override.
