# Bürgerkrieg und Kaiserzeit

Aus dem Konzept `../konzept/buergerkrieg.md`. Code: `rome/civil/` (Zahlen ohne Minecraft in `CivilRules`, Ablauf in `CivilService`, Schlachten in `CivilBattle`), Menü `client/CivilScreen`.
Öffnen: Knopf im Senat (Reiter „Ämter“), `/rom feldherren` oder `/rom reich`, Schreibstube.

## Die Feldherren
Fünf Männer führen die Legionen (`General`). Zwei trifft man in Rom, den anderen schreibt man ab dem Prätor.

| Feldherr | Männer | von sich aus | will für sein Schwert |
|---|---|---|---|
| Varro (Rom) | 24 | wartet ab | einen Triumphzug (90 D) |
| Messalla (Rom) | 14 | wartet ab | das höchste Amt (Gunst der Optimaten −12, der Popularen −5) |
| Labienus | 26 | hält zu Rom | eine Provinz (15 % der Steuern des Reichs) |
| Ventidius | 20 | wartet ab | Land für Veteranen (Weizen, Holz, Stein) |
| Caecina | 18 | wartet ab | 160 D, und er geht zum Stärkeren |

- **Neigung** −100 bis 100: ab 25 zieht er mit, ab −12 kämpft er für Rom. Sie kommt aus Geschenken (das erste zählt am meisten), einem **Versprechen** (+28), der Gunst der Feldherren und seiner Partei, bei Varro und Messalla aus dem
  Verhältnis in Rom (`roemer.md`), aus Siegen über fremde Städte und aus dem Verlauf des Kriegs. Der Rivale macht nie mit.
- Man sieht die Neigung nur ungefähr. Genau weiß man sie von Freunden, mit einem Spion (`fachleute.md`) und im Krieg.

## Der Krieg
1. **Beginn:** im Senat („Überschreite den Rubikon“) oder durch das **Ultimatum**, das ein Konsul mit mindestens 20 Soldaten bekommt (`ereignisse.md`). Beide Seiten werden genannt.
2. **Rom greift an:** alle drei Tage zieht ein Heer gegen die Stadt des Spielers (`feldzug.md`). Zurückgeschlagen zählt es als Sieg, geplündert als Niederlage.
3. **Das Heer im Feld:** 16 bis 40 Mann unter dem entschlossensten Feldherrn Roms lagern rund 120 Blöcke vor der Mauer auf dem Weg zur Stadt des Spielers. Der Ort steht im Menü. Solange es steht, ergibt sich Rom nicht.
4. **Der Kampf um Rom:** Tor (18 Mann), Straße (16), Forum (22 mit dem Feldherrn). Sie stehen an dem Tor, zu dem man geht. Ein Abschnitt fällt, wenn drei Viertel gefallen sind, die Hälfte der übrigen sammelt sich beim nächsten. Mögen einen die
   Popularen (Gunst ab 25), öffnet jemand das Tor, und dort steht nur die Hälfte. Wer zwei Tage nicht kommt, verliert einen Abschnitt wieder.
- **Verbündete Feldherren** kommen mit bis zu 26 Mann in jede dieser Schlachten und kämpfen selbstständig. Was sie verlieren, fehlt ihnen danach.
- **Gladiatoren** der eigenen Schule (`gladiatorenschule.md`) kommen im Kampf um die Stadt dazu, bis zu vier.
- **Farben:** Die Männer des Senats tragen Blau, die eines Usurpators Grün, die eigenen Rot.
- **Sieg und Niederlage** verschieben die Neigung aller. Eine Schlacht ist verloren, wenn der Spieler darin fällt. Um Gnade bitten kann man immer (150 D, zurück zum Quästor), nach drei Niederlagen zum halben Preis.
- Im Krieg gibt es keine Spiele und Sitzungen in Rom, und während der Kämpfe sind die Bürger in ihren Häusern.

## Der Kaiser
- **Das Ende:** Messalla fragt, was mit den Besiegten geschieht (verzeihen, Listen aushängen, Fest). Versprechen müssen in acht Tagen eingelöst werden. Wer sein Wort bricht, macht sich diesen Feldherrn zum Feind (−70).
- **Regieren:** Steuern (18, 38, 60 D am Tag) und drei Ausgaben (0, 8, 18 D): Getreide für die Popularen, Sold für die Feldherren, Ämter für die Optimaten. Nichts senkt die Gunst, viel hebt sie, alles nutzt sich ab. Das Geld liegt in der Kasse
  beim Tribut der Provinzen.
- **Ein zweiter Kaiser:** Der unzufriedenste Feldherr kann sich erheben, frühestens sechs Tage nach dem letzten Ärger, nie, wenn alle über 10 liegen. Er lagert bei einer Provinz, die dann unruhig wird, oder im Land um Rom. Nach sechs Tagen
  steht er vor der Stadt, und es kommt kein Geld mehr herein.
- **Verschwörer** bei schlechter Gunst der Optimaten oder nach den Listen: ein Zettel von Livilla. Wer ihn verbrennt, bekommt nachts Besuch.
- **Aufruhr** bei Gunst der Popularen unter −20.

## Technik
- `CivilState` je Spieler. Soldaten sind nur da, wenn der Spieler nahe ist, und werden nie von der Platte geladen (`onJoin`). Neue Schlacht: `CivilState.Army` füllen, den Rest macht `CivilBattle.army`.
- Der Ort im Feld wird erst gesucht, wenn das Land geladen ist (`settle`), dazu ein Lager aus `ArmyCamp`. Auf dem Forum sucht `square` die weiteste freie Fläche, in der Mitte stehen oft Denkmäler.
- Während des Kampfs füllt sich die Garnison Roms nicht auf (`CivilService.holds`), und `ConquestService` überlässt Rom diesem System (`contested`).
- Die gegnerische Fraktion für Usurpatoren und Mörder heißt „Usurpator“.

## Einstellungen
Einstellungen → „Rom und Senat …“: `senate.civilWar` (aus: Wer Roms Wachen besiegt, ist Kaiser, wie früher), `senate.civilStrength` (Größe der Heere, 0,25 bis 2), `senate.usurpers` (0: keine Usurpatoren und Verschwörer).

## Tests
Unit `CivilRulesTest`; GameTests `CivilGameTests` (Briefe, Krieg, Feldschlacht, Kaiser, Mörder) und `RomeWar` am Ende von `RomeGameTests` (alle drei Abschnitte in der gebauten Stadt, jeder Mann steht, wo man gehen kann). Konsole: `civil war`,
`civil own <wer|all> <n>`, `civil here`, `civil beaten`, `civil section <n>`, `civil kill`, `civil crown`, `civil rise <wer>`, `civil days <n>`, `civil daggers`, `civil report`; `rome office <n>`, `rome like <n>`.

## Offen
Die Stärke der Heere ist gerechnet, nicht erspielt. Nach Finns Probespiel prüfen.
