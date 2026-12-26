package app.learn.anki;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import app.learn.anki.model.Card;
import app.learn.anki.model.HardCard;
import app.learn.model.Deck;
import app.learn.model.DeckCategory;
import app.learn.model.LearnStat;
import app.shared.model.HardCardData;
import app.shared.model.Screen;
import app.shared.model.ScreenView;
import app.shared.model.SessionSwitchStrategy;
import app.shared.ui.HardCardsScreenView;

/**
 * Die schwersten Karten je Anki-Deck, zum Ansehen und zum freien Spielen.
 */
public class HardCardsScreen implements Screen {

	private final AnkiDeckService service;
	private final BiConsumer<Deck, List<Card>> onPlay;
	private final Map<String, Deck> decksByName = new LinkedHashMap<>();
	private final HardCardsScreenView view;

	private Deck deck = Deck.HANNOVER_CARDS;
	private boolean lastYearOnly = true;
	private List<HardCard> hardCards;

	/** @param onPlay startet ein freies Spiel mit den Karten und ersetzt damit diesen Screen */
	public HardCardsScreen(AnkiDeckService service, BiConsumer<Deck, List<Card>> onPlay) {
		this.service = service;
		this.onPlay = onPlay;
		for (Deck type : Deck.values())
			if (type.getCategory() == DeckCategory.ANKI_DECK)
				decksByName.put(type.getDisplayName(), type);

		view = new HardCardsScreenView(List.copyOf(decksByName.keySet()), new HardCardsScreenView.Listener() {
			@Override public void onDeckSelected(String deckName) { deck = decksByName.get(deckName); load(); }
			@Override public void onPeriodSelected(boolean onlyLastYear) { lastYearOnly = onlyLastYear; load(); }
			@Override public void onCardSelected(int index) { onPlay.accept(deck, List.of(hardCards.get(index).card())); }
			@Override public void onPlayAllSelected() { playAll(); }
		});
		load();
	}

	private void load() {
		hardCards = service.getHardestCards(deck, lastYearOnly);
		List<HardCardData> rows = new ArrayList<>();
		for (HardCard hard : hardCards) {
			LearnStat stat = hard.card().getLearnStat();
			rows.add(new HardCardData(hard.card().getStatisticText(), hard.mistakes(),
					stat.getCurrentLevel(), stat.getLastPlayed()));
		}
		view.show(deck.getDisplayName(), lastYearOnly, rows);
	}

	private void playAll() {
		List<Card> cards = new ArrayList<>();
		for (HardCard hard : hardCards)
			cards.add(hard.card());
		onPlay.accept(deck, cards);
	}

	@Override
	public ScreenView getView() {
		return view;
	}

	@Override
	public void refresh() {
		view.rebuild();
	}

	@Override
	public SessionSwitchStrategy getSwitchStrategy() {
		return SessionSwitchStrategy.IMMEDIATE;
	}
}
