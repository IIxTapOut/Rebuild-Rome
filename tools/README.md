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
