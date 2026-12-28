# ThosSuite — Deck-Syntax

Das Format der Anki-Deck-CSVs: eine Zeile je Karte, zerlegt in Steps. Nachschlagewerk — im besten
Fall reicht die Beispielsammlung. Maßgeblich ist `CardParser.parseStep`; ändert der sich, ändert sich das hier.

## Zeile

Aufbau: `<id>;<remark>;<label,label,…>;<step>;<step>;…`

| Zeile | Bedeutung |
|---|---|
| `42;;Geografie;Output:Hauptstadt?;MC:+Paris\|Lyon\|Marseille;Pause:` | Karte 42, Label „Geografie", drei Steps. |
| `7;knifflig;Sport,Historie;Input:1998,MCMXCVIII` | remark „knifflig", zwei Labels, ein Step. |

- `id` — ganze Zahl, überlebt jede Regenerierung. `remark` und `labels` dürfen leer sein.
- Eine Karte **muss irgendwo Input verlangen** (`MC`, `MC+`, `Input`, `Collect`, `Click`, `Fast`) — sonst fliegt sie.

## Trennzeichen

In jedem Step dasselbe:

| Zeichen | Bedeutung |
|---|---|
| `\|` | trennt **verschiedene** Antworten, Optionen oder Formen |
| `,` | trennt **Schreibweisen derselben** Antwort — nur in `Input`, `Collect` und `Fast`; in `MC` ist es gewöhnlicher Text |
| `\` | macht das nächste Zeichen zu Text: `\,` `\\|` `\-` `\~` · `\\` ist ein Backslash |

Ein führendes `~` heißt überall **toleriert**: kein Fehler, wenn gewählt, nicht nötig, wenn nicht.
Wie es aussieht, entscheidet der Step — `MC` schüttelt den Knopf, `Collect` lässt den Chip ohne Farbe,
`Click` färbt die Form grün, bei `Input` passiert beim Tippen nichts.

Alte Schreibweisen brechen ab, statt still etwas anderes zu bedeuten: `,` und `>` in `Click` und `Mark`.

## Beispielsammlung

| Step | Bedeutung |
|---|---|
| `Output:Wo liegt Rom?` | Zeigt den Text an. |
| `Image:rom.png` | Zeigt das Bild. |
| `Pause:` | Wartet auf einen Tastendruck. |
| `Input:Rom` | Tippen; „Rom" (ohne Groß/klein, getrimmt) ist richtig. |
| `Input:1998,MCMXCVIII` | Tippen; beide Schreibweisen gelten. Die erste wird beim Aufdecken gezeigt. |
| `Input:Eder\, Lahn und Sieg,Eder,Lahn,Sieg` | Komma im Text escapen. |
| `Input:Regnitz\|-Main` | Stoppwort: „Main" macht die Karte sofort falsch. |
| `Input:Esters\|Lange` | Beide nötig, beliebige Reihenfolge; nach jedem Treffer leert sich das Feld. |
| `Collect:Länder:Dänemark\|Polen\|…` | Aus den Vorschlägen der Liste „Länder" Chips sammeln, mit × entfernen; erst Absenden (Enter auf leerem Feld, Knopf) wertet, ganz oder gar nicht. Siehe [Wortlisten](#wortlisten). |
| `Collect:Länder:Litauen\|Belarus\|~Polen` | Polen ist toleriert: gewählt kein Fehler, weggelassen auch nicht. |
| `Click:hannover` | Die Form „hannover" auf der Karte anklicken. |
| `Click:berlin\|potsdam\|~brandenburg` | Pflicht: berlin + potsdam; toleriert: brandenburg (wird grün, muss aber nicht). |
| `Click:small:120:340` | Ein Kreis als Form: Größe, x, y. Größen: `ultra small`, `small`, `middle small`, `middle`, `middle big`, `big`, `ultra big`; `empty` zentriert nur. |
| `Mark:bayern\|sachsen` | Markiert die zwei Formen (nur Anzeige). |
| `MC:+Paris\|Lyon\|Marseille` | Auswahl, Einzelklick: Paris richtig, Rest falsch. |
| `MC:+Rot\|+Blau\|Grün` | Rot **und** Blau richtig, Grün falsch. |
| `MC:+Paris\|-Keine\|Lyon` | Paris richtig, „Keine" immer sichtbar, Lyon Füller. |
| `MC+:+Rot\|+Blau\|-Keine\|Gelb` | Sammeln + absenden: Rot+Blau richtig, „Keine" immer dabei. |
| `MC:=1\|2\|+3\|4\|mehr` | Feste Reihenfolge, 3 ist richtig. |
| `Fast:20:any:Berlin\|Hamburg` | Tippen auf Zeit, beliebige Reihenfolge, beide nötig. |
| `Fast:5:any:Median\|-Medina` | „Medina“ ist Stoppwort und macht die Karte sofort falsch. |
| `Fast:30:ordered:Gold\|Silber\|Bronze` | Tippen, in dieser Reihenfolge. |
| `Fast:5:shuffled:<Italien>Rom\|<Spanien>Madrid` | Tippen von oben nach unten, die Hinweise stehen jedes Mal anders gemischt. |
| `SketchImage:waagerecht-3` | Lädt eine Skizze (setzt sie zurück). |
| `SketchImageAdd:stern,4` | Hängt „stern" in Rasterfeld 4 an. |
| `SketchImageFill:2,Rot` | Färbt Fläche 2 rot. |

Reicht das, bist du durch. Der Rest sind die Feinheiten von MC, Fast, Sketch und den Shuffle-Markern.

## MC / MC+ — Optionen

`MC` wertet jeden Klick **sofort** (ein Fehlklick bricht ab). `MC+` lässt **markieren und absenden**
(alles oder nichts). Beide teilen sich dieselbe Optionssyntax, und es gibt nur eine:

**Warum es `MC+` gibt:** Bei `MC` kann Teilwissen nicht falsch sein. Wer bei mehreren richtigen Antworten
nur eine kennt, klickt sie, merkt an der Karte, dass noch etwas fehlt — sie geht nicht weiter —, und
sucht weiter. Die Vollständigkeit prüft die Karte. Bei `MC+` muss man selbst wissen, dass man fertig
ist: Wer nur einen Teil anhakt und absendet, liegt falsch. Deshalb `MC+` überall dort, wo aufgezählt
werden soll, was man weiß, und nicht erkannt, was man sieht.

Optionen trennt `|`. Ein führendes `+ - ~` gibt die Rolle, ohne Präfix ist die Option ein Füller. Die
Rolle frisst nur ihr Zeichen, der Rest ist Text. Einzige Doppelrolle: `-~` oder `~-` heißt toleriert und immer sichtbar.

Die alte Sternform `a|b*c|d` ist abgeschafft. Sie hat die Bedeutung einer Antwort davon abhängig
gemacht, ob eine **andere** Antwort derselben Zeile mit `+` beginnt: Ein führendes Minus war mal
Text und mal Rolle. Ein Step, der noch so geschrieben ist, hat jetzt keine richtige Antwort und
bricht ab, statt still etwas anderes zu bedeuten.

### Rollen

| Präfix | Rolle | Wirkung |
|---|---|---|
| `+` | richtig | die gesuchte Antwort |
| `-` | falsch, **immer sichtbar** | fester Distraktor (z. B. `Keine`) |
| `~` | falsch, **kein Abbruch** | der Knopf schüttelt beim Klick, die Karte läuft weiter; zählt in **keinem** der beiden Typen zur Antwort; wird aus dem Pool gelost |
| `-~` oder `~-` | falsch, kein Abbruch, **immer sichtbar** | wie `~`, wird aber nie weggelost |
| *(nackt)* | Füller | wird nur zum Auffüllen gezogen |

### Sonderfälle

| Beispiel | | Bedeutung |
|---|---|---|
| `MC:+-40°\|0°` | ✓ | Die Rolle frisst nur das erste Zeichen → richtig ist „-40°". |
| `MC:+50°\|--40°` | ✓ | `--40°` = fester Distraktor „-40°". |
| `MC:++5\|0\|10` | ✓ | Die Rolle frisst nur ihr Zeichen → richtig ist „+5", ohne Escape. |
| `MC:+0°\|\-40°` | ✓ | Escape ohne Rolle → „-40°" ist ein Füller, kein fester Distraktor. |
| `MC:+Ja, sie hat einen Rahmen\|Nein` | ✓ | Komma ist in MC gewöhnlicher Text. |
| `MC:+0°\|-~-40°` | ✓ | Doppelrolle, danach ist das Minus Text → toleriert und immer sichtbar „-40°". |
| `MC:+0°\|~\-40°` | ✓ | Einfache Rolle, deren Text mit dem anderen Zeichen des Paars beginnt → Escape nötig, sonst wäre es die Doppelrolle. |
| `MC:+Ja\|+Nein` | ✓ | Beide richtig. |
| `MC:+Bürger\|alle Einwohner*innen` | ✓ | `*` ist gewöhnlicher Text — der Gender-Stern braucht nichts. |
| `MC:Paris\|Lyon` | ✗ | Kein `+` → keine richtige Antwort. |
| `MC:+Berlin\|Berlin` | ✗ | Text doppelt. |
| `MC:` | ✗ | Leer. |

Feste Reihenfolge: führendes `=` am Body (`MC:=…`, `MC+:=…`). Mehr als 8 sichtbare Pflicht-Antworten
(`+`/`-` zusammen) fliegen erst zur Laufzeit.

### Verhalten

Nicht Syntax, aber die Antwort auf „warum tickt das so":

- **Der Typ bestimmt den Modus, nicht die Zahl der richtigen Antworten.** `MC+` sammelt **immer**,
  auch bei einer einzigen Richtigen — sonst verriete das Klickverhalten (sofort werten gegen
  markieren), wie viele gesucht sind.
- Aus demselben Grund ist der **Submit-Knopf immer sichtbar**, bei `MC` inert. Seine Anwesenheit darf
  den Modus nicht verraten.
- Ein `~`-Klick wird in beiden Typen als falsch **gezeigt**, aber nicht gewertet: In `MC` läuft die
  Karte weiter, in `MC+` landet er gar nicht erst in der Auswahl — sonst könnte man ihn *statt* der
  richtigen Antwort abschicken. `isFinallyCorrect` streicht ihn zusätzlich heraus.
- Ein `~`-Klick **schüttelt** den Knopf kurz und lässt ihn danach stehen wie vorher. Keine Farbe:
  Grün und Rot heißen „gewertet", und gewertet wird hier nichts. Eine bleibende Markierung würde
  außerdem verraten, dass die Antwort nicht dazugehört.
- **Fragt eine Karte dasselbe Vokabular mehrfach, schreibe überall dieselbe Optionsmenge** und lass nur
  die Präfixe wandern. Dann stehen die Antworten über alle diese Steps hinweg an ihrem Platz; sonst
  springen sie sichtbar. Erzwungen wird nur, dass die Pflicht-Antworten (`+`/`-`) in einer solchen
  Gruppe zusammen höchstens acht sind.

## Input — Details

Aufbau: `Input:[<liste>:]<antwort>|<antwort>|-<stoppwort>|~<toleriert>…`, jede mit Schreibweisen
`a,b,c`. Geprüft wird bei jedem Tastendruck.

| Präfix | Bedeutung |
|---|---|
| *(nackt)* | richtig; alle Antworten sind nötig, in beliebiger Reihenfolge |
| `-` | Stoppwort: Lösung ins Feld, Karte falsch, Pause — wie ESC |
| `~` | toleriert: kein Fehler, kein Treffer; fällt aus der Stoppliste der Liste |
| `+` | reserviert → Abbruch; als Text mit `\` schützen |

- Nach jedem Treffer leert sich das Feld. Doppelt Getipptes läuft ins Leere.
- Beim Aufdecken steht die erste Schreibweise jeder Antwort im Feld, mit Komma verbunden.
- Ist eine Antwort der Anfang einer anderen (`Main|Mainz`), rastet sie unterwegs ein — danach die
  andere tippen.

**Mit Liste** (`Input:Städte:Canberra`) ist jeder Eintrag der [Wortliste](#wortlisten) ein Stoppwort —
außer den Einträgen, die eine Antwort oder ein toleriertes Wort als Schreibweise tragen.

- Ein Listen-Stoppwort, das der Anfang einer richtigen Schreibweise ist, gilt nicht: Bei Benin stirbt
  „Porto-Novo" nicht schon bei „Porto". Von Hand gesetzte `-`-Stoppwörter bleiben, wie sie dastehen.
- Der Doppelpunkt trennt die Liste ab und ist in `Input` deshalb reserviert — im Text als `\:`
  (`Input:Star Trek\: Operation Enterprise`). Eine unbekannte Liste bricht ab.

## Wortlisten

Eine Liste ist der Wortvorrat einer Frage, genannt als erster Parameter. Bei `Collect:<liste>:…` wird
daraus gewählt — vorgeschlagen wird nur, was in der Liste steht, Freitext zählt nicht. Bei
`Input:<liste>:…` ist alles daraus, was nicht die Antwort ist, ein Stoppwort.

**Wer eine Liste nennt, schreibt nur Werte aus ihr.** Jede Antwort und jedes `~`-Wort nennt die
**Hauptform** eines Eintrags, seine erste Schreibweise — sonst bricht das Laden ab. Die übrigen
Schreibweisen kommen aus der Liste: `Input:Städte:Kiew` nimmt auch `Kyjiw` an, wenn der Eintrag
`Kiew;Kyjiw` lautet, und beim Aufdecken steht die Hauptform. Weitere Schreibweisen in der Karte sind
erlaubt, wenn sie zum Eintrag gehören. `-`-Stoppwörter stehen in keiner Liste und bleiben unberührt.

- Die Hauptform ist der Schlüssel und in ihrer Liste eindeutig. Nebenschreibweisen dürfen mehrere
  Einträge teilen: Libyen `Tripolis`, Libanon `Tripoli,Tripolis` — die Libyen-Karte nimmt nur
  „Tripolis" an, die Libanon-Karte beide.
- Stoppwörter sind die Schreibweisen der anderen Einträge, außer denen, die die Antwort selbst trägt.
  Die Liste wandert dafür **nicht** in die Karte: Im Step steht nur ihr Name, gefragt wird sie beim
  Tippen. Sonst hinge an jeder der hunderten Städtekarten eine eigene Kopie der ganzen Liste.

- Zwei Dateien im Deck-Ordner, eine je Schreiber: `listen.csv` pflegst du, `listen-generiert.csv` schreibt
  der Flaggen-Generator bei jedem Lauf neu. Fehlt eine, ist sie leer.
- Eine Zeile je Eintrag, drei Spalten: `Liste;Hauptform;Alternativen` — `Städte;Quezon City;Quezon-Stadt,Quezon Stadt`.
  Die Hauptform steht allein, damit man ihr ansieht, dass sie der Schlüssel ist; sie erscheint als
  Vorschlag und beim Aufdecken. Ohne Alternativen bleibt die dritte Spalte leer: `Länder;Belarus;`.
- `Collect` durchsucht beim Tippen alle Schreibweisen eines Eintrags; vorgeschlagen und gesammelt wird
  immer die Hauptform: „Swasi" findet `Eswatini`.
- Geladen wird einmal beim Start, zusammen mit den Decks — eine geänderte Liste gilt nach dem Neustart.
- Abbruch: unbekannte Liste, dieselbe Liste in beiden Dateien, eine Hauptform doppelt in einer Liste,
  eine Antwort, die keine Hauptform ihrer Liste ist.

## Fast — Details

Aufbau: `Fast:<sekunden>:<modus>:<antwort>\|-<stoppwort>\|…` — Zeit je Feld > 0, höchstens 10 Felder.

| Modus | Bedeutung |
|---|---|
| `ordered` | in dieser Reihenfolge eingeben; bekannte Antwort an falscher Position = Karte falsch, außer sie ist der Anfang der erwarteten („Main" vor „Mainz"); doppelte Antworten erlaubt |
| `shuffled` | wie `ordered`, aber bei jedem Durchgang neu gemischt; **jede** Antwort braucht einen Hinweis. Prüft die Zuordnung Hinweis → Antwort |
| `any` | beliebige Reihenfolge, **alle** nötig |
| `anyN` | N von allen genügen (`any3`); **keine** Hinweise; nach einem Fehlschlag wird der offene Vorrat gemischt aufgedeckt, auch in den Feldern unter den N, bis die zehn voll sind |

Je Antwort: Schreibvarianten mit `,` getrennt, optional ein `<Hinweis>` davor. Ein führendes `-`
macht stattdessen ein **Stoppwort**: Vollständig getippt deckt es den Rest auf, die Karte ist falsch
und pausiert. Das gilt in allen Modi. Stoppwörter belegen keine Felder und dürfen keine Hinweise tragen;
ihre Schreibvarianten werden wie bei `Input` mit `,` getrennt. Andere unbekannte Eingaben laufen ins Leere.
Ein literales führendes Minus wird als `\-` geschrieben. Dasselbe Wort als Antwort und Stoppwort bricht
das Laden ab.

| Beispiel | | Bedeutung |
|---|---|---|
| `Fast:15:any:Kubrick,Stanley Kubrick\|1968` | ✓ | Zwei Antworten, die erste mit zwei Varianten. |
| `Fast:5:any:Median\|-Medina` | ✓ | „Medina“ macht die Karte sofort falsch. |
| `Fast:5:any:\-40` | ✓ | Gesucht ist der Text „-40“. |
| `Fast:30:ordered:<1.>Gold\|<2.>Silber` | ✓ | Mit Hinweisen, in Reihenfolge. |
| `Fast:5:shuffled:<Italien>Rom\|<Spanien>Madrid` | ✓ | Gemischt; „Madrid“ bei Italien macht die Karte sofort falsch. |
| `Fast:5:shuffled:<Italien>Rom\|Madrid` | ✗ | `shuffled` ohne Hinweis geht nicht. |
| `Fast:20:any3:rot\|blau\|grün\|gelb\|schwarz` | ✓ | Drei von fünf genügen. |
| `Fast:20:any2:<Hinweis>rot\|blau` | ✗ | `anyN` + Hinweis geht nicht. |
| `Fast:5:any:Median\|-Median` | ✗ | Dasselbe Wort kann nicht Antwort und Stoppwort sein. |
| `Fast:0:any:rot\|blau` | ✗ | Zeit muss > 0 sein. |

## Sketch-Steps

Vom Flaggen-Generator ausgerechnet, selten von Hand. Felder `0…8` sind das 3×3-Raster.

| Step | Bedeutung |
|---|---|
| `SketchImage:waagerecht-3` | Hintergrund laden, Skizze zurücksetzen. |
| `SketchImageAdd:stern,4` | „stern" in Feld 4, Größe 1,0. |
| `SketchImageAdd:stern,4,0.8` | mit Größe 0,8. |
| `SketchImageAdd:stern,4,0.8,-10,0` | mit Größe und Versatz dx=-10, dy=0. |
| `SketchImageMark:2` | Fläche 2 hervorheben, alle anderen verlieren die Markierung. |
| `SketchImageMark:3\|4` | Flächen 3 und 4 gemeinsam hervorheben — ein Element aus mehreren Flächen. |
| `SketchImageFill:2,Rot` | Fläche 2 rot füllen (unbekannte Farbe fliegt). |
| `SketchImageFill:3\|4,Rot` | Flächen 3 und 4 rot füllen, eine Farbentscheidung für beide. |

## Shuffle-Marker

Einem Step **vorangestellt**; mischen die Reihenfolge ganzer Blöcke.

| Marker | Bedeutung |
|---|---|
| `<ShuffleStart>` | Beginn; Steps bis zum nächsten Marker = ein Segment. |
| `<ShuffleBreak>` | schließt das Segment, beginnt das nächste. |
| `<ShuffleEnd>` | schließt das letzte; die Segmente werden gegeneinander gemischt. |

- **Jedes Segment muss selbst Input verlangen** — sonst rutscht es je nach Wurf unbemerkt durch → Abbruch.
- `<ShuffleStart>` ohne `<ShuffleEnd>` → Abbruch.
- **Gemischt wird bei jedem Durchgang neu**, nicht einmal beim Einlesen des Decks — dieselbe
  Karte läuft beim nächsten Mal anders. Gleiche Stelle wie die Reihenfolge der MC-Antworten.

## Abspann — `<OnFail>`

Einem Step **vorangestellt**. Alles ab `<OnFail>` bis zum Zeilenende läuft nur, wenn die Karte falsch
beantwortet wurde, und ersetzt dann das sofortige Ende. Nach einem fehlerfreien Durchlauf wird der
Block nie erreicht.

| Zeile | Bedeutung |
|---|---|
| `Output:Frage?;MC:+A\|B;Image:X.svg;Pause:;<OnFail>Image:X.svg;Pause:` | Richtig: Bild, Pause, Ende. Falsch: Aufdeckung und Bild zugleich, Pause, Ende. |

- Der Block **darf nichts fragen** (`MC`, `MC+`, `Input`, `Collect`, `Click`, `Fast`) → Abbruch. Die Karte ist an
  dieser Stelle längst entschieden. Er zählt deshalb auch nicht für die Pflicht, dass eine Karte
  irgendwo Input verlangt.
- **Kein Endezeichen** — der Block reicht bis Zeilenende. Anders als bei `<ShuffleStart>` kann dabei
  nichts verloren gehen.
- Höchstens einmal je Zeile; nicht innerhalb eines Shuffle-Blocks und kein Shuffle darin → Abbruch.
- Der Abspann startet **sofort mit der Aufdeckung**; seine Pause hält beides stehen, ein Tastendruck.
  Was er anzeigt, kann die Aufdeckung überdecken — ein `Image:` ersetzt eine Skizze im selben Bildrahmen.
  Ohne `Pause:` im Block endet die Karte, bevor man die Aufdeckung sieht.
- Ohne Abspann hält eine automatische Pause die Aufdeckung stehen.
- Wer ihn **immer** sehen will, schreibt seine Steps zweimal: einmal am normalen Ende, einmal im
  Block. Der Flaggen-Generator tut genau das mit dem `Image:`-Step.

## Datei-Konventionen

- UTF-8 **mit BOM**, **CRLF**, `;` als Spaltentrenner.
- `x` in einer Spalte des Systematik-Blattes heißt „diese Frage nicht stellen" (Generator-Ebene, nicht im Deck).
