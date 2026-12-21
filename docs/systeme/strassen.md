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
- Enden: eine Straßenzelle am Rand der Siedlung (nächste zum Ziel) bzw. 26 Blöcke vor dem Kolonie-Zentrum.
- Gemieden: andere Siedlungen (+8), Kolonien (r 48), Räuberlager (r 30).

## Planung (Hintergrund-Thread)
1. A* auf einem 16er-Raster mit **Schätzhöhen** aus der Noise-Router-Dichte (`initialDensityWithoutJaggedness`,
   ~3 ms je Probe statt ~10 ms für eine ganze Noise-Säule mit Tectonic). Kosten: Länge, Steigung, Wasser (Brücken teuer),
   Klippen gesperrt; leicht gierige Heuristik (×1,4). Etwa 4 s für 650 Blöcke.
2. Chaikin-Glättung, alle 1 Block abgetastet → Mittellinie `px/pz`. Wasser > 56 Blöcke am Stück → keine Straße.

## Legen (Server-Thread, nur geladene Chunks)
Die Straße wird in **Abschnitten zu 32 Punkten** gelegt, sobald der Abschnitt ±64 Punkte samt 12 Blöcken Seitenraum
geladen ist – mit den **echten Höhen** der Welt (auch vom Spieler veränderte). Höhenprofil: gleitender Mittelwert,
Brücken (Deck 3 über Wasser, 2 Punkte Widerlager) und schon gelegte Nachbarn sind fest, Steigung ≤ 0,4
(halbe Stufen als Platten). Querschnitt römisch: Pflaster ±1,5, Randstein bis 2,5, Bankett bis 3,5, außerhalb
Böschungen (Damm/Einschnitt, je Block 1 Höhe, max. 6). Meilenstein alle 250 Blöcke, Seiten wechselnd.
Es werden nur **natürliche** Blöcke verändert (Gelände, Pflanzen, ganze Bäume, Wasser) – Gebäude, andere Straßen und
Spielerbauten bleiben unberührt.

## Weitere Verknüpfungen
- **Karawanen** fahren auf fertigen Straßen (Weg entlang der Mittellinie, ⅓ schneller).
- **Via Romana** erkennt die Pflasterblöcke als Weg (Namen enthalten polished/basalt/cobble/_slab).
- Befehle: `/rebuildrome roads list|here|finish`. Autotest-Szene `road`, GameTest
  `roman_road_crosses_hill_pond_and_wood`.

## Offen
Spieler gibt Straßen selbst in Auftrag (Denare), Wegweiser an Kreuzungen, Straßenbauer als sichtbare NPCs,
Baumkronen über der Straße großzügiger lichten.
