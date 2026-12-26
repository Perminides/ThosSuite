package app.shared.ui;

import java.util.ArrayList;
import java.util.List;

import app.shared.model.HardCardData;
import app.shared.model.ScreenView;
import app.shared.skin.SkinService;
import app.shared.ui.components.HardCardTile;
import app.shared.ui.components.SuiteBackground;
import app.shared.ui.components.SuiteCardList;
import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Die schwersten Karten eines Decks: links Deck und Zeitraum, rechts die Liste.
 *
 * <p>Entscheidet nichts selbst — jeder Klick geht an den {@link Listener}, der mit {@link #show}
 * antwortet.</p>
 */
public class HardCardsScreenView implements ScreenView {

	private static final PseudoClass CHOSEN = PseudoClass.getPseudoClass("chosen");
	private static final double SIDE_SHARE = 0.20; // Breite der linken Spalte, Anteil an der Contentbreite

	public interface Listener {
		void onDeckSelected(String deckName);
		void onPeriodSelected(boolean lastYearOnly);
		/** @param index Stelle der Karte in der zuletzt gezeigten Liste */
		void onCardSelected(int index);
		void onPlayAllSelected();
	}

	private final VBox pane = new VBox();
	private final List<String> deckNames;
	private final Listener listener;

	private final List<Button> deckButtons = new ArrayList<>();
	private Button lastYearButton;
	private Button totalButton;
	private Button playAllButton;
	private SuiteCardList cardList;

	private String shownDeck;
	private boolean shownLastYearOnly;
	private List<HardCardData> shownCards = List.of();

	public HardCardsScreenView(List<String> deckNames, Listener listener) {
		this.deckNames = deckNames;
		this.listener = listener;
		pane.getStyleClass().add("hard-cards-root");
		VBox.setVgrow(pane, Priority.ALWAYS);
		build();
	}

	public void show(String deckName, boolean lastYearOnly, List<HardCardData> cards) {
		shownDeck = deckName;
		shownLastYearOnly = lastYearOnly;
		shownCards = cards;
		update();
	}

	/** Neuaufbau nach einem Skinwechsel, Auswahl und Liste bleiben stehen. */
	public void rebuild() {
		build();
		update();
	}

	private void build() {
		pane.setBackground(SuiteBackground.of(SkinService.get().emptyWallpaperPath()));

		VBox side = new VBox();
		side.getStyleClass().add("hard-cards-side");
		double width = SkinService.get().getContentSize().getWidth() * SIDE_SHARE;
		side.setMinWidth(width);
		side.setMaxWidth(width);

		side.getChildren().add(new Label("Deck:"));
		deckButtons.clear();
		for (String name : deckNames)
			deckButtons.add(choice(name, () -> listener.onDeckSelected(name)));
		side.getChildren().addAll(deckButtons);

		lastYearButton = choice("Letztes Jahr", () -> listener.onPeriodSelected(true));
		totalButton = choice("Gesamt", () -> listener.onPeriodSelected(false));
		side.getChildren().addAll(new Label("Fehler:"), lastYearButton, totalButton);

		playAllButton = choice("Alle spielen", listener::onPlayAllSelected);
		side.getChildren().addAll(new Label("Freies Spiel:"), playAllButton);

		cardList = new SuiteCardList();
		HBox.setHgrow(cardList, Priority.ALWAYS);

		HBox content = new HBox(side, cardList);
		content.getStyleClass().add("hard-cards-content");
		VBox.setVgrow(content, Priority.ALWAYS);
		pane.getChildren().setAll(content);
	}

	private Button choice(String text, Runnable onClick) {
		Button button = new Button(text);
		button.getStyleClass().add("hard-cards-choice");
		button.setMaxWidth(Double.MAX_VALUE);
		button.setOnAction(_ -> onClick.run());
		return button;
	}

	private void update() {
		for (Button button : deckButtons)
			button.pseudoClassStateChanged(CHOSEN, button.getText().equals(shownDeck));
		lastYearButton.pseudoClassStateChanged(CHOSEN, shownLastYearOnly);
		totalButton.pseudoClassStateChanged(CHOSEN, !shownLastYearOnly);
		playAllButton.setDisable(shownCards.isEmpty());

		List<HardCardTile> tiles = new ArrayList<>();
		for (int i = 0; i < shownCards.size(); i++) {
			int index = i;
			HardCardTile tile = new HardCardTile(shownCards.get(i));
			tile.setOnMouseClicked(_ -> listener.onCardSelected(index));
			tiles.add(tile);
		}
		cardList.setCards(tiles);
		cardList.setVvalue(0);
	}

	@Override
	public Pane getPane() {
		return pane;
	}
}
