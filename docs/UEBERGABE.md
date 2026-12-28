# Übergabe

**Stand:** 2026-12-28 · zuletzt bearbeitet von: Claude (Opus 5.6) · Version 0.9.2

## Nächste Aufgaben
1. **Landschaft und Landmarken, Version 0.10.0** (Finn, 28.12. 21:16: „alles machen, außer Nummer 6“): Plan mit Plätzen und Technik in **`projekte/landschaft-0.10.md`**. Reihenfolge: Wüste, Naturwunder, Weltwunder, Sagenorte, Küste/Gebirge/Tiere. Noch nichts davon gebaut.
   Testwerkzeuge der KI zum Ansehen im Spiel: **`tools/testkit/README.md`**.
2. **Finns Probespiel mit 0.9.2**: Was er zum Mittelmeer, zu den Städten und zur eigenen Stadt sagt, geht vor (`projekte/mare-nostrum.md`, `systeme/stadt.md`).
3. Ideen für das Wasser: Hafenarbeiter, die sichtbar be- und entladen; Warenpreise, die mit den Schiffen schwanken. Nicht beauftragt.
4. Noch ungespielt: eine Stadt über viele Stunden bis Caput Imperii (Tempo der Steuern und Preise), Ausbau der Mauer mit der Stadt.
5. Insula Stufe 3 unterscheidet sich kaum von Stufe 2 (8 Blöcke) → Bauplan verschönern.
6. **Belagerungen sind zurückgestellt** (Finn, 25.12. 03:00): halb fertig auf dem Branch `projekt/belagerungen`, nicht auf `main`. Stand und offene Fehler: `projekte/belagerungen.md`. Der Branch kennt noch MineColonies.

## Zuletzt erledigt
- **28.12. abends – Version 0.9.2: Landschaft geprüft** (Finn 19:57, `projekte/mare-nostrum.md` „0.9.2“). Zwei Fehler aus 0.9.1 behoben: Bergnamen verrutscht, Flachland voller Löcher. Nur die Sahara ist wirklich leer.
  Merken: Bilder aus dem Flachland gehören zu jeder Änderung an `MareMap.relief`. Bisher hatte ich nur Hänge und Berge angesehen.
- **28.12. – Version 0.9.1: Landschaft, Häfen, Schiffe** (Finn 10:31, 10:32, 11:36, 12:20; `systeme/schiffe.md`, `projekte/mare-nostrum.md` „0.9.1“). Alles im Client angesehen: neun Schiffsmodelle rundum, alle sechs Häfen mit Ein- und
  Ausfahrt, Durchfahrten unter Brücken an Donau, Oder und Nil, Mitfahren und Abkürzen, Menüs. Straßennetz: alle Orte auf einem Netz, keine Straße über einen Seeweg.
  Merken: Nach jeder Änderung der Karte auch `seaways.py` laufen lassen (50 s). Es prüft Tiefe, Kurven, Zusammenstöße und die Häfen selbst. Neue Modelle: `tools/ships/shipyard.py`, Bild ohne Spiel mit `--look`.
  Konsole: `hour <Linie> <Schiff> <Tick>` stellt die Weltzeit so, dass das Schiff dort ist, `chase <Linie> <Schiff> x y z` hält die Kamera daneben, `chase off`, `ships cost` misst, `bell <Hafen>`, `act <Befehl>`.
  Drei GameTests hingen vom Zufall ab (Monster hinter einer Mauer, Straße neben einem fremden Dorf, Köcher der Reiter) und sind fest. Beim dritten steckte ein echter Fehler dahinter: abgeworfene Schützen behielten das Schwert.
  Paket testen: Städte entstehen nur für Spieler im Überlebens- oder Kreativmodus. Als Zuschauer wartet man vergeblich auf Ostia.
  Neue Bauplätze, Häfen und Seewege sperrt `RoadService.Terrain.blocked` für Straßen, auch bevor etwas gebaut ist: Vorher lief eine Straße durch den Hafen von Alexandria.
- **28.12. – Welttyp „Mare Nostrum“ fertig, Version 0.9.0** (`projekte/mare-nostrum.md`, `systeme/unterwegs.md`, Brücken in `systeme/strassen.md`). Alle neun Hauptstädte und alle 21 Städte im Spiel angesehen, das Straßennetz aus dem Spiel geprüft (31 von 31 Orten verbunden).
  Merken: Ein Garten, der innerhalb und außerhalb der Mauern gewünscht war, fiel innen weg, weil beide Wünsche denselben Schlüssel hatten (`CityCatalog.enter`). Der GameTest `drawn_cities_get_everything_drawn` passt jetzt darauf auf.
  Gezeichnete Städte heißen im Code nach sich selbst (`people` = „memphis“), ihr Volk steckt im Straßenstil (`CityStyle.of(people).road().id()`). Karte ändern: `mare_nostrum.py` → `landmarks.py` → `towns.py`, danach `TownPlansTest`.
  Konsole: `city capital <volk oder stadt> 0 0 [city]`, `citycam`, `road x0 z0 x1 z1 <volk>`, `wild <art> <x> <z>`, `ready` wartet jetzt, bis die Kamera angekommen ist.
- **27.12. – Eigenes Stadtsystem statt MineColonies** (Finn 16:02, `systeme/stadt.md`, ADR-0013) und **seine Fehlerliste von 13:02:** Fackeln und Banner in der Luft (97 Baupläne, `tools/roma/check_hanging.py` und `steady.py`),
  Eingänge des Kolosseums zu und beleuchtet, Händler von Rom hat Waren, Soldaten lassen sich nicht mehr per Klick anwerben, alle Menüs passen auf den Bildschirm (`client/MenuFit`) und haben eine gemeinsame Optik (`client/RomanButton`),
  Symbole auf beiden Karten (`JourneyMapPlaces`, `tools/map_icons.py`), Dörfer mit Bewohnern (`life/VillagePlace`) und mehr Soldaten, Bäume in der neuen Stadt weg, Roms Balken läuft nicht mehr rückwärts.
  Merken: Beim Neuerzeugen von Bauplänen **nie alle Generatoren** laufen lassen (die Reihenfolge ändert alte Dateien), nur gezielt einzelne, oder fertige Dateien mit `steady.py` ausbessern. `CityPlanScreen` gibt es nicht mehr, alles steht in `TownScreen`.
  Neue Texte für ein Gebäude: `rebuildrome.building.<pfad>` und `.about`. Konsole: `free <pfad>`, `scale <n>`, `city folk <nr> <abstand>`.
- **27.12. – Straßennetz, guter Bauplatz, Durchgang aller Systeme ohne MineColonies** (Finn 17:48 und 17:49). `road/RoadNet` verbindet alles auf demselben Land (`systeme/strassen.md`), `city/SiteRules` bewertet und sucht Bauland
  (`systeme/stadt.md`). Der Durchgang fand: drei Tests mit alten Erwartungen, die alte Geländeangleichung um fertige Häuser hätte neben frei gesetzten Bauten gegraben (entfernt). `CityGameTests.theRest` prüft Markt, Münze,
  Übungsplatz, Palast, Speicher und Arena in einer echten eigenen Stadt. Bilder an Finn: Straßennetz, Entwurf der Weltkarte.
  Merken: Der erste Lauf neuer Welten im Testclient dauert acht Minuten. `roads <name>` schreibt das Netz, `tools/draw_roads.py` malt es.
- **28.12. 21:15 – Paket 0.9.2 an Finn geschickt**, ersetzt 0.9.1 (neue Welt, Start geprüft) → Feedback _offen_.
- **28.12. abends – Paket 0.9.1 an Finn geschickt**, wie installiert getestet (neue Welt, Rom und Ostia gebaut, Hafenmenü über die Glocke) → Feedback _offen_.
- **28.12. – Paket 0.9.0 an Finn geschickt**, wie installiert getestet → Feedback _offen_.
- **27.12. – Paket 0.8.1 an Finn geschickt** (bepflanzte Bauplätze, Shader und Purescale zum Vergleichen, beide anfangs aus), wie installiert getestet → Feedback _offen_.
- **27.12. – Paket 0.8.0 an Finn geschickt**, wie installiert getestet → Feedback _offen_.
- **26.12. – Paket 0.7.0 an Finn geschickt**, er testet heute das ganze Modpack (`PROBESPIEL.md`) → Feedback _offen_.
- **26.12. – Leibwächter mit Geschichte** (Finn 25.12. 23:36/23:38, `systeme/leibwache.md`). Bild an Finn → Feedback _offen_.
- **25.12. nachts – Gladiatorenschule und eigene Spuren** (`systeme/gladiatorenschule.md`, `systeme/spuren.md`). Menüs, Hof, Kämpfe, Denkmäler, Bogen, Trophäen und dritter Leibwächter im Client angesehen. Bild an Finn → Feedback _offen_.
- **25.12. nachts – Bürgerkrieg und Kaiserzeit** (`systeme/buergerkrieg.md`). Feldschlacht, Kampf auf dem Forum, Menüs, Usurpator und Verschwörer im Client angesehen. Bild an Finn → Feedback _offen_.
  Merken: Neue Menüs auf Pergament erben von `client/ParchmentScreen`. `civil …` in der Konsole springt an jede Stelle des Kriegs. GameTests mit Testspielern brauchen `CivilService.observer`, sonst hält der Sekundentakt sie für abwesend.
- **25.12. abends – Provinzen regieren** (`systeme/provinzen.md`), Menü und Bauten im Client angesehen. Dabei gefunden und behoben: Dörfer, Weltwunder und Häuser, deren Bau beim Verlassen der Welt lief, blieben für immer halb fertig
  (`systeme/siedlungen.md`, „Wenn die Welt mitten im Bau verlassen wird“). Bild an Finn → Feedback _offen_.
  Merken: Neue Bauvorhaben über die `PlacementQueue` brauchen einen gespeicherten Merker, sonst fehlt nach einem Neustart die Hälfte.
- **25.12. abends – Schenke, Thermen, Tempel, Bibliothek und Fachleute** (`systeme/orte.md`, `systeme/fachleute.md`). Menüs im Client angesehen, Bild an Finn → Feedback _offen_.
  Merken: Der Testclient hat alte Welten bisher manchmal **doppelt** geöffnet (zwei Server in einer Welt). Daher kamen beschädigte Chunks und die Abstürze „Exception ticking world“ in Testläufen, nicht vom Mod. Behoben in
  `ClientAutotest.onScreenInit`.
- **25.12. abends – Handelshaus, Schreibstube, Reisewagen** (`systeme/handelshaus.md`, `haus-in-rom.md`, `reisewagen.md`). Alles im Client angesehen. Hängen beim Verlassen der Welt behoben (ADR-0012, Nachtrag).
  Merken: `trade city <x> <z>` gründet eine Teststadt mit vollem Speicher, `travel …` fährt. Den Testclient immer mit `quit` beenden: Abgeschossene Clients hinterlassen beschädigte Chunks in der Testwelt.
  Teleport in unberührtes Land dauert im Testclient bis zu 30 Sekunden (Grafik und Weltbau teilen sich zwei Kerne), das ist kein Fehler des Mods.
- **25.12. nachmittags – Finn 13:35: Musik passend zu jeder Nation, nur in Dörfern und Städten** (`systeme/musik.md`, `tools/music/`). Zwanzig Stücke, komponiert und berechnet. Hier gibt es keine Lautsprecher: geprüft sind
  Stimmung (alle Instrumente auf 3 Cent genau), Lautheit, Frequenzbild, Reibungen und der mitgeschnittene Ton des laufenden Spiels, nicht der Höreindruck. Hörprobe an Finn: `Hoerprobe_Musik_der_Voelker.mp3` → Feedback _offen_.
- **25.12. nachmittags – Finn 09:25, 10:54 und 11:01: „Rom lebt“ und Rom schöner** (`systeme/rom-lebt.md`, `systeme/roemer.md`, `systeme/ereignisse.md`, `systeme/stadtleben.md` „Streifen“). Alles im Client angesehen:
  Senatssitzung, Triumphzug über die neue Prachtstraße, Spiele, Rennen, Markttag, Streifen, Menüs. Bild an Finn: `Triumphzug_durch_Rom.jpg` → Feedback _offen_.
  Merken: Der Testclient braucht einen Spieler in der Nähe, damit Rom gebaut wird (`cmd tp @s 1191 150 3940`, dann `city capital roman 0 0 city`; die Autotest-Welt hat immer denselben Startwert).
- **25.12. vormittags – Haus auf dem Palatin und Einstellungsseite** (`systeme/haus-in-rom.md`, `SettingsScreen` Seite 2). Im Client gebaut, vergoldet, umgebaut und innen wie außen angesehen. Bild an Finn:
  `Haus_in_Rom.jpg` → Feedback _offen_. Konsole: `domus`, `domus build <Platz> <Teil>`, `domus pick <Platz> [Teil]`, `domus free 1`, Kamera `incam area_domus x y z tx ty tz`.
- **25.12. morgens – Finn 03:06 „Mach das gerne so“:** Rom als Stadt nahe am Start (`systeme/rom.md`), Senat mit Ansehen, Aufträgen, Ämtern, Abstimmungen und Rubikon (`systeme/senat.md`). Alle 156 GameTests grün,
  im Client angesehen. Bilder an Finn: `Rom_neue_Bauten.jpg`, `Rom_steht.jpg` → Feedback _offen_.
- **25.12. nachts – Finn 23:52 „gerne alles nacheinander“:** Punkte 1 bis 8 der Übersicht erledigt: Häfen, Dörfer im Wald und am Hang, Werkstätten für Karthager, Illyrer und Ägypter, römische Hütten,
  Tagessold, Legendenausrüstung, Phalanx der KI, Schützen auf „Halten“. Alle 152 GameTests grün. Punkt 9 (Belagerungen) zurückgestellt.
- **24.12. nachts – Finn 21:57 „Prätorianer nicht erst ganz am Ende“:** Alle römischen Truppen und beide Leibwächter eine Stadtstufe früher, Prätorianer ab Municipium (`balance.md`). Dazu Häfen am Meer
  und die Höhenschätzung berichtigt (`hauptstaedte.md`, `strassen.md`), kein zweites Dorf mehr auf demselben Platz, wenn eines per Befehl gegründet wurde (`SettlementSpawner.found`).
- **24.12. spätabends – Finn 17:45, 17:57, 21:14:** Ihm gefallen die neuen griechischen Bauten besser, deshalb Dörfer und Rhodos ganz umgestellt (`peoples_graecia_homes.py`, `peoples_graecia_town.py`,
  `siedlungen.md` „Bauten der Griechen“), Gebäude in Rasterstädten gleichmäßiger verteilt (`GridPlanner`). Bilder an Finn: je Volk `<Volk>_Hauptstadt.jpg` und `<Volk>_Dorf.jpg`, dazu
  `Rom_Hauptstadt.jpg` → Feedback _offen_. Übersicht aller Inhalte als Dokument → Feedback _offen_.
- **24.12. abends – Finn 15:53:** Reiche von Anfang an grob auf der Karte (`RealmMap`, `JourneyMapRealms`, `hauptstaedte.md`), Bild an Finn: `Reiche_auf_der_Karte.jpg` → Feedback _offen_.
  Acht griechische Beispielbauten (`peoples_graecia.py`), im Client von außen und innen angesehen. Bilder an Finn: `Wohnhaus_Stufe_1.jpg`, `Wohnhaus_Stufe_3.jpg`, `Villa.jpg`, `Tempel.jpg`,
  `Schmiede.jpg`, `Baeckerei.jpg`, `Bibliothek.jpg`, `Rathaus.jpg`.
- **24.12. nachmittags – Finn 11:53 und 11:58:** Rom ein gutes Stück stärker (`balance.md`), Reiche rund um die Hauptstädte (`Realms`, `hauptstaedte.md`), Spieler, Leibwache und Wirtschaft
  nachgemessen, Werkstatt im Staatsspeicher (`Workshop`, `rohstoffe.md`), Kupfer-Engpass behoben, alle Legenden mit eigenem Aussehen (`tools/legends.py`, `client/legend/`).
  Bild an Finn: `Legenden_neu.jpg` → Feedback _offen_. Reiche auf der Karte: Finn sagt ja (15:53), erledigt am Abend.
- **24.12. vormittags:** Dorfplätze werden verglichen statt ausgelost (`SiteScout`), schwarze Flecken weg (`LightCare`), eigene Arbeitsfäden für die Platzsuche (`core/Surveyor`),
  Hängen beim Beenden begrenzt (`ChunkMapMixin`, ADR-0012, der einzige eigene Mixin), Ausbruch des Keils meidet Hindernisse (`FormationMind.retreat`). Phalanx von vorn 38 %
  Schutz, Elefant 260 Leben/Rüssel 21, danach Griechen und Karthager neu gemessen (`balance.md`). Schwach bleibt Rom auf Stufe 5 in großen Schlachten gegen Germanen und Karthager.
- **24.12. nachts – Finn 01:03 „Features optimieren, alle Gebäude nochmal verbessern, danach Balance“:**
  **Feldherr für KI-Heere** (`taktiken.md`, `FieldCommand`/`FieldPlan`, Punkt 9 der Liste), **Dörfer entstehen außer Sicht** (`SettlementSpawner.REACH`), Vorderseiten der
  Bauten schauen zum Weg (`Blueprint.FRONT_SOUTH`), **Höfe und Obergeschosse** aller Völkerbauten (`tools/roma/yards.py`, läuft beim Erzeugen der Baupläne von selbst mit),
  Begrünung in der eigenen Stadt (`YardPlants`), Standbilder beim Laubräumen behoben. **Balance neu, jetzt auch in großen Schlachten** (`balance.md`). Bilder an Finn: Höfe, Schlacht
  → Feedback _offen_.
- **23.12. abends – Hauptstädte und Weltwunder aller acht Völker** (`hauptstaedte.md`, `tools/roma/capital_*.py`), Häfen nur noch am Meer (Finn 21:22), `TreeFeller` schont Holzbauten,
  alle Gebäude aller Völker geprüft (`check_ways.py`, `check_holes.py`, Übersichten außen/innen), sechs schlichte Bauten neu (skythischer Kurgan, Gerberei, Wagen, Steinkrieger;
  dakischer Obstgarten, Steinsonne). Balance neu gemessen (`balance.md`). Bilder an Finn: `Rhodos_*.png`, `Karthago_Hafen_am_Meer.png` → Feedback _offen_.
  Offene Frage an Finn (22:00): Sollen die Reiche von Anfang an grob auf der Karte stehen? Bisher erfährt man vom Ort der Hauptstadt im ersten Dorf des Volks.
- **23.12. tagsüber/abends – Zierplätze, lebendige Stadt, Volksmodelle, Erholung, Keil und Gruppen, Karthager, Ägypter, Kriegselefanten** (alles gepusht), dann:
  **Stall** mit Pferderassen und Reitelefant (`gefolge.md`), **Memphis** als erste Hauptstadt mit Pharao und Pyramide (`hauptstaedte.md`), **Palatium** (`palast.md`),
  **Ausbau von selbst** und Abtragen alter Ruinen (`stadtplaner.md`), Ruckler beim Erkunden behoben (`core/Chunks`: nie auf Gelände warten, das noch entsteht).
  Bilder an Finn: `Rom_von_oben.jpg`, `Rom_Nordwest.jpg`, `Palast_aussen.jpg`, `Palast_innen.jpg`, `Memphis_Zwischenstand.jpg` → Feedback _offen_.
- **23.12. nachts/morgens – Stadtplaner, Hilfstruppen, Gladiatorenkämpfe, alte Gräber mit Legenden, Großwildjagd, Gefangene, Späher** (Punkte 2 bis 6). Im Client gezeigt: Ein Baumeister
  baut nach dem Plan eine Hütte fertig und beginnt von selbst das nächste Haus. Alle 101 GameTests grün. Bilder an Finn: `Stadtplaner.jpg`, `Hilfstruppen.jpg`,
  `Gladiatorenkaempfe.jpg`, `Alte-Graeber.jpg`, `Jagd-Gefangene-Spaeher.jpg` → Feedback _offen_.
- **22./23.12. nachts – Übungsplatz, sechs Rohstoffgebäude, Staatsspeicher, günstigere Prachtbauten, Marktplatz, Kriegsbeute.** Bilder an Finn:
  `Uebungsplatz.jpg`, `Rohstoffgebaeude.jpg`, `Marktplatz.jpg` → Feedback _offen_.
- **22.12. abends – Finns Liste von 19:48–19:54:** Fähigkeiten erweitert, Leibwächter, eigenes Pferd, Veteranen, eigener Marmor, Tempo und
  Einstellungsmenü.
- **22.12. nachmittags – eigene Bauten der Germanen** (`tools/roma/peoples_germania.py`), Terrassenmauern bei den Griechen, Leuchter in
  allen Völkerbauten repariert, Einheitenübersicht `docs/systeme/einheiten.md`. Bilder an Finn: `Germanen-Bauten.jpg` → Feedback _offen_.
- **22.12. vormittags – Finns neue Wünsche** (Römerbauten, Balance, Fähigkeiten, Münzschmiede, sichere Dörfer), siehe unten.
- **22.12. morgens – Gesamt-Balance** (Punkt 5 der Liste), `docs/systeme/balance.md`. KI-Welt gemessen, Spielerseite gerechnet.
- **22.12. morgens – KI-Feldzüge** (Punkt 4 der Liste) fertig, `docs/systeme/feldzug.md`. Bild an Finn: `KI-Feldzuege.png`.
- **22.12. nachts – Reiter-KI** (Punkt 3 der Liste) fertig, `docs/systeme/reiterei.md`. Bild an Finn: `Reiter-KI.png`.
- **22.12. nachts – Bauten der neuen Völker** (Punkt 2 der Liste) fertig, `docs/systeme/siedlungen.md` (Abschnitt „Bauten
  der drei neuen Völker“). Bild an Finn: `Neue-Voelker-Bauten.png` → Feedback _offen_.
- **22.12. nachts – Taktiken** (Punkt 1 der Liste) fertig, dazu bemalte Schilde. `docs/systeme/taktiken.md`.
- **22.12. nachts – Straßen/Tore** (Finn 23:35 „ob unsere Wege zu den Dörfern funktionieren und ob in den Stadtmauern
  auch Tore entstehen“): beides war kaputt und ist repariert, siehe `docs/systeme/siedlungen.md` (Abschnitt Tore) und
  `strassen.md`.
- **21.12. nachts – drei neue Völker** (Thraker/Daker, Skythen, Illyrer) mit eigenen Bauplänen (`tools/roma/peoples.py`,
  danach `python3 tools/roma/peoples.py`), Einheiten, Biomen, Ringmauern. Im Client geprüft (Autotest
  `-Pscene=settlement -Pculture=thracian|scythian|illyrian -Ptier=3`).

## Für die nächste Session – Reihenfolge von Finn (22.12. 22:58/23:05, 23.12. 00:03)
**Arbeitsweise:** eigenständig bis zum Limit weitermachen, selbst testen, nach jedem fertigen Feature eine kurze Zusammenfassung auf Deutsch mit Bild
schicken, committen und direkt nach `main` pushen. Finn liest am Handy: kurz, Ergebnis zuerst. Er möchte, dass Claude selbst entscheidet, wann ein neuer
Chat sinnvoll ist, und ihm dann den genauen Text zum Einfügen gibt.
**Maßstab:** Spielspaß vor Realismus, nichts darf ein Grind sein (`balance.md`, Tempo). Krieg soll wirklich reich machen (`balance.md`, Wirtschaft).
Neues, das Zeit oder Geld kostet, immer daran messen. Balance der Soldaten bleibt (Römer am stärksten).

1. ✅ Übungsplatz (`uebungsplatz.md`), ✅ Rohstoffgebäude + Staatsspeicher (`rohstoffe.md`), ✅ Marktplatz + Kriegsbeute (`markt.md`)
2. ✅ **Stadtplaner für die eigene Stadt** (`stadtplaner.md`, ADR-0010). Straßen zu anderen Dörfern gehen durch unsere Tore, im Bauwerkzeug stehen nur noch
   Roma und Byzantine (Finn 23.12.: byzantinische gern mitnutzen), neue Gebäude kommen über `city_plan/*.json` dazu.
3. ✅ **Hilfstruppen** (`hilfstruppen.md`)
4. ✅ **Gladiatorenkämpfe** (`arena.md`)
5. ✅ **Legendäre Waffen und Rüstungen** in **alten Gräbern und Ruinen** (`graeber.md`)
6. ✅ **Großwildjagd** (`jagd.md`), **Gefangene** (`gefangene.md`), **Späher** (`spaeher.md`)
7. ✅ **Karthager und Ägypter, Kriegselefanten** (`siedlungen.md`, `kriegselefanten.md`)
8. **Neue Reihenfolge von Finn (23.12. nachmittags/abends):**
   a. ✅ **Balance** aller Völker (`balance.md`). Messen: `RR_ARGS="-PtacticsBalance=army3+roman -PbalanceRuns=8" tools/gametests.sh TacticsBalanceTests`; 4 Kämpfe je Paar schwanken um ±2 Mann.
   b. ✅ **Hauptstädte der übrigen Völker** (`hauptstaedte.md`)
   c. ✅ **Alle Gebäude jeder Nation geprüft**
9. ✅ **Feldherren-KI** (Linie, Reserve, Flanke) und **große Schlachten**: 200 Mann kosten 7–15 ms je Tick, es musste nichts beschleunigt werden (`taktiken.md`)
10. **Damit ist Finns Liste abgearbeitet.** Als Nächstes sein Probespiel und was er daraus wünscht. Reiche von Anfang an grob auf der Karte: ✅ (24.12.).

**Nicht bauen:** berühmte Gegner (nur Idee) und was Finn in `IDEEN.md` nicht gewählt hat.

**Offene Punkte:**
- Finns Probespiel steht aus: Stundenangaben und Preise sind gerechnet, nicht erspielt.
- Werkstatt: ein vollständiger Bau vom ersten Stein bis zum Dach nur mit ihr ist noch nicht zu Ende beobachtet.
- Ein Baumeister hat nach dem Stadtplan eine Hütte fertig gebaut (Client, Material im Test gestellt); eine ganze Stadt hat noch niemand erspielt.
- Eigene römische Hütten (statt der byzantinischen) nach und nach bauen, dann über `city_plan/*.json` eintragen.
- Mauern, die von Hand oder vor dem 22.12. gebaut wurden, kennt der Spawnschutz nicht (dort gilt die Hülle um die Gebäude).

**Technik, die Zeit spart:**
- Große Schlachten messen: `RR_ARGS="-PgreatBalance=3 -PbalanceRuns=4 [-PgreatFoes=greek,gallic] [-PgreatTactics=none|rome|foe]" tools/gametests.sh BattleLoadTests` → `[Great]` mit
  Überlebenden und Schaden je Einheitentyp. Im Client: `scene great gallic`.
- Baupläne der Völker nur über `tools/roma/peoples*.py` ändern: Danach laufen die Höfe automatisch darüber. `render_scene.py` zeichnet jetzt auch Pflanzen.
- Bauplan ansehen ohne Spiel: `tools/render_scene.py`; Wege und Löcher: `tools/roma/check_ways.py`, `check_holes.py`. Stadtplan ohne Spiel: `CityBench`.
- Konsole: `city capital egyptian 0 0` (Memphis an seinem natürlichen Platz), `citycam … w` (Kamera am Weltwunder), `incam <Bauplan>[#n] x y z tx ty tz` (Kamera in
  Bauplan-Koordinaten), `city fill 5 5` nach `busy`. Bauarbeiten laufen nur, wenn der Spieler in der Nähe ist: vorher `cmd tp @s x y z`.
- Bauten fotografieren: Konsole `gallery greece/house3` (auch `minecolonies/ancientathens/fundamentals/residence3`), dann `bcam 0 x y z tx ty tz` (Kamera in Bauplan-Koordinaten des ersten Gebäudes),
  `fov 50`, `clouds off`, `ready 8`, `shot name`. Geänderte Baupläne vorher nach `build/resources/main/blueprints/rebuildrome/…` kopieren, dann ohne Neustart erneut `gallery`. Große Karte: `bigmap 3`.
- Bestehende Testwelt wieder öffnen: `-Pworld=<Ordner in run/saves>` (Warnung wird von selbst bestätigt), Speicher `-Pheap=4200m`. Konsole `save` vor dem Beenden, `city pick <x> <z>` wählt eine schon
  gebaute Hauptstadt für `citycam`, `village <volk> <stufe> 0 0` baut unter dem Spieler. Sichtweite `far` höchstens 15, nach ein bis zwei Hauptstädten neu starten: Sonst geht der Speicher aus.
- Protokoll `Building took N ms in one tick` zeigt Bauschritte, die das Spiel anhalten.
- Langer Client-Lauf in Bergen mit vielen neuen Gegenden: nach etwa 25 Minuten ging der Speicher aus. Lieber zwei kurze Läufe.
- Mehrere Messungen hintereinander: nie zwei Testserver zugleich, der Speicher reicht nicht. Gradle im Arbeitsordner dann mit `--no-daemon`.
- Zwei Kerne, 8 GB: Client und GameTests nie gleichzeitig, vor dem Client `./gradlew --stop`. Alle GameTests dauern etwa 4 Minuten (immer in frischer Welt); eine einzelne
  Klasse läuft mit `tools/gametests.sh KlassenName` (in einer Kopie, Ergebnis in `/tmp/gametests.log`).
- Client-Konsole: `tools/autotest.sh -Pscene=console`, Befehle an `run/autotest.cmd` anhängen, Start dauert 4–6 Minuten (`taktiken.md`). `cam` nimmt x y z, `vcam` dagegen
  „vor, rechts, hoch“ (vor = weg vom Gebäude, zum Betrachter).
- Konsole für die neuen Systeme: `city plan|accept|report|menu …`, `citycam`, `auxilia menu|men`, `tab <n>`, `arena build|menu|do …`, `arenacam`,
  `tomb build <art>`, `tombcam`. `city accept` stellt den Baumeistern ihr Material. Ein Spieler hat höchstens eine Kolonie: `city accept` immer vor
  `arena build` oder `auxilia`.
- `tools/gametests.sh` beendet den Server jetzt selbst, wenn eine Mod ihn nach dem letzten Test festhält.
- Zweikämpfe eines echten Spielers testet `PlayerBalanceTests.Duelist` (kämpft mit Schwert und Schild, ist im Gegensatz zum FakePlayer verwundbar).
- Neue Kolonien im Test haben Stadtstufe −1, FakePlayer sind nicht in der Spielerliste und können nicht reiten.
- Villager Recruits nicht dekompilieren (ARR): nur `javap -public` und Tests im Spiel.
- Germanen-Symbole: keine, die an extremistische erinnern (keine Runen, keine geflügelte Irminsul, kein Schwarz-Weiß-Rot).

- **21.12. spät – Militär Teil 2:** Loot-Verteilung, mildes Konter-System, Elite-Fähigkeiten + Pilum, Reiter sitzen
  sofort auf (`Garrison.mount`), Kriegspferde 36 HP, Autotest `-Pscene=battle`. Finn hat **alle drei neuen Völker**
  gewählt (Thraker/Daker, Skythen, Illyrer) – nächste Aufgabe, siehe `docs/systeme/militaer.md`.
- **21.12. nachmittags (Finn: „mach weiter, wie du meinst“):** Nachbesserungen (Ansehen → Stadtstufen, Pilaster an
  Schrägfassaden, Gras-Erhalt per `blocksubstitution`, Supplementaries-Deko in alten Bauten, Small-Ships-Fehler geprüft
  = harmlos). Features: **JourneyMap-Wegpunkte** (`map/`, `integration/journeymap/`), **Chronik-Buch**
  (`chronicle/`), **Ämter/Titel** (`empire/OfficeService`, Stadtstufen-JSON `office`/`office_bonuses`),
  **Räuberlager** (`bandits/`), **Überfälle + KI-Eroberungen** (`military/raid/`), **Karawanen** (`trade/caravan/`,
  abstrakt unterwegs, echt erst in Spielernähe) und **Aufträge** (`quest/`). Bilder an Finn: JourneyMap-Wegpunkte,
  Chronik-Buch, Raeuberlager, Karawane, Roemerstrasse.
- **21.12. abends:** Römerstraßen (`road/`): KI-Netz + Spieler-Straßen, Planung im Hintergrund (Noise-Router-Schätzhöhen),
  Legen in 32er-Abschnitten mit echten Höhen. Tipp: `-ProadDebug` loggt jeden gelegten Abschnitt.
  Danach auf Finns Wunsch: Serpentinen, Laternen, große Wegweiser-Tafeln (Text-Display), Baumkronen weg.
- **M10 Schritte 3–14 (0.6.0):** Alle von Finn gewählten Prachtbauten im Roma-Paket, jeweils im echten Client geprüft
  und nachgebessert: Triumphbogen, Aquädukt (+ Wasserschloss), Brücke (+ Rampe), Markthalle, Villa rustica,
  Limes-Turm, Palisade, Kastell, Theater, Amphitheater, Circus, Pantheon, Leuchtturm, Kaimauer, Hafenspeicher, Kran.
  Bilder an Finn: Triumphbogen, Aquaedukt, Bruecke, Markthalle, Villa-Rustica, Kastell-und-Limes, Theater,
  Amphitheater, Circus, Pantheon, Leuchtturm-und-Hafen. **Vorteile-System** (`monument/`, Doku
  `docs/systeme/prachtbauten.md`): fertige Roma-Bauten erkannt über Bauaufträge + Blockzählung, Vorteile auf Legion,
  Werbegeld, Händlerpreise, Rationen, Ruf, Ansehen. Paket `build/pack/RebuildRome-0.6.0.mrpack` mit allen neuen Mods.
- **M10 Prachtbauten – Schritt 1+2:** Wunsch-Mods im Paket (siehe CHANGELOG). **Römisches Mauerset** im Roma-Paket
  (`tools/roma/walls.py`): `walls/murus` (8 lang, Mauerachse = Anker, Arkaden innen, Zinnen außen), `murus_scalae`
  (Treppe innen), `turris` (11×11, Wehrgang läuft durch, Wachstube, flaches Ziegeldach), `turris_angularis` (Mauern von
  W und N), `porta` (Porta-Appia-Vorbild: halbrunde Türme, 5 breiter Torbogen, Fallgitter, Galerie, Weihetafel).
  Alle Teile haben dieselbe Mauerachse: in einer Reihe auf gleicher Höhe gesetzt schließen sie nahtlos an. Vorschau aller
  Teile zusammen: `rebuildrome/dev/walls_preview` (nur für die Galerie). Bild an Finn: `Roemische-Stadtmauer.png`.
  Supplementaries-Blöcke darin: Steinfliesen, Wandleuchter, Säcke, Urne.
- Client-Autotest: Galerie wartet auf geladene Chunks, Abstand nach Bauplangröße, „preview“-Baupläne auch von innen.
- **M7 Teil 1 (0.5.0):** Gallier = MineColonies-Stil `caledonia`, Germanen = `nordic`. Neuer `OrganicPlanner`: Dorfplatz
  (15×15 bzw. 13×13), vier gerade Hauptwege N/O/S/W (damit Tore/Wachen wie bei Rasterstädten funktionieren), Häuser in
  Ringen mit Tür zur Mitte + Trampelpfad, Germanen mit mehr Abstand (Gehöfte). Gallier: Palisade aus Fichtenstämmen
  mit Toren an den Hauptwegen. Dorfplatz wird im SettlementState gespeichert. Garnison-Reiterrunden beginnen am
  Platzrand (vorher standen Reiter auf dem Laternenmast in der Mitte).
- **M6 Teil 1 (0.4.0):** Ruf −100…100 je Fraktionspaar, Status Krieg/feindselig/neutral/Handel/Bündnis, gekoppelt an
  Recruits (Krieg = ENEMY, Bündnis = ALLY). Eigene Spieler-Fraktion „Imperium <Name>“ (oder vorhandene Recruits-Fraktion).
  Aktionen im Reiter „Reiche“: Geschenk (10 D, +8, 3/Tag), Handelsvertrag (≥25), Bündnis (≥60), Krieg (−60, gleiche Kultur
  −15), Frieden anbieten (≥−40) / kaufen (20 D × Stufe). Händler (NoAI-Wanderhändler) auf jeder Agora, Waren aus
  `market_sell`/`market_buy` der Kultur, Preise nach Status, Handel +1 Ruf (max 10/Tag). Eroberung: Krieg + Garnison tot
  + Spieler auf der Agora → Provinz (Garnison neu, in Spielerfraktion), Tribut 3 D × Stufe pro Tag. KI-Kriege täglich
  (WarRules), Plünderung, Frieden; feindselige KI erklärt dem Spieler Krieg. Chronik in Reiter + Chat.
- Ideen-Sammlung für Bauwerke/Features/Mods: `docs/IDEEN.md` (Finn wählt aus).
- M4 Teil 1: Stadtstufen (JSON-Leiter, Auswertung alle 10 s, Aufstiegs-Titel), Denar, Rekrutierungstafel + Menü
  (Rom-Optik, Einheiten mit Helm/Waffe, Kosten grün/rot, gesperrte Knöpfe nennen die Bedingung), Bezahlung aus dem
  MineColonies-Lager + Inventar, Recruits-`hire()` macht den Soldaten zum eigenen, Armeelimit je Stufe. Version 0.2.0.
- M0: Recherche, ADRs, Doku, Gradle-Gerüst, Kulturen, TerrainFitter.
- Probespiel-Vorbereitung: Client-Autotest mit echten Screenshots (fand Erdwand an der Agora und schwebendes Laub → behoben:
  Stützmauern, Landmarken auf Agora-Höhe, Laub-Aufräumen), Vanilla-Dörfer aus, `.mrpack`-Builder, Anleitung.
- M3 (Teil 2): Persistenz, Gründung mit Name/Fraktion/Garnison (Antique-Legacy-Ausrüstung), Laufzeit-Weltgenerierung
  mit Biom-Kulturwahl, Debug-Befehl, Nature's Spirit + Tectonic (Profil) integriert, Weltgen-Vorschau.
- M3 (Teil 1): Bauplan-Pools, GridPlanner (Agora, Straßenraster, Parzellen, Füller), SettlementBuilder; komplettes
  griechisches Dorf auf Hügeln gebaut und gerendert.
- M2: PlacementQueue, schrittweises Platzieren, Terrain-Pass für Spieler-Gebäude (MineColonies-Bauevent), Stilpfade.
- M1 komplett von der KI selbst getestet: kopfloser GameTest-Server mit MineColonies + Recruits + Byzantine,
  Recruits-KI-Fraktionen (Krieg/Bündnis bewiesen), TerrainSampler/Applier, eigener Blueprint-Leser/-Platzierer,
  SceneExporter + `tools/render_scene.py` (Bilder von Szenen und Bauplänen).

## Nächste Aufgaben, in dieser Reihenfolge
1. ✅ Probespiel-Paket 0.1.0 + `docs/PROBESPIEL.md` – **warten auf Finns Feedback**, dann Fehler zuerst beheben.
2. ✅ Eingänge zeigen zur Straße/Agora (Tür im Bauplan je Ausbaustufe, Planer + `SettlementBuilder.orient`).
3. ✅ Garnison: Torwachen paarweise an den Straßenenden, Bogenschützen an den Agora-Ecken, Plänkler laufen um die Agora,
   Reiter (ab Stufe 3) patrouillieren beritten die Hauptstraßen. Dienst steht in den Entity-Daten (`military/Duty`).
   Recruits ohne Besitzer: Follow-State 2 + HoldPos (per GameTest ermittelt, Recruits nicht dekompiliert – ARR).
4. ✅ Vanilla-Dörfer/Außenposten abgeschaltet.
5. ✅ Mindestabstand KI-Siedlung ↔ Spieler-Kolonie (`settlements.minColonyDistance`, Standard 300).
6. 🟡 **M4: Stadtstufen & Armee-Brücke** – Teil 1 fertig (siehe oben). Rest von M4:
   - Stadtstufen-Belohnungen über das Armeelimit hinaus (z. B. Handelsrouten-Slots, Diplomatie-Aktionen – mit M6).
   - ✅ Armee-Übersicht im Reiter „Legion“ + Befehle Antreten / Mir folgen / Stillgestanden.
   - ✅ Recruits-Sold geprüft (standardmäßig aus); Upkeep-Kisten gehen nicht mit dem Warenhaus → eigene Annona
     (Rationen aus dem Lager alle 5 min, Meldung bei leerem Lager).
   - Offen: optional eigener Sold in Denaren aus dem Lager (mit Handel/M6 sinnvoll).
7. 🟡 **M5: Wachstum & Roma-Stil** – Teil 1 ✅ Wachstum (Ringe von innen nach außen, Wohlstand pro Ingame-Tag,
   Ausbau wenn Spieler nah, Straßen neu angeglichen, Garnison aufgefüllt, `/rebuildrome settlement grow`).
   Rest von M5:
   - Bestehende Gebäude auf höhere Ausbaustufen umbauen (Abriss im Bauplan-Volumen + neue Stufe).
   - ✅ Umbau bestehender Gebäude beim Wachstum (Fundamenthöhe je Parzelle gespeichert, Abtragen + neue Stufe).
   - 🟡 **Eigener römischer Stil = Prachtbauten** (Finn 20.12.: „schöner und detaillierter, als Stil für Prachtbauten“).
     v2: Detail-Bibliothek `tools/roma/details.py` (Gesimse, Pilaster, Fenster mit Sturz/Bank/Läden, Markisen,
     Säulen mit Basis/Kapitell, Giebel mit Relief + Akroterion, Brunnen ohne Überlauf, Kuppel), Randstreifen für
     Überstände; Ringhallentempel, Forum (Portiken, Ehrensäule, Brunnen, Statuensockel), Basilika (Apsis,
     Lichtgaden, Vorhalle), Thermen (Palaestra, Kalt-/Warmbad, Kuppel), Domus 1–5 (tiefer, größerer Säulengarten),
     Insula 1–5. Structurize erkennt das Paket „Roma“ (GameTest `roma_pack_readable_by_structurize`).
     Nächste Ideen: Triumphbogen, Theater/Amphitheater, Aquädukt-Stücke, Stadttor; Prachtbauten an Stadtstufen koppeln.
     Erster Entwurf (alt): Generator `tools/roma/gen_roma.py` → Structurize-Baupläne in
     `src/main/resources/blueprints/rebuildrome/roma/` (Domus 1–5 mit Atrium/Impluvium/Peristyl, Insula 1–5 aus Ziegeln
     mit Läden + Loggia, Tempel auf Podium). Galerie im echten Client: `tools/autotest.sh -Pscene=gallery`.
     **Wartet auf Finns Urteil** (Bilder `Roma-Stil-Entwurf.png`, `Roma-Ausbaustufen.png`). Noch nicht im Spiel verwendet.
     Danach: Forum/Basilika, Thermen; Einsatz klären (Deko-Paket für Finns Baumeister und/oder KI).
   - Regelmäßiger Garnison-Nachschub (auch ohne Wachstum).

8. 🟡 **M6 Diplomatie/Handel/Krieg** – Teil 1 ✅. Rest: KI-Eroberungen (Besitzwechsel inkl. Garnison), echte Überfälle
   feindlicher Reiche auf die Kolonie (Recruits-Trupps marschieren), Karawanen, Sold in Denaren, Kriegsdauer speichern.
9. 🟡 M7 Barbaren – Teil 1 ✅ (Siedlungen). Rest: eigene Barbaren-Einheiten/Loot, Banditenlager, Überfälle auf die
   Kolonie; prüfen ob Caledonia „gallisch“ genug wirkt (Finn fragen), sonst eigene Gallier-Baupläne generieren.
10. 🟡 **M10 Prachtbauten & Boni**: Schritte 1–14 ✅. Schritt 15 = Features, Reihenfolge mit Finn (21.12.) abgestimmt:
    ✅ Karte, ✅ Chronik-Buch, ✅ Ämter, ✅ Räuberlager → ✅ Überfälle + KI-Eroberungen → ✅ Karawanen + Aufträge →
    ✅ Römerstraßen (eigenes Netz, `docs/systeme/strassen.md`; RoadWeaver verworfen) → ✅ Aquila/Feldlager/Triumphzug
    (`docs/systeme/feldzug.md`) → große Militär-Überarbeitung: Teil 1 ✅ (Ausrüstung, Varianten, Offiziere, Elite, Pferderüstung) → Teil 2 ✅ (Loot,
    Konter, Elite-Fähigkeiten, Pilum) → **als Nächstes: drei neue Völker (Thraker/Daker, Skythen, Illyrer), dann Taktiken** (`docs/systeme/militaer.md`), Aquila/Feldlager/Triumphzug, Soldatenkonzept
    (`docs/systeme/militaer.md`), Belagerungen, danach M8 Feinschliff. Restliche Ideen aus `docs/IDEEN.md`
    (Ämter/Titel, Römerstraßen mit Via Romana, Aquila, Karawanen, Aufträge, Banditen, Überfälle, Karten-Wegpunkte für
    JourneyMap, Chronik-Buch, Triumphzug, Feldlager) – jeweils einzeln und gründlich. Außerdem: Finns Urteil zu den
    Bauten abwarten; Ansehen an Stadtstufen koppeln (z. B. Caput Imperii braucht Ansehen); Supplementaries-Deko in
    älteren Roma-Bauten (Domus/Insula/Forum) nachrüsten; Theater-Schrägfassaden noch schlicht.
    Offen beim Mauerset: Luftzellen in Schicht 0 räumen das Gras weg (Erde sichtbar) – mit Structurize-Platzhalter
    (`structurize:blocksubstitution`) füllen, wenn der eigene Platzierer das unterstützt.

## Was Finn sich ansehen soll (nur Optik/Spielen)
- `Screenshot-Reiche.png` (Reiter „Reiche“) und `docs/IDEEN.md` → Auswahl der nächsten Bauwerke/Features/Mods _offen_
- Rekrutierungsmenü (`Screenshot-Rekrutierung.png` im Chat) und Tafel in der Welt → Feedback _offen_
- ✅ Byzantine-Galerie: gefällt Finn (20.12.2026).
- ✅ Ancient Athens für die Griechen: gefällt Finn.
- ✅ Erstes griechisches Dorf: Größe passt für ein Dorf (Finn, 20.12.).
- `Tectonic-Vergleich.png` (im Chat geschickt): Standard vs. Rebuild-Rome-Profil → Feedback _offen_
- **Probespiel 0.1.0** (`RebuildRome-0.1.0.mrpack`, Anleitung `docs/PROBESPIEL.md`) → Feedback _offen_
- Später: Renders der ersten griechischen Siedlung (M3).

## Entscheidungen von Finn (20.12.2026)
- **Nur Einzelspieler.** Kein Multiplayer-Aufwand (siehe ADR-0005).
- **Mythologie: später**, nicht vor dem Kern-Loop (frühestens nach M8).
- **Griechen sind die erste Fremdkultur** (M3).
- **Kulturen insgesamt: Römer, Griechen, Barbaren** – mehr braucht es nicht. Barbaren = eine Kulturfamilie mit
  zwei regionalen Varianten (gallisch: Wälder/Hügel, germanisch: Taiga) über die vorhandenen JSONs.
- **KI-Fraktionen bekriegen sich auch untereinander**, aber als **Hintergrundsimulation**: nicht sichtbar, nur
  Meldungen/Chronik; Folgen (Besitzerwechsel, Ruinen, Grenzen) sieht man beim Besuch (ADR-0005).

- **Römer nutzen zunächst den Byzantine-Stil**; eigener Roma-Stil frühestens M5.
- **Biome:** Nature's Spirit fest im Paket; **Tectonic optional** mit kompaktem Profil (Finn: Gelände schöner, aber
  nicht so weitläufig, dass man stundenlang zwischen Bergen läuft).
- **Soldaten (für später, noch nicht bauen):** verschiedene Typen pro Reich, Schere-Stein-Papier-Konter, Elite-Einheiten,
  eigene passende Rüstungen/Waffen mit guten Texturen (z. B. Hopliten mit langen Speeren), ggf. weitere Waffen-/Rüstungsmods.
  Details: `docs/systeme/militaer.md`.
- **Probespiel:** Finn hat sich notiert, was er testen will; er möchte vorher noch mehr Features.
- **21.12.: Alle Bauwerke + Features aus `docs/IDEEN.md` kommen, nacheinander und hochwertig** (Maßstab: gute
  MineColonies-Gebäude). Mods: Better Combat, Small Ships, Supplementaries, Via Romana, JourneyMap, Chunky (Blöcke der
  Mods in unseren Gebäuden nutzen). Caledonia bleibt. Stadtmauer für die eigene Basis ist wichtig. Plan: ROADMAP M10.
- **Straßennetz** wird bei der Gründung komplett angelegt (auch wenn Parzellen erst später bebaut werden) – Finn: „gut so“ (20.12.).
- **Finn testet nicht selbst** – die KI testet alles Prüfbare (GameTests, Renders); Finn schaut nur Optik/Menüs an und spielt.

## Offene Fragen an Finn
- Keine.

## Blocker
Keine.
