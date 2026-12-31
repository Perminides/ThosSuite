# Health-Migrations-Log

**Charakter dieses Dokuments:** Übergabe an das September-Ich. Kein Dokument, das Perminides
lesen wird — es ist die Notiz an den Entwickler-Instanz, die beim Cutover von Fitbit auf
Google Health die Arbeit fortsetzt. Hier stehen die getroffenen Entscheidungen *und warum*,
die offenen Punkte und der grobe Plan. Bewusst ausführlich.

**Stand:** 05.07.2026. Fitbit-Web-API wird im **September 2026** abgeschaltet (genaues Datum
laut Google TBD). Ab dann liefert nur noch die Google-Health-API Daten.

**Aktueller Zustand:** Fitbit ist **Master** (holt, zeigt Review-Dialog, speichert Punkte).
Health läuft als **stiller Schatten** mit: holt dieselben Tage, vergleicht Roh-Schritte und
Roh-Rad-km, zeigt ein Popup nach dem Fitbit-Popup, loggt eingedampft in eine eigene Datei.
Health schreibt **nichts** in die DB und hat **keinen** Dialog.

---

## 1. Die zentrale, unbequeme Erkenntnis (Schritte) — NICHT neu aufrollen

**Keine API-Methode reproduziert die App-/Uhr-Zahl.** An sauberen Ein-Quellen-Tagen liefern
`list`, `reconcile` und `dailyRollUp` **exakt dieselbe** Zahl — und die liegt **konstant ~1 %
unter** dem, was die Uhr und die Health-App anzeigen (Beispiel 17.06.: App/Uhr 17013,
API 16836, Δ 177). Empirisch bewiesen mit `StepsListSum` (eine Quelle, Charge 6, `list` = 16836
= die anderen).

Wichtige Konsequenzen, damit das September-Ich nicht dieselben Sackgassen erneut abläuft:

- ~~**Die Lücke ist NICHT die Nicht-getragen-Kürzung.**~~ **WIDERLEGT, siehe Abschnitt 13.**
  Der Schluss lautete: `reconcile` hat keine solche Klausel und liefert trotzdem denselben Wert wie
  `dailyRollUp`, also kann es die Kürzung nicht sein. Der Schluss war falsch — die Kürzung sitzt
  nicht in der Methode, sondern im gemeinsamen Datenspeicher, aus dem alle drei Methoden lesen.
- **Die App liest nicht über die öffentliche API**, sondern über einen internen Erstanbieter-Kanal
  (mutmaßlich). Cache wurde ausgeschlossen (App-Daten gelöscht, neu geladen → weiterhin 17013).
- **Health Connect** ist eine *separate*, gerätelokale Quelle und liegt **über** der Uhr (zählt
  noch höher). Also auch nicht die Uhr-Zahl. Für die Windows-Suite ohnehin nicht erreichbar
  (Android-lokal). Als Weg **verworfen**.
- **Die alte Fitbit-Web-API trifft die App exakt** (17013 = 17013). Sie stirbt aber im September.

**Hoffnung, aber nicht darauf bauen:** Googles eigene Doku sagt, der „Reconciled Stream" solle
die App treffen — tut er messbar nicht. Dazu läuft ein **Known Issue** in der Google-Health-
Community („Google Health app daily steps sometimes differ from legacy Fitbit Web API tracker
steps"), aktiv in Bearbeitung. Es ist also gut möglich, dass sich die ~1 % noch von allein
schließen. **Genau das ist der Zweck des Vergleichs-Popups:** Es sensibilisiert täglich, und
wenn es von „Δ -177" auf „identisch" springt, hat Google den Bug gefixt.

**Das ungelöste Kernproblem:** Am letzten Wochentag steuert Perminides live nach der Uhr. Läuft die
Suite auf Health, verbucht sie ~1 % weniger → Uhr sagt „geschafft", Suite sagt „knapp verfehlt".
Über die API nicht lösbar. **Entscheidung vertagt:** die ~1 % akzeptieren (Wochenziel großzügig
setzen) *oder* auf Googles Fix warten. Ein fester Sicherheitsabschlag hilft nur bedingt, weil die
Lücke schwankt (0,1–1,8 %) und an Mehrquellen-Tagen sogar die Richtung dreht (Health höher).

---

## 2. Methodenwahl

**Schritte → `dailyRollUp`.** Ein POST über den Bereich, `windowSizeDays: 1`, ein Bucket pro
Tag. Gründe: Google zieht die Tagesgrenze selbst (zeitzonen- und DST-fest, „näht" den lokalen
Tag über Zeitzonensprünge — urlaubsfest), keine eigene Grenzberechnung, keine Paginierung. An
sauberen Tagen ohnehin identisch zu `reconcile`/`list`, also kein Genauigkeitsverlust.
`reconcile` wurde geprüft und verworfen: keine bessere App-Treue, dafür Paginierung + selbst
gezogene Tagesgrenze + spürbar langsamer.

**Wichtig — Fehlt ≠ Null:** Ein Tag, der im Rollup **fehlt**, heißt „nicht getragen / nicht
synchronisiert", **nicht** 0 Schritte. Niemals zu 0 machen — das würde eine erfüllte Woche
zerreißen. `countSum: "0"` dagegen ist eine echte Null.

**Aktivitäten → `list`.** Die einzige Methode, die `exerciseType` und Distanz **pro Aktivität
einzeln** liefert (`reconcile` fasst zusammen).

**Dokumentierter Bruch (bewusst):** Schritte über `dailyRollUp` (rekonziliiert), Aktivitäten über
`list` (roh, pro Quelle, **ungemerged**). An Mehrquellen-Tagen (Health Connect schreibt mit)
zählt `list` Aktivitäten potenziell **doppelt**. Aktuell tolerierbar, weil im Schatten und weil
Perminides das Handy-Tracking abschalten will. **Beim Master-Umbau auflösen** — entweder `reconcile`
für Aktivitäten (mit Verlust der Einzel-Provenienz) oder `list` mit eigener Deduplizierung.

---

## 3. Aktivitäts-Übersetzung — die drei stillen Killer

Alle in der Lese-DTO `Exercise` gekapselt. Das war der aufwändigste Teil der Analyse.

1. **`exerciseType`-Enum → die Fitbit-Fälle.** Google liefert einen stabilen Enum, **nicht** die
   alten Freitext-Strings. Gesicherte Zuordnungen: `WALKING`, `SPINNING`, `BIKING`,
   `OUTDOOR_BIKE`, `WORKOUT`. **„Sport" noch NICHT gesehen** — Enum-Wert offen, beim ersten
   Sport-Tag ablesen. Unbekannte Typen fallen in den `default`-Zweig → Alert „ignoriere
   Aktivität X" (dort den **`exerciseType`** zeigen, nicht den lokalisierten `displayName`, weil
   man den Wert direkt in den Code übernehmen können will). **Keine erschöpfende Enum-Tabelle
   bauen** — Google kann neue Typen nachziehen; der `default`-Zweig ist die einzige robuste
   Behandlung. Bewusst verworfen.
2. **Millimeter → Kilometer.** Google liefert `distanceMillimeters`. Naiv weiterrechnen =
   Faktor-Million-Fehler (1,63 km stünden als 1633641 da). Gekapselt in `Exercise.distanceKm()`.
3. **UTC + Offset → lokaler Tag/Zeit.** Die `exercise`-Antwort liefert `interval.startTime` in
   **UTC** plus `startUtcOffset` (z. B. `"7200s"`) — **ohne** fertige lokale Zeit (anders als
   Schritte, die `civilStartTime` mitbringen). Der Offset ist der zum *Aufzeichnungszeitpunkt am
   Ort* geltende (urlaubsfest: in Japan liefert Google +9h). Gekapselt in `Exercise.localDate()`;
   die lokale Uhrzeit rechnet das Log selbst aus den beiden Rohfeldern.

**Schritte pro Aktivität (`metricsSummary.steps`):** vorhanden bei manchen Typen (Gehen),
**fehlend** bei Spinning/Biking (Feld wird weggelassen, nicht 0). Nullbar — **fehlend ≠ 0**.
- Der alte **Spinning-Abzug ist tot**: Google liefert keine Spinning-Schritte, also gibt es
  nichts abzuziehen. Die Logik muss **entfernt** werden (nicht „so lassen" — sie läse sonst ein
  fehlendes Feld und wäre toter Code).
- Aber: gewünscht ist eine **Warnung**, falls eine punkte-erzeugende / null-erwartende Aktivität
  jemals `steps != 0` trägt. Deshalb bleibt `steps` als **Wächter-Feld** in der DTO. Der Check
  gehört in den künftigen PointsCalculator (nur dort liegt das Wissen, welche Aktivität Punkte
  erzeugt): warnen bei BIKING, OUTDOOR_BIKE, SPINNING, WORKOUT; **nicht** bei WALKING/Sport
  (die laufen durch).

---

## 4. OAuth / Auth-Modell (anders als Fitbit!)

- **Statisches Refresh-Token.** Google rotiert das Refresh-Token **nicht** (Fitbit tat es bei
  jedem Refresh — daher dort die beschreibbare JSON-Datei). Health: nur lesen, in place refreshen,
  **nichts** zurückschreiben.
- **Access-Token 1h** (Fitbit 8h) — egal, wir holen einmal täglich und refreshen ohnehin.
- **Haltbarkeit gesichert:** App-Status **„In production", unverifiziert**, restricted Scope,
  Personal-Use-Ausnahme (<100 Nutzer). Das ist Googles dokumentierter Eigengebrauchs-Pfad —
  **keine** Verifizierung/CASA nötig. Refresh-Token dauerhaft gültig bei regelmäßiger Nutzung
  (verfällt nur nach 6 Monaten Nichtnutzung; die 7-Tage-Regel gilt **nur im Testing-Modus**, wir
  sind in Production).
- **Credentials in der Config:** `healthClientId`, `healthClientSecret`, `healthRefreshToken`.
  Einmal von Hand gesetzt, aus Suite-Sicht read-only (wie `tmdb.v4.accessToken`). Keine Datei,
  keine Rotation.
- **Ersteinwilligung:** über das eigenständige Tool `scripts.GoogleHealthConsent` — pures JDK
  (Loopback-Listener + PKCE, `access_type=offline`, `prompt=consent`, `S256`), **keine** Google-
  Bibliothek, Desktop-OAuth-Client. Gibt das Refresh-Token auf der Konsole aus, wird von Hand in
  die Config gelegt. **Kein Wegwerf-Skript** — stehende Reaktivierungs-Utility, aufheben.
- **Bruno / externe Abfragen:** Desktop-Client-Token + Desktop-Credentials nutzen (nicht den
  Playground-Web-Client — der kann verfallen). Token und Credentials nie über Kreuz mischen.
- **Google-Cloud-Projekt:** `thos-suite`, Health API aktiviert, Scope
  `activity_and_fitness.readonly` (restricted).

---

## 5. Health-Connect-Rauschen (Kontext für September)

- Seit **19.06.** (Akku der Uhr war leer) trackt das **Smartphone** Schritte über Health Connect
  und schreibt in den rekonziliierten Strom. Das erzeugt Mehrquellen-Tage: `reconcile`/`dailyRollUp`
  laufen dort auseinander, `list` zählt doppelt.
- Perminides will das Handy-Schreibrecht für Schritte entziehen. Das bereinigt **nur künftige** Tage,
  nicht die Historie (die schreibt man nicht um).
- **Fitbit-Web-API hat auf Mehrquellen-Tagen ein GRÖSSERES Problem:** sie revidiert rückwirkend
  (Tracker-Priorität überschreibt Handy-Schritte; 19.06.: Import-Zeitpunkt 7198 → heute 2728).
  „Fitbit war immer konsistent" stimmt für solche Tage also nicht. → Anmerkung Perminides: Das stimmt
  nicht! Die 2728 war schon immer die Antwort der Fitbit-Api. Ich habe das vermutlich manuell angepasst.

---

## 6. Was gebaut wurde (Dateien & Orte)

**Bleibender Kern (`app.activity`, wird der Master):**
- `app.activity.model.Exercise` — unveränderliche Lese-DTO (Record). Kapselt `distanceKm()` und
  `localDate()`. *(Exercise wird von Perminides ins `model`-Unterpaket verschoben; `ApiClient`
  braucht dann den passenden Import.)*
- `app.activity.ApiClient` — Health-Client: refresh (aus Config), `fetchDailySteps` (dailyRollUp),
  `fetchActivities` (exercise-list, paginiert). *(Methode `MAPPER_readTree` hat hässlichen Namen →
  umbenennen auf `parse`.)*

**Übergangsgerüst (stirbt im September):**
- `app.fitbit.FitbitDayProjection` — Record, minimale öffentliche Projektion der geholten Fitbit-
  Rohwerte (Datum, Schritte, Aktivitätsliste). **Der einzige Fitbit-Eingriff.**
- `DataFetcher.getProjection()` — baut die Projektion. Liest **rohe** Schritte (vor dem Dialog).
- `app.tmp.Comparison` — der isolierte Schatten-Vergleicher. Holt Health pro Tag, vergleicht
  Schritte + Rad-km, Popup nach dem Fitbit-Popup, loggt über `HealthImportLog`.
- `app.tmp.HealthImportLog` — eingedampftes `health_import.log`, eine JSON-Zeile pro Tag, eigene
  Datei, Format symmetrisch zum Fitbit-Log (Datum als `[J,M,T]`, lokale ISO-Startzeit). Append,
  legt Datei bei Bedarf selbst an. **Dubletten möglich** bei Mehrfachlauf desselben Tages → beim
  Auswerten gilt die letzte Zeile pro Tag.
- **Controller:** zwei `!tmp`-Felder (`comparison`, `comparisonError`); `runPreTasks` (im
  offline-`if`, try-catch → Fehler merken, nicht über dem Splash melden); `runPostTasks`
  (Option A: direkt nach dem Fitbit-Block; Fehler → Alert, sonst `showPopup()`).

**Messskripte:**
- `scripts.StepSourceComparison` — **wird weiterhin gebraucht**, nicht löschen. Damit werden die
  Unterschiede zwischen Health und Fitbit verfolgt, solange die Lücke offen ist. *(Korrigiert
  30.07.: stand hier fälschlich als „jederzeit löschbar, erledigt" — das galt nur für die einmalige
  Analyse im Juli.)*
- `scripts.StepsListSum` — diente der einmaligen Datenanalyse, erledigt.

> ⚠️ `StepSourceComparison` trägt seine Zugangsdaten im Quelltext und ist versioniert. Beim
> „alles committen" rutscht sie deshalb mit — am 30.07. genau so passiert, GitHub Push Protection
> hat den Push gestoppt. Auf GitHub gelandet ist nie etwas. Dauerhafte Abhilfe: die drei Werte aus
> der Config lesen, wie `app.activity.ApiClient` es tut.

---

## 7. Fehler-Handling-Design (bewusst so)

`Comparison` **wirft** (FailFast). Der **Controller** fängt im PreTask, merkt den Fehler, zeigt ihn
im PostTask (erst da steht das MainWindow — kein Alert über dem Splash). Der Schatten darf den
Master-Start **niemals** reißen. Das ist eine **bewusste Ausnahme** von FailFast, lokalisiert an
der Orchestrierungs-Grenze — **nicht** in den Datenklassen (anders als Fitbits `DataFetcher`, der
den Fehler selbst sammelt; genau das wollen wir hier nicht nachahmen, es ist die Aufweichung, die
Perminides missfällt).

---

## 8. Weitere getroffene Entscheidungen

- **Rad-km-Definition** (in `Comparison`, an einer Stelle, für beide Seiten): Fitbit-Namen „Bike",
  „Fahrrad", „Outdoor Bike"; Health-Enum BIKING, OUTDOOR_BIKE. „Outdoor Bike" ist **mitgezählt**,
  weil hier *rohe gefahrene Kilometer* verglichen werden (nicht Punkte — in der Punktelogik trägt
  Outdoor Bike keine km). *(Offen: finale Bestätigung, ob Outdoor Bike rein oder raus.)*
- **Popup zeigt Rohdaten, keine Punkte** — Punkte hätten Schwellen/Rundungen, die kleine
  Schrittdifferenzen verwischen. Das Roh-Signal ist das, woran man Googles Fix ablesen will.
- **Vergleich vor der Dialog-Korrektur:** Fitbit-Schritte werden roh projiziert (vor dem Review),
  damit Roh gegen Roh steht. Nebenwirkung: An Tagen mit Fitbit-Korrektur weicht das Health-Log
  (roh) vom Fitbit-Log (nach Review) um genau die Korrektur ab. Selten, aber wissen.

---

## 9. DB-Entscheidung für September (vereinbart, aufgeschoben)

Wenn Health Master wird, sollen roh und angepasst **direkt an den Punkte-Datensatz des Tages**:
zwei neue Spalten `raw_data` und `adjusted_data` in die Punkte-Tabelle (heute `fitbit`, **beim
Cutover umbenennen**). `adjusted_data` nur gefüllt, wenn es abweicht — eindeutig, weil erst
**nach** dem Review geschrieben wird (leer = keine Korrektur, nicht „noch nicht reviewt"). **Keine**
separate Audit-Tabelle (kein Mehrzeilen-Verlauf nötig, same key, same row). Das Datei-Logging
(`HealthImportLog`) ist damit Wegwerf — **löschen, nicht umbauen**.

---

## 10. Offene Punkte (klein)

- `list`-vs-`reconcile`-Bruch dokumentieren → *hiermit erledigt* (Abschnitt 2).
- `MAPPER_readTree` → `parse` umbenennen.
- `localDate()` behalten oder streichen → **behalten**. Im jetzigen Per-Tag-Abruf-Vergleicher
  ungenutzt, aber die lokale Log-Zeit nutzt den Offset, und der Master braucht `localDate()`,
  falls er im Bereich holt. Löschen-und-neu-bauen wäre Doppelarbeit.
- Bike-km-Definition final bestätigen.
- „Sport"-Enum-Wert ablesen, wenn ein Sport-Tag auftaucht.
- `Exercise` nach `app.activity.model` verschieben (läuft) + `ApiClient`-Import nachziehen.

---

## 11. Cutover-Plan September (grob)

1. **Bug-Status prüfen:** Hat das Vergleichs-Popup gezeigt, dass Google die ~1 % geschlossen hat?
   Wenn ja → Health ist app-treu, sauber. Wenn nein → Entscheidung ~1 % akzeptieren (großzügiges
   Wochenziel); ein anderer API-Weg existiert nicht.
2. **Master-Umbau in `app.activity`:**
   - PointsCalculator auf Health-Daten: volle `exerciseType`-Behandlung (Bike km×19, Spinning 300,
     Workout 200, Walk/Sport durchlaufend; Steps-Wächter-Warnung).
   - Review-Dialog auf die neutrale Ergebnis-Struktur (unveränderliche Lese-DTO rein, editierbare
     `ActivityRow`, eigene Ergebnis-Struktur raus — **nicht** Fitbits `Activity` recyceln).
   - Persistenz: DB mit `raw_data`/`adjusted_data`; `fitbit`-Tabelle umbenennen.
   - Aktivitäts-Methode entscheiden (`list`-Deduplizierung vs. `reconcile`), sobald das Health-
     Connect-Rauschen geklärt ist.
   - `GoogleHealthConsent`-Tool bleibt.
3. **Löschen:** `app.tmp` (Comparison, HealthImportLog), die vier `!tmp`-Controller-Stellen +
   Felder, `FitbitDayProjection`, den Fitbit-Code (ApiClient, DataFetcher, DataReviewService,
   PointsCalculator, ActivityTableDialog, `model.json`), das Datei-Logging, die Messskripte.
4. **Altes Fitbit-Token revoken.**

---

## 12. NICHT neu herleiten (abgeschlossen, nicht relitigieren)

- Keine API-Methode erreicht die App-/Uhr-Zahl. Nicht erneut testen. → Anmerkung Perminides: Das
ist falsch. Wir müssen das sogar testen. Vielleicht wurde an den anderen API-Punkten mittlerweile
etwas geändert und neuerdings gibt es doch einen Weg an die echten Zahlen zu kommen!
  → **Beantwortet in Abschnitt 13 und 14:** einen solchen Weg gibt es laut Google derzeit nicht.
- ~~Die ~1 % sind **nicht** die Nicht-getragen-Kürzung.~~ **Falsch, siehe Abschnitt 13.**
- Health Connect liegt **über** der Uhr — nicht die Antwort.
- Refresh-Token in Production-unverifiziert **dauerhaft** (Eigengebrauch <100 Nutzer).
- Die App = die Uhr = die Live-Zahl, nach der Perminides am letzten Wochentag steuert (empirisch
  bestätigt: Live-Uhr = spätere App-Tagessumme).

---

## 13. Nachtrag 20.09.2026 — Googles Antwort, und was sie umstößt

**Quelle:** Google-Health-Community, Thread 451666573, Antwort von „Doris @ Google Health"
(Community Specialist) vom 26.08.2026.

**Die Ursache ist doch die Nicht-getragen-Kürzung.** Abschnitt 1 hat das ausgeschlossen, und zwar
mit einem Fehlschluss: aus „`reconcile` kennt keine Nicht-getragen-Klausel" wurde geschlossen, die
Kürzung könne es nicht sein. Google sagt, warum das nicht trägt — die Kürzung sitzt nicht in der
Lesemethode, sondern im **gemeinsamen rekonziliierten Datenspeicher**, aus dem `list`,
`dailyRollUp` und `reconcile` alle drei lesen. Genau deshalb waren die drei untereinander immer
identisch. Die Beobachtung war richtig, der Schluss daraus falsch.

Im Einzelnen:

- **Consumer-Apps** (Fitbit-App, Health-App) zählen Schritte mit, die das Gerät als „off-wrist"
  erkannt hat — in der Tasche, in der Hand, Vibration von außen.
- **Die Health-API** erzwingt in ihrer Pipeline per Default „on-wrist"-Gültigkeit und filtert
  genau diese Schritte weg.
- Weil der Anteil off-wrist täglich schwankt, schwankt auch die Lücke (Googles eigene Angabe:
  0,3 % bis ~15 %). Das deckt sich mit den hier gemessenen 0,1–1,8 %.
- **Es gibt derzeit kein API-Flag**, um die off-wrist-Schritte mitzunehmen. Google arbeitet an
  einer Lösung (Query-Parameter oder eigene Datenoption) mit dem erklärten Ziel, 1:1-Parität zur
  App-Oberfläche zu erreichen. Kein Termin genannt.

**Was sich seit dem 03.09. geändert hat** (**WIDERLEGT, siehe Abschnitt 14**)**:** Die API trifft die Anzeige der **Health-App** exakt.
Die **Uhr** weicht weiterhin ab. Welche der beiden Seiten sich bewegt hat, ist von außen nicht
feststellbar.

**Damit ist Abschnitt 11, Schritt 1 entschieden** (**überholt, siehe Abschnitt 14**)**:** beides gleichzeitig zu treffen ist unmöglich,
weil App und Uhr selbst auseinanderliegen. Die Suite richtet sich nach der **Health-App**, weil
das der Wert ist, den die API liefert — und einen anderen gibt es nicht.

---

## 14. Nachtrag 31.12.2026 — Die Lücke war nie zu, und Google hat noch keine Lösung

**Anlass:** Issue 11. Die Suite zeigt andere Schritte als die Health-App.

**Gemessen** (alle Werte in `Health vs Fitibit.xlsx`):

- **Die API liegt weiter unter der App.** Verglichen sind 19 Tage, 03. bis 13.09. und 20. bis
  27.09. An 17 davon zeigt die App mehr, bis zu 2,4 %. Gleich sind nur der 03. und der 07.09. Die
  Aussage aus Abschnitt 13, die API treffe die App seit dem 03.09., ist damit widerlegt.
  Einschränkung: Die App-Werte sind am 31.12. abgelesen. Ob die App alte Tage nachträglich neu
  berechnet, ist nicht bekannt.
- **App und alte Fitbit-API zeigen dieselbe Zahl** (03. bis 13.09., Ausnahme 12.09.).
- **Zu früh abgeholt ist nicht die Ursache.** Für 24 von 25 Tagen (03. bis 27.09.) liefert
  `dailyRollUp` am 31.12. exakt den Importwert. Ausnahme ist der 12.09. mit 10 Schritten mehr; um
  dieselben 10 liegt dort die App über dem Fitbit-Log.
- **`list` liefert jetzt weniger als `reconcile` und `dailyRollUp`**, an allen 25 Tagen, um 0,8 bis
  17 %. An sauberen Tagen im Juni und Juli waren alle drei gleich. Ursache unbekannt. Für die
  Schritte der Suite ohne Folgen, sie nutzt `dailyRollUp`.

**Was Google sagt:**

- 11.08.2026: Fitbit-API und Health-App enthalten off-wrist-Schritte, die Health-API nicht. An einer
  Lösung wird gearbeitet. [Thread 450893169](https://support.google.com/googlehealth/thread/450893169)
- 25. und 26.08.2026: Ausführliche Erklärung. Geplant ist etwa ein Query-Parameter oder eine eigene
  Datenoption, Ziel ist 1:1-Parität zur App. [Thread 451666573](https://support.google.com/googlehealth/thread/451666573)
- 17.10.2026: Kein Zeitrahmen, die Lösung hängt an mehreren Backend-Teams.
  [Thread 468336291](https://support.google.com/googlehealth/thread/468336291)
- 04.11.2026: Ein Google-Mitarbeiter bestätigt das Problem. Es werde noch dauern; die Daten seien
  seines Wissens vorhanden, die API gebe sie nur nicht heraus. Die Frage nach einem Termin vom
  14.12. ist unbeantwortet. [Thread 476210586](https://support.google.com/googlehealth/thread/476210586)
- Die [Release Notes](https://developers.google.com/health/release-notes) enthalten bis zum letzten
  Eintrag vom 16.12.2026 nichts dazu.

**Folge:** In der Suite nicht behebbar. Bis Google liefert, lässt sich die App-Zahl im Review-Dialog
von Hand eintragen. Bereits importierte Tage werden auch nach einer Korrektur nicht neu abgeholt.

**Woran man die Lösung erkennt:** an einem Eintrag in den Release Notes oder daran, dass Importwert
und App-Zahl über mehrere Tage gleich sind. Ein einzelner gleicher Tag beweist nichts.
