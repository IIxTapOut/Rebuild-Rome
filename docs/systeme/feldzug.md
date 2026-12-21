# Feldzug: Aquila, Feldlager, Triumphzug

Stand 2026-12-21. Code: `military/field/` (`CastraRules` rein + Unit-Test, `CastraState`, `CastraService`,
`CastraKitItem`, `AquilaItem`, `TriumphState`, `TriumphService`). GameTest `field_camp_and_triumph`,
Autotest-Szene `castra`.

## Aquila (Legionsadler)
- Item `rebuildrome:aquila` (episch, Rezept: Gold + rotes Banner + Stock). In der Haupt- oder Nebenhand: eigene
  Soldaten (Recruits-Besitzer = Spieler) in 24 Blöcken bekommen alle 2 s Stärke I + Resistenz I.
- Fällt der Träger (Adler im Inventar), ist der Adler verloren: eigene Soldaten in 32 Blöcken bekommen Schwäche
  (60 s) und Langsamkeit (30 s), Meldung an alle, Chronik „Schande …“. Der Adler fällt als Beute zu Boden.
- Rechtsklick: Liste der Marschziele (siehe Feldlager).

## Feldlager (castra aestiva)
- Item `rebuildrome:castra_kit` (Rezept: braune Wolle, Stämme, Stöcke, Denar). Auf den Boden anwenden → 18 Blöcke vor
  dem Spieler entsteht ein Marschlager (33×33, Bauplan `blueprints/rebuildrome/castra/castra_aestiva`, Generator
  `tools/roma/castra.py`), Haupttor zum Spieler. Wall mit Palisade und abgerundeten Ecken, 4 Tore mit Bannern,
  Laternen und Titulum, Via principalis/praetoria, Praetorium (rotes Zelt mit Kartentisch, Pult, Bett, Truhe),
  Feldzeichen an der Kreuzung, Lederzelte, Küche, Waffenkammer, Pferdereihe. Bäume auf dem Platz werden gefällt.
- Abgelehnt bei: Höhenunterschied > 5, Wasser, < 64 Blöcke zu Lager/Kolonie, < 104 zu einer Siedlung.
- Höchstens 6 Lager je Spieler, das älteste wird aufgegeben. Name „Castra I, II, …“, Chronik-Eintrag.
- Im Lager: Spieler und eigene Soldaten bekommen Regeneration I.
- **Marsch (Schnellreise):** `/castra list` bzw. Rechtsklick mit der Aquila zeigt anklickbare Ziele (eigene Lager
  und Kolonien). Aufbruch nur aus einem eigenen Lager oder einer eigenen Kolonie; alle eigenen Soldaten in 20 Blöcken
  (auch Reiter samt Pferd) kommen mit. Danach 60 s Erholung. `/castra` braucht keine OP-Rechte.

## Triumphzug
- Jede Eroberung (ConquestService) bringt einen ausstehenden Triumph (Meldung).
- Betritt der Spieler danach eine eigene Kolonie (25–90 Blöcke vom Zentrum) mit ≥ 3 eigenen Soldaten, beginnt der Zug:
  Titel „TRIUMPHUS“, Horn, die Soldaten marschieren in Zweierreihe zum Zentrum – durch den Triumphbogen, falls die
  Kolonie einen hat (Prachtbau `arcus`) –, unterwegs Feuerwerk in Rot/Gold.
- Danach: Ruf bei allen Reichen + (4 + 3 × Siege, max. 15), durch den Triumphbogen doppelt; Chronik.
- Test: `/rebuildrome triumph` gibt einen Triumph.
