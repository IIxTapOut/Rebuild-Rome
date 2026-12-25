# Reisewagen

Wagen zwischen Rom und den eigenen Städten (Konzept: `konzept/rom-und-reich.md`, Baustein 2). Code: `rome/travel/`, Bild `client/stage/CarriageRenderer`, Seite und Fahrt `client/TravelScreen`, Textur `tools/carriage.py`.

## Im Spiel
- An **jedem Stadttor Roms** und **beim Rathaus jeder eigenen Stadt** wartet ein Planwagen mit zwei Pferden und Kutscher. Rechtsklick öffnet die Ziele: Rom und alle Städte, in denen man Mitglied ist.
- Fahrgeld: 3 Denare und einer je 400 Blöcke, mal Preisregler (`fare`). Bei 900 Blöcken also 5.
- **Es kommt mit:** das eigene Reittier, bis zu 16 Soldaten, die einem folgen und in der Nähe stehen (Reiter samt Pferd), Tiere an der Leine. Wer Wache hält, bleibt.
- Nach Rom kommt man an dem Tor an, das der Abfahrt am nächsten liegt.
- Nicht mitten im Kampf (8 Sekunden nach dem letzten Treffer). Wer den Rubikon überschritten hat und nicht Kaiser ist, kommt nicht mehr nach Rom.
- Steht man das erste Mal mit einem Wagen in der eigenen Stadt, nennt eine Zeile im Chat den Platz.

## Technik
- **Platz (`find`, `room`):** 9 × 3 Blöcke eben, frei bis 4 Blöcke hoch. In Rom neben der Torstraße, sonst in Ringen ab 8 Blöcken um das Rathaus. Alle 5 Sekunden wird nachgesehen: Hat jemand dort gebaut, zieht der Wagen um.
- **Entität `Carriage`:** wird nie gespeichert und verschwindet von selbst, wenn `CarriageService` sie 15 Sekunden lang nicht bestätigt. Sie steht nur, solange ein Spieler näher als 72 Blöcke ist.
- **Fahrt:** Der Vorhang fällt, das Land am Ziel wird geladen (`WAY`-Ticket, 4 Chunks rundum), frühestens nach 28 Ticks und erst wenn es da ist, kommt der Spieler an (spätestens nach 30 Sekunden). Dann meldet der Server
  `arrived`, und der Vorhang hebt sich. Unterwegs ist man unverwundbar.

## Einstellungen
`rome.carriage` (Einstellungen → „Rom und Senat …“ → „Reisewagen“).

## Tests
GameTest `TravelGameTests` (Platz, Fahrgeld, wer mitkommt und wer nicht, beide Richtungen). Konsole: `travel stand <Ort>` (−1 = Rom), `travel open`, `travel ride <Ort>`, `trade city <x> <z>` gründet eine Stadt.
Das Reiten des Spielers selbst ist im Client geprüft, weil Testspieler nicht reiten können.
