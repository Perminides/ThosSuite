package app.shared.ui.components;

import java.time.format.DateTimeFormatter;

import app.shared.model.HardCardData;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Eine schwere Lernkarte in der Liste: ihr Text, darunter Fehler, Level und letztes Spielen.
 *
 * <p>Trägt bewusst das CSS der Tagebuch-Karte, wie die Film-Kachel auch.</p>
 */
public class HardCardTile extends VBox implements Card {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");

	public HardCardTile(HardCardData data) {
		Label text = new Label(data.text());
		text.setWrapText(true);
		text.getStyleClass().add("diary-card-date");

		Label details = new Label(data.mistakes() + "x falsch · Level " + data.level()
				+ " · zuletzt " + data.lastPlayed().format(DAY));
		details.getStyleClass().add("diary-card-text");

		getStyleClass().add("diary-card");
		getChildren().addAll(text, details);
	}
}
