package app.learn.anki.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import app.learn.model.Deck;
import app.learn.model.LearnStat;
import app.shared.AppClock;

/**
 * Aktueller Ansatz: Jede Karte gibt es genau 1x im Speicher!
 */
public class Card {
    /**
     * Ein Stück Karte: ein fester Schritt oder ein Block, dessen Segmente gegeneinander gewürfelt
     * werden. Die Karte hält ihre Stücke und nicht die fertige Folge — gewürfelt wird beim Abrufen,
     * einmal je Durchgang.
     */
    public sealed interface Chunk permits FixedStep, ShuffleBlock {}
    public record FixedStep(Step step) implements Chunk {}
    public record ShuffleBlock(List<List<Step>> segments) implements Chunk {}

    private final List<Chunk> chunks;
	private final List<Step> onFailSteps;
	/** Erst Deck und Id zusammen sind eindeutig. */
	private final Deck deck;
	private final int id;
	/** Spalte 2 der Deck-Datei, darf leer sein. */
	private final String remark;
	private final Set<String> labels;
	
	private LearnStat learnStat;

	/**
	 * Baut die Karte aus ihren fertigen Teilen. Die Prüfungen hier sind Sinnfragen — sie lesen sich
	 * an der Struktur ab und hängen nicht daran, wie die Zeile geschrieben war. Die Grammatik der
	 * Zeile selbst prüft der Parser.
	 */
	public Card(Deck deck, int id, String remark, Set<String> labels, List<Chunk> chunks, List<Step> onFailSteps) {
		this.deck = deck;
		this.id = id;
		this.remark = remark;
		this.labels = Set.copyOf(labels);
		this.chunks = List.copyOf(chunks);
		this.onFailSteps = List.copyOf(onFailSteps);

		// Die Karte ist an dieser Stelle längst entschieden — eine Frage danach wäre keine.
		for (Step step : this.onFailSteps)
			if (expectsInput(step))
				throw new RuntimeException("Karte " + id + ": der <OnFail>-Block fragt etwas");

		boolean asks = false;
		for (Chunk chunk : this.chunks) {
			if (chunk instanceof FixedStep fixed) {
				if (expectsInput(fixed.step()))
					asks = true;
				continue;
			}
			// Jedes Segment muss selbst nach Input fragen. Gewürfelt wird die Reihenfolge der
			// Segmente — eines ohne Input rutscht deshalb an JEDER Position unbemerkt durch, und je
			// nach Wurf mal hier, mal dort. Die Prüfung auf Kartenebene reicht nicht: die ist schon
			// zufrieden, wenn irgendein anderes Segment etwas fragt.
			List<List<Step>> segments = ((ShuffleBlock) chunk).segments();
			for (int i = 0; i < segments.size(); i++) {
				if (!expectsInput(segments.get(i)))
					throw new RuntimeException("Karte " + id + ": Shuffle-Segment " + (i + 1) + " von "
							+ segments.size() + " erwartet keinen Input");
				asks = true;
			}
		}
		if (!asks)
			throw new RuntimeException("Karte " + id + " erwartet keinen Input");
	}

	/** Die Schritte, bei denen die Karte etwas von mir will. Alles andere zeigt nur an. */
	private static boolean expectsInput(Step step) {
		return step instanceof Step.ChoiceStep || step instanceof Step.Input || step instanceof Step.Collect
				|| step instanceof Step.ClickMapElements || step instanceof Step.Fast;
	}

	/** Ob in dieser Folge überhaupt irgendwo nach Input gefragt wird. */
	private static boolean expectsInput(List<Step> steps) {
		for (Step step : steps)
			if (expectsInput(step))
				return true;
		return false;
	}

    public boolean isDueToday() {
    	return (learnStat != null && learnStat.getDueDate().isBefore(AppClock.LEARN_DAY.plusDays(1)));
    }
    
    public boolean isNew() {
    	return (learnStat == null);
    }
    
    public Deck getDeck() {
    	return deck;
    }
    
    public int getId() {
    	return id;
    }
    
    public String getRemark() {
    	return remark;
    }
    
    public LearnStat getLearnStat() {
    	return learnStat;
    }

	public void setLearnStat(LearnStat learnStat) {
		this.learnStat = learnStat;
	}

	/**
	 * Die Schritte eines Durchgangs. Shuffle-Blöcke werden dabei frisch gewürfelt
	 */
	public List<Step> getSteps() {
		List<Step> out = new ArrayList<>();
		for (Chunk chunk : chunks) {
			if (chunk instanceof FixedStep fixed) {
				out.add(fixed.step());
				continue;
			}
			List<List<Step>> segments = new ArrayList<>(((ShuffleBlock) chunk).segments());
			Collections.shuffle(segments);
			for (List<Step> segment : segments)
				out.addAll(segment);
		}
		return List.copyOf(out);
	}

	/**
	 * Der Abspann hinter {@code <OnFail>} — läuft nur, wenn die Karte falsch beantwortet wurde, und
	 * dann gleich mit der Aufdeckung. Leer, wenn die Zeile keinen Block trägt.
	 *
	 * <p>Er zeigt nur an: eine Merkhilfe fürs nächste Mal, die Auflösung, das echte Bild. Eine Frage
	 * darf nicht darin stehen — an dieser Stelle ist die Karte längst entschieden.</p>
	 *
	 * <p>Eine eigene Liste und kein Index in {@link #getSteps()}: So kann kein Aufrufer versehentlich
	 * durchlaufen und den Abspann auch nach einem fehlerfreien Durchgang zeigen.</p>
	 */
	public List<Step> getOnFailSteps() {
		return onFailSteps;
	}
	
	public Set<String> getLabels() {
		return labels;
	}
}