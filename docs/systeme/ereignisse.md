# Ereignisse in Rom

Baustein B aus `../konzept/rom-und-reich.md` (Finn, 25.12.2026: Ereignisse mit Folgen, alle drei bis vier Spieltage, einstellbar).

## Was der Spieler erlebt
Ein Bote bringt eine Nachricht, überall in der Welt. `/rom ereignis` (oder der Knopf im Chat und im Kalender) öffnet sie: wer sie bringt, was geschehen ist, drei bis vier Auswege. Unter jedem steht vorher **alles**, was er
kostet und bewirkt. Man hat drei Tage Zeit, danach gilt der letzte Ausweg („abwarten“).

| Ereignis | Kern | Auswege |
|---|---|---|
| Getreideschiff | Brot wird knapp | Weizen schicken, Schiff bezahlen, Staatsspeicher öffnen, abwarten (Preise +25 %, dann Aufruhr) |
| Brand in der Subura | drei Häuser weg | bezahlen, Holz und Ziegel schicken, billig aufkaufen, nichts |
| Anklage | der Rivale klagt | selbst reden (Ansehen 40), Anwalt, abkaufen, ignorieren |
| Gesandte | ein echtes anderes Volk | Geschenke, Tribut, wegschicken |
| Rüstungen | ein unfreundliches Volk | Legionäre leihen, Frieden kaufen, angreifen lassen (echter Überfall) |
| Ausbruch im Ludus | vier Gladiatoren | selbst stellen (vor einem Tor, Koordinaten im Chat), ersetzen, freilassen, nichts |
| Veteranen | wollen Land | ansiedeln (drei Soldaten), auszahlen, vertrösten |
| Feuer der Vesta | erloschen | Kerzen und Honig, bezahlen, abtun |
| Wasserleitung | ein Riss | Steine, Geld, dem Rivalen die Schuld geben, nichts |
| Abend bei Livilla | Farbe bekennen | drei Parteien oder ausweichen |
| Friedensangebot | des Rivalen | annehmen, veröffentlichen, schweigen |
| Räuber | auf den Straßen | Lager in sechs Tagen ausräumen, Eskorte, nichts (Preise +15 %) |
| Aufruhr | folgt auf das Getreide | reden, Brot, Soldaten, zu Hause bleiben |
| Erbschaft | ein Glücksfall | behalten, spenden, verteilen |
| Aufruhr in der Provinz | Unruhe ab 70 | selbst mit sechs Soldaten hinreiten (drei Tage), Getreide und Öl, Steuern halbieren, Anführer festnehmen, abwarten |
| Klage gegen den Statthalter | nur bei Corvus | abberufen, Schaden bezahlen, Anteil nehmen, heraushalten |
| Gesandte aus der Provinz | sie ist treu und ruhig | mehr Rechte, Geschenke, ihre Söhne als Soldaten, warten lassen |
| Ultimatum | Konsul mit mindestens 20 Soldaten | nachgeben, Zeit gewinnen (Ansehen 60), Krieg mit Rom, den Saal verlassen |
| Sie rufen nach … | ein Gladiator der eigenen Schule ab 55 Ruhm | freilassen, an Corvus abgeben, Wein für alle, Tür zu |
| Rom gehört dir | nach dem Sieg im Bürgerkrieg | verzeihen, Listen aushängen, Fest, weitermachen |
| Zettel von Livilla | Verschwörer (nur Kaiser) | Wachen, Naso, verhaften, verbrennen (Mörder in der Nacht) |

## Technik (`rome/affairs/`)
- `Affair` ist eine Liste von Daten: jeder Ausweg (`Option`) besteht aus Zeilen (Bedarf, Kosten, Folgen). Anzeige und Wirkung kommen aus derselben Zeile, deshalb stimmt immer, was dasteht.
  Neues Ereignis = neuer Eintrag plus Texte `rebuildrome.affair.<id>.*`, Bedingung in `AffairService.fits`.
- `AffairState` hält je Spieler das offene Ereignis, Versprechen (`Pledge`) und Späteres (`Later`), dazu die Preise in Rom.
- Zahlen wachsen mit dem Amt (`AffairRules.scale`): der Konsul zahlt und bekommt doppelt so viel wie der Tribun.
- Waren kommen aus dem Rucksack und aus den Lagern der eigenen Städte.

## Einstellungen
`rome.affairs` (Regler „Ereignisse in Rom“): 1 = alle drei bis vier Tage, 0 = nie.

## Prüfen
Unit `AffairTest` (jeder letzte Ausweg ist frei, alle Texte da), GameTest `FigureGameTests` (jeder Ausweg jedes Ereignisses wird ausgeführt). Konsole: `rome begin <EREIGNIS>`, `rome affair`.
