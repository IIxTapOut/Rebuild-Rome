# Der Senat

Code: `senate/`, Menü `client/SenateScreen`. Regeln ohne Minecraft in `SenateRules`, Zahlen dort ändern. Öffnen: Konsul oder Senator in der Curia anklicken, `/senat`, Knopf im Brief.

## Ablauf
1. **Start:** Tribun vor den Toren. Der Konsul gibt Gründungsauftrag, Groma, Bauwerkzeug, Vorratslager, Brot, Fackeln, Denare und vier Soldaten für zehn Tage (`RomeWelcome`).
2. **Ansehen** 0 bis 100 und **Gunst** bei drei Gruppen (−50 bis 50): Optimaten 120 Sitze, Popularen 110, Feldherren 70. Taten zählen von selbst (`Deeds.count` → `SenateService.deed`).
3. **Aufträge:** drei zur Wahl, zwei zugleich, neue alle drei Tage per Brief. Lieferungen gehen aus der Tasche oder dem Lager.
4. **Ämter:** Quästor, Ädil, Prätor, Konsul. Nötig sind Stadtstufe 1 bis 4, Ansehen 20/35/50/65 und eine gewonnene Wahl in Rom.
5. **Abstimmungen:** 300 Sitze, Mehrheit ab 151. Vorher umwirbt man Gruppen mit Geschenken (7 %, zweimal) und Versprechen (10 %, acht Tage Zeit). Das Glück (±4 %) wird beim Einbringen gezogen.
6. **Anträge:** Zuschuss (Quästor), Spiele (Ädil), Legion leihen (Prätor), Krieg, Frieden, Bündnis und „Vater des Vaterlandes“ (Konsul, Ansehen 90).
7. **Rubikon** (`Rubicon`): Ein Konsul erklärt Rom den Krieg. Was dann kommt, steht in `buergerkrieg.md`. Mit abgeschaltetem Bürgerkrieg reicht es, die Garnison zu besiegen und auf dem Forum zu stehen. Wer scheitert, bittet um Gnade
   (150 Denare, zurück zum Quästor).

- Krieg ohne Senat ist erlaubt, kostet aber 6 Ansehen. Mit Rom selbst verhandelt man nur im Senat.
- Ohne Rom in der Welt (oder abgeschaltet) kommen die Titel wie früher aus der Stadtstufe (`OfficeService`).
- KI-Kriege, Dorfaufträge, Überfälle und Hilfstruppen lassen Rom aus (`SenateService.isRome`).

- Räume im eigenen Haus helfen im Senat, siehe `haus-in-rom.md`.

## Einstellungen
Im Spiel unter Einstellungen → „Rom und Senat …“ (`daysToElection` nur in der Datei).

| Schalter | Wirkung |
|---|---|
| `senate.enabled` | ganzes System aus |
| `senate.elections` | aus: Ämter kommen von selbst, sobald alles erfüllt ist |
| `senate.votes` | aus: Anträge gelten ohne Abstimmung |
| `senate.byLetter` | an: Wahlen und Abstimmungen von überall |
| `senate.lenient` | an: nichts kostet Ansehen |
| `senate.civilWar`, `senate.civilStrength`, `senate.usurpers` | siehe `buergerkrieg.md` |
| `senate.rubicon`, `senate.outfit` | Finale, Ausstattung am Anfang |
| `senate.speed`, `senate.daysToElection` | Tempo des Ansehens, Wartezeit bis zur Wahl |

## Tests
`SenateRulesTest`, `SenateGameTests` (ganzer Weg vom Tribun zum Kaiser, vereinfachte Fassung).
