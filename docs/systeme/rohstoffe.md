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
- Alle 10 Sekunden wird das MineColonies-Lagerhaus aufgefüllt, je Sorte bis 256 / 384 / 640 / 1.024 / 1.536 (Lagerhaus Stufe 1–5). So bekommen die
  Baumeister ihr Material über die Kuriere wie sonst, und kleine Lagerhäuser verstopfen nicht.
- Gekaufte Ware vom Marktplatz (`markt.md`) und Kriegsbeute kommen auch hierher.
- Rekrutierungstafel → „Rohstoffe“: Bestand und Tagesmenge, Klick nimmt 64 heraus, Umschalt-Klick 320.
- Das MineColonies-Lagerhaus allein fasst je nach Stil rund 20.000–40.000 Teile auf Stufe 1 und rund 220.000 auf Stufe 5 (gezählt an den Regalen in den
  mitgelieferten Bauplänen).

## Werkstatt im Staatsspeicher (24.12.)
Finn (24.12. 11:58): locker spielen, obwohl die Bauten sehr viele Blöcke brauchen.

- **Problem:** Die Betriebe liefern rund 78 % der Blöcke einer Stadt. Treppen, Stufen, Dachziegel, Fässer, Lampen, Lehmziegel und Deko (rund 14 %) lieferte niemand, der Rest war nur am Markt zu haben.
- **Lösung:** Steht ein Staatsspeicher, fertigt seine Werkstatt alle 10 Sekunden, worauf die Baumeister warten und was sonst niemand bringt (`Workshop`, `ColonyAccess.serveBuilders`).
  Die Teile kommen ins Lagerhaus und mit dem Kurier zum Baumeister; ohne Lagerhaus bekommt er sie direkt.
- **Kosten:** Die Rezepte des Spiels werden zurückverfolgt, bis nur noch Waren des Speichers übrig sind (`WorkshopRules`, Unit-Test), und dort abgezogen. Eine Dachschindel aus Domum
  Ornamentum kostet ein Viertel ihrer Materialien. Kleinkram (Farbe, Faden, Stroh, Pflanzen: Tag `workshop_trifles`) kostet nichts. Andere Holz- und Steinarten entstehen aus denen der
  Betriebe (`workshop/equivalents.json`). Diamanten, Netherit und Ähnliches fertigt sie nicht. Fehlt einem
  Baumeister Werkzeug, macht sie das beste, wofür der Speicher reicht.
- **Abdeckung:** GameTest `the_workshop_makes_what_the_town_is_built_of` geht alle Baupläne von Roma und Byzantine durch und schreibt ins Log, was fehlt (`[Workshop]`).

**Wie lange ein Bau Material braucht** (`python3 tools/build_days.py`, je ein Betrieb, ein Tag = 20 Minuten): Domus und Marktplatz unter 10 Minuten im Vicus, Basilika 40, Forum und Thermen knapp 60,
Tempel 65, Pantheon 110, Circus 125, Amphitheater 140. In der Colonia rund ein Drittel weniger, mit zwei gleichen Betrieben die Hälfte. Bis 24.12. bremste Kupfer: das Dach des
Pantheons brauchte über sieben Stunden.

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
