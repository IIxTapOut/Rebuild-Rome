# Modpack-Definition

- `modlist.json` – welche Mods ins Paket kommen (Versionen in `gradle.properties`)
- `config/` – Konfigurationen, die ins Paket kopiert werden (z. B. Tectonic-Profil)

Bauen:
```bash
./gradlew build
python3 tools/build_mrpack.py   # → build/pack/RebuildRome-<version>.mrpack
```
Domum Ornamentum gibt es für 1.21.1 nicht auf Modrinth, seine Jar liegt deshalb als `override` im Paket. Nur für den privaten Gebrauch.

## Shader und Purescale (seit 0.8.1)
Beides liegt bei und ist anfangs aus, damit man mit und ohne vergleichen kann.
- **Complementary Reimagined** r5.10.1 von Complementary Development, <https://modrinth.com/shader/complementary-reimagined>. Unverändert, über Modrinth geladen (so verlangt es seine Lizenz). `shaderpacks/*.txt` sind nur
  unsere Einstellungen (Profil „Mittel“), `config/iris.properties` wählt ihn aus und lässt ihn aus.
- **Iris** 1.8.14-beta.1 nennt Sodium 0.8.13 als Voraussetzung, läuft aber mit 0.8.15 aus dem Paket (27.12. wie installiert getestet, mit Shader und Purescale zugleich).
- **Purescale** 1.4.0 rechnet die Welt kleiner und vergrößert sie wieder. Es hilft nur, wenn die Grafikkarte bremst.
- Tasten: F10 Shader an/aus, F8 Shaderauswahl, F6 Purescale an/aus, F9 dessen Einstellungen, F7 Bildrate. `integration/iris/ShaderKeys` legt die Iris-Tasten von K, O, R weg.
