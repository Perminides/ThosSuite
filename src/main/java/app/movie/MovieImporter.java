package app.movie;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import app.movie.model.json.CastJSON;
import app.movie.model.json.CreditListJSON;
import app.movie.model.json.CrewJSON;
import app.movie.model.json.MovieJSON;
import app.movie.model.json.MovieRatingJSON;
import app.movie.model.json.MovieRatingsPageJSON;
import app.movie.repository.CrewFilterRepository;
import app.movie.repository.MovieRepository;
import app.movie.repository.PendingRepository;
import app.shared.Config;
import app.shared.DB;
import app.movie.PosterFiles.StoredPoster;
import app.shared.Log;

/**
 * Orchestriert den täglichen TMDB-Import.
 *
 * Ablauf:
 * 1. Seite 1 der bewerteten Filme laden
 * 2. Neue Bewertungen importieren (bis zum ersten Film, der schon in der DB steht)
 * 3. Rolling-Check: eine weitere Seite auf Umbewertungen prüfen
 * 4. Timestamps und Seitenzähler in key_values aktualisieren
 *
 * Serien und Episoden werden nicht hier behandelt — die laufen über einen
 * separaten manuellen Menüpunkt.
 *
 * Bilder landen im Dateisystem unter Config.getPath("imageFolder") im Unterordner "tmdb" —
 * den letzten Schritt resolved die Aufrufstelle, nicht Config.
 * Bild-Metadaten landen in der DB.
 *
 * Alle Fehler sind fatal — kein stiller Fallback.
 *
 * <p>Und dieser Import fragt nichts: er läuft als PreTask über dem Splash, wo kein Dialog
 * hingehört (siehe {@code Controller.runPreTasks}). Was er nicht entscheiden kann, parkt er —
 * unbekannte Crew-Jobs in den Pending-Tabellen für den {@code MovieCleanup}-PostTask, fehlende
 * Poster beim Lücken-Check des Serien-Imports.</p>
 */
public class MovieImporter {


    private final ApiClient api;
    private final MovieRepository movieRepo;
    private final CrewFilterRepository crewFilterRepo;
    private final PendingRepository pendingRepo;

    public MovieImporter() {
        this.api = new ApiClient();
        this.movieRepo = new MovieRepository();
        this.crewFilterRepo = new CrewFilterRepository();
        this.pendingRepo = new PendingRepository();
    }

    public void run() {
        Log.info(MovieImporter.class, "TmdbImporter gestartet");
        importMovies();
        Log.info(MovieImporter.class, "TmdbImporter abgeschlossen");
    }

    /**
     * Hauptablauf für den Filmimport.
     * Lädt zuerst Seite 1 für neue Bewertungen, dann die Rolling-Check-Seite
     * für Umbewertungen.
     */
    private void importMovies() {
        LocalDateTime lastImport = Config.getTime("tmdb.lastMovieImport");
        if (lastImport.toLocalDate().equals(LocalDate.now())) {
            Log.info(MovieImporter.class, "TMDB Filmimport heute bereits durchgeführt, überspringe.");
            return;
        }
        Log.info(MovieImporter.class, "Letzter Filmimport: " + lastImport + ". Wir starten einen neuen Import-Lauf.");

        crewFilterRepo.load();

        // Schritt 1+2: Seite 1 laden, neue Bewertungen importieren
        MovieRatingsPageJSON firstPage = api.getRatedMovies(1);
        int totalPages = firstPage.total_pages;
        int newMoviesImported = processNewMovies(firstPage);
        Log.info(MovieImporter.class, "Neue Filme importiert: " + newMoviesImported);

        // Schritt 3: Rolling-Check für Umbewertungen
        int lastCheckedPage = Config.getInt("tmdb.lastCheckedMoviePage");
        int nextPageToCheck = lastCheckedPage + 1;
        if (nextPageToCheck > totalPages)
            nextPageToCheck = 1;
        Log.info(MovieImporter.class, "Rolling-Check auf Seite " + nextPageToCheck + " von " + totalPages);
        MovieRatingsPageJSON rollingPage = nextPageToCheck == 1
                ? firstPage
                : api.getRatedMovies(nextPageToCheck);
        processReratedMovies(rollingPage);

        // Schritt 4: Timestamps aktualisieren
        Config.setTime("tmdb.lastMovieImport", LocalDateTime.now());
        Config.setInt("tmdb.lastCheckedMoviePage", nextPageToCheck);
        Log.info(MovieImporter.class, "Timestamps aktualisiert");
    }

    /**
     * Importiert alle neuen Bewertungen, von alt nach neu.
     *
     * <p>TMDB liefert von neu nach alt, und der erste Film, der schon in der DB steht, gilt als
     * Grenze. Deshalb wird erst gesammelt und dann rückwärts importiert: Scheitert ein Film, sind
     * nur ältere committet, und der nächste Lauf setzt genau bei ihm wieder an.</p>
     *
     * @return Anzahl neu importierter Filme
     */
    private int processNewMovies(MovieRatingsPageJSON firstPage) {
        List<MovieRatingJSON> newRatings = collectNewRatings(firstPage);
        for (MovieRatingJSON rating : newRatings.reversed())
            importNewMovie(rating);
        return newRatings.size();
    }

    /** Sammelt die Bewertungen bis zum ersten bekannten Film, von neu nach alt. Schreibt nichts. */
    private List<MovieRatingJSON> collectNewRatings(MovieRatingsPageJSON firstPage) {
        List<MovieRatingJSON> newRatings = new ArrayList<>();
        int pageNo = 1;
        MovieRatingsPageJSON page = firstPage;
        while (true) {
            for (MovieRatingJSON rating : page.results) {
                if (movieRepo.getMovieRating(rating.id) != null)
                    return newRatings;
                newRatings.add(rating);
            }
            if (pageNo >= page.total_pages)
                return newRatings;
            pageNo++;
            page = api.getRatedMovies(pageNo);
        }
    }

    /**
     * Prüft alle Einträge einer Seite auf Umbewertungen.
     * Vergleicht account_rating.value mit dem gespeicherten Wert in der DB.
     */
    private void processReratedMovies(MovieRatingsPageJSON page) {
        for (MovieRatingJSON rating : page.results) {
            Integer dbRating = movieRepo.getMovieRating(rating.id);
            if (dbRating == null)
                throw new RuntimeException("Film auf der Umbewertungs-Prüfseite nicht in DB gefunden. movieId: " + rating.id + " (" + rating.title + ")");
            if (!dbRating.equals(rating.account_rating.value)) {
                Log.info(MovieImporter.class, "Umbewertung erkannt für Film " + rating.id + " (" + rating.title + ")");
                String existingComment = movieRepo.getMovieComment(rating.id);
                movieRepo.updateMovieRating(rating, existingComment);
            }
        }
    }

    /**
     * Importiert einen einzelnen neuen Film vollständig:
     * Movie, Credits, Personen, Bilder, Rating — alles in einer Transaktion.
     */
    private void importNewMovie(MovieRatingJSON rating) {
        Log.info(MovieImporter.class, "Importiere neuen Film: " + rating.title + " (id=" + rating.id + ")");
        MovieJSON movie = api.getMovieDetails(rating.id);
        CreditListJSON credits = api.getMovieCredits(rating.id);
        List<byte[]> posters = movie.poster_path == null ? List.of() : api.getPosters(movie.poster_path);

        try (var conn = DB.getNewTmdbConnection()) {
            try {
                movieRepo.insertMovie(movie, conn);
                if (posters.isEmpty())
                    // Kein Dialog: der Import läuft als PreTask über dem Splash. Die Lücke holt der
                    // Lücken-Check des Serien-Imports nach und zählt sie bis dahin in seiner Zusammenfassung.
                    Log.info(MovieImporter.class, "Kein Poster bei TMDB für " + movie.title
                            + " (id=" + movie.id + ")");

                for (byte[] image : posters) {
                    StoredPoster stored = PosterFiles.store(movie.poster_path, image);
                    movieRepo.insertMovieImage(movie, stored.width(), stored.height(), stored.filename(), conn);
                }
                movieRepo.insertMovieRating(rating, null, conn);
                processCredits(credits, movie, conn);
                movieRepo.insertMovieGenres(movie, conn);
                movieRepo.insertMovieCountries(movie, conn);
                movieRepo.insertMovieLanguages(movie, conn);
                conn.commit();
                Log.info(MovieImporter.class, "Film erfolgreich importiert: " + movie.title);
            } catch (Exception e) {
                conn.rollback();
                throw new RuntimeException("Import fehlgeschlagen für Film: " + rating.title + " (id=" + rating.id + ")", e);
            }
        } catch (SQLException e) {
            throw new RuntimeException("TMDB-DB-Verbindung fehlgeschlagen", e);
        }
    }

    /**
     * Verarbeitet Credits eines Films:
     * - Cast: Person in DB, dann movie_to_person-Eintrag
     * - Crew whitelisted: wie Cast
     * - Crew blacklisted: ignorieren
     * - Crew unbekannt: Person und Crew-Eintrag in pending-Tabellen
     *
     * Alle Operationen laufen auf der übergebenen Transaktions-Connection.
     */
    private void processCredits(CreditListJSON credits, MovieJSON movie, Connection conn) {
        for (CastJSON cast : credits.cast) {
            movieRepo.insertPersonIfNotExists(api.getPerson(cast.id), conn);
            movieRepo.insertMovieCast(cast, movie.id, conn);
        }
        for (CrewJSON crew : credits.crew) {
            String job = crew.getJob();
            if (crewFilterRepo.isBlacklisted(job)) {
                Log.debug(MovieImporter.class, "Crew blacklisted, überspringe. personId=" + crew.id + ", job=" + job);
            } else if (crewFilterRepo.isWhitelisted(job)) {
                movieRepo.insertPersonIfNotExists(api.getPerson(crew.id), conn);
                movieRepo.insertMovieCrew(crew, movie.id, conn);
            } else {
                Log.info(MovieImporter.class, "Crew-Job unbekannt, in pending. personId=" + crew.id + ", job=" + job + ", film=" + movie.title);
                pendingRepo.insertPersonPending(api.getPerson(crew.id), conn);
                pendingRepo.insertCrewPending(movie.id, crew.id, crew.name, job, crew.department, crew.getCredit_id(), conn);
            }
        }
    }
}
