# Straßen (Römerstraßen)

Stand 2026-12-21. Code: `road/` (`RoadRules` rein + Unit-Test, `RoadStyle`, `RoadState`, `RoadBuilder`, `RoadService`).

## Warum kein RoadWeaver
RoadWeaver (MIT) verbindet nur Strukturen der Weltgenerierung, ist laut eigener Seite **inkompatibel mit Tectonic v3**
(unser Paket) und baut nicht in schon geladenen Chunks. Unsere Siedlungen entstehen zur Laufzeit, Städte baut der
Spieler – deshalb ein eigenes Netz.

## Netz (`RoadNet`, neu am 27.12.)
Finn: „… dass die ganzen Ländereien, die ganzen Dörfer und Städte und auch die Hauptstädte verbunden werden.“ Ziel: Alles, was auf demselben Land liegt, hängt zusammen.

1. **Fernstraßen** verbinden zuerst die Hauptstädte, sobald ihre Plätze feststehen, also bevor jemand sie gesehen hat (`k:<Volk>` als Knoten, Ende vor dem künftigen Bauland). Immer das kürzeste
   Paar, das noch nicht zusammenhängt; geht es nicht, das nächste. Danach bekommt Rom bis zu drei. Steht die Stadt, heißt der Knoten `s:<id>` und die Straßen werden an ihre Tore gelegt (`RoadService.founded`).
   Im Umkreis des Baulands wird vorher nichts gepflastert.
2. **Jedes Dorf** und die eigene Stadt hängen sich dort an, wo es am nächsten ist: an einen Ort oder als **Abzweig** an eine Straße, die vorbeiführt (`j:<Straße>:<x>:<z>`, mindestens 130 Blöcke von deren Enden, bis
   1.700 Blöcke, bis zu acht Versuche).
3. **Querstraßen** zu den natürlichen Nachbarn (höchstens 3 je Dorf, 5 je Hauptstadt) nur, wenn der Weg über das Netz mehr als 1,6-mal so weit wäre. Vorher liefen Straßen nebeneinander her.

Eine Straße wird nach der anderen geplant, das Land um den Spieler zuerst. Nur Orte jenseits von breitem Wasser bleiben ohne Straße: Führt ein Weg über mehr als 84 Blöcke Wasser, wird diese Stelle gesperrt und
ein anderer gesucht (bis zu fünfmal).
- **Ein neuer Ort auf einer alten Straße:** Dörfer suchen sich Plätze neben den Straßen. Gründest du deine Stadt auf einer, wird die Straße außen herumgelegt und das alte Pflaster aufgenommen (`RoadService.goRound`).
- **Reisen über mehrere Straßen:** `RoadNet.way` sucht den kürzesten Weg über das Netz samt Abzweigen. Karawanen und Fracht fahren auch durch andere Orte (über deren Platz), Heere nur daran vorbei (`RoadService.march`).
- **Karte:** Die große JourneyMap-Karte zeigt die Straßen zu allen Orten, die man kennt, auch über unerforschtes Land (`JourneyMapRoads`).
- **Prüfen:** `/rebuildrome roads net` zählt, wie viele Orte zusammenhängen. Im Testclient schreibt `roads <name> [Raster]` das Netz mit Gelände nach `run/rr_exports`, `tools/draw_roads.py` malt daraus eine Karte.
  Testwelt vom 27.12.: 5 von 5 erreichbaren Hauptstädten und alle Dörfer zusammen, vier Reiche liegen dort jenseits des Meeres.
- **Spieler-Straßen:** jede Stadt zu eigenen Städten und zu Reichen mit Handel/Bündnis bzw. eigenen Provinzen
  (max. 4 je Stadt, Prüfung jede Minute, nur wo das Netz ein Umweg wäre). Straßenbauer legen 480 Blöcke pro Spieltag, von beiden Enden her;
  Meldung beim Start, Meldung + Chronik bei Fertigstellung. Immer römischer Stil.
- Stil einer KI-Straße: der höher entwickelte der beiden Enden (Römer > Griechen > Barbaren).
- Enden (seit 22.12.): das **Ende der Hauptstraße vor dem günstigsten Tor** (`MainStreets.exits`), danach 14 Blöcke
  geradeaus. Hat die Stadt einen Stadtplan (`stadtplaner.md`), das Ende ihrer Hauptstraße vor dem günstigsten Stadttor; ältere Straßen in die
  Stadt werden beim Annehmen des Plans dorthin umgelegt und in der Stadt zurückgebaut. Sonst das eigene Stadttor (`walls/porta` aus dem Roma-Paket, nächstes zum Ziel), sonst 26 Blöcke
  vor dem Stadt-Zentrum. Vorher endeten Straßen irgendwo am Planrand, ohne Verbindung zur Dorfstraße.
- Gemieden: andere Siedlungen (+8), Städte (r 48), Räuberlager (r 30).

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
2. Chaikin-Glättung, alle 1 Block abgetastet → Mittellinie in Achtelblöcken (`fx/fz`, glatte Diagonalen). Wasser > 84 Blöcke am Stück → außen herum.

## Legen (Server-Thread, nur geladene Chunks)
Die Straße wird in **Abschnitten zu 32 Punkten** gelegt, sobald der Abschnitt ±90 Punkte samt 12 Blöcken Seitenraum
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

## Brücken (`BridgeRules`, `BridgeBuilder`, 28.12.)
Finn (28.12. 01:50): „Die Brücken sollen bitte … richtig schön und passend zur Umgebung aussehen, wie von Hand platziert.“
- **Gerade über den Strom:** Schon bei der Planung wird die Mittellinie über jedem Fluss begradigt und auf eine Himmelsrichtung oder Diagonale gelegt (`straighten`), die Pfeiler stehen in gleichen Abständen (`bay`), das Deck steigt sanft
  zur Mitte (`deck`). Höchstens 124 Blöcke am Stück, sonst führt die Straße außen herum.
- **Bauart nach Volk:** römisch und griechisch in Stein mit Bögen, ägyptisch und punisch in Sandstein (Obelisken an den Enden), illyrisch und dakisch Steinpfeiler mit Holzdeck, gallisch, germanisch und skythisch ganz in Holz. Ab 44 Blöcken Länge
  stehen Tore an beiden Enden.
- **Ufer:** gemauerte Rampen von 14 Punkten, kein Erdwall. Pfützen im Marschland zählen nicht als Fluss, dort liegt ein Damm.
- **Ansehen:** Konsole im Autotest `road x0 z0 x1 z1 <volk>` (`client/dev/BridgeScenes`). **Test:** `BridgeRulesTest`.

**Durchfahrt für Boote (0.9.1, `schiffe.md`):** Die mittlere Öffnung ist 8,6 + L/10 Blöcke breit (höchstens 13), Brücken bis 13 Blöcke haben nur eine. Fahren dort Boote, prüft `BridgeRules.lift` beim Vermessen ihren Umriss gegen
Bögen, Rippen und Balken und hebt das Deck um bis zu 4 Blöcke. Rampen dürfen dafür 22 statt 14 Punkte lang sein. Vor Stegen (34 Blöcke) wird keine Brücke geplant. Ebenso keine über Seewege der großen Schiffe (`Seaways.lane`), und keine Straße läuft über den
Platz eines Hafens oder Wunders, das noch nicht gebaut ist. Wird eine Straße umgelegt (an ein Tor, um einen neuen Ort), behält sie ihre vermessenen Brücken (`Span.moved`); vorher galten sie danach als gewöhnliches Pflaster.

## Weitere Verknüpfungen
- **Karawanen** fahren auf fertigen Straßen (Weg entlang der Mittellinie, ⅓ schneller).
- **Via Romana** erkennt die Pflasterblöcke als Weg (Namen enthalten polished/basalt/cobble/_slab).
- Befehle: `/rebuildrome roads list|net|here|finish`. Autotest-Szenen `road` (Straße zum höchsten Punkt in der Nähe,
  Wegweiser, Nachtbild) und `road_hill` (künstlicher steiler Berg → Serpentinen), GameTest
  `roman_road_crosses_hill_pond_and_wood`.

## Offen
Spieler gibt Straßen selbst in Auftrag (Denare), Wegweiser an Abzweigen, Straßenbauer als
sichtbare NPCs, Einschnitt-Böschungen oben begrünen.
