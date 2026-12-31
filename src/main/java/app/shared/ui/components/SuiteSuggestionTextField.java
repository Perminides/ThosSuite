package app.shared.ui.components;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import app.shared.UiUtils;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;

/**
 * Ein Textfeld, das während des Tippens passende Vorschläge unter sich einblendet
 * (SWYT = „Search While You Type").
 *
 * <p>Es <b>ist</b> ein {@link SuiteTextField} — wer es einbaut, hängt es direkt in sein Layout und
 * nutzt alles, was ein Textfeld kann: {@code setPromptText}, {@code setPrefWidth}, {@code setOnAction},
 * {@code requestFocus}, dazu {@code onType} und {@code setActive}. Ohne Einträge öffnet sich nie eine
 * Liste; es ist dann ein gewöhnliches Suite-Textfeld.</p>
 *
 * <p>Was es <b>nicht</b> entscheidet: was eine Auswahl bedeutet. Über {@link #setOnSelected} meldet
 * es nur, dass der Benutzer einen Eintrag aus der Liste genommen hat. Ob daraus ein Chip wird
 * (Tagebuch), eine Kontakt-Id (WhatsApp) oder ein Filter (Filme), ist Sache des Aufrufers.</p>
 *
 * <p>Treffer werden nach Position des Suchtexts, dann nach Länge und abschließend alphabetisch
 * sortiert. Erst danach wird die Liste auf 20 Einträge begrenzt.</p>
 *
 * <p>Ein Eintrag kann mehrere Schreibweisen haben ({@link #setAllEntries}): Gesucht wird in allen,
 * gezeigt und gemeldet wird immer die erste. Es zählt die Schreibweise mit dem frühesten Treffer.</p>
 *
 * <p>Freitext, der auf keinen Vorschlag passt, läuft am Popup vorbei: dann ist es zu, ENTER wird
 * nicht abgefangen und landet beim {@code setOnAction} des Aufrufers. Genau daran unterscheiden
 * Tagebuch und WhatsApp „aus der Liste gewählt" von „selbst getippt".</p>
 *
 * <p>Reihenfolge bei einer Auswahl: erst steht der Text im Feld, dann kommt der Callback. Ein
 * {@code textProperty}-Listener des Aufrufers hat also bereits gefeuert, wenn
 * {@link #setOnSelected} an der Reihe ist — wer beides nutzt, darf im Callback das letzte Wort
 * behalten.</p>
 *
 * <p>CSS: Liste = {@code .suggestion-box}, hervorgehobene Zeile = {@code :highlighted}.</p>
 */
public class SuiteSuggestionTextField extends SuiteTextField {

    private static final PseudoClass HIGHLIGHTED = PseudoClass.getPseudoClass("highlighted");
    private static final int MAX_SUGGESTIONS = 20;

    private final Popup suggestionPopup = new Popup();
    private final VBox suggestionBox = new VBox();

    /** Je Eintrag seine Schreibweisen, die angezeigte vorn. */
    private List<List<String>> allEntries = List.of();
    private final List<String> currentMatches = new ArrayList<>();
    private int activeIndex = -1;

    /** Gesetzt, solange wir den Text selbst schreiben — sonst löste unser eigenes setText neue Vorschläge aus. */
    private boolean suppressSuggestions = false;

    /** Wird aufgerufen, wenn ein Vorschlag ausgewählt wird (Enter, Tab, Klick). */
    private Consumer<String> onSelected;

    /** Wird bei Tab ohne offene Liste aufgerufen; {@code null} heißt, Tab tut dann nichts. */
    private Runnable onTab;

    private String typedBeforeSelection = "";

    private boolean suggestionsAbove = false;

    public SuiteSuggestionTextField(String promptText) {
        setPromptText(promptText);

        suggestionBox.getStyleClass().add("suggestion-box");

        suggestionPopup.setAutoHide(true);
        suggestionPopup.getContent().add(suggestionBox);

        setupListeners();
    }

    /** Mit fester Lage — für absolut positionierende Hosts. Die Höhe bestimmen Schrift und Padding. */
    public SuiteSuggestionTextField(String promptText, Rectangle2D bounds) {
        this(promptText);
        placeAt(bounds);
    }

    public void setAllItems(List<String> items) {
        List<List<String>> entries = new ArrayList<>();
        for (String item : items)
            entries.add(List.of(item));
        setAllEntries(entries);
    }

    /** Einträge mit weiteren Schreibweisen — die erste ist die angezeigte. */
    public void setAllEntries(List<List<String>> entries) {
        this.allEntries = List.copyOf(entries);
    }

    public void setOnSelected(Consumer<String> onSelected) {
        this.onSelected = onSelected;
    }

    /** Was Tab tut, wenn keine Liste offen ist — ohne Angabe nichts. Umschalt+Tab löst es nicht aus. */
    public void setOnTab(Runnable onTab) {
        this.onTab = onTab;
    }

    /** Was vor der letzten Auswahl im Feld stand — im Callback steht dort schon der Vorschlag. */
    public String typedBeforeSelection() {
        return typedBeforeSelection;
    }

    /**
     * Die Liste über statt unter dem Feld. Sie steht dann umgedreht: der beste Treffer direkt über
     * dem Feld, Pfeil hoch führt vom Feld weg.
     *
     * <p>Ohne {@code autoFix}: Beim Nachschieben hat das Fenster noch die alte Höhe, autoFix würde es
     * damit vom unteren Bildschirmrand zurückholen — nach dem Schrumpfen bliebe eine Lücke zum Feld.
     * Die Unterkante ist die Oberkante des Felds, unten hinaus kann die Liste ohnehin nicht.</p>
     */
    public void setSuggestionsAbove(boolean above) {
        this.suggestionsAbove = above;
        suggestionPopup.setAutoFix(!above);
    }

    /**
     * Setzt den Text programmatisch und löst den Callback aus, ohne die Vorschlagsliste zu öffnen.
     * Wird von den Links in den Filmkacheln aufgerufen.
     */
    public void setTextAndTrigger(String text) {
        setTextSilent(text);
        hideSuggestions();
        if (onSelected != null)
            onSelected.accept(text);
    }

    /**
     * Setzt den Text ohne Callback und ohne Popup — zum Wiederherstellen nach einem Neuaufbau.
     * Der Gegenspieler zu {@link #setTextAndTrigger(String)}: derselbe Text, aber niemand erfährt davon.
     */
    public void setTextSilent(String text) {
        suppressSuggestions = true;
        setText(text);
        suppressSuggestions = false;
    }

    /** Leert das Feld, ohne Callback oder Popup auszulösen. */
    public void clearSilent() {
        suppressSuggestions = true;
        clear();
        suppressSuggestions = false;
    }

    // -------------------------------------------------------------------------

    private void setupListeners() {
        UiUtils.allowTab(this);
        addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (!suggestionPopup.isShowing() || currentMatches.isEmpty()) {
                if (e.getCode() == KeyCode.TAB) {
                    e.consume();
                    if (onTab != null && !e.isShiftDown())
                        onTab.run();
                }
                return;
            }
            switch (e.getCode()) {
                case ENTER, TAB -> {
                    e.consume();
                    if (activeIndex >= 0 && activeIndex < currentMatches.size())
                        selectItem(currentMatches.get(activeIndex));
                }
                case DOWN -> {
                    e.consume();
                    moveActive(suggestionsAbove ? -1 : 1);
                }
                case UP -> {
                    e.consume();
                    moveActive(suggestionsAbove ? 1 : -1);
                }
                case ESCAPE -> {
                    e.consume();
                    hideSuggestions();
                }
                default -> {}
            }
        });

        textProperty().addListener((_, _, newVal) -> {
            if (!suppressSuggestions)
                updateSuggestions(newVal == null ? null : newVal.trim());
        });

        // Popup schließen wenn das Feld den Fokus verliert
        focusedProperty().addListener((_, _, focused) -> {
            if (!focused)
                hideSuggestions();
        });
    }

    private void selectItem(String item) {
        typedBeforeSelection = getText();
        setTextSilent(item);
        hideSuggestions();
        // Gesamten Text markieren, damit Weitertippen ihn ersetzt
        selectAll();
        if (onSelected != null)
            onSelected.accept(item);
    }

    private void hideSuggestions() {
        suggestionPopup.hide();
        currentMatches.clear();
        activeIndex = -1;
    }

    private void updateSuggestions(String filter) {
        if (filter == null || filter.isBlank()) {
            hideSuggestions();
            return;
        }

        String lower = filter.toLowerCase();
        List<Match> matches = new ArrayList<>();
        for (List<String> entry : allEntries) {
            int position = earliestHit(entry, lower);
            if (position >= 0)
                matches.add(new Match(entry.get(0), position));
        }
        matches.sort(Comparator
                .comparingInt(Match::position)
                .thenComparingInt(match -> match.item().length())
                .thenComparing(Match::item, String.CASE_INSENSITIVE_ORDER));
        currentMatches.clear();
        for (Match match : matches.subList(0, Math.min(MAX_SUGGESTIONS, matches.size())))
            currentMatches.add(match.item());

        if (currentMatches.isEmpty()) {
            hideSuggestions();
            return;
        }

        rebuildSuggestionBox();
        activeIndex = 0;
        highlightActive();
        showPopup();
    }

    private record Match(String item, int position) {}

    /** Die früheste Stelle, an der eine der Schreibweisen den Suchtext enthält, sonst -1. */
    private static int earliestHit(List<String> spellings, String lower) {
        int earliest = -1;
        for (String spelling : spellings) {
            int position = spelling.toLowerCase().indexOf(lower);
            if (position >= 0 && (earliest < 0 || position < earliest))
                earliest = position;
        }
        return earliest;
    }

    /** Die Zeilen in Trefferreihenfolge, über dem Feld umgedreht — der beste Treffer steht immer am Feld. */
    private void rebuildSuggestionBox() {
        suggestionBox.getChildren().clear();
        for (int i = 0; i < currentMatches.size(); i++) {
            String match = currentMatches.get(i);
            Label label = new Label(match);
            label.setMaxWidth(Double.MAX_VALUE);

            int index = i;
            label.setOnMouseEntered(_ -> setActiveIndex(index));
            label.setOnMouseClicked(_ -> selectItem(match));

            if (suggestionsAbove)
                suggestionBox.getChildren().add(0, label);
            else
                suggestionBox.getChildren().add(label);
        }
        suggestionBox.setPrefWidth(getWidth());
    }

    private void moveActive(int step) {
        setActiveIndex(Math.max(0, Math.min(activeIndex + step, currentMatches.size() - 1)));
    }

    private void setActiveIndex(int index) {
        activeIndex = index;
        highlightActive();
    }

    private void highlightActive() {
        var children = suggestionBox.getChildren();
        for (int i = 0; i < children.size(); i++) {
            Label label = (Label) children.get(i);
            int match = suggestionsAbove ? children.size() - 1 - i : i;
            label.pseudoClassStateChanged(HIGHLIGHTED, match == activeIndex);
        }
    }

    /**
     * Unter dem Feld oder darüber. Darüber steht erst nach dem Öffnen fest, wie hoch die Liste ist —
     * deshalb erst zeigen, dann um ihre Höhe hochschieben; bei jeder Aktualisierung neu.
     */
    private void showPopup() {
        Bounds bounds = localToScreen(getBoundsInLocal());
        if (bounds == null)
            return;
        suggestionPopup.show(this, bounds.getMinX(), bounds.getMaxY() + 2);
        if (suggestionsAbove) {
            suggestionBox.applyCss();
            double height = suggestionBox.prefHeight(-1);
            suggestionPopup.setY(bounds.getMinY() - height - 2);
        }
    }
}
