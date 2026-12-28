# Projekt: Welttyp „Mare Nostrum“

**Stand 28.12.2026: fertig, Version 0.9.1.** Der Welttyp steht in der normalen Weltauswahl. Alles Folgende beschreibt, wie es dazu kam und wie es gebaut ist.

Finn (27.12. 18:22): „… ob du irgendwie eine qualitativ hochwertige Karte zeichnen kannst, wo dann eben die ganzen Städte schon vorgeneriert drin sind und alles durch Straßen verbunden ist … Karthago am Wasser mit Hafen,
Memphis in irgendeiner Flussmündung in der Wüste … verschiedene Temperaturzonen … dazwischen noch Dörfer, die eben zu den jeweiligen Nationen passen … mehrere tausend Blöcke groß … Vegetation und Höhlen … natürliche Ressourcen,
die soll auch im Survival spielbar sein.“ (18:33): „… ich hätte gerne auch eine Bergkette wie die Alpen.“

**Zugesagt:** eigener Welttyp statt fertiger Weltdatei (mehrere Gigabyte, nach jedem Update veraltet), normale Zufallswelten bleiben. Entwurf von oben zuerst an Finn, dann bauen. Alpen nördlich von Rom mit Pässen.
**Entschieden (27.12. 19:19):** „… das echte Mittelmeer finde ich richtig, richtig gut … ich finde auch die Entfernung gut, von der Größe finde ich super.“ Also echtes Mittelmeer, etwa 12.300 × 9.000 Blöcke.
**Seine Bedingungen:** Geländegenerierung muss passen (alle Blöcke, Erze, im Survival spielbar), Klimazonen müssen stimmen, Dörfer gehören zu ihrer Nation („dass also ein römisches Dorf eben auch in Italien ist und nicht
plötzlich irgendwie bei Memphis auftaucht“). Zugesagt: feste Plätze und Völker für alle Dörfer mit echten Namen, keine Zufallsdörfer auf dieser Karte, Stichprobe der Erze und Höhlen gegen eine Zufallswelt.

**Weitere Wünsche (27.12. 19:35 und 19:39):** echte Namen als Landmarken („wie Nil, Mittelmeer und auch die Alpen“): auf der großen Karte und als kurze Einblendung beim ersten Betreten einer Gegend. Hauptstadt der Griechen
wird **Athen** statt Rhodos („ein bisschen passender und … näher noch an Rom“; Wahl zwischen Athen und Sparta war mir überlassen): Akropolis mit Parthenon als Weltwunder, Hafen Piräus. Sparta wird eine griechische Stadt,
Rhodos bleibt Inselstadt mit Koloss. Das Straßennetz auf der Karte gefällt ihm.

**Städte (27.12. 19:48):** „… wollen wir das mit den mehreren Städten auch bei den anderen Nationen machen? Und vielleicht auch Pompeji mit dem Vesuv? … müsste man schauen, dass die nicht alle gleich aussehen und die
Hauptstadt die größte Stadt bleibt.“ Zugesagt: drei Größen. **Hauptstadt** (eine je Volk, Herrscher, große Mauer, Weltwunder), **Städte** (zwei bis vier je Volk, etwa halb so groß, ohne Herrscher und Weltwunder, wachsen nie darüber
hinaus), **Dörfer**. Jede Stadt mit eigenem Grundriss und eigenem Wahrzeichen: Pompeji am rauchenden Vesuv (Theater), Ostia (Hafen, Speicher), Mediolanum; Sparta (Kasernen, keine Mauer), Rhodos (Koloss), Alexandria oder
Syrakus; Utica, Neu-Karthago; Theben, Gizeh mit Pyramiden; Alesia (Hügel), Lutetia (Flussinsel); je zwei bei Germanen, Illyrern, Thrakern, Skythen (Hafen, Bergfestung, Zeltlager).

**Vulkane (27.12. 20:05):** „… vielleicht noch den Ätna mit rein, aber die Vulkane sollen schon beeindruckend sein, also auch von der Größe zu den anderen Bergen passen, eine realistische Form haben und auch Lava drinnen und
auch Rauch aus dem Krater.“ Zugesagt: Alpen gut 220 Blöcke über dem Land, Ätna rund 180, Vesuv rund 120; hohle Kegel mit Rinnen und gezacktem Rand, dunkles Gestein und Asche oben, Lavasee im Krater, erstarrte Lavaströme am
Ätna, Rauchsäule von Weitem sichtbar.

**Städte von Hand (27.12. 21:01):** „… dass du die fertigen Städte, die ja immer gleich in der Welt spawnen, quasi per Hand perfekt und schön baust mit Gärten, Plätzen, Brunnen etc., je nach Nation … die Städte sollen möglichst
gut aussehen.“ Zugesagt: jede feste Stadt bekommt einen gezeichneten Grundriss wie Rom (`core` im Stadtplan), Stadt für Stadt mit Bild an Finn: Athen (Agora, Säulenhallen, Olivenhaine unter der Akropolis), Karthago (runder
Kriegshafen, Palmengärten), Memphis (Tempelallee mit Sphingen, Wasserbecken), Gallier und Germanen (Haine, Holzhallen, Dorfteiche).

**Start, Chunky, Shader (27.12. 20:22 bis 20:48):** Start vor dem Südtor von Rom (Rom liegt bei 0/0). Chunky ist im Paket; Tempo messen und Befehl nennen (Umkreis 3.000 Blöcke etwa 140.000 Chunks und 1 GB, ganze Karte 430.000 und
3 GB). Purescale, Iris und Complementary Reimagined will er im Paket haben („nimm den Mod mal mit rein … und den Shader auch gerne so, wie du es denkst“) → 0.8.1, beides anfangs aus.

**Flüsse, Wüste, Brücken (28.12. 01:32 bis 01:50):** „Sind die großen Flüsse auch dementsprechend beeindruckend? Gerade der Nil mit seinem Delta?“ · „… dass du in die Wüste und andere karge Plätze irgendwie auch was reinbaust …
Dörfer … an der Oase“ · „… sie müssen dann irgendwie im Meer enden“ · nichts anderes darf kaputtgehen, Städte und Dörfer bleiben an ihren Plätzen, die größten Städte haben immer denselben Grundriss, Häfen führen wirklich ins Meer ·
Brücken „richtig schön und passend zur Umgebung“, weniger Oasen und nicht rund. → Alles umgesetzt, siehe unten.

## Was auf der Karte liegt
- **Werkzeuge:** `tools/world/mare_nostrum.py` (Küste, Höhen, Klima, Flüsse, Felsen, Oasen, 261 Orte), `tools/world/landmarks.py` (165 Namen), `tools/world/towns.py` und `town_plans.py` (gezeichnete Grundrisse und feste Plätze der
  Wunder). Reihenfolge: erst Karte, dann Namen, dann Städte.
- **Flüsse** haben eine Quelle und führen bis ins tiefe Meer (`river_line`), zur Mündung hin breiter, die großen mit Inseln. `MareWaterTest` geht jeden Fluss ab. Ausnahmen mit Absicht: Der Jordan endet im Toten Meer, der Nil kommt von
  außerhalb der Karte.
- **Fester Boden:** Unter Städten, Dörfern und Wundern gilt die gezeichnete Höhe auf den Block genau, ohne Höhlen und Schluchten (`MareGround`). Deshalb ist jeder Grundriss in jeder Welt gleich. Verglichen an zwei Welten mit
  verschiedenen Seeds: Rom und Memphis sind innerhalb der Mauern Block für Block gleich geplant, nur Felder vor der Stadt können um ein paar Blöcke wandern.
- **Häfen und Wunder** haben feste Plätze (`places.json`, `wonders`), geprüft in `MareWaterTest`.
- **Felsen und Schluchten** (`Crag`, `Gorge`): Gibraltar, Abila, Olymp, Meteora, Eisernes Tor, Rheinschlucht. Steile Wände sind Stein (`MareShore.cliffs`), Wasser und Lava laufen nicht heraus (`dry`, `ConfiguredFeatureMixin`).
- **Namen** (`MareLands`, `MareTravel`, `client/LandBanner`, `integration/journeymap/JourneyMapLands`): auf der großen Karte und beim ersten Betreten. Einstellung `mare.placeNames`.
- **Rauch** (`client/SmokeColumns`): aus großer Entfernung sichtbar, auch wenn der Berg selbst noch nicht geladen ist.

### 0.9.1 (28.12., Finn 10:31): Landschaft, Häfen, Leben auf dem Wasser
- **Flüsse** (`mare_nostrum.py`): Schleifen, wechselnde Breite, Sandbänke, Inseln und Nebenarme, dazwischen bleibt immer eine tiefe Fahrrinne. Fluss- und Uferhöhe gelten im Spiel auf den Block genau (`MareGround.loose`, `shift`);
  vorher hob das Rauschen des Generators das Bett stellenweise um bis zu 9 Blöcke. **Jordan:** In 0.9.0 lief der Euphrat bis zum Toten Meer weiter, das ist behoben.
- **Alpen** als Bogen mit Haupttälern und Pässen, Schnee nur oben. **Hügel** mit ausgefransten Stufen (`MareMap.surface`), Felsen und Geröll. **Felswände** (`MareRock`, `MareShore.cliffs`) in Schichten mit Vorsprüngen, Rissen und
  Bewuchs, je Gegend eine andere Gesteinsart.
- **Häfen** Ostia, Alexandria, Syrakus (`systeme/hauptstaedte.md`), **Schiffe, Boote, Stege** (`systeme/schiffe.md`).
- Reihenfolge nach einer Änderung der Karte: `mare_nostrum.py` → `landmarks.py` → `towns.py` → **`seaways.py`**, danach `TownPlansTest`, `MareWaterTest`, `SeawaysTest`.

### 0.9.2 (28.12., Finn 19:57): Prüfung der Landschaft
Finn: „Guck mal, ob man landschaftlich noch irgendwas verbessern muss … irgendwelche Landmarke … ob das spielerisch Spaß macht, ob Ressourcen da spawnen, ob es irgendwelche zu großen leeren Flächen gibt … nicht unbedingt immer neue Dörfer.“
Geprüft: ganze Karte in 16er-Schritten ausgerechnet (Landschaft, Gefälle, Abstand zu Ort, Straße, Fluss), 13 Gegenden im Spiel angesehen, Erze und Tiere gezählt.
- **Behoben, Namen der Gebirge:** 22 von 23 saßen seit 0.9.1 am falschen Gebirge („Pyrenäen“ am Apennin), weil sie an Listennummern hingen und die Alpen eine zweite Kette bekommen hatten. Jetzt an einem Punkt auf dem Kamm (`landmarks.py`), Test `MareLandsTest`.
- **Behoben, unruhiger Boden:** Das Ausfransen gegen die Reisterrassen lief auch in der Ebene: 6 % aller Säulen waren einzelne Löcher oder Höcker. Es richtet sich jetzt nach dem Gefälle (`MareMap.slope`), Ebenen bekommen breite Wellen. Test `plainsAreCalm`.
- **Leer ist nur die Sahara:** Wüste ist ein Viertel des Landes, 58 % davon liegen über 300 Blöcke vom nächsten Ort. Größter Kreis ohne Ort und Straße: 1.200 Blöcke um −3408/5071. Überall sonst höchstens 700, meist unter 500. Die Wüste hat keine Dünen und keine Felsen.
- **Kleine Orte (`wild`):** an Küsten keine, auf Gipfeln keine, im Gebirge drei Arten, für die es meist zu steil ist.
- **Erze** wie in einer Zufallswelt (Stichprobe 59 Chunks), aber überall gleich verteilt. **Tiere:** am Nil keine Krokodile und Flusspferde (`nile_valley` steht in keinem Schlagwort von Naturalist), in der Steppe keine Wildpferde in der Stichprobe.
- **Vorschläge an Finn (28.12. abends, Antwort _offen_):** 1 Wüste mit Dünenmeer, Tafelbergen, Wadis, Salzsee. 2 die vier fehlenden der Sieben Weltwunder (Zeus, Artemis, Mausoleum, Hängende Gärten) und Sagenorte (Labyrinth, Troja, Delphi, Carnac).
  3 Naturwunder (Kappadokien, Pamukkale, Plitvice, Rheinfall, Dover, Verdon, Blaue Grotte, Weiße Wüste). 4 kleine Orte für Küste und Gebirge, Tiere je Gegend. 5 Bergbau-Gegenden und ein Reisebuch mit Belohnungen.

## Technik (geprüft, was Tectonic 3.0 bietet)
Tectonic ist ein Datenpaket aus Dichtefunktionen. Die Geländehöhe steckt in einer einzigen Zahl je Säule (`offset`): Oberfläche ≈ 128 + 128 · offset. Klima und Biome hängen an fünf weiteren (Temperatur, Feuchte, Kontinent, Erosion,
Grate). Der Welttyp ersetzt genau diese sechs durch unsere Karte und behält den Rest (3D-Rauschen, Höhlen, Erze, Grundwasser, Oberflächenregeln, Biome von Nature's Spirit, Vegetation).
1. **Karte als Daten:** Höhe, Temperatur, Feuchte, Küstenabstand, Fluss als Bilder im Mod (4 oder 8 Blöcke je Punkt, glatt interpoliert), dazu feines Rauschen, damit nichts gerastert aussieht.
2. **Eigene Dichtefunktion** `rebuildrome:map` (`layer`), eigene `noise_settings` und `world_preset`, wählbar beim Erstellen der Welt.
3. **Feste Orte:** Liste der Hauptstädte und Dörfer mit Volk und Namen je Welttyp; `CapitalSites` und `SettlementSpawner` nehmen sie statt zu suchen. Bauland ist in der Höhenkarte schon eben. `RoadNet` verbindet sie wie sonst,
   die Schätzhöhe (`ColumnNoise`) funktioniert mit den eigenen Einstellungen unverändert.
4. **Rand:** nach außen tiefes Meer, dahinter vielleicht die normale Zufallswelt.
5. **Prüfen:** Karte aus dem Spiel gegen die Zeichnung, jede Hauptstadt und jedes Dorf passt, jede Straße kommt an, Flüsse fließen auf Meereshöhe, Erze und Höhlen wie in der Standardwelt (Stichprobe), Bauzeit je Chunk.

## Biome (`mare/MareClimate`, rein, Unit-Test `MareClimateTest`)
Eigene Biomquelle statt der Klimatabelle des Spiels, die am Vesuv Dschungel und in den Alpen Pilzwald ergab. Wärme, Feuchte, Höhe, Küste und Fluss der gezeichneten Karte bestimmen die Zone, unregelmäßige Flecken von etwa 200 Blöcken das
Biom darin: Zypressen, Oliven und Lavendel am Mittelmeer, Laub- und Tannenwald mit Heide im Norden, Steppe am Schwarzen Meer, Zedern an Taurus, Libanon und Atlas, Wüste mit grünem Streifen am Nil, Schnee über der Baumgrenze. Fehlt Nature's
Spirit, tritt je ein Biom des Spiels an die Stelle. Höhlenbiome (`below`) ab 24 Blöcken Tiefe.

## Quellen
Küstenlinie: Natural Earth 1:10m (gemeinfrei) über das npm-Paket `world-atlas`. Berge, Flüsse, Klima, Orte sind von Hand gesetzt.
