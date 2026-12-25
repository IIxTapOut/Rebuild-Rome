# Konzept: Rom, der Senat und deine Kolonie (von Finn angenommen, wird gebaut)

Stand 25.12.2026. Grundlage: Finn, 25.12. 03:00: Rom soll es als eigene, größere und prunkvollere Stadt in der Nähe des Startpunkts geben. Er ist nicht von
Anfang an Kaiser, sondern Heerführer mit dem Auftrag, eine Siedlung zu gründen und groß zu machen. Ein Senat entscheidet mit, man steigt politisch auf und hat
Gründe, nach Rom zurückzukommen (Belohnungen, Aufgaben). **Finns Antwort (25.12. 03:06): „Mach das gerne so.“** Start vor den Toren: ja. Kaiser
am Ende: ja. Die Systeme dürfen tief sein, müssen aber abschaltbar oder vereinfachbar sein. Rom soll sich am echten Rom orientieren, gut ins Gelände passen und sehr prunkvoll sein. Neu dazu: ein eigenes Haus in
Rom, modular mit Menü wie in Skyrim, am Ende ein logisches Gebäude mit passenden Türen, innen schön und ganz nutzbar. Gebaut ist: `systeme/rom.md`, `systeme/senat.md`, `systeme/haus-in-rom.md`.

## Warum es passt
- Heute kommen die Ämter (`empire/OfficeService`) allein aus der Stadtstufe, niemand verleiht sie. Nach der letzten Stufe fehlt ein Ziel.
- Hauptstädte anderer Völker gibt es schon mit Platzsuche, Stadtplaner, Herrscher, Audienz und Weltwunder (`capital/`). Rom wird die neunte, mit Sonderrolle.
- Aufträge (`quest/`), Triumph (`military/`), Arena, Handel, Straßen und Schnellreise (Via Romana) bekommen einen gemeinsamen Mittelpunkt.

## Rom als Stadt
- Radius rund 180 (andere Hauptstädte 110 bis 120, eigene Stadt höchstens 150). `CityPlanner.Params` nimmt jeden Radius; 180 ist noch **nicht gemessen**.
- **Neue Bauten:** Curia (Senat), Tempel des Jupiter auf dem Kapitol mit Treppe, großes Forum mit Rostra, Via Sacra mit Triumphbögen, Kolosseum rund 100 × 85 (heutiges
  Amphitheater 61 × 51), Circus Maximus, hohe Mietshäuser der Subura, Aquädukt in die Stadt, wenn möglich Tiber mit Brücke. Vorhanden: Pantheon, Thermen, Palatium, Basilika, Theater.
- **Lage:** bester Platz im Umkreis von etwa 1.500 Blöcken um den ursprünglichen Startpunkt, dann rückt der Startpunkt neuer Welten vor das Stadttor. So muss Rom nicht dorthin, wo
  zufällig der Start liegt. Die eigene Kolonie braucht Abstand (Vorschlag: ab 500 Blöcken). Alte Welten: Rom bekommt einen freien Platz, der Startpunkt bleibt.

## Spielablauf
1. **Ankunft:** Start vor den Toren. In der Curia bekommst du als Tribun die Gründungsurkunde, Groma, Vorräte und ein paar Hastati.
2. **Gründung:** Platz frei wählbar. Danach baust du deine Kolonie wie bisher.
3. **Ansehen beim Senat** (eine Zahl, 0 bis 100): steigt durch Aufträge, Siege, Prachtbauten, Getreide für Rom und Spiele, sinkt durch gebrochene Zusagen und eigenmächtige Kriege.
4. **Aufträge des Senats:** immer zwei bis drei zur Wahl (Feldzug, Räuber, Getreide, Bündnis, Bauwerk, Erkundung). Briefe bringt ein Bote in die Kolonie.
5. **Ämter:** Stadtstufe **und** Ansehen, dazu eine Wahl in Rom. Jedes Amt gibt echte Macht:

| Amt | Macht |
|---|---|
| Tribun | darf eine Kolonie gründen |
| Quästor | besserer Handel, Haus in Rom |
| Ädil | richtet Spiele im Kolosseum aus |
| Prätor | leiht sich eine Legion Roms für einen Feldzug |
| Konsul | bringt Anträge ein: Krieg, Frieden, Bündnis, Geld für Bauten; Roms Heere ziehen mit |

6. **Abstimmungen:** drei Gruppen (Optimaten, Popularen, Feldherren) mit verschiedenen Wünschen. Vorher sieht man, wer dafür ist, und kann einzelne durch Geschenke, Taten oder
   Versprechen gewinnen. Versprechen muss man halten.
7. **Ende:** Wer Konsul war, hat die Wahl: Vater des Vaterlandes bleiben oder mit dem eigenen Heer über den Rubikon gehen, Rom einnehmen und Kaiser werden.

## Gründe, nach Rom zu kommen
Ämter und Wahlen, Triumph auf der Via Sacra bis zum Kapitol (mehr Lohn als zu Hause), Veteranen und besondere Männer, Markt mit Waren aller Völker, große Spiele, eigenes Haus, Hilfe in Not.

## Leitplanken
- **Kein Botengang:** Alltag per Brief, nach Rom nur für das Besondere, grob alle ein bis zwei Spielstunden. Straße und Schnellreise von Anfang an.
- **Nichts wird verboten:** Kriege ohne Senat sind erlaubt, kosten aber Ansehen.
- **Rom darf nicht alles gewinnen:** Legionen nur geliehen, mit Pause und Verlusten, die Ansehen kosten.
- **Die eigene Stadt bleibt der Star:** Nur sie wächst, Rom ist fertig.
- **Tempo:** Rom ist die größte Stadt am Start. Ladezeit, Bildrate und Zahl der Bewohner zuerst messen.

## Technik (Vorschlag)
- `capital/roman.json` + eigener Plan `city_plan/rome.json` (nicht `roman.json`, der gehört zur Stadt des Spielers), eigene Fraktion „Rom", fest verbündet, Spieler behält seine.
- `senate/`: `SenateState` (Ansehen, Amt, Aufträge, Versprechen), `SenateRules` (rein), `SenateService`, `VoteService`, Menü `client/SenateScreen`.
- `OfficeService` liest das Amt dann aus `SenateState`; bestehende Welten behalten ihren Titel als Startwert.

## Reihenfolge, jeder Schritt für sich spielbar
1. Rom als Stadt (erst Bilder der neuen Bauten), 2. Start und Gründungsauftrag, 3. Senat mit Ansehen und Aufträgen, 4. Ämter und Wahlen, 5. Abstimmungen, 6. Rubikon.
