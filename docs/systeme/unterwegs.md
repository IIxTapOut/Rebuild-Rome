# Unterwegs: kleine Orte in der Wildnis

Finn (28.12. 01:42): „guck mal, dass du in die Wüste und andere karge Plätze irgendwie auch was reinbaust … sodass dann eben auch so leere Flächen, wo auch immer, so ein bisschen gefüllt sind.“

Zwischen Städten und Dörfern steht jetzt überall etwas, das man findet, ohne es zu suchen. Gilt für alle Welttypen.

| Gegend | Orte |
|---|---|
| Wüste | Karawanenbrunnen, Lager der Händler, versunkener Tempel, gestürzter König, zerbrochener Obelisk, Knochen eines Riesentiers, Felsbogen |
| Steppe | Grabhügel mit Steinfigur, Jurten einer Hirtenfamilie, Reihe steinerner Männer |
| Wald im Norden | Steinkreis, Jägerlager, heilige Eiche, Köhler, Dolmen |
| rund ums Mittelmeer | Hirtenhütte mit Pferch, Wegschrein, Tempelruine, Rest eines Aquädukts, Weinberg mit Kelter |
| Gebirge | Steinhaufen am Pass, alter Stollen, Almhütte |

- **Technik:** `wild/WildService` nach dem Vorbild der Gräber: Weltzellen von 300 Blöcken, in drei von vier steht etwas, gebaut wird beim ersten Näherkommen über die Bauwarteschlange. `WildType` liest `data/<ns>/rebuildrome/wild/*.json`
  (Bauplan, Biome, Gewicht, erlaubtes Gefälle, Tiere), `WildState` merkt sich Orte und geprüfte Zellen.
- **Abstand:** nichts neben Dörfern, Städten, der eigenen Stadt, Gräbern, Banditen, Straßen oder am Start; auf der gezeichneten Karte auch nicht dort, wo ein fester Ort erst noch entsteht, und nicht am Fluss. Zwei gleiche Orte liegen
  mindestens 1.300 Blöcke auseinander.
- **Baupläne:** `tools/roma/wild.py` zeichnet die 23 Stücke und schreibt ihre Datendateien. Zellen ohne Block lassen das Gelände, wie es ist.
- **Inhalt:** Truhen mit Reisevorrat (`loot_table/chests/wild`), Tiere, die dorthin gehören (Kamele, Pferde, Schafe, Ziegen).
- **Einstellungen:** `wild.enabled`, `wild.spacing`, `wild.chance`. **Zum Ansehen:** `/rebuildrome wild <Art>`.
- **Test:** `WildGameTests` baut alle Arten auf unebenem Boden, prüft Truhen, Tiere und dass nichts in der Luft hängt.
