# Das Haus in Rom

Code: `domus/`, Menü `client/DomusScreen`. Regeln und Preise ohne Minecraft in `DomusRules`. Bauteile: `tools/roma/aeterna_domus.py`. Öffnen: Verwalter am Grundstück anklicken, Knopf „Dein Haus“ im Senat, `/domus rom`.

## Grundstück
`palatin/area_domus` neben dem Kolosseum, 61 × 45 Blöcke, sechs Plätze:

| | links | Mitte | rechts |
|---|---|---|---|
| **hinten** | Flügel | Peristyl | Flügel |
| **vorn (Straße)** | Flügel | Atrium | Flügel |

- Das Atrium kommt zuerst, die hinteren Flügel brauchen das Peristyl. Jeder Flügel passt auf jeden Platz (rechts um 180° gedreht) und lässt sich tauschen oder abreißen (40 % zurück).
- Türen liegen immer an derselben Stelle. Ein leerer Platz ist ein Gärtchen, das die Wand schließt. Wird ein Teil neu gebaut, öffnet `gang1` die Durchgänge wieder.
- Inhalt von Truhen und Ständern bekommt der Spieler vor dem Umbau zurück.
- Gebaut wird sofort und nur, solange man in Rom ist.

## Teile
Jedes Teil hat zwei Stufen: Putz und Ziegel, dann Marmor und Gold. Das Atrium wird in Stufe 2 ein Palast mit Obergeschoss und Balkon.

| Flügel | Nutzen (Stufe 1 / 2) |
|---|---|
| Bibliothek | Ansehen wächst 10 / 20 % schneller; zwei Abschriften zugleich, auch von hier aus (`orte.md`) |
| Turm | Aufträge und Abstimmungen 1 / 2 Tage eher |
| Speisesaal, Wintergarten, Rüstkammer | Geschenke an Optimaten, Popularen, Feldherren 30 / 50 % billiger |
| Bad | heilt, 15 Minuten zusätzliche Herzen |
| Gemächer | nach dem Schlafen Ruhm und Schutz, einmal am Tag |
| Hausheiligtum | mehr Glück bei Wahlen und Abstimmungen; opfern wie im Tempel, günstiger um 5 / 10 % (`orte.md`) |
| Werkstatt | Zuschüsse des Senats 15 / 30 % höher |
| Schreibstube | Seite mit allem, was in der eigenen Stadt und im Reich geschieht; Verträge und Speicher von Rom aus / Maultierzüge ein Viertel schneller |

**Amt:** Quästor 2 Flügel, Ädil 3 und der Palast, Prätor 4 und Gold überall. Ohne Senat zählt die Stadtstufe. In einer Welt gibt es ein Haus, wer eine Stadt mit dem Besitzer teilt, darf es mitnutzen.

## Schreibstube (`rome/desk/DeskService`, `client/DeskScreen`)
Rechtsklick auf eines der Schreibpulte, `/rom schreibstube` oder Knopf im Kalender (nur in Rom). Links die eigene Stadt: Gefahr zuerst, dann Einwohner, was bis zum nächsten Rang fehlt, Bau, Kasse und Sold, Vorräte, Heer, Räuberlager. Rechts Rom:
Kalender, Ereignis, Senat, Rivale, Handelshaus, Kriege, Verträge, Tribut. Zeilen mit Pfeil öffnen die passende Seite. Die Rekrutierungstafel zeigt aus der Ferne nur „Reiche“ und „Rohstoffe“ (`remote`), Soldaten wirbt man vor Ort an.

## Einstellungen
`rome.house` (ganz aus), `rome.houseWithoutOffice` (alles sofort erlaubt), `rome.houseCost` (Preise). Im Spiel: Einstellungen → „Rom und Senat …“.

## Neuen Flügel bauen
Funktion in `aeterna_domus.py` (Raum 19 × 21, Tür in der Mitte der rechten Wand), Eintrag in `DomusRules.Piece`, Texte `rebuildrome.domus.piece.<name>[.text|.use]`. Danach `python3 tools/roma/aeterna_domus.py <name>`,
`check_ways.py rome/domus` und `tools/gametests.sh DomusGameTests`: Der Test läuft von der Straße in alle Räume und druckt bei Fehlern eine Karte. Vorschau ohne Spiel: `tools/roma/preview.py`.

## Tests
`DomusRulesTest`, `DomusGameTests` (alle Flügel, beide Stufen, beide Ausrichtungen, Umbau, Truheninhalt, Nutzen im Senat), Grundstück und Schlafen im echten Rom mit `RomeGameTests`.
