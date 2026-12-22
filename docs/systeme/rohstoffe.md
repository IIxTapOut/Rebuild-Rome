# Rohstoffgebäude und Staatsspeicher

Finn (22.12. 22:58 und 23:05): Baumaterial soll man entspannt selbst sammeln können oder von Gebäuden in großen Mengen bekommen, passend für lockeres
Spielen, mit einem Lager, in das alles hineinpasst.

## Betriebe (Paket Roma → `industry`)
Alle kosten rund 1.000–1.350 Blöcke, vor allem Bruchstein, Stein, Fichte und Erde. Jeder Betrieb zählt, mehrere gleiche addieren sich.
Menge je Tag in einem Vicus; je Stadtstufe +30 % (Caput Imperii ×2,5). Daten: `data/rebuildrome/rebuildrome/industries/*.json`.

| Betrieb | Bauplan | liefert je Tag |
|---|---|---|
| Steinbruch | `lapicidina` | 512 Bruchstein, 768 Steinziegel, 256 glatter Stein, 192 polierter Andesit, 192 Steinfliesen |
| Marmorbruch | `marmor` | 256 Marmor, 384 Marmorquader, 384 glatter Marmor, 64 Marmorsäulen |
| Ziegelei | `figlina` | 512 Ziegelblöcke, 256 Terrakotta, 192 rote Terrakotta, 128 Tonklumpen |
| Forsthof | `silva` | 256 Eichen- und 256 Fichtenstämme, 768 Fichtenbretter, 96 Holzkohle |
| Sandgrube (mit Kalkofen) | `arenaria` | 256 Sand, 512 glatter Sandstein, 256 geschnittener Sandstein, 384 weißer Beton, 128 Glas |
| Eisenhütte | `ferraria` | 48 Eisen, 64 Kupfer, 96 Kohle, 6 Gold (genug für eine Münzschmiede) |

Ein Tag sind 20 Minuten. Eine verschlafene Nacht zählt mit, mehr als ein Tag auf einmal nicht. Arbeiter braucht kein Betrieb. Regler: „Ertrag der
Rohstoffgebäude“ im Einstellungsmenü.

## Staatsspeicher (`industry/horreum`)
- Eigener Platz je Sorte: 16.384 Stück je Speicher, ein zweiter verdoppelt. Ohne Speicher bleiben 2.048 je Sorte an den Betrieben liegen.
- Alle 10 Sekunden wird das MineColonies-Lagerhaus aufgefüllt, je Sorte bis 256 / 384 / 640 / 1.024 / 1.536 (Lagerhaus Stufe 1–5). So bekommen die
  Baumeister ihr Material über die Kuriere wie sonst, und kleine Lagerhäuser verstopfen nicht.
- Gekaufte Ware vom Marktplatz (`markt.md`) und Kriegsbeute kommen auch hierher.
- Rekrutierungstafel → „Rohstoffe“: Bestand und Tagesmenge, Klick nimmt 64 heraus, Umschalt-Klick 320.
- Das MineColonies-Lagerhaus allein fasst je nach Stil rund 20.000–40.000 Teile auf Stufe 1 und rund 220.000 auf Stufe 5 (gezählt an den Regalen in den
  mitgelieferten Bauplänen).

## Prachtbauten günstiger
- `voxel.hollow()` lässt beim Erzeugen jeden vollen Block weg, der auf allen sechs Seiten von vollen Blöcken umgeben ist (nicht in der Bodenschicht, nicht
  unter Sand oder Kies). In der Datei steht dort `structurize:blocksubstitution`: Was da ist, darf bleiben.
- Verkleidung: 1 Marmor + 8 Stein (oder Bruchstein) → 8 Marmor.

| Bau | Blöcke vorher | jetzt | davon Marmor |
|---|---|---|---|
| Amphitheater | 26.922 | 11.715 | 2.028 |
| Circus | 17.265 | 11.890 | 2.384 |
| Theater | 10.684 | 6.691 | 1.408 |
| Triumphbogen | 3.825 | 2.407 | 1.792 |

## Technik
`industry/IndustryRules` (Zahlen, `IndustryRulesTest`), `Industry` (Daten), `IndustryState` (Bestand je Kolonie), `IndustryService` (Tick, Lagerhaus,
Tafel). GameTests `IndustryGameTests`. Autotest: `worksmenu`, `gallery roma/industry/…`.
Waren aus Mods, die fehlen, werden übersprungen.
