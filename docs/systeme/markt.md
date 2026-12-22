# Marktplatz (Forum Venalium)

Finn (22.12. 23:49): Rohstoffe für Denare kaufen, zu Preisen, die zum Rest der Wirtschaft passen. (23.12. 00:03): Krieg soll so viel bringen, dass man
damit wirklich reich wird und viel kaufen kann, wie Cäsar in Gallien.

- **Bauen:** Bauplan `civic/mercatus` im Paket Roma, 27 × 25, rund 1.000 Blöcke, Ansehen +4. Der Händler (Mercator) erscheint hinter dem Lesepult.
- **Kaufen:** Rechtsklick auf den Händler oder Rekrutierungstafel → „Rohstoffe“ → „Marktplatz“. Fünf Stände: Stein, Ton und Holz, Metall, Vorräte, Luxus.
  Menge ×1, ×8, ×32; Lieferung in den Staatsspeicher (füllt das Lagerhaus) oder in die Tasche. Luxus geht immer in die Tasche. Rechtsklick auf eine
  Ware nimmt 64 aus dem Speicher.
- **Bezahlen:** erst aus der Tasche, dann aus dem Lagerhaus der Stadt.
- **Preise:** `data/rebuildrome/rebuildrome/market/*.json`, je Posten Ware, Menge, Preis, ab welcher Stadtstufe. Markthalle, Hafen, Forum und die
  Fähigkeiten für Händlerpreise wirken auch hier, zusammen höchstens 25 % (sonst ließe sich gekauftes Gold mit Gewinn prägen). Dazu der Preisregler.
- Der Markt kauft nichts an. Überschuss verkauft man bei fremden Händlern, deren Tagesvorrat begrenzt ist.
- Preise neu prüfen: `python3 tools/economy.py` (was jeder Bau kosten würde), `CityMarketRulesTest` (Prägen, Weiterverkauf, Krieg), GameTest
  `the_market_sells_for_denarii`. Autotest: `marketmenu <Stand>`.
- **Technik:** `trade/market/`. Wer den Bauplan ändert, muss das Lesepult behalten: Der Händler steht dort, wohin es zeigt.
