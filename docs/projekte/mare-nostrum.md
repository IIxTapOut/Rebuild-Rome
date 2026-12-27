# Projekt: Welttyp „Mare Nostrum“

**Stand 27.12.2026:** Der Welttyp läuft im Spiel (`mare/`): Küsten, Höhen, Flüsse, Klima, Biome, Vulkane mit Lavasee, Rom an seinem Platz. Er steht im Tag `extended`, also nur mit Alt in der Weltauswahl, bis er fertig ist.
Offen: feste Städte je Volk, Landschaftsnamen, Rauch, gezeichnete Grundrisse, Prüfung der ganzen Karte.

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
