# ADR-0013: Eigenes Stadtsystem statt MineColonies

**Status:** angenommen · **Datum:** 2026-12-27 · ersetzt ADR-0002 (Teil „MineColonies für den Spieler“)

## Kontext
Finn hat das Paket 0.7.0 gespielt. Der Anfang mit MineColonies nervte ihn: Baumeister brauchen Schaufel und Rohstoffe, ihr Inventar läuft voll, es braucht ein Lager, Kuriere und Forschung, jedes Haus dauert sehr lange. Zugleich hatte die Mod
schon fast alles selbst: Baupläne, Stadtplaner, Rohstoffe, Staatsspeicher, Stufen, Soldaten, Passanten. Von MineColonies blieben nur die Baumeister, die Bürgerzahl und das Lagerhaus.

## Entscheidung
`town/` ersetzt MineColonies ganz. Bezahlt wird beim Auftrag aus einem gemeinsamen Vorrat, Bautrupps bauen sichtbar in Minuten, Einwohner sind eine Zahl, gezeigt werden sie von den Passanten (`life/`).
Die Schnittstelle `ColonyAccess` bleibt (gekürzt), damit Rekrutierung, Steuern, Überfälle, Handel und Fachleute unverändert weiterlaufen.

## Folgen
- MineColonies, Structurize, BlockUI, MultiPiston und das Byzantine-Paket sind aus dem Paket. **Domum Ornamentum bleibt** (die Baupläne nutzen seine Blöcke).
- Weggefallen: Forschungsbaum, Kuriere, Fähigkeiten der Bürger, Handwerksketten, das Bauwerkzeug. Für Bauten ohne Bauplatz gibt es „Frei bauen“.
- Weniger Fremdcode im Takt, kürzere Ladezeit, das Paket besteht bis auf Domum Ornamentum aus Modrinth-Mods.
- Städte aus alten Welten müssen neu gegründet werden.
