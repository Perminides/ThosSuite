package app.learn.anki.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import app.shared.model.SketchColor;

/** Ein Schritt einer Karte: Er zeigt etwas an oder fragt etwas. Darunter alle Arten, die es gibt. */
public sealed interface Step {

    /** MC und MC+ teilen sich Optionen und Reihenfolge; der Typ trägt das Verhalten. */
    sealed interface ChoiceStep extends Step permits MC, MCPlus {
        Set<AnswerOption> options();
        List<String> orderHint();
    }

    /** So viele Antwortfelder passen höchstens auf den Schirm — gilt für jeden Skin gleich. */
    int MAX_FAST_SLOTS = 10;

    record Image(String file) implements Step {}
    record ClickMapElements(Set<String> mandatory, Set<String> optional) implements Step {}
    record Output(String text) implements Step {}
    /**
     * Alle Antworten sind nötig, je mit ihren Schreibweisen; ein Stoppwort macht die Karte sofort falsch.
     *
     * <p>Mit Liste ({@code listName}) steht hier nur die Hauptform jeder Antwort. Ihre Schreibweisen und
     * die Stoppwörter der Liste holt der Progress zur Laufzeit — sonst hinge an jeder Karte eine eigene
     * Kopie der ganzen Liste. {@code tolerated} sind Wörter, die weder zählen noch bestraft werden.</p>
     */
    record Input(List<List<String>> answers, List<String> tolerated, String listName,
            List<String> stopWords) implements Step {
        /** Die erste Schreibweise jeder Antwort — das steht beim Aufdecken im Feld. */
        public String solutionText() {
            List<String> firsts = new ArrayList<>();
            for (List<String> variants : answers)
                firsts.add(variants.get(0));
            return String.join(", ", firsts);
        }
    }
    /**
     * Aus Vorschlägen sammeln, frei ändern, erst das Absenden wertet — ganz oder gar nicht. Die
     * Vorschläge sind die Einträge der Wortliste, beim Einlesen aufgelöst: Gefunden wird jede
     * Schreibweise, die erste ist der Chip-Text. Tolerierte Wörter sind weder nötig noch falsch.
     */
    record Collect(List<List<String>> suggestions, List<List<String>> answers, List<String> tolerated) implements Step {}
    record MC(Set<AnswerOption> options, List<String> orderHint) implements ChoiceStep {}
    record MCPlus(Set<AnswerOption> options, List<String> orderHint) implements ChoiceStep {}
    record MarkMapElements(Set<String> shapes) implements Step {}
    record Pause() implements Step {}
    /**
     * Ein Stoppwort macht den Step sofort falsch; es belegt keines der Antwortfelder. {@code shuffled}
     * heißt: Die Karte würfelt die Antworten bei jedem Durchgang, gefragt wird dann der Reihe nach —
     * {@code ordered} ist dabei immer mitgesetzt.
     */
    record Fast(int seconds, boolean ordered, boolean shuffled, int slots, List<Answer> answers,
            List<String> stopWords) implements Step {
        /** Derselbe Step mit neu gewürfelten Antworten, jede samt ihrem Hinweis. */
        public Fast withShuffledAnswers() {
            List<Answer> mixed = new ArrayList<>(answers);
            Collections.shuffle(mixed);
            return new Fast(seconds, ordered, shuffled, slots, List.copyOf(mixed), stopWords);
        }
    }

    /**
     * Die drei Schritte einer Skizze: laden, eine Fläche hervorheben, eine Fläche färben.
     *
     * <p>Sie zeigen nur an und fragen nichts — gefragt wird daneben per MC. Getrennt, damit der
     * Ablauf vollständig in der Zeile steht und keiner der Schritte etwas über seine Nachbarn
     * wissen muss. {@code SketchImage} ist zugleich das Zurücksetzen: eine neu geladene Struktur
     * ist wieder leer.</p>
     */
    record SketchImage(String structure) implements Step {}
    record SketchImageAdd(String structure, int cell, double size, double offsetX,
            double offsetY) implements Step {}
    record SketchImageMark(List<Integer> areas) implements Step {}
    record SketchImageFill(List<Integer> areas, SketchColor color) implements Step {}
    
    record AnswerOption(String text, Role role) {}
    enum Role {
        CORRECT, WRONG_ALWAYS_SHOWN, TOLERATED, TOLERATED_ALWAYS_SHOWN, DISTRACTOR_OPTIONAL;

        /** Falsch, aber ohne Abbruch — gleich ob gelost oder immer sichtbar. */
        public boolean tolerated() {
            return this == TOLERATED || this == TOLERATED_ALWAYS_SHOWN;
        }

        /** Steht in jedem Fall in der Auswahl und wird nie weggelost. */
        public boolean alwaysShown() {
            return this == CORRECT || this == WRONG_ALWAYS_SHOWN || this == TOLERATED_ALWAYS_SHOWN;
        }
    }
    record Answer(String hint, List<String> variants) {} // Eine gesuchte Antwort: ihre Schreibvarianten und ein Hinweis, der bis zum Treffer im Feld steht.
}
