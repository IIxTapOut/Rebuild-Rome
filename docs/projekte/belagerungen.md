# Projekt: Belagerungen (zurückgestellt)

Stand 25.12.2026. **Nicht Teil des Spiels.** Der Code liegt nur auf dem Branch `projekt/belagerungen`, `main` enthält nichts davon.
Finn hat das Thema am 25.12. zurückgestellt, um zuerst Rom als eigene Stadt mit Senat anzugehen.

## Idee
Ummauerte Orte (Hügeldörfer der Gallier, Thraker und Illyrer, alle Hauptstädte, die eigene Stadt) schließen ihre Tore, sobald Feinde nahen und
jemand zur Verteidigung da ist. Hinein kommt man mit Rammbock, Sturmleitern, Axt oder Sprengstoff. Heere ohne Spieler helfen sich selbst.

## Was auf dem Branch liegt (Paket `siege/`)
| Teil | Stand |
|---|---|
| Tore finden, schließen, abnutzen, brechen, nach einem Tag flicken (`Strongholds`, `GateService`, `TownGate`) | läuft; alle 9 Torhäuser der Hauptstädte und die Dorftore der drei Völker in allen vier Richtungen geprüft |
| Sturmleitern (`Scaling`, `ScaleGoal`, `ScalingLadderItem`) | läuft; 8 Mann nach 591 Ticks über einer 5 Blöcke dicken Mauer |
| Rammbock (`BatteringRam`, `CrewGoal`, Modell, Bausatz) | fährt mit 6 Mann vor, schlägt aber noch nicht zu |
| Heer der KI (`SiegeWorks`) | baut Ramme und Leitern, steigt aber nicht hinauf |
| Texturen, Modelle, Rezepte, Texte (`tools/siege.py`) | gezeichnet, im Spiel noch nie angesehen |
| Schalter „Belagerungen" in den Einstellungen | da (`siege.gates`) |

## Offene Fehler (drei von fünf Tests in `SiegeGameTests` sind rot)
1. **Rammbock bleibt 5,1 Blöcke vor dem Tor stehen.** Bei 1,8 Breite endet die Wegsuche schon rund 2 Blöcke vor dem Ziel. Lösung: nur bis etwa 7 Blöcke
   vor das Tor per Wegsuche, das letzte Stück geradeaus schieben (`setDeltaMovement` wie beim Ausrichten).
2. **Explosionen treffen das Tor nicht.** Der Torblock ist so fest, dass er nie in `getAffectedBlocks()` steht. Lösung: Tore über den Abstand zur Explosion suchen.
3. **Männer der KI steigen nicht auf die Leitern**, weil `TacticsAI` sie in eine Formation stellt und `Scaling.fit` Männer in Formation auslässt.
   Lösung: Solange das Tor hält und draußen kein Feind steht, Formationen ohne Spieler auflösen und `rebuildrome_free_until` verlängern.

## Danach
- Mit Feldzügen und Überfällen abstimmen: `CampaignRules.BATTLE_LIMIT` (4800 Ticks) reicht für eine Belagerung vermutlich nicht, `MarchGoal` versetzt steckengebliebene Männer.
- Voller Testlauf, im Client ansehen, Bild an Finn, `docs/systeme/belagerung.md`, CHANGELOG.

## Weitermachen
```
git fetch && git switch projekt/belagerungen && git merge origin/main
tools/gametests.sh SiegeGameTests
```
