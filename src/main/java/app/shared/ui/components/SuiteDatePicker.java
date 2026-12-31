package app.shared.ui.components;

import java.time.LocalDate;

import app.shared.UiUtils;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Skin;
import javafx.scene.control.skin.DatePickerSkin;

/**
 * Der DatePicker der Suite.
 * Zwei Festlegungen: keine Kalenderwochen, und Tab ist auch im aufgeklappten Kalender gesperrt.
 */
public class SuiteDatePicker extends DatePicker {

	public SuiteDatePicker(LocalDate defaultDate) {
		super(defaultDate);
		setShowWeekNumbers(false);
	}

	/** Der Kalender ist ein Popup mit eigener Scene — die Sperre des Fensters reicht dort nicht hin. */
	@Override
	protected Skin<?> createDefaultSkin() {
		DatePickerSkin skin = new DatePickerSkin(this);
		skin.getPopupContent().sceneProperty().addListener((_, _, scene) -> {
			if (scene != null)
				UiUtils.blockTab(scene);
		});
		return skin;
	}
}
