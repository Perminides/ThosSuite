# ThosSuite — Feature-Details

**Stand:** 31.12.2026 · Schrittdifferenz zwischen API und Health-App

**Charakter:** Das *Nachschlagewerk* — pro Feature (der Lern-Kern als größtes eingeschlossen),
wie es konkret gebaut ist. Deskriptiv wie das Architektur-Dokument, aber feature-tief statt
feature-agnostisch: Das immer geltende Fundament (technische Basis, Orchestrierungs-Mechanik,
Startup) steht in `Architektur-Dokumentation.md`; hier steht, was *ein bestimmtes* Feature
ausmacht. Jeder Block ist so geschrieben, dass er sich einzeln mitgeben lässt und für sich steht.
Die *Regeln* (warum so geschnitten und benannt) stehen in `Design-Regeln.md`.

**Aufbau eines Blocks:** feste Reihenfolge, leere Teile entfallen — Zweck, Mechanik, DB-Schema,
dann der Screen als Unterabschnitt. Genau eine Unterebene unter dem Feature (`###`);
tiefer wird es Fett-Label, Fließtext oder Liste.

## 🎓 Lern-Kern (`learn`)

Das zentrale Feature der Suite. Es bündelt mehrere Lerndecks, die sich Fortschrittslogik und Session-Aufbau teilen.

### Was gelernt wird

Gelernt wird nach dem Prinzip der [Spaced Repetition](https://de.wikipedia.org/wiki/Spaced_Repetition):
Wer eine Aufgabe richtig löst, hebt ihr Level, und mit dem Level wächst der Abstand bis zur
nächsten Wiederholung. Ein Fehler wirft das Level zurück — die Aufgabe kommt schon am nächsten Tag
erneut. Sicheres verschwindet so für Wochen aus dem Blick, Wackeliges bleibt eng getaktet.

**Deutschland.** Eine Deutschlandkarte aus rund 400 anklickbaren Formen — den Kreisen und
kreisfreien Städten. Dazu ein Vorrat von etwa 2500 Fragen, von denen jede ihren eigenen Lernstand
trägt. Eine Frage mischt bis zu drei Bausteine: einen Text, ein Bild und eine Markierung auf der
Karte, einzeln oder zusammen. Geantwortet wird je nach Aufgabe verschieden — eine aus mehreren
vorgegebenen Antworten anklicken, die richtige Form auf der Karte treffen oder den gesuchten Namen
eintippen.

**Welt und Hannover.** Aufgebaut wie Deutschland, nur liegt die Karte als ein großes Bild vor, von
dem stets nur ein Ausschnitt zu sehen ist und das sich frei verschieben lässt; die beiden
unterscheiden sich allein in diesem Bild. Weil die Karte kein Raster einzelner Formen ist, zielt
ein Klick auf einen bestimmten, unsichtbar hinterlegten Bereich, und markiert werden frei
gezeichnete Umrisse auf dem Bild statt vorgestanzter Formen.

**Multiple Choice.** Rund 6000 reine Auswahlfragen, ohne Geografie und ohne Karte — hier zählt
allein, aus den vorgegebenen Antworten die richtige zu erkennen. Wie bei Deutschland trägt jede
Frage ihren eigenen Lernstand.

**Fast Write.** Ein von Hand gepflegtes Deck, bei dem ausschließlich getippt wird — keine Landkarte,
keine Auswahl, dafür Zeitdruck. Jede gesuchte Antwort hat ihr eigenes Limit; eine Uhr zählt herunter
und beginnt mit jedem Treffer von vorn. Untereinander stehen die Antwortfelder, leer oder mit einem
Hinweis darin, und decken sich nach und nach auf. Läuft die Zeit ab, erscheint das Fehlende, und die
Karte gilt als falsch. Genügt eine Zahl von Treffern aus einem größeren Vorrat, erscheint dabei der
ganze offene Vorrat, gemischt und so weit die Felder reichen. Bei erzwungener Reihenfolge gilt das auch, sobald eine bekannte Antwort an
falscher Position eingegeben wird. Ein mit `-` ausdrücklich markiertes Stoppwort bricht ebenfalls sofort
ab; andere unbekannte Eingaben laufen ins Leere. Je nach Aufgabe zählt die Reihenfolge, oder es genügt
eine bestimmte Zahl von Treffern aus einem größeren Vorrat.

**Flaggen.** Die Flaggen der Welt, in zwei Richtungen gefragt. Die eine Karte zeigt den Namen eines
Landes und lässt seine Flagge **Schritt für Schritt entstehen**: erst die grobe Gliederung, dann der
Hintergrund, dann die Zusatzelemente mit Anzahl und Ort, zuletzt alle Farben. Nach jeder Antwort
wächst eine Skizze mit, am Ende steht die echte Flagge daneben. Die Gegenrichtung zeigt die Flagge
und lässt das Land auf der Weltkarte anklicken. Anders als die übrigen Decks ist dieses nicht von
Hand geschrieben, sondern **erzeugt**: Quelle ist eine Tabelle mit einer Zeile je Flagge, aus der
ein Skript die Karten baut. Die Regeln dazu stehen in `docs/flaggen/Regeln.md`.

**Regionen.** Mehrere Karten aus anklickbaren Formen (analog der Deutschlandkarte oben) — Schweizer
Kantone, US-Bundesstaaten, deutsche Bundesländer und etliche mehr. Gelernt werden die Regionen
selbst und ihre Hauptorte. Anders als bei den Fragen oben trägt nicht die einzelne Region einen
Lernstand, sondern das Deck als Ganzes. Drei Arten von Aufgabe gibt es:

- **Finden** — die genannte Region oder den genannten Ort auf der Karte anklicken.
- **Eliminieren** — der Reihe nach alle Regionen oder alle Orte abklappern; ein Fehler beendet den
  Durchgang.
- **Benennen** — die gerade markierte Region oder den markierten Ort eintippen. Ein anderer bekannter
  Regions- oder Ortsname gilt als Fehlgriff und deckt die Lösung auf; nur die Lernsession öffnet dabei
  den Fehlerdialog mit Fortsetzen. Im freien Spiel führen ESC oder Pause ohne Dialog weiter. Unbekannte
  Eingaben laufen ins Leere. Eliminieren bleibt davon ausgenommen: Dort ist auch ein bereits genannter
  Name kein Fehler.

Im Menü **Lernen** liegt bereit, was heute fällig ist: bei den Regionen die anstehenden Sessions,
bei den Frage-Decks die Decks mitsamt ihren fälligen Karten. Unabhängig davon lässt sich jedes
Deck im **Freien Spiel** öffnen — dieselben Aufgaben außer der Reihe, ohne Fälligkeit und ohne dass
sich am Lernstand etwas ändert.

### Spaced Repetition

Für jede Aufgabe steuert ein Level, wann sie wieder fällig wird (`Progress.calculateNewLevel`). Bei
richtiger Antwort steigt das Level ungefähr auf das Doppelte des Abstands, der seit dem letzten
Spielen vergangen ist — mit einem Zufalls-Wackler von ±10 %, damit nicht alle Aufgaben im
Gleichschritt fällig werden:

    newLevel = max(1, round(2·gap · (1 ± 0,1)))     // gap = Tage seit lastPlayed

Bei falscher Antwort fällt das Level zurück, und die Aufgabe wird heute (bei Karten) oder morgen
(bei Regionen) wieder gestellt.

Das Level *ist* zugleich der Abstand in Tagen: Die nächste Fälligkeit ergibt sich als `lastPlayed +
level` und wird nicht gespeichert, sondern bei Bedarf berechnet.

### Map-System

Eine Karte ist ein `GeoMap`-Container: eine Sammlung von `ShapeMap`-Objekten (je eine anklickbare
Region mit ihren Namen und ihrem JavaFX-Node) plus die zugehörigen Bilder. Alle Daten einer Region
— IDs, Regions- und Ortsnamen samt Alternativschreibweisen — stecken in einer GeoJSON-Datei und
werden beim Laden in die `ShapeMap`-Objekte übernommen.

Zwei Sorten Karte, unterschieden über `MapType`:

- **SHAPE** — die Formen *sind* die Karte (Deutschland, alle Regionen-Decks). Jede Form ist ein
  eigener anklickbarer Node.
- **IMAGE** — ein großes Hintergrundbild *ist* die Karte (Welt, Hannover); die Formen liegen als
  unsichtbare Klickflächen darüber.

### Session-Aufbau

Eine Lern-Session besteht aus vier Klassen — bei Anki wie bei Region, mit denselben Begriffen:

```
   AnkiDeckSession (RegionSession)
        │
        ▼
   SessionProgress  ◄────►  SessionPresenter  ◄────►  LearnView
      (Ablauf)              (Scharnier)                (GUI)
```

- Die **Schale** (`AnkiDeckSession` / `RegionSession`) sitzt oben, ist der Ansprechpartner des
  Controllers (`Screen`) und kennt nur den Progress — und den nur in eine Richtung. Der Rückweg
  „ich bin fertig" läuft in beiden Zweigen als `Runnable`, nicht als gehaltene Referenz: Der
  Progress kennt seine Schale nicht.
- Darunter die Dreierkette **GUI ↔ Presenter ↔ Progress.** Beide Kanten sind echt gegenseitig; der
  Presenter ist das Scharnier zwischen Oberfläche und Progress. Er baut die View und meldet sich
  beim Progress an.

Zwei Unterschiede im Bau, beide fachlich begründet:

- **Anki hat vier Views, Region eine.** `AnkiLearnView` ist abstrakt, darunter hängen
  `ShapeMapLearnView`, `ImageMapLearnView`, `McLearnView` und `FastWriteLearnView` — sie
  unterscheiden sich in der Kartenart und darin, welche Bedienelemente dazukommen: Eingabefeld,
  Antwortauswahl, Antwortfelder mit Uhr. `RegionLearnView` kennt nur eine Variante und regelt sie
  über einen Schalter.
- **Anki hat eine Progress-Klasse, Region drei.** `SessionProgress` ist dort abstrakt, darunter
  `ClickSessionProgress`, `EliminationSessionProgress` und `WriteSessionProgress`. Was sie teilen —
  Spec, Presenter, Fortschreiben des Lernstands —, steht in der Basisklasse.

**Ankis Progress hält zusätzlich eine Map**: zu jeder Karte ein `CardProgress`, das den Stand
*dieser einen Karte* führt (welche Schritte erledigt sind, ob schon falsch geantwortet wurde).
Region braucht das nicht — dort gibt es kein Gegenstück zur einzelnen Karte.

#### Wie eine Session endet

In beiden Zweigen derselbe Dreisprung, ausgelöst vom Progress und ausgeführt von der Schale:

```
1. Ergebnis anzeigen
2. im Lernmodus: Fortschritt speichern (der Progress tut es, er hat die Daten)
3. beim Controller abmelden — der ersetzt die Session
```

Zwischen Schritt 1 und 3 darf nichts stehen, das die Kontrolle an die Event-Schleife zurückgibt;
die Begründung steht im Regel-Dokument unter „Ein Screen beendet sich nicht selbst".

**Bei Region ist Schritt 1 aufwendiger** — nicht weil es anders gebaut wäre, sondern weil die
Fachlichkeit mehr hergibt:

- Eine Regions-Session ist am Ende **geschafft oder nicht**. Es gibt ein Gesamtergebnis.
- Im Lernmodus **beendet der erste Fehler die Session**. Der Fehler *ist* also das Ende, und das
  Ende muss erklären, was falsch war.
- Deshalb gibt es dort ein **Fortsetzen**: Wer das erzwungene Ende nicht hinnehmen will, spielt
  weiter — die Session endet dann gar nicht.
- Im **freien Spiel** wird nicht abgebrochen, sondern gesammelt. Fehlgriffe werden festgeschrieben
  und am Ende aufgelistet: ein zweiter Ergebnistext, den es im Lernmodus nicht gibt.
- Es gibt einen **Ausblick**, weil die Fälligkeit am Deck als Ganzem hängt und ein Datum zu nennen
  ist.

Was daraus im Einzelnen folgt — welcher Dialog in welcher Konstellation erscheint —, steht als
Tabelle im Javadoc von `RegionSession.closeLoud()`, wo es beim Lesen des Codes gebraucht wird.

### DB-Schema (Anki-Lernstand)

Zwei Tabellen, mit verschiedener Aufgabe:

- **`card_learn_stat`** — eine Zeile je Karte mit dem aktuellen Stand (`last_played`, `level`).
  Jedes Spielen überschreibt sie. Was heute fällig ist, steht nur hier verlässlich.
- **`card_log`** — eine Zeile je Spielen, die Historie. `played_day` ist der Suite-Tag, nicht das
  Datum aus `played_timestamp`: Wer nach Mitternacht weiterspielt, spielt noch am Vortag.
  Beim Vorlernen ist `played_day` der Folgetag, `played_timestamp` bleibt die echte Zeit.

`played_day` und `new_level` werden erst seit dem 14.09.2026 geschrieben; ältere Zeilen haben dort
`NULL`. Zwei Ausnahmen sorgen dafür, dass der aktuelle Stand jeder Karte auch im Log steht:

- **Seed-Zeilen mit Zeitstempel `2001-01-01T00:…`** und `correct_flag = NULL` — der Stand der
  Karten, die zuletzt vor Beginn des Logs (27.10.2025) gespielt wurden; einige Dutzend liegen etwas
  später. Sie sind kein Spielen.
- **Das letzte Spiel vor dem 14.09.2026** trägt `played_day` und `new_level`, nachgetragen aus
  `card_learn_stat` für jede Karte, die bis zum 15.11.2026 nicht wieder gespielt worden war.

Die Auswertungs-Views liegen nur in der DB, nicht im Repo. `card_day_history` nimmt den offenen
Zeitraum einer Karte aus `card_learn_stat` und nur die abgeschlossenen aus `card_log`. Fehlt einem
Spiel der Level, nimmt sie an, die Karte sei am Tag ihres nächsten Spielens fällig geworden — die
Annahme steht als Kommentar in der View-Definition. `deck_succes_history` gruppiert nach `played_day`.

**Regionen** haben dasselbe Paar: `region_learn_stat` mit dem aktuellen Stand je Deck und Modus,
`region_log` mit der Historie. `played_day` und `new_level` werden dort erst seit dem 28.12.2026
geschrieben. Bei älteren Zeilen sind sie leer, außer beim jeweils letzten Spiel, das aus
`region_learn_stat` nachgetragen ist.

## 💪 Aktivitäts-Integration (`activity`)

Holt Aktivitätsdaten aus der Google-Health-API — Schritte wie auch Aktivitäten (z. B. Radfahren) —
und rechnet sie nach einem Schlüssel in Tagespunkte um. Daraus entstehen Wochenpunkte und ein
Streak erfüllter Wochen. Eine Woche gilt als **erfüllt**, wenn ihre Punkte das zum Zeitpunkt
gültige Wochenziel (`activity_goal_history`) erreichen — darauf beruhen Streak und
Diagramm-Färbung.

> **Die Schrittzahl ist nicht die Zahl aus der Health-App.** Die API filtert "off-wrist" erkannte
> Schritte weg, die App zählt sie mit. Die API liegt deshalb meist 0 bis 2,5 % unter der App, und
> die Differenz schwankt täglich. Ein Schalter dagegen existiert nicht. Google kennt das Problem
> und arbeitet an einer Lösung, nennt aber keinen Termin (Stand 31.12.2026). In der Suite ist das
> nicht behebbar; wer die App-Zahl will, trägt sie im Review-Dialog ein. Messwerte und Links zu
> Googles Antworten stehen im `Health-Migrations-Log.md`, Abschnitt 14.

**Datenabruf (`ActivityDataFetcher` / `ApiClient`):** holen die Daten in `runPreTasks()` —
blockierend auf dem FX-Thread, während der Splash sichtbar ist (externer API-Call, siehe
Architektur → Startup-Flow). Der gesamte fehlende Zeitraum geht in zwei Aufrufe: Schritte über
`dailyRollUp`, Aktivitäten über `list`.

**Review (`ActivityDataReviewService`):** zeigt in `runPostTasks()` die Review-/Bestätigungsdialoge
und speichert. Ein Tag wird erst nach dem Review geschrieben. Führt Health für einen Tag keine
Schritte (Uhr nicht getragen oder nicht synchronisiert), hält das den Import der übrigen Tage
nicht auf: Ein Alert nennt den Tag, und in der Summenzeile steht eine 0, die sich füllen lässt.

**Punkte (`PointsCalculator`):** rechnet Schritte und Aktivitäten nach einem Schlüssel in
Tagespunkte um. Geschaltet wird über Googles `exerciseType`-Enum; unbekannte Typen landen im
`default`-Zweig und melden sich, statt still zu verschwinden.

**Dashboard-Metriken (`ActivityDashboardService`):** `calculateRemainingDailySteps(today)`,
`calculateCurrentStreak(today)` (erfüllte Wochen ohne die laufende), `calculateRecordStreak()` —
konsumiert vom DashboardScreen (`controller`).

**DB-Schema:** Tagespunkte liegen in `activity`; Wochenpunkte werden **nicht** gespeichert, sondern
im View `activity_weekly_points` täglich zu Wochen (ab Montag) aggregiert. `raw_data` hält die
Rohwerte der API, `adjusted_data` die im Dialog korrigierten — letzteres bleibt leer, wenn nichts
korrigiert wurde, und heißt deshalb nie "noch nicht reviewt".
```sql
CREATE TABLE activity (
    date          TEXT PRIMARY KEY,
    points        INTEGER,
    remark        TEXT,
    raw_data      TEXT,
    adjusted_data TEXT
);
CREATE TABLE activity_goal_history (
    valid_from  DATE PRIMARY KEY,
    weekly_goal INTEGER NOT NULL
);
CREATE VIEW activity_weekly_points AS
    SELECT DATE(date, '-' || ((CAST(strftime('%w', date) AS INTEGER) + 6) % 7) || ' days')
               AS week_start,
           SUM(points)          AS points,
           group_concat(remark) AS remark
      FROM activity
     GROUP BY week_start
     ORDER BY week_start DESC;
```

### ActivityStatisticsScreen

BarChart + LineChart in einem `StackPane`. BarChart: Wochenpunkte pro Woche
(`:achieved` / `:failed` / `:in-progress` für die laufende Woche). LineChart (maus-transparent):
das Wochenziel als Linie. Steuerung über DatePicker (Von/Bis) und Spinner (Balkenabstand).

## 📝 Tagebuch (`diary`)

Führt ein Tagebuch mit Bild-Anhängen; Einträge lassen sich über eine tag-basierte Suche browsen
und durchsuchen.

**Eintragsdialog (`DiaryDialog`):** im `Controller` als Post-Startup-Task verankert. Liegt der
letzte Eintrag länger als `diary.invasiveAfterHours` (Default 18 h) zurück, drängt der Dialog auf
einen neuen Eintrag und blockiert für bis zu `diary.invasiveSeconds` (Default 120 s), solange
nichts geschrieben wird. Nimmt Text, Tags und Bild-Anhänge auf. Kann auch aus dem Menü heraus aufgerufen werden ohne Neustart der Suite.

**Bilder** werden als externe Attachments gespeichert (siehe Architektur → Externe Attachments);
fehlt eine Bilddatei beim Anzeigen, wird das toleriert — das Fehlen ist erwartet, kein Fehlerfall.

**DB-Schema:**
```sql
CREATE TABLE diary_entry (
    created_at TEXT PRIMARY KEY,   -- ISO-8601-Timestamp, Identität des Eintrags
    entry_date TEXT NOT NULL,      -- vom DatePicker gewähltes Datum (≠ created_at)
    text       TEXT NOT NULL
);
CREATE TABLE diary_tag (
    name TEXT PRIMARY KEY           -- Tag-Name ist die Identität
);
CREATE TABLE diary_entry_tag (      -- Zuordnung Eintrag ↔ Tag
    entry_created_at TEXT NOT NULL REFERENCES diary_entry(created_at),
    tag_name         TEXT NOT NULL REFERENCES diary_tag(name),
    PRIMARY KEY (entry_created_at, tag_name)
);
CREATE TABLE diary_entry_attachment (
    entry_created_at TEXT NOT NULL REFERENCES diary_entry(created_at),
    path             TEXT NOT NULL,
    PRIMARY KEY (entry_created_at, path),
    CHECK (path NOT LIKE '%,%')     -- kein Komma im Pfad (wird woanders komma-gejoint)
);
```

## 🎬 Film-Bewertungen (`movie`)

Importiert die eigenen Film-, Serien- und Episodenbewertungen aus dem TMDB-Account und zeigt sie
in einem gemeinsamen Viewer. Der Viewer ist **typ-agnostisch**: dieselbe Kachel rendert Film,
Serie und Episode. Grundlage ist das dumme DTO `CardData` (`shared.model`), das die
typ-spezifische `CardDataFactory` (`movie.repository`) für jeden der drei Typen baut.

**Film-Import (`Importer`):** täglicher PreTask beim Start, unbeaufsichtigt während des Splash
(externer API-Call, siehe Architektur → Startup-Flow). Holt zu bewerteten Filmen Zusammenfassung,
Cast, Crew und die eigene Wertung; zu jeder neuen Bewertung wird ein Kommentar erfragt und
gespeichert. Weil er nicht nachfragen kann, parkt er unbekannte Crew-Jobs in den Pending-Tabellen
und überlässt die Entscheidung dem `MovieCleanup`-PostTask.

**Erweiterter Import (`SeriesImporter`):** manuell per Menübutton, komplett interaktiv auf dem
FX-Thread mit Inline-Dialogen. Drei Durchgänge — Serien-Check (neue Serien, erkannte
Umbewertungen, geänderte Seriendaten auf Rückfrage), Episoden-Check (neue Episoden samt Kommentar-
und `rated_season`-Frage, Umbewertungen) und ein Lücken-Check, der fehlende Poster und Overviews
für alle drei Typen nachholt:

- **Kaskade:** Eine bewertete Episode kann auf eine noch nicht importierte Serie/Staffel verweisen;
  `ensureShowExists` / `ensureSeasonExists` ziehen sie bei Bedarf nach — die Serie ggf. ohne
  eigenes Rating, nur über den Episodenpfad hereingekommen.
- **`rated_season`-Frage:** Pro neuer Episode genau eine Frage — bezieht sich die Bewertung auf
  diese eine Episode oder auf die ganze Staffel (Staffel-Bezug, wenn abgebrochen oder die letzte
  Episode bewertet wurde). Das Flag lässt sich später direkt in der DB korrigieren.
- **Crew-Filter:** Unbekannte Crew-Jobs lösen sofort eine Whitelist/Blacklist-Abfrage aus; die
  Entscheidung wird persistiert und gilt für den restlichen Lauf.
- **Transaktionen:** Jeder Entitäts-Import (Serie, Staffel, Episode) läuft in einer eigenen
  Transaktion über `getNewTmdbConnection()`; jeder Fehler — auch der Regular-Flip — rollt die ganze
  Entität zurück, kein halber Import.

**Repositories.** Der Import verteilt sich auf vier Entitäts-Repositories (`MovieRepository`,
`TvShowRepository`, `SeasonRepository`, `EpisodeRepository`) plus `CrewFilterRepository`
(Whitelist/Blacklist) und `PendingRepository`; der Viewer liest getrennt über
`MovieViewerRepository`. Import- und Lesepfad teilen sich bewusst nicht dieselbe Klasse.

### DB-Schema (Film-DB)

Das Filmschema liegt in der separaten Film-DB. Es dreht sich um drei bewertbare Typen — Film,
Serie, Episode — die sich Personen, Genres und Bilder teilen. Statt aller Spalten hier die Karte
nach Gruppen; die drei Typen sind durchweg parallel gebaut (`movie_*` ↔ `tv_show_*`).

**Kern-Entitäten:** `movie`, `tv_show`, `season`, `episode`, `person`, `genre` — je eine Zeile pro
TMDB-Objekt. `season` und `episode` hängen an `tv_show`; `person` und `genre` sind typübergreifend.

**Verknüpfungen (`*_to_*`):** Länder, Sprachen und Genres je Typ als reine n:m-Brücken. Die vier
Credit-Tabellen — `movie_to_person`, `tv_show_to_person`, `season_to_person`, `episode_to_person`
— tragen Rolle/Job jeder Person am jeweiligen Objekt (PK je `(objekt, person, credit_id)`, Cast =
`job IS NULL`, Crew = benannter Job). `season_to_person` hat zusätzlich die `regular`-Spalte
(siehe Regular-Flip).

**Bewertungen (`*_rating`):** `movie_rating`, `tv_show_rating`, `episode_rating` — eine Zeile je
bewertetem Objekt mit eigener Wertung, Kommentar und Zeitstempeln. `episode_rating` trägt zudem
`rated_season` — das Flag, das die Credit-Anzeige der Episode im Viewer steuert (unten).

**Bilder (`*_image`):** Poster/Backdrops je Typ, in mehreren Breiten; der Viewer greift auf die
154er-Variante. In der DB steht nur der Dateiname (siehe Architektur → Externe Attachments).

**Crew-Filter:** `crew_whitelist` / `crew_blacklist` entscheiden, welche Crew-Jobs übernommen
werden (`movie_to_person.job` hat einen FK auf die Whitelist). Unbekannte Jobs landen bei Filmen
in `crew_pending` / `person_pending` — beide **nur film-skopiert** (`crew_pending` kennt allein
`movie_id`), weil der unbeaufsichtigte Film-PreTask nicht fragen kann und die Entscheidung dem
`MovieCleanup`-PostTask überlässt. Der interaktive Serien-/Episoden-Import fragt sofort und
braucht darum keine Pending-Tabellen — eine gewollte Asymmetrie entlang der PreTask/PostTask-Linie.

**Such-Views (`all_directors`, `all_actors`, `all_titles`):** vereinen über alle drei Typen und
speisen die Tipp-Vorschläge der Suche im Viewer. `all_titles` zieht dabei alle Titelvarianten
(Original, Deutsch, Serien-/Episodenname) zusammen.

**Lese-Views (`*_details`):** `movie_details`, `tv_show_details`, `episode_details` bündeln je
Typ das, was die Kachel braucht (Titel, Rating, Kommentar, 154er-Bild), damit der Viewer nicht
selbst zusammen-joinen muss.

**Fallstrick — der Regular-Flip.** TMDB führt an einer Staffel zweierlei Credits: die
*aggregierten* (Vereinigung aller Episoden-Credits inkl. Gaststars, aus `/aggregate_credits`) und
die schmaleren *Season Regulars* (Stammbesetzung, auf Staffelebene gepflegt, aus `/credits`).
`season_to_person` wird mit den aggregierten befüllt; direkt danach werden in derselben
Transaktion die Zeilen, die auch im `/credits`-Ergebnis stehen, auf `regular = 1` markiert. Kein
Insert, nur ein Flip — möglich, weil *regulär ⊆ aggregiert* gilt (empirisch geprüft) und der Match
über `(season_id, person_id, credit_id)` eindeutig ist. Findet der Flip keine passende Zeile, ist
die Invariante verletzt → FailFast → Rollback der ganzen Staffel. Dieser `regular`-Wert speist
dann die Episoden-Anzeige: Bei `rated_season = 0` zeigt eine Episode ihre eigenen Credits *plus*
die Stammbesetzung der Staffel; bei `rated_season = 1` die volle Staffel-Besetzung.

### MovieViewerScreen

Zeigt alle bewerteten Filme, Serien und Episoden als einheitliche Kacheln (typ-agnostisch, siehe
oben). Die Suche läuft über drei Vorschlagsfelder — Regisseur, Schauspieler, Titel —, die schon
beim Tippen filtern; ihre Vorschläge kommen aus den typübergreifenden Such-Views `all_directors` /
`all_actors` / `all_titles`. Implementiert `Screen` mit `SessionSwitchStrategy.IMMEDIATE`.

### DiaryViewerScreen

Browsen und Durchsuchen der Einträge. Tag-basierter Query-Parser mit booleschem AND/OR und
Klammern, in SQL übersetzt. Bild-Hover-Vorschau über `Popup`.

## 🛏️ Matratzen-Erinnerung (`mattress`)

Erinnert daran, die Matratze zu wenden. Als Post-Startup-Task prüft `TurnDialog`, ob das Wenden
fällig ist, zeigt in dem Fall den Dialog und protokolliert die Bestätigung.

## 📅 Wochentagsberechnung (`weekday`)

Trainiert Datums-/Wochentagswissen: `WeekdayDialog` erzeugt eine Datumsaufgabe, nimmt die Antwort
entgegen und wertet aus. Läuft als Post-Startup-Task, an die tägliche Nutzung gekoppelt.

## ❓ Quizfragen (`quiz`)

Legt Fragen aus gespielten Quiz-Sets (Online-Liga, später Deutschland-Cup) einzeln vor und macht
aus den interessanten Vorschläge für **echte Anki-Karten** — Vorder- und Rückseite, im
Anki-Programm von Hand angelegt, nicht für Decks der Suite. Aufgerufen über „Module → Quiz“, nicht
beim Start. Die Planung mit allen Entscheidungen und dem Import steht im tools-Repo unter
`quiz/Quiz-Karten.md`; hier steht nur, was die Suite davon tut.

**Ablauf (`QuizRound`).** Eine Runde zeigt offene Fragen (`QuizQuestionDialog`), bis *Fertig*
kommt oder keine mehr offen ist — zuerst die mit Vorschlag von Claude, über die schon nachgedacht
wurde, dann zufällig. Je Frage ein Dialog mit framework-freiem Ergebnis; die Schleife, die Auswahl
und das Speichern liegen im Feature. Jede Antwort wird sofort gespeichert, *Fertig* verwirft nichts.

- **Ein Dialog, immer dieselben Knöpfe:** *Lösung zeigen* deckt auf und legt Frage und Lösung in
  die Zwischenablage. Bis dahin sind die Antwortknöpfe ausgegraut: *Weiß ich*, *Claude*, *Karte
  erstellt*, *Wird keine Karte*. *Überspringen* geht immer und speichert nichts — die Frage bleibt
  offen, kommt aber erst in der nächsten Runde wieder.
- **Claude:** holt einen Vorschlag, mit dem Hinweis aus dem Hinweisfeld. Danach erscheint dieselbe
  Frage aufgedeckt wieder, mit dem Vorschlag in einem kopierbaren Textfeld; ein weiterer Klick auf
  *Claude* bessert nach. Die Frage bleibt dabei offen. Kommt sie später wieder, steht der neueste
  Vorschlag mit da — erst nach *Lösung zeigen*, weil er die Lösung verrät.
- **Kein Rückgängig:** Fehlklicks werden von Hand in der DB korrigiert.

**Kartenvorschlag (`ClaudeClient`).** Der Prompt ist der **komplette Anfrage-Body** an die
Claude-API, als JSON in der Quiz-DB; die Suite nimmt die höchste Version. Modell, `max_tokens` und
Rückfallmodell wählt der Prompt, nicht der Code. Ersetzt werden nur `<<FRAGE>>`, `<<ANTWORT>>`
und `<<ZUSATZ>>` (der Hinweis) — in den Textwerten des geparsten JSON, nicht im Rohtext, damit
Anführungszeichen und Umbrüche korrekt escapt werden. Raw HTTP statt des offiziellen SDK, weil der
Body unverändert durchgereicht wird. Der Schlüssel steht als `anthropicApiKey` in der Config.

**Warten auf Claude (`WaitDialog`).** Ein Vorschlag dauert bis zu einer halben Minute. Der Aufruf
läuft im `WaitDialog` aus `shared.ui`: modal, drehender Kreis, für den Aufrufer synchron. Er ist
die dritte benannte Ausnahme von Architekturregel 13 (siehe Architektur → Nebenläufigkeit). Die
Arbeit im Hintergrund darf weder Anzeige noch DB anfassen — deshalb liest `ClaudeClient` den
Schlüssel im Konstruktor, denn `Config.get` fällt für unbekannte Schlüssel auf die Suite-DB
zurück. Gespeichert wird danach im FX-Thread. Scheitert die API (nicht erreichbar, Ablehnung,
abgeschnitten), kommt eine Meldung über `ClaudeException`; die Frage bleibt, wie sie war.

### DB-Schema (Quiz-DB)

Eine eigene DB (`quiz.db`), nicht die Suite-DB: Befüllt wird sie von einem Import **außerhalb der
Suite** (Python im tools-Repo), und ein Fehler darin soll Tagebuch, Nachrichten und
Gesundheitsdaten nicht erreichen. Die Suite liest die Fragen und schreibt nur die Antwort (Status
und Zeitpunkt) und Vorschläge. Das vollständige Schema samt Begründungen steht in `quiz/Quiz-Karten.md` §4.

- **`quiz_set`, `question`, `category`:** Spieltage und Fragen; die Antwort ist der Rohtext aus
  der Quelle samt Alternativen. Kategorien als eigene Tabelle mit Fremdschlüssel.
- **Antwort an der Frage:** Status `open`, `known`, `no_card`, `card_created` und der Zeitpunkt der
  Antwort in `answered_at`. Eine beantwortete Frage kommt nie wieder, ein eigenes Log bräuchte es
  erst, wenn sie mehrmals beantwortet werden könnte. Dazu `paused`, nur von Hand gesetzt, um ein Set
  ruhen zu lassen; die Suite holt nur `open` und übergeht `paused` damit von selbst.
- **`prompt`:** die Prompt-Versionen. **`card_suggestion`:** jeder Vorschlag eine Zeile, mit
  Modell laut API, Prompt-Version und dem Hinweis, der zu ihm geführt hat; der neueste gilt. Ein
  Vorschlag ist keine Antwort — er lässt die Frage unberührt.

## 💬 Nachrichten-Archiv (`messaging`)

Importiert Signal- und WhatsApp-Nachrichten inkrementell in die Suite-DB, wo sie vielleicht
einmal die Tagebuch-Timeline mitspeisen (Anzeige im `DiaryViewerScreen`). Beide Quellen laufen
als PostTask beim Start; ein eigener Screen existiert nicht.

**Geteilter Kern, getrennte Zweige.** Was beide teilen, ist fast nur das Ziel-Schema und der
Schreibweg: `MessageRepository` (`messaging.repository`) schreibt quellunabhängig in die
`msg_`-Tabellen. Jeder Zweig bringt sein eigenes Fremdquellen-Lesen mit —
`SignalSourceRepository` liest die Signal-DB, `WhatsAppSourceRepository` die WhatsApp-Quelle. Der
gemeinsame Primärschlüssel `(source, source_id)` in `msg_messages` hält Signal- und
WhatsApp-IDs kollisionsfrei in einer Tabelle.

**DB-Schema** (quellunabhängig, von beiden Zweigen beschrieben):
- `msg_contacts` — die Personen, quellübergreifende Identität.
- `msg_contact_mapping` — bildet die rohe Kennung einer Quelle (serviceId/Nummer) auf einen
  Kontakt ab; die Brücke, über die ein Mensch Signal *und* WhatsApp umspannen könnte.
- `msg_chats` — Chats je Quelle, trägt das `blacklisted`-Flag (gesetzt, wenn ein neuer Chat
  abgelehnt wird).
- `msg_chat_members` — Teilnehmer eines Chats, lazy befüllt.
- `msg_messages` — die Nachrichten; PK `(source, source_id)`; hält `quote_message_id`.
- `msg_message_attachment` — Anhänge als relativer Pfad + Thumbnail + `available`-Flag. Beim
  *Import* ist eine fehlende Quelldatei FailFast. Die Anzeige wird vermutlich toleranter.

### Signal (`messaging.signal`)

Liest die Signal-Quelle live (SQLCipher-DB). Anker ist die zuletzt importierte `source_id`: über
sie wird der zugehörige `sent_at` direkt in der Signal-DB nachgeschlagen (keine
Zeitzonenkonvertierung) und als untere Grenze genutzt; ohne bisherigen Import ist die Grenze
Epoch 0. Obere Grenze ist *jetzt − 5 Minuten* — Puffer gegen Nachrichten, die die Signal-DB noch
nicht fertig geschrieben hat; die jüngsten fünf Minuten bleiben also bewusst außen vor.
Nachrichten mit `sent_at` genau auf der unteren Grenze werden per DB-Abfrage als bereits
importiert erkannt und übersprungen.

Die vollständige Filterkette sitzt an *einer* Stelle (`forEachImportableMessage`): Typ-Whitelist
(nur incoming/outgoing), `isErased`, bereits-importiert, Blacklist, sowie „weder Body noch
Attachment". Trifft der Import auf einen unbekannten Chat, hält er an und fragt per blockierendem
Alert (importieren / blacklisten); bei Ablehnung wird `blacklisted=1` gesetzt. Attachments werden
per AES/CBC in den suite-aufgelösten Signal-Unterordner entschlüsselt, in der DB steht nur der
Dateiname. Der gesamte Lauf ist eine Transaktion — alles oder nichts.

### WhatsApp (`messaging.whatsapp`)

Läuft einmal täglich nach `whatsapp.daystartHour` und nur, wenn sich das Vollbackup
(`msgstore.db.crypt15`, aus dem Filen-Sync) seit dem letzten Import geändert hat — erkannt per
SHA-256-Hash. Anders als Signal liest WhatsApp nicht live, sondern entschlüsselt die `crypt15`
mit dem E2E-Backup-Schlüssel in ein Temp-Verzeichnis, importiert daraus und löscht es wieder.
Untere Grenze ist die zeitlich neueste importierte Nachricht (`lastId`, `lastTs`): gelesen wird
alles mit `_id > lastId OR timestamp > lastTs` (Sortierung timestamp, dann `_id`), das Aussortieren
bereits importierter Zeilen macht der Aufrufer. Nachzügler mit neuer `_id` und älterem Timestamp
sind normal (verspätete Zustellung, „Gruppe erstellt" beim Beitritt) und werden nicht pro Zeile
geprüft. Stattdessen prüft der Import vor dem ersten Lesen, ob die WhatsApp-DB neu nummeriert
wurde, und bricht sonst ab: höchste `_id` unter der höchsten importierten `source_id`; einer der
10 höchsten importierten Anker fehlt oder hat einen anderen Timestamp; mehr als
`whatsapp.maxLowerIds` (Default 5) gelesene Zeilen liegen unter `lastId`. Nach dem Commit werden
Hash und Check-Zeitpunkt gespeichert; die Attachments zieht ein eigener PostTask nach. Bleibt der Import länger aus
(`whatsapp.warningAfterDays`), warnt die Suite.

WhatsApp hält kein `model`-Paket — die Fremdzeilen werden direkt aus dem `ResultSet` gelesen,
ohne freistehende DTOs dazwischen.

## 🍺 Alkohol-Tracker (`alc`)

Hält pro Tag fest, wie der Alkoholkonsum war, und führt daraus einen laufenden Kontostand zur
Selbstbeobachtung — grüne und gelbe Tage zahlen ein, rote ziehen ab.

**Punktesystem — zeitlich konfigurierbare Ratios:** **GREEN** (positiver Beitrag), **YELLOW**
(kleiner positiver Beitrag), **RED** (negativer Beitrag). Welche Ratio zählt, hängt am Datum
(`valid_from`), sodass sich die Gewichtung über die Zeit verschieben lässt.

**Startup-Dialog (`StartupService`):** in `runPostTasks()` aufgerufen; prüft auf fehlende Tage
seit dem letzten Eintrag bis gestern und fragt je fehlendem Tag „Wie war [Wochentag] der
[Datum]?" (Grün/Gelb/Rot/Abbrechen; bei Abbrechen kein Auto-Fill).

**Kontostand** wird on-the-fly berechnet, nicht gespeichert: alle Ratios nach `valid_from` laden,
je Tag die gültige Ratio (`valid_from <= date`) finden, kumulativ aufaddieren (RED negativ).

**DB-Schema:**
```sql
CREATE TABLE alcohol_days (
    date TEXT PRIMARY KEY,
    status TEXT  -- 'GREEN', 'YELLOW', 'RED'
);
CREATE TABLE alcohol_ratios (
    valid_from TEXT PRIMARY KEY,
    green_points INTEGER, yellow_points INTEGER, red_points INTEGER
);
```

### AlcStatisticsScreen

BarChart mit kumulativem Kontostand. X: Tage, Y: Kontostand. Balken `:achieved` (positiv) /
`:failed` (negativ). Tooltip: Datum | Kontostand | Grün:Gelb:Rot-Ratio. Der Kontostand startet
beim Wert *vor* dem gewählten Zeitraum, nicht bei 0.

## 🧭 Dashboard (`controller`)

Der einzige Screen, der keinem Feature gehört: Er zieht Kennzahlen quer durch die Suite auf einen
Blick zusammen. `FlowPane` aus Kacheln (`createDashboardTile()` des Skins), in fester Reihenfolge:

- Restschritte des Tages (`activity.ActivityDashboardService`, mit Tausenderpunkt)
- aktueller Wochen-Streak samt Rekord
- aktueller Alkohol-Kontostand
- aktueller Wochentags-Streak in Tagen samt Rekord
- Tage bis zum Wenden der Matratze
- heute importierte Nachrichten
- Tage seit dem letzten Extra-TMDB-Import (`Config.getDaysSince(...)`)

Jede Kachel ruft das Repository bzw. den Service ihres Features direkt — der Controller greift von
oben in alle herab (siehe Architektur → Orchestrierung). Implementiert `Screen` mit
`SessionSwitchStrategy.IMMEDIATE`.
---

## 💡 Wunschliste

Features, die es noch nicht gibt. **Keine Schuld und keine Aufgabenliste** — offene Arbeit an
bestehendem Code steht als Marker im Code selbst, nicht hier. Was hier steht, hat noch keine
Codestelle, an der ein Marker sitzen könnte.

**Lernen:** automatische Endbedingungen für Anki-Sessions · graphische Fortschrittsanzeige
innerhalb einer Session · weitere Region-Decks (z. B. Frankreich).

**Statistiken:** schwerste Regionen und Performance-Trends · Dashboard als Startbildschirm statt
des leeren Hintergrunds.

**Film:** eigene Anzeige-Varianten für Serien, Staffeln und Episoden im Viewer · manueller
TMDB-Vollabgleich mit Dashboard-Kachel („Zeit seit letztem Lauf") · die veraltete
Episoden-Flag-Struktur (`rated_season`, `directors_from_show`, `actors_from_show`) ablösen.

**Nachrichten:** monatlicher Konsistenz-Check (am 5., für den Vormonat, nur bei vollständiger
Vormonats-Abdeckung; Status-Anzeige statt FailFast) · WhatsApp-Zitate (`quote_message_id` über den
Join `message_quoted.key_id → message._id`).
