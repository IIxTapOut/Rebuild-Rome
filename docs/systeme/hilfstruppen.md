# Hilfstruppen (Auxilia)

Finn (22.12.): eroberte oder verbündete Völker stellen eigene Einheiten.

- **Wer Männer schickt:** jede **Provinz** (eroberte Stadt) und jede **verbündete** Stadt. Seite „Hilfstruppen“ an der Rekrutierungstafel, links das Volk
  wählen, rechts den Krieger.
- **Wie viele:** Provinz 2 + 2 × Stadtstufe, Verbündete 1 + Stadtstufe. Jeden Tag kommt ein Drittel nach, nach drei Tagen sind alle wieder da.
- **Was sie kosten:** nur Denare, die Waffen bringen sie mit (Ausrüstung aus ihrer Kultur-JSON). Plänkler ab 5, Krieger ab 8, Reiter ab 17, Elite 36;
  Provinzen ein Viertel billiger, Rabatte der Prachtbauten und Fähigkeiten gelten wie bei der Legion. Eine Kaserne brauchen sie nicht.
- **Welche:** Einheiten bis zur Stufe der Stadt, Elite nur aus Städten ab Stufe 4.
- **Platz:** eigene Plätze neben der Legion, halb so viele wie deren Obergrenze (Vicus 2 … Caput Imperii 25). Die Legion verliert dadurch nichts.
- **Im Heer** zählen sie mit: Befehle, Formationen, Übungsplatz, Erfahrung, Annona. In der Übersicht steht ihr Name in der Farbe ihres Volks.
- **Treue:** Geht die Provinz verloren oder zerbricht das Bündnis, ziehen ihre Männer ab.

Der Reiz: Rom fehlen berittene Bogenschützen, Falxkämpfer oder Spartiaten. Wer sie will, erobert oder verhandelt.

**Code:** `military/recruit/Auxilia{Rules,State,Service}`, Seite in `client/RecruitmentScreen` (Reiter 4). Neue Völker sind mit ihrer Kultur-JSON sofort dabei.
**Tests:** Unit `AuxiliaRulesTest`, GameTest `provinces_and_allies_send_auxiliaries`, Bild mit `auxiliamenu` in der Testkonsole.
