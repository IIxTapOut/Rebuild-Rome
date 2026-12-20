# Werkzeuge

## render_scene.py – Bilder ohne Spielstart
Rendert isometrische Ansichten aus
- **GameTest-Szenen** (`run/rr_exports/*.scene`, werden von `./gradlew runGameTestServer` erzeugt) und
- **Bauplänen** von Stilpaketen (`*.blueprint`, z. B. aus der Byzantine-Jar entpackt).

```bash
pip install pillow nbtlib
./gradlew runGameTestServer
python3 tools/render_scene.py "run/rr_exports/*.scene" --out renders
python3 tools/render_scene.py pfad/zu/townhall5.blueprint --out renders --angle 2
```
Farben = Durchschnitt der echten Texturen (Minecraft-Client-Jar + LDTTeam-Mod-Jars aus dem Gradle-Cache).
Zweck: Terrain-Übergänge und Gebäude prüfen (KI-Selbstkontrolle) und Finn Gebäude zur Auswahl zeigen.

## render_worldgen.py – Weltgenerierung vergleichen
```bash
./gradlew runGameTestServer -PworldgenPreview      # schreibt run/rr_exports/worldgen_preview.map (4×4 km, ~1 min)
python3 tools/render_worldgen.py run/rr_exports/worldgen_preview.map karte.png "Titel"
```
Nutzt den echten Overworld-Generator inkl. Tectonic (liest `run/config/tectonic.json`) und Nature's Spirit.
Für einen Vergleich: `pack/config/tectonic.json` nach `run/config/` kopieren, erneut laufen lassen.
