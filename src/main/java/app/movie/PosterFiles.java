package app.movie;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import app.shared.Config;
import app.shared.ImageUtils;
import app.shared.Log;

/**
 * Die Posterdateien der TMDB-Importe: Dateiname bauen und ablegen.
 *
 * <p>Alle Poster liegen im selben Ordner, gleich ob sie zu einem Film, einer Serie oder einer
 * Staffel gehören — deshalb steht der Pfad hier einmal und nicht in jedem Importer.</p>
 *
 * <p>{@link #store} nimmt den rohen {@code poster_path} von TMDB und das Bild — Maße und Dateiname
 * entstehen hier, nicht beim Aufrufer. Zurück kommt, was dessen DB-Schreiben braucht.</p>
 */
class PosterFiles {

	/** Die Sprache im Dateinamen und in der Bild-Tabelle. Alle Poster kommen in der TMDB-Grundsprache. */
	static final String LANGUAGE = "en-US";

	/** Ein abgelegtes Poster: wie die Datei heißt und welche Maße das Bild wirklich hat. */
	record StoredPoster(String filename, int width, int height) {}

	private PosterFiles() {
	}

	/**
	 * Legt ein Poster ab und überschreibt eine vorhandene Datei.
	 *
	 * <p>Der Name enthält den Bildnamen von TMDB und die Maße, gleicher Name heißt also gleiches
	 * Bild. Vorhanden sein darf es: aus einem gescheiterten Import, weil sich Staffel und Serie ein
	 * Bild teilen oder weil die Film-DB von einem anderen Rechner stammt. Überschreiben statt
	 * stehen lassen, weil das auch eine beschädigte Datei repariert.</p>
	 */
	static StoredPoster store(String posterPath, byte[] image) {
		StoredPoster stored = describe(posterPath, image);
		File file = pathFor(stored.filename()).toFile();
		if (file.exists())
			Log.info(PosterFiles.class, "Poster schon vorhanden, wird überschrieben: " + stored.filename());
		write(file, image, stored.filename());
		return stored;
	}

	private static StoredPoster describe(String posterPath, byte[] image) {
		int[] dim = ImageUtils.dimensions(image);
		return new StoredPoster(buildFilename(posterPath, dim[0], dim[1]), dim[0], dim[1]);
	}

	/** {@code originalname_language_width_height.jpg} */
	private static String buildFilename(String posterPath, int width, int height) {
		String base = posterPath.startsWith("/") ? posterPath.substring(1) : posterPath;
		base = base.substring(0, base.lastIndexOf('.'));
		return base + "_" + LANGUAGE + "_" + width + "_" + height + ".jpg";
	}

	private static Path pathFor(String filename) {
		return Config.getPath("imageFolder").resolve("tmdb").resolve(filename);
	}

	private static void write(File file, byte[] image, String filename) {
		try {
			file.getParentFile().mkdirs();
			Files.write(file.toPath(), image);
			Log.debug(PosterFiles.class, "Bild gespeichert: " + filename);
		} catch (Exception e) {
			throw new RuntimeException("Poster speichern fehlgeschlagen. filename: " + filename, e);
		}
	}
}
