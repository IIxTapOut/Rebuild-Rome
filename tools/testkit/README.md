# Testwerkzeuge der KI

Kleine Skripte, mit denen die KI den Mod selbst im Spiel ansieht. Sie erwarten das Projekt unter `/home/claude/rebuild-rome` und liegen beim Arbeiten in `/tmp`:

```bash
cp tools/testkit/*.{sh,py} /tmp/; chmod +x /tmp/*.sh; mkdir -p /tmp/leer; cp tools/testkit/karte/*.{py,sh} /tmp/leer/
pip install --break-system-packages pillow numpy nbtlib python-xlib opencv-python-headless scipy
```

**Nie Testclient und Gradle/GameTests gleichzeitig** (2 Kerne, 8 GB). Vor Gradle `export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=`. Beenden: Testclient `pkill -f fml.modFolders`, Paket-Client `pkill -f neoforge-21.1.268.jar`.

## Testclient ohne Gradle (startet in 40 s statt 3 min)
Einmal je Arbeitsumgebung: `tools/autotest.sh` starten und, solange der Client läuft, seine Befehlszeile sichern. **`/tmp/client.env` enthält Zugangsdaten der Umgebung und darf nie ins Repo.**
```bash
P=$(pgrep -f fml.modFolders | head -1); tr '\0' '\n' < /proc/$P/cmdline > /tmp/client.args; tr '\0' '\n' < /proc/$P/environ > /tmp/client.env
```
- `/tmp/restart.sh [welt]`: übersetzt, startet in einer neuen Mare-Nostrum-Welt (oder der genannten), wartet auf den Spieler.
- `T=<5-s-Schritte> /tmp/go.sh <letztes_foto> < befehle.txt`: schickt Befehle an die Konsole (`run/autotest.cmd`) und wartet auf das letzte Foto. Befehle: `cam x y z blickX blickY blickZ` (`+30` = Höhe über dem Boden),
  `ready <chunks>` (warten, bis alles gezeichnet ist), `wait <ticks>`, `shot <name>`, `far <chunks>`, `cmd <befehl>`, für Schiffe `hour`, `chase`, `shipcam`, `ships`, `bell`, `act`. Die Welt erzeugt nur etwa 5 Chunks/s, je Ort 1 bis 2 Minuten einplanen.
- `python3 /tmp/cs.py <spalten> namen…` → Kontaktbogen `/tmp/s.jpg`. `/tmp/collage.py`: beschriftete Bilder für Finn (`make(out, spalten, [(foto, titel, (x, y, breite)), …])`).

## Tests
- `N=40 /tmp/gt.sh "<muster>" KlasseA KlasseB`: einzelne GameTest-Klassen. Voller Lauf (10 min): `(setsid nohup tools/gametests.sh > /tmp/gt.out 2>&1 &)`, Ergebnis in `/tmp/gametests.log`.
- `python3 /tmp/fails.py` nach `./gradlew test`: welche Unit-Tests rot sind.

## Paket wie installiert testen
`inst.py` installiert ein `.mrpack` wie eine Startsoftware, `prod.py` startet es, `newworld.sh` macht beides und legt eine neue Mare-Nostrum-Welt an (Versionsnummer darin anpassen). Braucht `/tmp/mc/versions/1.21.1` und `neoforge-21.1.268`
(NeoForge-Installer mit `--installClient /tmp/mc`). `say.py "/befehl"`, `click.py x y`, `sclick.py` (mit Umschalt), `rclick.py` bedienen das Fenster, Bild mit `DISPLAY=:99 import -window root bild.png`.
Städte entstehen nur für Spieler im Überlebens- oder Kreativmodus, nicht für Zuschauer.

## Karte auswerten (ohne Spiel, Sekunden)
- `karte/src/Paint.java` rechnet Landschaft, Höhe, Fluss, Küste der ganzen Karte aus (`/tmp/leer/map.bin`), `an.py` liest das, `a1.py` sucht leere Flächen, `a2.py` zählt Arten kleiner Orte je Landschaft, `karte.py` malt die Übersicht.
- `karte/src/Relief.java`: **Boden von oben** an beliebigen Stellen samt Maß für Unruhe (`rel.sh out.png x z x z …`). Beide Klassen gegen `build/classes/java/main` und gson übersetzen (`/tmp/leer/out`, Pfad zu gson in `/tmp/leer/gson`).
- `roads.py <roads.dat>`, `passes.py`, `ports.py`, `tour.py`: Straßen gegen Bootswege, Rundflüge. `ores.py <n> <welt>`: Erze und Hohlräume je Chunk. `karte/tiere.py <welt>`: Tiere je Gegend.

`gc.sh "Nachricht"`: Commit und Push auf main.
