# ADR-0010: Der Stadtplaner formt Boden, Straßen und Mauer, die Baumeister bauen die Häuser

**Status:** angenommen (23.12.2026)

## Kontext
Der Stadtplaner braucht viele tausend Blöcke Erdarbeit, Pflaster und Mauer. Als Bauaufträge von MineColonies wären das hunderte Dekorationen, die ein
Baumeister wochenlang einzeln abarbeitet; Kurtinen beliebiger Länge gibt es als Bauplan gar nicht. Häuser dagegen sind das Herz von MineColonies:
Bewohner, Berufe und Ausbau hängen an seinen Aufträgen.

## Entscheidung
- Boden, Straßen, Terrassen, Laternen und Mauer baut die Mod selbst über die `PlacementQueue`, sichtbar und nach und nach. Boden und Straßen kosten nichts,
  die Mauer wird in Steinziegeln aus Lager und Staatsspeicher bezahlt.
- Alle Gebäude gehen als gewöhnliche Aufträge an die Baumeister der Kolonie. Der Hüttenblock wird dafür kostenlos gesetzt.
- Der Plan ist eine Rechnung ohne Welt (`city/plan/`) und wird vollständig gespeichert. Die Stadt merkt sich, welche Spalten sie selbst angelegt hat, und
  unterscheidet so ihre Straßen von fremden Bauten.

## Folgen
- Der Plan lässt sich in Sekunden auf vielen Geländen prüfen, bevor im Spiel ein Block fällt.
- Türme und Tore zählen als Prachtbauten, obwohl kein Baumeister sie gebaut hat (`CityWalls.register`).
- Neue Gebäude brauchen nur einen Bauplan und eine Zeile in der Gebäudeliste.
