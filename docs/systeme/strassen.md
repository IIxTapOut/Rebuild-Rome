# Straßen (Römerstraßen)

Stand 2026-12-21. Code: `road/` (`RoadRules` rein + Unit-Test, `RoadStyle`, `RoadState`, `RoadBuilder`, `RoadService`).

## Warum kein RoadWeaver
RoadWeaver (MIT) verbindet nur Strukturen der Weltgenerierung, ist laut eigener Seite **inkompatibel mit Tectonic v3**
(unser Paket) und baut nicht in schon geladenen Chunks. Unsere Siedlungen entstehen zur Laufzeit, Kolonien baut der
Spieler – deshalb ein eigenes Netz.

## Netz
- **KI-Straßen:** jede Siedlung wird ~1 min nach ihrer Gründung mit ihren natürlichen Nachbarn verbunden
  (Relative-Neighbourhood-Graph, max. 3, ≤ 1100 Blöcke) → dünnes Netz ohne Parallelstraßen. Sofort fertig.
- **Spieler-Straßen:** jede Kolonie zu eigenen Kolonien und zu Reichen mit Handel/Bündnis bzw. eigenen Provinzen
  (max. 3 je Kolonie, Prüfung jede Minute). Straßenbauer legen 240 Blöcke pro Spieltag, von beiden Enden her;
  Meldung beim Start, Meldung + Chronik bei Fertigstellung. Immer römischer Stil.
- Stil einer KI-Straße: der höher entwickelte der beiden Enden (Römer > Griechen > Barbaren).
- Enden (seit 22.12.): das **Ende der Hauptstraße vor dem günstigsten Tor** (`MainStreets.exits`), danach 14 Blöcke
  geradeaus. Hat die Kolonie einen Stadtplan (`stadtplaner.md`), das Ende ihrer Hauptstraße vor dem günstigsten Stadttor; ältere Straßen in die
  Kolonie werden beim Annehmen des Plans dorthin umgelegt und in der Stadt zurückgebaut. Sonst das eigene Stadttor (`walls/porta` aus dem Roma-Paket, nächstes zum Ziel), sonst 26 Blöcke
  vor dem Kolonie-Zentrum. Vorher endeten Straßen irgendwo am Planrand, ohne Verbindung zur Dorfstraße.
- Gemieden: andere Siedlungen (+8), Kolonien (r 48), Räuberlager (r 30).

## Planung (Hintergrund-Thread)
**Schätzhöhe (24.12. berichtigt):** `roughGround` lag überall 6 bis 8 Blöcke zu tief, flache Wiesen galten als Wasser. Grund: Der Generator zieht von dieser Dichte 0,703125 ab, die Oberfläche liegt deshalb bei
−0,703125 und nicht bei 0. Seitdem trifft die Schätzung im Mittel auf 1 bis 2 Blöcke (gemessen an 4.500 Säulen in drei Welten), bei 0,02 ms statt 4 ms für eine ganze Säule. Straßen, Dorfplätze, Stadtplaner und
Hauptstädte nutzen dieselbe Schätzung.

1. A* auf einem 16er-Raster (8 Nachbarn + 8 „Springer“-Züge, damit die Route Höhenlinien folgen kann) mit **Schätzhöhen** aus der Noise-Router-Dichte (`initialDensityWithoutJaggedness`,
   ~3 ms je Probe statt ~10 ms für eine ganze Noise-Säule mit Tectonic). Kosten: Länge, Steigung, Wasser (Brücken teuer),
   leicht gierige Heuristik (×1,4). Etwa 4–5 s für 650 Blöcke.
   **Serpentinen (Finn 21.12.):** ab 0,2 Steigung wird es schnell teuer, über 0,45 ist ein Schritt verboten
   (nur je 2 Rasterpunkte an den Enden dürfen steiler sein, wegen Siedlungsterrassen). Steile Hänge werden so schräg
   bzw. in Kehren erklommen. Findet sich gar kein Weg, wird mit Grenze 1,6 nachgeplant (Log-Meldung).
2. Chaikin-Glättung, alle 1 Block abgetastet → Mittellinie in Achtelblöcken (`fx/fz`, glatte Diagonalen). Wasser > 56 Blöcke am Stück → keine Straße.

## Legen (Server-Thread, nur geladene Chunks)
Die Straße wird in **Abschnitten zu 32 Punkten** gelegt, sobald der Abschnitt ±64 Punkte samt 12 Blöcken Seitenraum
geladen ist – mit den **echten Höhen** der Welt (auch vom Spieler veränderte). Höhenprofil: gleitender Mittelwert,
Brücken (Deck 3 über Wasser, 2 Punkte Widerlager) und schon gelegte Nachbarn sind fest, Steigung ≤ 0,4
(halbe Stufen als Platten). Querschnitt römisch: Pflaster ±1,5, Randstein bis 2,5, Bankett bis 3,5, außerhalb
Böschungen (Damm/Einschnitt, je Block 1 Höhe, max. 6). Meilenstein alle 250 Blöcke, Seiten wechselnd.
**Laternen** alle 16 Blöcke, Seiten wechselnd (Pfosten aus 2 Mauerblöcken bzw. Zaun + Laterne), auf Brücken auf der
Brüstung. **Wegweiser-Tafeln** 8 Blöcke nach jedem Ende und alle 500 Blöcke: Brett 3 breit × 2 hoch auf zwei Stämmen mit
Plattendach, quer zur Straße; auf jeder Seite große leuchtende Schrift (Text-Display-Entity, Maßstab 1,6) für die
Reisenden, die darauf zufahren („↑ Thasos / 640 m“). Erst waren es Supplementaries-Wegweiser – Finn fand sie zu klein. **Baumkronen** über der Straße (Blätter, Ranken, Äste bis 24 Blöcke
hoch, auch Dschungel) werden entfernt; Stämme neben der Straße bleiben.
„Natürlich“ = Tag `rebuildrome:natural_ground` (enthält auch Nature's Spirit: Kaolin, Kreide, Sandboden, Travertin …)
plus Wildpflanzen. Vorher ließ die Straße solche Biome einfach aus (36 unpassierbare Stellen auf 470 Blöcken, jetzt 0).
Es werden nur **natürliche** Blöcke verändert (Gelände, Pflanzen, ganze Bäume, Wasser) – Gebäude, andere Straßen und
Spielerbauten bleiben unberührt.

## Weitere Verknüpfungen
- **Karawanen** fahren auf fertigen Straßen (Weg entlang der Mittellinie, ⅓ schneller).
- **Via Romana** erkennt die Pflasterblöcke als Weg (Namen enthalten polished/basalt/cobble/_slab).
- Befehle: `/rebuildrome roads list|here|finish`. Autotest-Szenen `road` (Straße zum höchsten Punkt in der Nähe,
  Wegweiser, Nachtbild) und `road_hill` (künstlicher steiler Berg → Serpentinen), GameTest
  `roman_road_crosses_hill_pond_and_wood`.

## Offen
Spieler gibt Straßen selbst in Auftrag (Denare), Wegweiser an Kreuzungen mitten auf der Strecke, Straßenbauer als
sichtbare NPCs, Einschnitt-Böschungen oben begrünen.
