package app.controller;

import java.util.List;

import app.controller.model.PlayMenuNode;
import app.controller.model.StatisticsItem;
import app.learn.anki.model.CardSortOrder;
import app.learn.model.LearnSessionInfo;
import app.shared.AppClock;
import app.shared.Config;
import app.shared.Log;
import app.shared.UiUtils;
import app.shared.model.ScreenView;
import app.shared.skin.Skin;
import app.shared.skin.SkinService;
import app.shared.ui.MainWindowHeaderBar;
import javafx.collections.ObservableList;
import javafx.geometry.Dimension2D;
import javafx.scene.Scene;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HeaderBar;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/**
 * A wrapper around the stage (the window) of the application. Holds a StackPane as its contentPane, the anchor.
 * The Stack Pane is sized correctly according to the current skin. All children will be sized by the contentPane.
 */
/*
 * Klassenweit, nicht je Methode: betroffen sind {@code javafx.scene.layout.HeaderBar} und
 * {@code StageStyle.EXTENDED} an vier Stellen — eine davon ist die Felddeklaration des
 * HeaderBar, und ein Feld braucht seine eigene Annotation. Drei Stücke statt einem.
 */
@SuppressWarnings("deprecation")
public class MainWindow {

	private final StackPane contentPane;
	
    private Menu menuLearn = null;
    private Menu menuSort = null;
    // Untermenüs von Lernen (unten, hinter einem Trenner)
    private Menu menuFreePlay = null;
    private List<PlayMenuNode> playMenuNodes;
    private List<LearnSessionInfo> todaysLearnSessions;
    
    /**
     * Der Controller bekommt alle Menü- und Tastenereignisse dieses Fensters — und nur er.
     * Deshalb ruft das Fenster ihn direkt, statt 18 einzelne Callbacks zu halten, die ohnehin
     * alle aus demselben Konstruktor kommen. Gesetzt wird er dort, bevor das Fenster sichtbar
     * ist; beide wohnen im selben Paket, der Paketgraph bleibt davon unberührt.
     */
    private Controller controller;
    
    private Stage stage;
    private HeaderBar headerBar;
    private BorderPane root;
    
    private long lastEscapeTime;

    public MainWindow(Stage stage) {
    	this.stage = stage;
        // 1. Fenster-Basics (unabhängig vom Skin)
        stage.initStyle(StageStyle.EXTENDED);
        stage.setTitle("Thos Suite"); // Steht in der Titelleiste und beim Hovern über das Taskleisten-Icon.
        stage.setResizable(false);
        
        // 2. Struktur anlegen (Container überleben den Skin-Wechsel)
        root = new BorderPane();
        
        // 3. Unseren Anker direkt hier bauen und einhängen
        contentPane = new StackPane();
        root.setCenter(contentPane);
        
        // 4. Scene erstellen
        Scene scene = new Scene(root);
        stage.setScene(scene);
        
        // 5. Globale Handler
        initKeyBindings();
    }
    
    /**
     * Baut die UI-Inhalte neu auf basierend auf dem aktuellen Skin.
     * Wird in der Startklasse und bei Skin-Wechsel aufgerufen.
     */
    public void buildStyledUi() {
        Skin skin = SkinService.get();
        
        // A. Sizing unserer contentPane
        Dimension2D size = skin.getContentSize();
        contentPane.setPrefSize(size.getWidth(), size.getHeight());
        contentPane.setMinSize(size.getWidth(), size.getHeight());
        contentPane.setMaxSize(size.getWidth(), size.getHeight());
        
        // B. Styling
        skin.styleScene(stage.getScene());
        
        // C. Header & Menü (Neu erstellen & setzen)
        headerBar = new MainWindowHeaderBar(stage, buildMenuBar());

        // D. Sicherstellen, dass Minimize und Close-Button die ganze Höhe ausnutzen...
        headerBar.heightProperty().addListener((_, _, newVal) ->
            HeaderBar.setPrefButtonHeight(stage, newVal.doubleValue())
        );
        
        root.setTop(headerBar);

        // E. Fenster nachmessen. Die Höhe der Titelleiste hängt an der Schrift des Skins — ohne das
        // hier bliebe das Fenster auf dem Maß des vorigen Skins, und die BorderPane zeigte den
        // Überschuss als Streifen über und unter der starren contentPane. applyCss davor, damit die
        // neue Schriftgröße schon in den Maßen steckt und nicht erst beim nächsten Puls.
        root.applyCss();
        stage.sizeToScene();
    }
    
	/** Welche Menüs es gibt, ist Navigation — das entscheidet das Fenster, nicht der Skin. */
	private MenuBar buildMenuBar() {
        MenuBar menuBar = new MenuBar();
        HeaderBar.setDragType(menuBar, null);
        
        // DATEI-MENÜ
        Menu menuFile = new Menu("Datei");
        MenuItem item = new MenuItem("Schließen");
        item.setOnAction(_ -> controller.closeSelected());
        menuFile.getItems().add(item);
        item = new MenuItem("Suite beenden");
        item.setOnAction(_ -> controller.quitSelected());
        menuFile.getItems().add(item);
        
        // SORTIER-UNTERMENÜ (unter Lernen) — vor dem Lernen-Menü anlegen, weil
        // updateLearnMenuItems() es ans Ende der Lernen-Einträge hängt.
        menuSort = new Menu("Anzeigereihenfolge");

        String lastSortOrderString = Config.get("pref.sortOrder");
        for (CardSortOrder order : CardSortOrder.values()) {
            item = new MenuItem(order.getDisplayName());
            item.setOnAction(e -> {
            	Config.set("pref.sortOrder", order.name());
                controller.sortOrderChanged();
                // Alle anderen enablen, dieses disablen
                for (MenuItem menuItem : menuSort.getItems()) {
                    menuItem.setDisable(menuItem == e.getSource());
                }
            });
            if (order.name().equals(lastSortOrderString))
            	item.setDisable(true);
            menuSort.getItems().add(item);
        }
        
        // OHNE-FORTSCHRITT-UNTERMENÜ (unter Lernen) — vor dem Lernen-Menü anlegen, weil
        // updateLearnMenuItems() es ans Ende der Lernen-Einträge hängt.
        menuFreePlay = new Menu("Ohne Fortschritt");
        if (playMenuNodes != null) {
            updatePlayMenuItems();
        }

        // LERNEN-MENÜ
        menuLearn = new Menu("Lernen");
        if (todaysLearnSessions != null) {
            updateLearnMenuItems();
        }
        
        // STATISTIK-MENÜ
        Menu menuStatistics = new Menu("Statistik");
        for (StatisticsItem statisticsItem : StatisticsItem.values()) {
            MenuItem menuItem = new MenuItem(statisticsItem.label());
            menuItem.setOnAction(_ -> controller.onStatisticsMenuItemSelected(statisticsItem));
            menuStatistics.getItems().add(menuItem);
        }
        
        // MODULE-MENÜ
        Menu menuModule = new Menu("Module");
        MenuItem exportItem = new MenuItem("Export");
        exportItem.setOnAction(_ -> controller.exportSelected());
        menuModule.getItems().add(exportItem);
        MenuItem movieItem = new MenuItem("Filme");
        movieItem.setOnAction(_ -> controller.movieSelected());
        menuModule.getItems().add(movieItem);
        MenuItem diaryViewItem = new MenuItem("Tagebuch lesen");
        diaryViewItem.setOnAction(_ -> controller.diaryViewSelected());
        menuModule.getItems().add(diaryViewItem);
        MenuItem diaryItem = new MenuItem("Tagebucheintrag erstellen");
        diaryItem.setOnAction(_ -> controller.diaryCreateSelected());
        menuModule.getItems().add(diaryItem);
        MenuItem additionalMovieItem = new MenuItem("Erweiterter TMDB-Import");
        additionalMovieItem.setOnAction(_ -> controller.additionalTmdbImportSelected());
        menuModule.getItems().add(additionalMovieItem);
        MenuItem weekdayItem = new MenuItem("Wochentagsberechnung");
        weekdayItem.setOnAction(_ -> controller.weekdaySelected());
        menuModule.getItems().add(weekdayItem);
        MenuItem mattressItem = new MenuItem("Matratze");
        mattressItem.setOnAction(_ -> controller.mattressSelected());
        menuModule.getItems().add(mattressItem);
        MenuItem quizItem = new MenuItem("Quiz");
        quizItem.setOnAction(_ -> controller.quizSelected());
        menuModule.getItems().add(quizItem);
        MenuItem learnAheadItem = new MenuItem("Vorlernen");
        learnAheadItem.setOnAction(_ -> controller.learnAheadSelected());
        menuModule.getItems().add(learnAheadItem);
        menuModule.setOnShowing(_ -> learnAheadItem.setDisable(!controller.canLearnAhead()));

        
        // ANSICHT-MENÜ
        Menu menuView = new Menu("Ansicht");
        Skin currentSkin = SkinService.get();
        
        for (Skin availableSkin : SkinService.getAllSkins()) {
            String displayName = availableSkin.getDisplayName();
            boolean isCurrentSkin = availableSkin.getClass() == currentSkin.getClass();
            String menuText = (isCurrentSkin ? "✓ " : "") + displayName;
            
            item = new MenuItem(menuText);
            item.setOnAction(_ -> {
                if (availableSkin == currentSkin) return;
                controller.newSkinSelected(availableSkin);
            });
            menuView.getItems().add(item);
        }
        addSpacer(menuView);
        MenuItem itemReload = new MenuItem("Aktualisieren");
        itemReload.setOnAction(_ -> controller.triggerSkinRefresh());
        menuView.getItems().add(itemReload);

        // HILFE-MENÜ ("?")
        Menu menuHelp = new Menu("?");
        MenuItem infoItem = new MenuItem("Info");
        infoItem.setOnAction(_ -> controller.infoSelected());
        menuHelp.getItems().add(infoItem);

        // Menüs zur MenuBar hinzufügen
        menuBar.getMenus().addAll(menuFile, menuLearn, menuStatistics, menuModule, menuView, menuHelp);
        return menuBar;
    }
    
    private void updateLearnMenuItems() {
        menuLearn.setText(AppClock.isLearningAhead() ? "Vorlernen" : "Lernen");
        menuLearn.getItems().clear();
        for (LearnSessionInfo info : todaysLearnSessions) {
            MenuItem item = new MenuItem(info.formatForMenu());
            if (!info.isStillDueToday()) {
                item.setDisable(true);
            } else {
                item.setOnAction(_ -> controller.onLearnMenuItemSelected(info));
            }
            menuLearn.getItems().add(item);
        }
        addSpacer(menuLearn);
        menuLearn.getItems().addAll(menuSort, menuFreePlay);
    }
    
 // Methoden
    public void setPlayItems(List<PlayMenuNode> nodes) {
        playMenuNodes = nodes;
        updatePlayMenuItems();
    }

    private void updatePlayMenuItems() {
        if (menuFreePlay == null) return;
        
        menuFreePlay.getItems().clear();
        for (PlayMenuNode node : playMenuNodes) {
            MenuItem menuItem = new MenuItem(node.label());
            menuItem.setOnAction(_ -> controller.onPlayMenuItemSelected(node));
            menuFreePlay.getItems().add(menuItem);
        }
    }
    
    public void setTitle(String title) {
        stage.setTitle(title);
    }

    public void setLearnItems(List<LearnSessionInfo> infoList) {
        todaysLearnSessions = infoList;
        updateLearnMenuItems();
    }
    
    public void addLearnItems(List<LearnSessionInfo> infoList) {
        todaysLearnSessions.addAll(infoList);
        updateLearnMenuItems();
    }
    
    public void showScreenView(ScreenView view) {
    	contentPane.getChildren().setAll(view.getPane());
    }
    
    private void initKeyBindings() {
        UiUtils.blockTab(stage.getScene());

        // Filter, weil Pause keinem Bedienelement gehört: so kommt sie auch an, wenn ein Eingabefeld sie schluckt.
        stage.getScene().addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.PAUSE)
                controller.pausePressed();
        });

        // Handler, weil ESC ein Bedienelement legitim für sich beanspruchen darf (Vorschlags-Popup schließen).
    	stage.getScene().setOnKeyPressed(event -> {
            switch (event.getCode()) {
                case ESCAPE: {
                	long now = System.currentTimeMillis();
                    // Ignoriere wenn letzter ESC gerade eben gedrückt wurde
                    if (now - lastEscapeTime < 500) {
                    	Log.debug(this, "Oha, wohl ein Tastatur-Glitsch, so schnell hintereinander 2x ESC...");
                        event.consume();
                        return;
                    }
                    lastEscapeTime = now;
                    controller.escPressed();
                    break;
                }
                case ENTER: {
                    controller.enterPressed();
                    break;
                }
                default:
                    break;
            }
        });
    }
    
    /**
     * Ich habe es nicht hinbekommen, dem Trenner über CSS mehr vertikales Padding zu geben, deswegen der Hack...
     */
    private void addSpacer(Menu menu) {
        SeparatorMenuItem separator = new SeparatorMenuItem();
        MenuItem spacer = new MenuItem("");
        spacer.setDisable(true);
        spacer.getStyleClass().add("my-spacer");
        menu.getItems().add(spacer);
        menu.getItems().add(separator);
        MenuItem spacer2 = new MenuItem("");
        spacer2.setDisable(true);
        spacer2.getStyleClass().add("my-spacer");
        menu.getItems().add(spacer2);
    }
    
    /** Setzt der Controller in seinem Konstruktor, bevor das Fenster sichtbar wird. */
    public void setController(Controller controller) {
        this.controller = controller;
    }

	public void show() {
		stage.show();		
	}

	public ObservableList<Image> getIcons() {
		return stage.getIcons();
	}

	public void centerOnScreen() {
		stage.centerOnScreen();
	}

	public Window getStage() {
		return stage;
	}
}