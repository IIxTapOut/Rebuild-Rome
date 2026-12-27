# Rohstoffgebäude und Staatsspeicher

Finn (22.12. 22:58 und 23:05): Baumaterial soll man entspannt selbst sammeln können oder von Gebäuden in großen Mengen bekommen, passend für lockeres
Spielen, mit einem Lager, in das alles hineinpasst.

## Betriebe (Paket Roma → `industry`)
Alle kosten rund 1.000–1.350 Blöcke, vor allem Bruchstein, Stein, Fichte und Erde. Jeder Betrieb zählt, mehrere gleiche addieren sich.
Menge je Tag in einem Vicus; je Stadtstufe +30 % (Caput Imperii ×2,5). Daten: `data/rebuildrome/rebuildrome/industries/*.json`.

| Betrieb | Bauplan | liefert je Tag |
|---|---|---|
| Steinbruch | `lapicidina` | 512 Bruchstein, 768 Steinziegel, 256 glatter Stein, 320 polierter Andesit, 320 Steinfliesen |
| Marmorbruch | `marmor` | 256 Marmor, 384 Marmorquader, 384 glatter Marmor, 64 Marmorsäulen |
| Ziegelei | `figlina` | 512 Ziegelblöcke, 256 Terrakotta, 192 rote Terrakotta, 128 Tonklumpen |
| Forsthof | `silva` | 256 Eichen- und 256 Fichtenstämme, 768 Fichtenbretter, 96 Holzkohle |
| Sandgrube (mit Kalkofen) | `arenaria` | 256 Sand, 512 glatter Sandstein, 384 geschnittener Sandstein, 384 weißer Beton, 128 Glas |
| Eisenhütte | `ferraria` | 48 Eisen, 256 Kupfer, 96 Kohle, 6 Gold (genug für eine Münzschmiede) |

Ein Tag sind 20 Minuten. Eine verschlafene Nacht zählt mit, mehr als ein Tag auf einmal nicht. Arbeiter braucht kein Betrieb. Regler: „Ertrag der
Rohstoffgebäude“ im Einstellungsmenü.

## Staatsspeicher (`industry/horreum`)
- Eigener Platz je Sorte: 16.384 Stück je Speicher, ein zweiter verdoppelt. Ohne Speicher bleiben 2.048 je Sorte an den Betrieben liegen.
- Daraus wird gebaut, rekrutiert, verpflegt und besoldet (`stadt.md`). Lagerhaus und Kuriere gibt es nicht mehr.
- Gekaufte Ware vom Marktplatz (`markt.md`) und Kriegsbeute kommen auch hierher.
- Stadtmenü (Taste G) → „Staatsspeicher“ oder Rechtsklick auf ein Fass im Gebäude: Bestand und Tagesmenge jeder Sorte, Klick nimmt einen Stapel heraus, mit Umschalt fünf. Auch an der Rekrutierungstafel unter „Rohstoffe“.
- Reicht für alles: Das teuerste Gebäude (Amphitheater) braucht rund 4.600 Stein.

## Was ein Bau kostet
Jeder Block zählt als Holz, Stein, Ziegel oder Marmor (`town_materials/*.json`), Preise und Dauer stehen in `stadt.md`. Die frühere Werkstatt, die einzelne Teile für die Baumeister fertigte, ist damit überflüssig und entfernt (27.12.).
