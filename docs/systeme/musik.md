# Musik der Völker

Jedes Volk hat eigene Musik (Finn, 25.12. 13:35). Sie spielt **nur in den Dörfern und Städten dieses Volks**, in Rom und in der eigenen Stadt die römische. Draußen gehört die Welt wieder Minecraft.
Alle Stücke sind für diesen Mod geschrieben und vollständig berechnet: keine Aufnahmen, keine fremden Klänge, keine fremden Rechte.

## Die Stücke

| Volk | Dorf | Stadt | Klang |
|---|---|---|---|
| Römer | Am Herdfeuer | Markttag, Roma aeterna; nachts: Nacht am Tiber | Kithara, Tibia, Wasserorgel, Cornu, Tuba, Fußklapper, Chor |
| Griechen | Hirten am Hang | Paian an Apollon (Fünfertakt wie die Hymnen von Delphi) | Panflöte, Lyra, Aulos mit Halteton, Männerchor, Zimbeln |
| Karthager | Purpur und Zeder | Hafen der hundert Schiffe | Kinnor, Doppelflöte, Laute, Handtrommel (Maqsum), Muschelhorn |
| Ägypter | Im Schilf | Zug zum Tempel | Bogenharfe, Rohrflöte, Sistren, Scheneb-Trompeten, tiefer Chor, große Trommel |
| Gallier | Rauch über den Dächern | Rundtanz im Oppidum | Leier mit Bronzesaiten, Pfeife, Sackpfeife, zwei Carnyces im Wechsel |
| Germanen | Nebel im Wald | Volksversammlung | sechssaitige Leier, Knochenflöte, Luren, Männerstimmen, Schildschläge |
| Thraker | Lied des Orpheus (Siebenertakt, langsam) | Reitertanz (2+2+3) | Lyra, lange Flöte, Sackpfeife, Doppeltrommel, Frauenchor mit engen Stimmen |
| Skythen | Zelte im Wind | Goldene Steppe | Kehlgesang, Streichlaute, Maultrommel, Zupflaute, Hufschlag |
| Illyrer | Abend in der Bucht | Die schnellen Schiffe (Neunertakt) | Halteton-Chor, Doppelpfeife, Laute, Muschelhorn, Ruderschläge |

Zusammen rund 40 Minuten, 22 MB.

## Wann was spielt

- **Server** (`music/MusicService`): sieht einmal je Sekunde nach, in wessen Ort ein Spieler ist, und meldet nur Änderungen (`MusicNetwork.Around`: Volk, Größe, zu laut, bestimmtes Stück).
  Die Musik beginnt 8 Blöcke vor dem Ort und bleibt bis 36 Blöcke dahinter, damit sie an der Grenze nicht flackert. In der eigenen Kolonie zählt die Nähe zu fertigen Häusern, nicht das ganze beanspruchte Land.
- **Größe:** Dorf, Stadt (ab Stufe 3, Hauptstädte, eigene Stadt ab Municipium), Rom. `music/Tunes` gewichtet danach: ruhige Stücke in Dörfern und nachts, große in Städten, `Nacht am Tiber` nur nachts. Nie zweimal dasselbe hintereinander.
- **Client** (`client/music/TownMusic`, `Piece`): blendet ein (2,5 s) und aus (4,5 s). Wer umkehrt, bevor das Stück verklungen ist, hört es weiter. Zwischen zwei Stücken ist Pause (im Mittel 90 s).
- **Still wird es** bei Kampf, Überfall, Spielen und Rennen, neben einem Plattenspieler und bei Musik von MineColonies (Taverne, Überfall).
- **Triumphzug:** immer `Roma aeterna`.
- **Minecrafts Musik** wird beim Betreten ausgeblendet und beginnt erst ein bis zwei Minuten nach dem Verlassen wieder. Endkampf, Abspann und Titelbild haben Vorrang.

## Einstellen

Einstellungen des Mods → Knopf **„♪ Musik“** oben rechts: an/aus, Titel anzeigen, Lautstärke (zusätzlich zum Regler „Musik“ von Minecraft), Pause von keiner bis zehn Minuten. Dort lässt sich jedes Stück anhören.
Die Werte gehören zum eigenen Rechner: `config/rebuildrome-client.toml` (`RRClientConfig`).

## Ändern und neu berechnen (`tools/music/`)

- `pieces.py`: die Kompositionen in einer kleinen Notenschrift (Stufen der Tonleiter, Längen, Verzierungen; erklärt in `score.py`). Jeder Takt wird geprüft, falsche Takte bricht das Programm ab.
- `score.py`: Tonarten, Tempo, Begleitfiguren, Trommelmuster, leichte Ungenauigkeit wie von Menschen; `clashes` meldet Halbtonreibungen zwischen Stimmen.
- `band.py` und `voices.c`: die Instrumente. Saiten nach Karplus und Strong, Pfeifen, Hörner, Stimmen und Streicher aus Obertönen mit Resonanzen, Trommeln und Zimbeln aus Eigenschwingungen; Raum und Mischpult (Lautheit −19 LUFS).
- `python3 tools/music/make.py [Stück …] [-v]` schreibt `sounds/music/*.ogg` (numpy, scipy, gcc, ffmpeg). Alles dauert rund fünf Minuten.
- Neues Stück: in `pieces.py` schreiben, in `Tunes` eintragen, Eintrag in `sounds.json` und Titel in beiden Sprachen. `TunesTest` prüft, dass nichts fehlt.
- **Anhören ohne Lautsprecher:** `ALSOFT_DRIVERS=wave` und eine `ALSOFT_CONF` mit `[wave] file=…` lassen das Spiel seinen Ton in eine Datei schreiben. Konsole des Testclients: `music`, `music page`, `music <stück>`.

## Tests
Unit `TunesTest` (Dateien, Titel, Auswahl), GameTest `MusicGameTests` (Dorf, Stadt, Wildnis, eigene Stadt).
