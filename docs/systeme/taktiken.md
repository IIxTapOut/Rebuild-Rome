# System: Taktiken (Schildwall, Testudo, Phalanx, Keil)

Stand 23.12.2026. Paket `military/tactics/`, Darstellung `client/tactics/` + zwei Client-Mixins (ADR-0006).

## Was der Spieler hat
- **Taste H** (`key.rebuildrome.legion_menu`): Menü „Legionsbefehle“ – Taktiken 1–3, Befehle 4–8 (Klick oder Ziffer).
  Dieselben Taktiken stehen im Reiter „Legion“ der Rekrutierungstafel (Antreten vor der Tafel).
- **Vorrücken** = Punkt, auf den man schaut (bis 64 Blöcke), **Folgen**, **Halten** (Front dreht zum Feind),
  **Sturmangriff** (löst auf, greift dort an, wohin man blickt), **Auflösen**.
- Rufweite 80 Blöcke. Bogenschützen/Plänkler stellen sich hinter den Block, Reiter an die Flanken und kämpfen normal.
- Plakette links am Bildschirm: Taktik, Männer, Modus („Flanke bedroht!“), Balken = Ordnung.
- Wer als Spieler **in** der eigenen Testudo/im Schildwall steht, ist mit gedeckt (90 % des Pfeilschutzes).

| Taktik | braucht | Pfeile | Nahkampf vorn | offen | Marsch |
|---|---|---|---|---|---|
| Schildwall | 4 Schildträger | 70 % abgewehrt (vorn) | −30 % Schaden | hinten +15 % | 2,3 Blöcke/s |
| Testudo | 6 Scuta | **97 %** (hinten 90 %) | −20 %, teilt nur 70 % aus | hinten +20 % | 1,5 Blöcke/s |
| Keil | 5 Mann, beritten 5 Reiter mit Schwert oder Lanze | 30 % (vorn) | −15 %, teilt 20 % mehr aus | Flanke +15 %, hinten +30 % | 3,4 Blöcke/s, beritten 6–9 |
| Phalanx | 6 Speere/Sarissen | 35 % (vorn) | −38 %, hält Gegner auf Abstand | Flanke +15 %, hinten +30 % | 1,9 Blöcke/s |

Alles skaliert mit der **Ordnung** (Anteil der Männer am Platz: unter 40 % kein Schutz, ab 80 % voller Schutz).
Ein Pilum, das im Schild steckt, nimmt dem Mann 5 s die Deckung; Rhomphaia/Falx umgehen den Schild zur Hälfte.

**Nachgemessen** (`FormationRosterTests`, alle elf römischen Einheiten in jeder Formation, `[Roster]`): Alle Boni wirken. Bis 23.12. war die offene Seite
wirkungslos (`Math.min` mit dem Schildwert in `UnitAbilities`). Schützen hinter Schildwall und Testudo treffen auf 27 Blöcke mit 9 von 10 Pfeilen, nie die eigenen
Leute (`ArcherSupportTests`).

## Gruppen (Finn 23.12. 13:32)
Reiter im Menü: Alle, Fußvolk, Schützen (mit Plänklern), Reiter (mit Elefanten); Tab oder Pfeiltasten wechseln. Befehl an den Server: `riders/advance`, ohne Gruppe
wie bisher. Wer einen eigenen Befehl hat, trägt `rebuildrome_apart` und läuft nicht mehr mit dem Block mit, bis „Alle“ gerufen wird. Ein Spieler hat höchstens zwei
Formationen: eine zu Fuß, eine zu Pferd (`Formation.mounted`).

## Der Verstand der Formation (Finn 23.12. 13:34)
`BattleMind` (rein, Unit-Test) entscheidet, `FormationMind` führt aus, nur im Modus `ATTACK`:
suchen → anrücken (um eine feindliche Front herum) → durchbrechen → **freier Kampf** (`Formation.loosed`: die Männer bekommen ihr eigenes Verhalten zurück) → sammeln → suchen.
- Der freie Kampf nach dem Stoß ist wichtig: In der ersten Fassung standen Reiter im Pulk still und verloren Kämpfe, die sie einzeln gewannen.
- **Rückzug** (`mustWithdraw`): umzingelt (5 von 8 Richtungen über 2 s, genug Gegner dicht dran), Hälfte gefallen bei etwa gleich starkem Gegner, unter 40 % Leben oder
  2,5-fache Übermacht. Nie, wenn der Gegner fast geschlagen ist. Weg durch die Lücke, dann zum Feldherrn (KI: zum Ausgangspunkt). Danach decken sie sich im
  Schildwall, bis sie wieder bei Atem sind; frühestens nach 15 s erneut.
  **Hindernisse (24.12.):** Mauern, Steilhänge und Ufer zählen beim Aussuchen der Lücke mit (`BattleMind.obstacle`). Geht es trotzdem nicht weiter, wartet der Keil nicht
  davor, sondern schwenkt sofort zum Feldherrn um. Vorher blieb er bis zu zehn Sekunden vor dem Hindernis stehen und wurde eingeholt. GameTest `a_wall_does_not_hold_up_the_way_out`.
- **Vorrücken** weckt den Angriff ab 11 Blöcken (Reiter 18), danach geht der Marsch weiter. **Halten** startet nie einen Angriff.
- **Dach:** Fünf Geschosse in 3 s und kein Nahkämpfer in 10 Blöcken: Schildwall → Testudo, und zurück.
- **Phalanx gegen Keil (25.12.):** Eine geordnete Phalanx (ab 60 % am Platz) hält den Keil an ihren Speerspitzen auf (`FormationService.pointsAhead`). Vorher schob er sich durch sie hindurch, und die
  Männer kämpften mitten zwischen den Reihen. Umgangen bricht die KI-Phalanx die Reihen sofort auf, statt sich langsam mit dem Rücken zum Feind herauszuhauen.
- KI: Völker mit `wedge` in `tactics` nutzen ihn auch, Reiter ab 5 Mann. Umgangene Blöcke hauen sich einmal heraus, bevor sie sich auflösen.

| Messung `[wedge]`, nur eine Seite mit Keil | mit | ohne |
|---|---|---|
| 8 Equites – 10 gallische Krieger | 4,3 : 0,5 | 1,0 : 3,3 |
| 8 Adelsreiter – 12 Hastati | 0 : 7,3 | 0 : 10,8 |
| 12 gallische Krieger – 12 Hastati | 8,3 : 0 | 8,8 : 0 |

Danach bekam das Fußvolk 10 s lang 15 % mehr Schaden nach dem Durchbruch (`TacticRules.SWING`).

## Der Feldherr der KI (24.12.)
Ab 20 Mann einer Seite, davon 12 in der Linie, und 12 Gegnern in 50 Blöcken führt `FieldCommand` das ganze Heer (Zahlen in `FieldPlan`, rein, Unit-Test):
- **Aufstellen:** zwei bis fünf Blöcke zu rund 13 Mann nebeneinander, Schützen dahinter, ein Fünftel als Reserve 11 Blöcke zurück (die Schwersten),
  Reiter als Keil auf dem Flügel mit weniger Gegnern. Taktik je Block: Phalanx, wer Speere und das Wissen hat; hitzige Völker (Angriffslust > 0,65) Keil; sonst Schildwall.
- **Vorrücken:** die Linie geht im Takt ihres langsamsten Blocks und dreht sich mit dem Gegner. Besonnene Völker (< 0,5) mit mehr Schützen lassen ihn bis zu 13 s kommen.
- **Treffen:** jeder Block geht an den Gegner. Reiter greifen nach 3 s die Flanke an, bei vielen feindlichen Schützen sofort. Die Reserve geht dorthin, wo ein Block
  unter 55 % fällt oder umgangen wird, spätestens nach 21 s. Reste unter vier Mann schließen sich dem Nachbarn an.
- Rückzug nur einmal je Block. Trupps unter neun Mann bilden neben der Linie keine eigenen Formationen mehr.
- Wo keine Linie stehen kann (Gassen, Klippen, Wasser), bleibt es bei der Trupp-KI (`TacticsAI`).

Gemessen mit `RR_ARGS=-PbigBattle=60 tools/gametests.sh BattleLoadTests` (60 gegen 60, Zeilen `[Load]`): Vorher standen nach drei Minuten noch die Hälfte der Männer in
winzigen Schildwällen herum, bei 45 Rückzügen. Jetzt treffen die Linien nach rund 20 s aufeinander, nach weiteren 45 s ist die Schlacht entschieden. Serverzeit 5–13 ms je Tick.

## Aufbau
- `Tactic`, `Stance`, `FormationLayout` (Plätze, Zuteilung: Offizier vorn rechts, Schilde vorn, Sarissen dahinter,
  Adlerträger in die Mitte), `TacticRules` (Zahlen), `TacticChooser` (KI-Entscheidung) – rein, mit Unit-Tests.
- `Formation` (Anker = Mitte der Frontreihe, Blickrichtung, Modus), `FormationState` (SavedData; nur Spieler-Formationen
  werden gespeichert), `FormationService` (Marsch über echten Pfad, Schwenken, Lücken schließen, **Verengen an Toren**).
- `FormationGoal` ersetzt im Dienst **alle** Goals des Soldaten (werden beim Auflösen zurückgegeben) – so kann kein
  Recruits-Ziel die Reihe sprengen, ohne dass wir Recruits-Interna kennen müssen.
- `TacticsOrders` (Spielerbefehle), `TacticsAI` (Kommandant ohne Spieler: ≥4 Mann einer Fraktion, Feind in 32 Blöcken).
  Umgangene KI-Formationen lösen sich nach ~2 s auf, geschlagene Gegner werden verfolgt.
- Welche Taktik ein Volk kennt: `personality.tactics` in der Kultur-JSON (Rom alle drei, Griechen Phalanx+Schildwall,
  Barbaren Schildwall, Skythen keine).
- Haltung: Attachment `rebuildrome:stance` (synchronisiert), gezeichnet in `StancePoses`.

## Bemalte Schilde
`GearSpec`: `item@farbe;muster/farbe;…|andere Bemalung|…` – je Soldat wird eine Bemalung gezogen (Banner-Muster von
Minecraft und Epic Knights). Rom rot/gelb mit Strahlen, Hopliten je „Stadt“ ein Zeichen, Barbaren bunt.

## Messen und ansehen
- `./gradlew runGameTestServer -PtacticsBalance[=phalanx]` – Schlachten mit/ohne Taktik, Ergebnis `[Balance]` im Log.
- `tools/autotest.sh -Pscene=console` – ferngesteuerter Client: Zeilen an `run/autotest.cmd` anhängen
  (`scene testudo|shieldwall|phalanx|spartans|germans|arrows|battle|charge|legion`, `cam`, `wait`, `shot`, `order`, `quit`);
  Haltungen live nachstellen über `run/stances.properties` + `poses`.

Messung 25.12. (12 gegen 12, je 10 Kämpfe, Überlebende im Schnitt, `-PtacticsBalance=phalanx -PbalanceRuns=10`):

| Phalanx gegen | vorher | jetzt | dieselben Männer ohne Taktik |
|---|---|---|---|
| gallische Krieger (Keil) | 2,2 : 5,4 | 10,0 : 0 | 5–7 : 0,6 |
| Legionäre | 1,5 : 6,9 | 7,1 : 0 | 2 : 2–4 |
| gallische Reiter | 10,5 : 2,4 | 10,2 : 0,8 | 11,7 : 0 |

In großen Schlachten mit Feldherrn (36 gegen 36) gewinnt Rom gegen Griechen weiterhin (`balance.md`).

**Schützen auf „Halten“ (25.12.):** Eigene Bogenschützen und Plänkler weichen einem Gegner höchstens 5 Blöcke von ihrem Platz aus (`military/ArcherPost`), dann stehen sie und schießen. Vorher liefen sie
8 bis 16 Blöcke weit. Am Ausgang ändert das nichts: Sechs Schützen ohne Fußvolk verlieren gegen fünf Krieger in beiden Fällen. Test `archers_on_hold_stay_by_their_post`.

Messung 22.12. (12 gegen 12, Überlebende): Phalanx–Gallier 12:0, Phalanx–Legion 0:8 (ohne Taktik 1:7),
Phalanx–Reiter 8:1 (ohne 12:0), Legion–Bogenschützen 12:0, Germanen–Legion 0:12. **Rom ist insgesamt klar stärker** –
gewollt für den Spieler, gehört aber in die Gesamt-Balance (Punkt 5 der Liste).

## Ideen für später
Kreis der Skythen, Orbis (Rundumverteidigung), Sold/Moral-Einfluss.
