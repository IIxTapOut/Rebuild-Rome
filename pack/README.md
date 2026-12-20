# Modpack-Definition

- `modlist.json` – welche Mods ins Paket kommen (Versionen in `gradle.properties`)
- `config/` – Konfigurationen, die ins Paket kopiert werden (z. B. Tectonic-Profil)

Bauen:
```bash
./gradlew build
python3 tools/build_mrpack.py   # → build/pack/RebuildRome-<version>.mrpack
```
MineColonies & LDTTeam-Bibliotheken sind für 1.21.1 nur auf CurseForge und liegen deshalb als `overrides` im Paket –
**nur für den privaten Gebrauch**, nicht weiterverteilen.
