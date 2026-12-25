package app.controller;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import app.activity.ActivityDashboardService;
import app.alc.repository.AlcRepository;
import app.learn.anki.AnkiDeckService;
import app.learn.anki.repository.DeckRepository;
import app.learn.model.Deck;
import app.mattress.repository.MattressRepository;
import app.messaging.repository.MessageRepository;
import app.shared.Config;
import app.shared.model.DashboardTileData;
import app.shared.model.Screen;
import app.shared.model.ScreenView;
import app.shared.model.SessionSwitchStrategy;
import app.shared.ui.DashboardScreenView;
import app.weekday.model.WeekdayStats;
import app.weekday.repository.WeekdayRepository;

public class DashboardScreen implements Screen {

    private DashboardScreenView view = new DashboardScreenView();
    private final AnkiDeckService ankiDeckService;

    public DashboardScreen(AnkiDeckService ankiDeckService) {
        this.ankiDeckService = ankiDeckService;
        buildContent();
    }

    private void buildContent() {
        List<DashboardTileData> tiles = new ArrayList<>();

        ActivityDashboardService activityService = new ActivityDashboardService();
        int stepsNeeded = activityService.calculateRemainingDailySteps();
        if (stepsNeeded < 0)
        	stepsNeeded = 0;
        String formattedSteps = NumberFormat.getInstance(Locale.GERMANY).format(stepsNeeded);
        tiles.add(new DashboardTileData(
            	formattedSteps,
                "Schritte pro Tag noch nötig"
            ));

        tiles.add(new DashboardTileData(
            	"" + activityService.calculateCurrentStreak(),
                "Aktueller Aktivitäts-Streak in Wochen (Rekord: " + activityService.calculateRecordStreak() + ")"
            ));

        AlcRepository alcoholRepo = new AlcRepository();
        int balance = alcoholRepo.getCurrentBalance();
        tiles.add(new DashboardTileData(
                "" + balance,
                "Aktueller Alkoholkontostand"
            ));

        WeekdayRepository wr = new WeekdayRepository();
        WeekdayStats ws = wr.getWeekdayStats();
        tiles.add(new DashboardTileData(
            	"" + ws.currentStreak(),
                "Aktueller Wochentags-Streak in Tagen (Rekord: " + ws.maxStreak() + ")"
            ));

        MattressRepository mr = new MattressRepository();
        long daysUntilMattressTurn = mr.getDaysUntilNextTurn();
        tiles.add(new DashboardTileData(
                "" + daysUntilMattressTurn,
                "Tage bis zum Wenden der Matratze"
            ));

        MessageRepository sr = new MessageRepository();
        int messagesToday = sr.getMessageCountToday();
        tiles.add(new DashboardTileData(
            	"" + messagesToday,
                "Heute importierte Nachrichten"));
        
        LocalDate lastWhatsApp = sr.getLastMessageDate("whatsapp");
        tiles.add(new DashboardTileData(
            	lastWhatsApp.format(DateTimeFormatter.ofPattern("dd.MM.")),
                "Letzte WhatsApp-Nachricht"));

        int daysSinceLastAdditionalTmdbImport = Config.getDaysSince("tmdb.lastAdditionalImportRun");
        tiles.add(new DashboardTileData(
            	"" + daysSinceLastAdditionalTmdbImport,
                "Tage seit letztem Extra-TMDB-Import"));
        
        DeckRepository dr = new DeckRepository();
        int ankiCards = dr.getNoOfLearnedCards();
        String formattedCards = NumberFormat.getInstance(Locale.GERMANY).format(ankiCards);
        tiles.add(new DashboardTileData(
                formattedCards,
                "Anzahl Ankikarten"
            ));

        // Nur solange noch Karten offen sind; kommen neue dazu, ist die Kachel wieder da.
        int newFlagCards = ankiDeckService.getNewCardCount(Deck.FLAG_CARDS);
        if (newFlagCards > 0) {
            int allFlagCards = ankiDeckService.getCardCount(Deck.FLAG_CARDS);
            int percentSeen = (allFlagCards - newFlagCards) * 100 / allFlagCards; // abgerundet
            tiles.add(new DashboardTileData(
                    percentSeen + " %",
                    "Länderfragen schon gesehen (noch " + NumberFormat.getInstance(Locale.GERMANY).format(newFlagCards) + ")"
                ));
        }

        view.build(tiles);

    }

    @Override
    public ScreenView getView() {
    	return view;
    }

    @Override
    public void refresh() {
    	buildContent();
    }

    @Override
    public SessionSwitchStrategy getSwitchStrategy() {
        return SessionSwitchStrategy.IMMEDIATE;
    }
}
