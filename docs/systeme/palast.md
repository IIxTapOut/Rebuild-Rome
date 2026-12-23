# Der Palast in Rom

Dein Wohnsitz als Herrscher (Finn, 23.12. 16:58): **Palatium**, nach dem Vorbild der Domus Flavia, 51 × 49 Blöcke auf einem Podium. Erzeugt von `tools/roma/palatium.py`.

## Was drin ist
- **Außen:** Freitreppe zwischen Statuen, Vorhalle mit acht Porphyrsäulen und vergoldetem Giebel, Marmorwände mit Pilastern in zwei Geschossen, Ziegeldächer, Zypressen und Rosen.
- **Empfang:** Vestibül mit Mosaik und Kassettendecke, dahinter der Säulenhof mit Garten, Becken und Brunnen.
- **Aula Regia:** Thronsaal mit farbigen Säulen, Fenstern im Obergaden, Decke in Gold und Purpur, goldener Thron auf drei Stufen.
- **Westflügel:** Schatzkammer, Treppenhaus, Speisesaal mit Liegen, Wachraum. **Ostflügel:** Küche, Hausaltar mit Treppe, Bad mit warmem Becken, Arbeitszimmer mit Kartentisch.
- **Oben:** dein Schlafgemach mit Himmelbett und Balkon zum Hof, Gästezimmer, Galerie, Bibliothek, Kammern der Diener.

## Darin leben (`palace/ThroneService`)
- **Rechtsklick auf den Thron:** Du setzt dich. Zwei Leibwächter stellen sich neben den Thron, weitere an die Stufen. Noch ein Rechtsklick öffnet die Tafel (Reiche, Legion, Aufträge).
  Schleichen: aufstehen, die Leibwächter folgen wieder.
- **Im Palast schlafen:** bis zum nächsten Tag zwei Herzen mehr.
- **Vorteile der Stadt:** +6 Plätze in der Legion, Ruf +2 am Tag, Ansehen +30 (`monuments/palatium.json`).

## Im Stadtplan
- Ab Stadtstufe **Urbs** (4), Stadtradius ab 80. Er steht am Forum in einem eigenen Baublock, der Eingang schaut zum Platz.
- **Schon bestehende Stadt:** Neu vermessen (Groma). Ist am Forum kein Platz mehr, kommt der Palast als Villa vor das Tor.

## Prüfen
- `check_ways.py civic/palatium` und `check_holes.py civic/palatium`: alle 183 eingerichteten Stellen sind erreichbar, keine Löcher.
- GameTest `PalaceGameTests`: vom Forum bis zum Thron und bis zum Bett gelaufen, Blickrichtung des Throns, Erholung. Unit `CityPlannerTest` (Palast im Programm).
