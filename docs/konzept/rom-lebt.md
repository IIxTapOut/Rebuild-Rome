# Konzept: Rom lebt

Stand 25.12.2026. Finn (25.12. 09:25): Triumphzug und Kolosseum zuerst. Tagesroutinen wie in der eigenen Stadt, Senatssitzungen, Spiele, die man wirklich sieht. „Es soll wirklich Gründe für mich geben, nach Rom zu
kommen“, „dass man nicht das Gefühl hat, das ist nur so ein Platzhalter“. Es darf nicht zu viel Leistung kosten.

## Der Kalender
Rom hat eine Woche von acht Tagen wie im Altertum (`rome/Calendar`). Jeder Tag hat etwas, das man besuchen kann, und man weiß vorher, wann.

| Tag | Was | Zeit |
|---|---|---|
| 1 und 5 | Senatssitzung in der Curia | vormittags |
| 2 und 6 | Spiele im Kolosseum | nachmittags |
| 4 und 7 | Wagenrennen im Circus Maximus | vormittags bis nachmittags, zwei Rennen |
| 3 | Opfer und Rede auf dem Forum | vormittags |
| 8 | Markttag (Nundinae) auf dem Forum Boarium | ganzer Tag |

## Leitplanken für die Leistung
- Nichts läuft ohne Spieler in Rom, die großen Bauten nur, wenn er in ihrer Nähe ist.
- Zuschauer sind **ein** Objekt je Bau, gezeichnet auf dem Rechner des Spielers, ohne Kosten für den Server.
- Passanten nutzen das vorhandene leichte System (`life/`), Senatoren in der Curia ebenso.
- Wagen fahren nach Rechnung auf ihrer Bahn, ohne Wegsuche und Kollision.
- Ziel: zusammen unter 2 ms je Tick. Alles einzeln abschaltbar.
