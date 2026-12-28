# Projekt: Landschaft und Landmarken (Version 0.10.0)

**Stand 28.12.2026, 21:30: beauftragt, noch nichts gebaut.** Der neue Chat beginnt hier mit Schritt 1.

Finn (28.12. 19:57): „Guck mal, ob man landschaftlich noch irgendwas verbessern muss … irgendwelche Landmarke … ob das spielerisch Spaß macht … zu großen leeren Flächen … nicht unbedingt immer neue Dörfer, … dass da irgendwas anderes [ist], das nicht so leer aussieht.“
Auf meine sechs Vorschläge (21:16): **„Du kannst gerne alles machen, außer Nummer 6, sonst brauchen wir wieder neue Ressourcen.“**
→ Schritte 1 bis 5 bauen. **Nicht bauen:** Bergbaugegenden, neue Rohstoffe, Reisebuch.

## Regeln, die weiter gelten
- Städte, Dörfer, Häfen und Wunder bleiben auf ihren Plätzen, Grundrisse fest, Straßen und Seewege funktionieren (Finn, 28.12. 01:48). Neue Formen halten Abstand: `rough` in `climate.png` ist bei Orten 0, dort darf nichts wachsen.
- Hochwertig und wie von Hand, nicht perfekt rund, nicht zu viele, wenig Leistung. Keine Piraten. Belagerungen, Klienten am Morgen, Gericht bleiben weg.
- Baupläne in `tools/roma/`, Karte in `tools/world/`. Nach jeder Kartenänderung: `mare_nostrum.py` → `landmarks.py` → `towns.py` → `seaways.py`, dann `TownPlansTest`, `MareWaterTest`, `SeawaysTest`, `MareLandsTest`, `MareMapTest`.
- Jede Form **im Spiel** ansehen, auch das Flachland daneben (Testwerkzeuge: `tools/testkit/README.md`).
- Neue Landschaft wirkt nur in neuem Land. Finn weiß das und wartet mit einer langen Welt auf 0.10.

## 1 Wüste (ein Viertel des Landes, heute ohne Dünen und Felsen)
- **Dünenmeer** (um −3000/4500, große Teile der westlichen Sahara): in `MareMap.land()` als Form, also in `surface` und `ground`. Schräges Profil (flache Luvseite, steile Leeseite), Kämme gebogen und unterbrochen, 6 bis 20 hoch, Abstand 60 bis 90.
  Nur wo Wüste (`wet < 0.24`, `warm > 0.45`), wenig `high`, fern von Fluss und Küste, mal `rough`. Dazwischen ebene Flächen lassen.
- **Tafelberge und Wadis** (um 1500/4600): neue Art `mesa` in `CRAGS` (steile Wände, flaches Dach, Schuttfuß), Schichten aus Sandstein, rotem Sandstein und Terrakotta (`MareShore.kind`). Trockentäler mit Kiesbett und Akazien. Einzelne Felsen auch im Rest der Wüste.
- **Salzsee Schott el Djerid** (−1162/3088): weite, fast ebene weiße Fläche mit Salzkruste und flachen Wasserlachen. Abstand zu Capsa (157 Blöcke) beachten.
- **Weiße Wüste** (4300/4720): Kreidefelsen, vom Wind zu Pilzen geschliffen, auf Sand (`natures_spirit:white_chalk`, sonst Kalzit).

## 2 Naturwunder
| Ort | Platz | Form |
|---|---|---|
| Kappadokien | 5853/1300 (Tyana 94 Blöcke entfernt) | Felskegel mit dunkler Kappe, 8 bis 22 hoch, manche ausgehöhlt mit Tür, Fenstern, Truhe |
| Pamukkale | 4761/1700 | Kalkterrassen (`travertine`, Kalzit) mit warmem Wasser, Becken unter Becken |
| Plitvice | 941/−1110 | Seen in Stufen, dazwischen viele kleine Wasserfälle, Wald |
| Rheinfall | −1107/−2003 | breiter Wasserfall mit Felsen in der Mitte. Der Rhein trägt Boote: prüfen, ob er oberhalb der Bootslinie liegt |
| Kreidefelsen von Dover | −2655/−2990 | weiße Steilküste, oben Wiese |
| Verdonschlucht | −1643/−707 | wie `GORGES`, türkiser Bach |
| Blaue Grotte | 470/590 (Capri) | Meereshöhle mit leuchtendem Wasser |

Wasser über Meereshöhe räumen `MareShore.drain` und `dry` bisher weg: für diese Orte ausnehmen. Türen, Becken und Pilze brauchen Formen in 3D: ein eigenes Modul (Vorschlag `mare/MareForms`), das je Chunk aus festen Plätzen und Zellen rechnet, Vorbild `MareRock`.
Alle bekommen Namen auf der Karte (`landmarks.py`, Art `rock`/`gorge` oder neue Art).

## 3 Vier fehlende Weltwunder (Pyramiden, Pharos, Koloss gibt es)
Zeus von Olympia (2885/1700), Tempel der Artemis bei Ephesos (4378/1560), Mausoleum von Halikarnassos (4420/1979), Hängende Gärten von Babylon (7400/3400). Prunkvoll, mit Innenraum und Statue. Artemis und Zeus bekleidet und würdevoll, wie der Koloss.
Fester Platz unabhängig von einer Stadt: `MareWorld.Wonder` hängt heute an einer Stadt (`town`). Vorschlag: eigene Liste `sites` in `places.json` (id, x, z, turns, reach), ebener fester Grund über `MareGround`, gesperrt für Straßen (`RoadService.Terrain.blocked`) und kleine Orte
(`WildService.empty`), gebaut beim Näherkommen über `PlacementQueue` wie `WildService.found`. Auf der großen Karte markieren (`MapService`).

## 4 Sagenorte mit Aufgabe
- **Labyrinth von Knossos** (3700/2700, bei Knossos): unterirdischer Irrgarten, Eingang mit Ariadnes Faden, in der Mitte der Minotaurus (Vorbild: Wächter in `tomb/TombService`, Balken oben, eigene Gestalt), Schatz.
- **Troja** (4117/824): Mauerring mit Türmen in Trümmern, hölzernes Pferd (begehbar), Schatz des Priamos in einer verborgenen Kammer.
- **Orakel von Delphi** (3131/1427): Apollontempel am Hang, die Pythia antwortet gegen eine Gabe: rätselhafter Spruch, der auf ein noch nicht entdecktes Grab zeigt (wie `OldMapItem`), dazu ein kleiner Segen für einen Tag.
- **Steinreihen von Carnac** (−3453/−1979): lange Reihen aufgerichteter Steine, bei Sonnenaufgang leuchtet einer, darunter liegt eine Opfergabe.
Belohnungen aus dem, was es gibt (Denare, Ruhm, Legenden, Segen), **keine neuen Rohstoffe**.

## 5 Küste, Gebirge, Tiere
- **Kleine Orte (`tools/roma/wild.py`, `wild/*.json`):** Küste und Gipfel haben heute keine, das Gebirge drei, für die es meist zu steil ist. Küste: Wrack am Strand, Fischerhütte mit Netzen, Salzgärten, Ruine eines Leuchtfeuers, Meeresgrotte. Gebirge: Gipfelheiligtum,
  Bergsee, Felsunterschlupf, Hängebrücke. `WildService.empty` verbietet Küste unter 34 Blöcken, `span` begrenzt das Gefälle: je Art eigene Regeln.
- **Tiere (Naturalist, nur Schlagworte in Daten):** Nil: `rebuildrome:nile_valley` in `has_alligator`, `has_hippo` (heute in keinem). Steppe: Wildpferde in `prairie`. Numidien und Mauretanien: Löwen, Elefanten (heute nur in 0,8 % des Landes). Eintrag mit `"required": false`.

## 6 Abschluss
Alle Tests, Straßennetz und Seewege prüfen, Erzeugungstempo messen (0.9.0: 8 Chunks/s mit Chunky, 0.9.1: 4 bis 6,5), Doku, Paket 0.10.0 wie installiert testen, mit Bildern an Finn schicken.
