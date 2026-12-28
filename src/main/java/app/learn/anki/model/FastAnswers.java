package app.learn.anki.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.learn.anki.model.Step.Answer;
import app.learn.anki.model.Step.Fast;

/**
 * Der Stand eines laufenden {@link Fast}-Steps: welche Antwort schon saß, in welchem Feld sie steht
 * und was nach einem Fehlschlag noch aufzudecken ist. Pendant zu {@link MultipleChoiceAnswers} — der
 * CardProgress hält beide für die Dauer eines Steps.
 *
 * <p><b>Gebunden oder nicht.</b> Ein Feld gehört genau dann einer bestimmten Antwort, wenn es etwas
 * zu binden gibt: ein Hinweistext oder eine erzwungene Reihenfolge. Dann steht jede Antwort in ihrem
 * eigenen Feld. Ohne Bindung trägt die Position keine Information — die Felder füllen sich von oben
 * in der Reihenfolge, in der die Antworten kommen, und der Vorrat darf größer sein als die Zahl der
 * Felder.</p>
 */
public class FastAnswers {

	/** Das Ergebnis einer Eingabeprüfung. */
	public sealed interface Result permits Hit, StopWord, WrongPosition, NoMatch {}

	/** Ein Treffer: in welches Feld er gehört und was dort stehen soll. */
	public record Hit(int slot, String text) implements Result {}

	/** Ein ausdrücklich als falsch ausgewiesenes Wort. */
	public record StopWord() implements Result {}

	/** Eine bekannte Antwort, die bei erzwungener Reihenfolge gerade nicht erwartet wird. */
	public record WrongPosition() implements Result {}

	/** Eine Eingabe, die keine offene Antwort trifft. */
	public record NoMatch() implements Result {}

	private final Fast step;
	private final boolean bound;
	private final Map<String, List<Integer>> answerIndexesByVariant = new HashMap<>(); // erlaubte Antwort -> [Indexe an denen sie erlaubt ist]
	private final Set<String> stopWords = new HashSet<>();

	private final int[] slotToAnswer; // -1 = Feld noch leer
	private final boolean[] answered;
	private int filledSlots;
	private int nextOrdered;

	public FastAnswers(Fast step) {
		this.step = step;
		this.bound = step.ordered() || hasHints(step);
		this.slotToAnswer = new int[step.slots()];
		this.answered = new boolean[step.answers().size()];

		for (int slot = 0; slot < slotToAnswer.length; slot++)
			slotToAnswer[slot] = -1;

		for (int index = 0; index < step.answers().size(); index++)
			for (String variant : step.answers().get(index).variants())
				answerIndexesByVariant.computeIfAbsent(variant.toLowerCase(), _ -> new ArrayList<>()).add(index);
		for (String stopWord : step.stopWords())
			stopWords.add(stopWord.toLowerCase());
	}

	/** Prüft die Eingabe einmal gegen Stoppwörter, offene Antworten und ihre geforderte Position. */
	public Result check(String typed) {
		String normalized = typed.trim().toLowerCase();
		if (stopWords.contains(normalized))
			return new StopWord();
		List<Integer> candidates = answerIndexesByVariant.get(normalized);
		if (candidates == null)
			return new NoMatch();

		int answerIndex = pickAnswer(candidates);
		if (answerIndex < 0)
			return step.ordered() && !startsExpected(normalized) ? new WrongPosition() : new NoMatch();

		int slot = bound ? answerIndex : nextFreeSlot();
		answered[answerIndex] = true;
		slotToAnswer[slot] = answerIndex;
		filledSlots++;
		if (step.ordered())
			nextOrdered++;
		return new Hit(slot, textOf(answerIndex));
	}

	public boolean isComplete() {
		return filledSlots >= slotToAnswer.length;
	}

	/** Die Texte, die zu Beginn in den Feldern stehen — ein Hinweis oder nichts. */
	public List<String> slotHints() {
		List<String> hints = new ArrayList<>();
		for (int slot = 0; slot < slotToAnswer.length; slot++) {
			String hint = bound ? step.answers().get(slot).hint() : null;
			hints.add(hint == null ? "" : hint);
		}
		return hints;
	}

	/**
	 * Was nach einem Fehlschlag aufgedeckt wird. Mit Bindung die leeren Felder mit ihrer Antwort. Ohne
	 * Bindung der ganze offene Vorrat, gemischt: erst in die leeren Spielfelder, dann in die Felder
	 * darunter, so viele wie die Spalte hat — bei einem größeren Vorrat jedes Mal eine andere Auswahl.
	 */
	public Map<Integer, String> revealRest() {
		Map<Integer, String> rest = new LinkedHashMap<>();
		if (bound) {
			for (int slot = 0; slot < slotToAnswer.length; slot++)
				if (slotToAnswer[slot] < 0)
					rest.put(slot, textOf(slot));
			return rest;
		}

		List<Integer> open = new ArrayList<>();
		for (int index = 0; index < answered.length; index++)
			if (!answered[index])
				open.add(index);
		Collections.shuffle(open);

		List<Integer> freeSlots = new ArrayList<>();
		for (int slot = 0; slot < slotToAnswer.length; slot++)
			if (slotToAnswer[slot] < 0)
				freeSlots.add(slot);
		for (int slot = slotToAnswer.length; slot < Step.MAX_FAST_SLOTS; slot++)
			freeSlots.add(slot);

		for (int i = 0; i < open.size() && i < freeSlots.size(); i++)
			rest.put(freeSlots.get(i), textOf(open.get(i)));
		return rest;
	}

	/**
	 * Das Feld, das als nächstes dran ist.
	 *
	 * @return der Feldindex, oder {@code null} wenn die Reihenfolge egal ist oder der Step durch ist.
	 *         Ohne Reihenfolge ist es ohnehin sichtbar das oberste ungefüllte.
	 */
	public Integer expectedSlot() {
		if (!step.ordered() || isComplete())
			return null;
		return nextOrdered;
	}

	private int pickAnswer(List<Integer> candidates) {
		for (int index : candidates) {
			if (answered[index])
				continue;
			if (step.ordered() && index != nextOrdered)
				continue;
			return index;
		}
		return -1;
	}

	/** Ob das Getippte der Anfang der erwarteten Antwort ist — sonst stürbe „Mainz" schon bei „Main". */
	private boolean startsExpected(String normalized) {
		for (String variant : step.answers().get(nextOrdered).variants())
			if (variant.toLowerCase().startsWith(normalized))
				return true;
		return false;
	}

	private int nextFreeSlot() {
		for (int slot = 0; slot < slotToAnswer.length; slot++)
			if (slotToAnswer[slot] < 0)
				return slot;
		throw new RuntimeException("Kein freies Antwortfeld mehr — isComplete() hätte vorher greifen müssen");
	}

	/** Aufgedeckt wird immer die erste Schreibvariante. */
	private String textOf(int answerIndex) {
		return step.answers().get(answerIndex).variants().get(0);
	}


	private static boolean hasHints(Fast step) {
		for (Answer answer : step.answers())
			if (answer.hint() != null)
				return true;
		return false;
	}
}
