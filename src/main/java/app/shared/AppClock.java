package app.shared;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.TimeZone;

/**
 * Der <b>Arbeitstag</b> der Suite: der Kalendertag, an dem sie gestartet wurde, eingefroren bis
 * zum Beenden.
 *
 * <p><b>Zwei Tage.</b> {@link #TODAY} ist der Tag in der Heimatzone und gilt für die beim Start
 * geholten Activity- und Alkoholdaten samt ihrer Auswertung im Dashboard. {@link #learnDay()} ist
 * der Tag nach der Windows-Uhr und gilt für die Fälligkeit von Karten und Regionen samt dem
 * Fortschreiben des Lernstands. Verschieden sind die beiden, wenn Windows in einer anderen Zone
 * steht oder vorgelernt wird.</p>
 *
 * <p><b>Vorlernen.</b> {@link #learnAhead()} stellt den Lerntag einmalig um einen Tag vor, bis zum
 * Beenden der Suite. Das darf nur zwischen zwei Lernsessions geschehen, und wer Fälligkeiten hält,
 * muss danach neu laden — beides stellt der Controller sicher.</p>
 *
 * <p><b>Warum.</b> Zwei Gründe, und beide verlangen dasselbe. Eine Lernsession, die um 23:58
 * beginnt und um 00:03 speichert, muss durchgehend einen Tag meinen — sonst wird gegen den einen
 * Tag gerechnet und auf den anderen geschrieben. Und eine Auswertung muss denselben Tag nehmen,
 * mit dem ihre Daten geholt wurden: Der Wochen-Streak kann am Montag um 00:30 nichts über den
 * Sonntag sagen, weil der noch nicht importiert ist. Die laufende Uhr lieferte dort eine Zahl
 * über einen Tag, für den es keine Daten gibt.</p>
 *
 * <p><b>Wofür nicht.</b> Zeitstempel ({@code played_timestamp}, Logzeilen), Zeitspannen („wie
 * lange her") und Uhrzeiten („ist es vor 6 Uhr") nehmen die laufende Uhr. Sie fragen nicht nach
 * dem Arbeitstag. Sie laufen in der Heimatzone, die {@link #init()} zur Standardzone der JVM macht;
 * nur Lernen und Wochentagsberechnung stempeln über {@link #learnNow()} nach der Windows-Uhr. Das
 * gilt auch beim Vorlernen: {@code played_timestamp} trägt die echte Zeit, {@code played_day} den
 * Lerntag.</p>
 */
public final class AppClock {
    /** Maßgeblich für alles, was die Suite selbst stempelt oder umrechnet, außer dem Lernen. */
    public static final ZoneId HOME_ZONE = ZoneId.of("Europe/Berlin");
    /** Die in Windows eingestellte Zone. Muss vor {@link #init()} gelesen sein. */
    public static final ZoneId WINDOWS_ZONE = ZoneId.systemDefault();

    public static final LocalDate TODAY = LocalDate.now(HOME_ZONE);

    private static LocalDate learnDay = LocalDate.now(WINDOWS_ZONE);
    private static boolean learningAhead;

    private AppClock() {}

    /** Friert beide Tage ein und stellt die JVM auf die Heimatzone. {@code ThosSuiteApp} ruft sie als Erstes. */
    public static void init() {
        TimeZone.setDefault(TimeZone.getTimeZone(HOME_ZONE));
    }

    public static LocalDate learnDay() {
        return learnDay;
    }

    /** Ob der Lerntag vorgestellt ist. */
    public static boolean isLearningAhead() {
        return learningAhead;
    }

    /** Stellt den Lerntag auf den nächsten Tag. Geht nur einmal je Lauf. */
    public static void learnAhead() {
        if (learningAhead)
            throw new IllegalStateException("Der Lerntag ist bereits vorgestellt: " + learnDay);
        learnDay = learnDay.plusDays(1);
        learningAhead = true;
    }

    /** Die laufende Uhr des Lernens, nach der Windows-Zone. */
    public static LocalDateTime learnNow() {
        return LocalDateTime.now(WINDOWS_ZONE);
    }

    /**
     * Der letzte Tag, der in beiden Zonen vorbei ist. Nur bis hierhin werden Tagesdaten geholt oder
     * abgefragt: Ein noch laufender Tag würde unvollständig gespeichert und nie wieder geholt.
     */
    public static LocalDate lastCompletedDay() {
        LocalDate earlier = learnDay.isBefore(TODAY) ? learnDay : TODAY;
        return earlier.minusDays(1);
    }
}