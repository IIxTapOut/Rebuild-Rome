# Konzept: Der Bürgerkrieg (Ideen)

**Gebaut am 25.12.2026**, Beschreibung: `../systeme/buergerkrieg.md`. Weggelassen: der Fluss als Ort, Verhandlungen einzelner Städte, Nachfolge des Kaisers. Der Rest dieser Seite ist der Stand vorher.

Stand 25.12.2026. Finn (25.12. 09:25): „Notiere deine Ideen zum Bürgerkrieg mal.“ Vorher kommen Triumphzug, Spiele und das Leben in Rom (`rom-lebt.md`).

**Heute:** Ein Konsul erklärt Rom den Krieg (`senate/Rubicon`), besiegt die 56 Mann der Garnison, steht auf dem Forum und ist Kaiser. Rom greift nie an, niemand nimmt Partei,
und als Kaiser gibt es nichts Neues zu tun. Die ganze Schlacht um Rom hat noch niemand gespielt.

## 1. Vorspiel: Wer steht auf wessen Seite?
- **Feldherren mit Namen** (4 bis 6), jeder mit eigener Legion, Heimat und Neigung, zum Beispiel „Titus Labienus, 24 Mann, hält zu den Optimaten“. Sie sitzen auch in der Senatssitzung.
- Als Konsul wirbt man sie: Geschenk, Versprechen (Provinz, Amt, Beute), gemeinsamer Feldzug, hohe Gunst bei den Feldherren. Man sieht ihre Neigung, aber nicht ganz sicher.
- Vor dem Rubikon zeigt der Senat eine Übersicht: wer kommt mit, wer bleibt neutral, wer kämpft für Rom. Wer viele Versprechen gibt, muss sie als Kaiser einlösen.
- **Zeichen der Krise:** Tumulte auf dem Forum, Briefe von Freunden, ein Ultimatum des Senats („Entlass dein Heer“). Annehmen heißt Frieden und Verlust an Macht, ablehnen heißt Krieg.

## 2. Der Rubikon als Ort
- Ein Fluss oder Grenzstein auf der Straße vor Rom. Wer mit Soldaten hinübergeht, löst den Krieg aus. Rückfrage vorher, danach „Alea iacta est“.

## 3. Der Krieg, etwa drei bis fünf Spieltage
1. **Rom schlägt zu:** Ein Heer unter einem treuen Feldherrn zieht gegen die Stadt des Spielers (`CampaignService` kann Heere auf Straßen, `FieldCommand` führt sie).
2. **Städte entscheiden sich:** Verbündete Dörfer und Provinzen wählen nach Ruf eine Seite, schicken Hilfstruppen oder sperren die Tore.
3. **Feldschlacht vor den Toren:** Roms Hauptheer stellt sich 300 bis 400 Blöcke vor der Stadt. Verbündete Feldherren kommen mit. Ziel 60 bis 90 Mann je Seite (Großschlachten kosten 7 bis 15 ms je Tick, `taktiken.md`).
4. **Kampf um Rom:** Tor, Straße, Forum in drei Abschnitten statt „alle Wachen töten“. Fällt ein Abschnitt, zieht sich die Garnison zurück. Zivilisten sind in den Häusern.
   Mit den Belagerungen (`projekte/belagerungen.md`) kämen Rammbock und Leitern dazu, ohne sie öffnen Freunde in der Stadt nachts ein Tor (wenn die Popularen zu dir halten).
5. **Auswege:** jederzeit Verhandlung (Amnestie gegen Geld und Ämter), Überlaufen einzelner Feldherren nach gewonnenen Schlachten, Flucht des Senats nach Osten.

## 4. Ende
- **Sieg:** Einzug durch Rom als Triumph, Krönung in der Curia. Wahl: Milde (Senatoren bleiben, langsamer Aufbau von Gunst) oder Proskriptionen (Geld sofort, dafür Verschwörer).
- **Niederlage:** Verlust von Amt und Feldherren, Buße, die eigene Stadt bleibt. Nie ein verlorener Spielstand.

## 5. Kaiserzeit: warum es danach weitergeht
- **Rivalen:** Alle 10 bis 15 Tage erhebt sich ein Statthalter oder unzufriedener Feldherr, je nach Zufriedenheit der drei Gruppen. Er hat ein Heer und eine Provinz.
- **Verschwörung:** Hinweise in Rom (ein nervöser Senator, ein Brief), dann ein Anschlag, wenn man sie übersieht. Leibwache und Turm im eigenen Haus helfen.
- **Aufgaben des Kaisers:** Provinzen Statthalter geben, Getreide für Rom, Spiele, Bauten, Grenzen. Ein Regler für Steuern mit Folgen für die Gunst.
- **Nachfolge:** Kaiser können abdanken und mit einem Bonus als Tribun neu beginnen (nur Idee).

## Technik und Leitplanken
- Neu: `senate/civil/` mit `General`, `CivilWarState`, `CivilWarRules` (rein, Unit-Tests), Schlachten über vorhandene Feldzüge.
- Immer nur ein echtes Heer gleichzeitig in Spielernähe, alles andere wird gerechnet.
- Alles abschaltbar: `senate.rubicon` wie bisher, dazu „einfacher Bürgerkrieg“ (heutige Fassung), Dauer und Stärke der Heere, Rivalen aus.
- **Balance zuerst messen:** Heute stehen 56 Mann gegen eine Armee von 30 bis 50. Ob das zu leicht oder zu schwer ist, weiß noch niemand.

## Vorschlag für die Reihenfolge
1. Schlacht um Rom einmal ganz durchspielen und messen, 2. Feldherren mit Seiten, 3. Heer gegen die eigene Stadt und Feldschlacht, 4. Kampf um Rom in Abschnitten, 5. Kaiserzeit.
