# Modpack-Definition

- `modlist.json` – welche Mods ins Paket kommen (Versionen in `gradle.properties`)
- `config/` – Konfigurationen, die ins Paket kopiert werden (z. B. Tectonic-Profil)

Bauen:
```bash
./gradlew build
python3 tools/build_mrpack.py   # → build/pack/RebuildRome-<version>.mrpack
```
Domum Ornamentum gibt es für 1.21.1 nicht auf Modrinth, seine Jar liegt deshalb als `override` im Paket. Nur für den privaten Gebrauch.
