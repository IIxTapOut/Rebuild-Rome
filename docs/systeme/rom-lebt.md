# Rom lebt

Finn (25.12.2026, 09:25 und 11:01): Senatssitzungen, sichtbare Spiele, ein Triumphzug, Tagesabläufe, Soldaten auf Streife, prunkvolle Plätze. Rom soll sich lohnen und „nicht nur so ein Platzhalter“ sein, ohne viel
Leistung zu kosten. Ursprünglicher Plan: `../konzept/rom-lebt.md`, wie es weitergeht: `../konzept/rom-und-reich.md`.

## Der Kalender (`rome/life/Calendar`)
Rom hat eine Woche von acht Tagen. `/rom` zeigt sie, mit Hinweis, was heute noch kommt.

| Ereignis | Wo | Was man tun kann |
|---|---|---|
| Senatssitzung | Curia | Zuhören, einen Rat geben (dafür, dagegen, enthalten: `/rom rat`), eigene Anträge aus dem Senatsmenü werden hier vor allen abgestimmt |
| Spiele | Kolosseum | Zuschauen, wetten, sich beim Lanista melden und selbst in die Arena gehen |
| Wagenrennen | Circus Maximus | Wetten (`/rom wetten`) oder selbst fahren (`/rom fahren`), zwei Rennen am Tag |
| Opfer und Rede | Forum | Segen eines von fünf Göttern, die Rede erzählt aus der echten Chronik |
| Markttag | Forum Boarium | Vier fremde Händler, Preise ein Fünftel niedriger, seltene Ware |
| **Triumphzug** | ganze Stadt | Nach einem Sieg über eine fremde Stadt: `/rom triumph`. Auf dem Wagen von den Stadttoren über die Prachtstraße zum Kapitol |

`/rom platz colosseum|circus|curia` bringt zum Ehrenplatz. Wer bis zum Ende bleibt, gewinnt ein wenig Ansehen.

## Regie
- `RomeDays` entscheidet, was gerade läuft, und schreibt Einladungen in den Chat. Ein Ereignis beginnt nur, wenn jemand in der Nähe ist, und endet ohne ihn.
- `Show` ist die Grundlage aller Aufführungen: eine Liste von Zeitpunkten (`beat`, `between`). Dazu `SenateShow`, `ColosseumShow`, `CircusShow`, `ForumShow`, `MarketShow`, `TriumphShow`.
- `rome/stage/Troupe` führt Figuren (`Townsman`) nach Stichworten: gehen, sitzen, sprechen, warten.
- `rome/stage/Audience`: das Publikum ist **ein** Objekt je Bau, gezeichnet nur auf dem Rechner des Spielers (`client/stage/AudienceRenderer`). Es hängt über der Bauhöhe, weil Sodium nie gesehene
  Abschnitte sonst auslässt. Lange Reihen entlang der Straße sind in Stücke von 48 Blöcken geteilt, sonst verschwinden sie außer Reichweite.
- `Venue` rechnet Punkte eines Bauplans in die Welt um. Alle Plätze stehen in Bauplan-Koordinaten im Code.
- Senat: 36 Senatoren kommen herein, streiten, gehen zur Abstimmung sichtbar auf die Seite ihrer Meinung. Das Ergebnis gilt (`SenateService`).

## Die Prachtstraße (`city/Avenue`, `tools/roma/aeterna_via.py`)
- Die Hauptstraße von Ost nach West ist 17 Blöcke breit: 7 Straße, je 5 Promenade mit Zypressen, Pinien, Brunnen, Statuen, Leuchtern und Bänken. Die von Nord nach Süd 13. Vom Forum zum Kapitol führt eine 13 breite Straße.
- Einstellbar im Stadtplan: `core.along`, `core.across`, `street` an einem Block (`tools/roma/rome_plan.py`). Der Planer hört mit der Promenade auf, wo Wasser kommt, und lässt keinen Großbau an einer Straße
  stehen, die vorher endet (`CityPlanner.beyond`).
- **Kein Gestrüpp:** `Gardens` legt in Rom Rasen mit Buchs, Wege, Brunnen, Pinien und Zypressen an. `Evergreen` ersetzt am Ende trockenes Gras durch Moos und entfernt Wildwuchs, damit Rom in jedem Biom grün ist.

## Menschen und Streifen
- Passanten wie in der eigenen Stadt (`stadtleben.md`), aber zwei Drittel gehen nur durch: Sie kommen um eine Straßenecke und verschwinden um die nächste. Vor und nach den Spielen strömen sie zum Bau (`Place.Rush`).
- **Streifen** (`military/patrol/`): Soldaten der Garnison ohne eigenen Posten ziehen zu viert, Reiter zu zweit, im Gleichschritt durch die Straßen. Gilt auch in den anderen Hauptstädten und auf Befehl in der eigenen
  Stadt (Taste H → „Streife“). Beschreibung: `stadtleben.md`.

## Einstellungen
Seite „Rom und Senat“: `rome.life` (Leben in Rom), `rome.people` (Menschen in Rom). Hauptseite: `life.patrols` (Streifen).

## Prüfen
- GameTest `RomeGameTests` (über `RomeLife`): Triumphweg frei, eine ganze Senatssitzung, Opfer, Markttag, Menschen, Streifen und ein Monster, zwei Rennen, ein Tag Spiele.
- Konsole: `rome start <EVENT>`, `rome stop`, `rome men <n> [Siege…]`, `rome triumph`, `people doors`, `people patrols`.
- Gelände: `RR_ARGS=-PromeSeeds=8 tools/gametests.sh WorldgenPreviewTests`, dann `CityBench` mit `-Drome=true -Dlands.size=525`.
