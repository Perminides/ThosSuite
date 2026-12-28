package app.learn.anki.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import app.learn.model.Deck;
import app.learn.model.LearnStat;
import app.shared.AppClock;
import app.shared.DB;

/**
 * Zugriff auf den Anki-Lernfortschritt in {@code card_learn_stat} und {@code card_log}.
 *
 * <p><b>Schlüssel ist die Deck-Id.</b> In der Spalte {@code deck} steht {@code Deck.getId()} — ein
 * Wert, den nur eine Code-Änderung ändert. Der Anzeigename bleibt damit frei: „Welt" darf jederzeit
 * „Weltkarte" werden, ohne dass die Historie verwaist. Der Region-Zweig schlüsselt genauso.</p>
 *
 * <p><b>Statement oder PreparedStatement.</b> Vorbereitet wird, wo dasselbe Statement mit
 * wechselnden Werten läuft — das ist allein {@code saveLearned} mit seiner Schleife über die
 * Zeilen. Die übrigen laufen je Aufruf einmal und nehmen ein schlichtes {@code Statement}; die
 * eingesetzten Werte sind Code-Konstanten, keine Benutzereingabe.</p>
 */
class DbDeckProgressRepository {

		DbDeckProgressRepository() {
		}

		Map<Integer, LearnStat> loadAll(Deck type) {
			Connection conn = DB.getConnection();
	        String sql = "SELECT * FROM card_learn_stat where deck = '" + type.getId() + "'";
	        Map<Integer, LearnStat> result = new HashMap<>();
	        try (Statement statement = conn.createStatement();
	             ResultSet rs = statement.executeQuery(sql)) {
	            while (rs.next()) {
	                int id = rs.getInt("card_id");
	                LocalDate lastPlayed = LocalDate.parse(rs.getString("last_played"));
	                int level = rs.getInt("level");
	                int wrongCount = rs.getInt("wrong_count");
	                result.put(id, new LearnStat(lastPlayed, level, wrongCount));
	            }
	        } catch (SQLException e) {
	            throw new RuntimeException("Fehler beim Lesen der Card-Progress-Daten", e);
	        }
	        return result;
	    }
		
		void saveLearned(Deck type, List<PlayedCardData> rows) {
		    String logSQL = "INSERT INTO card_log (deck, card_id, played_timestamp, correct_flag, new_level, played_day) VALUES (?, ?, ?, ?, ?, ?)";
		    String learnStatSQL = "INSERT INTO card_learn_stat (deck, card_id, first_played, last_played, level, wrong_count) "
		            + "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (deck, card_id) DO UPDATE SET "
		            + "last_played = excluded.last_played, "
		            + "level = excluded.level, "
		            + "wrong_count = excluded.wrong_count";
		    try (Connection conn = DB.getNewConnection(); // Unbedingt! 40 Karten mit Autocommit: Schleife 783 ms. Ohne: 11 ms
		         PreparedStatement psLog = conn.prepareStatement(logSQL);
		         PreparedStatement psLearn = conn.prepareStatement(learnStatSQL)) {
		        for (PlayedCardData row : rows) {
		            psLearn.setString(1, type.getId());
		            psLearn.setInt(2, row.cardId());
		            psLearn.setString(3, AppClock.learnDay().toString()); // Wird nur im Insert-Fall genutzt
		            psLearn.setString(4, AppClock.learnDay().toString());
		            psLearn.setInt(5, row.level());
		            psLearn.setInt(6, row.wrongCount());
		            psLearn.execute();

		            psLog.setString(1, type.getId());
		            psLog.setInt(2, row.cardId());
		            psLog.setString(3, row.playedTimestamp().truncatedTo(ChronoUnit.SECONDS).toString());
		            psLog.setBoolean(4, row.correctFlag());
		            psLog.setInt(5, row.level());
		            psLog.setString(6, AppClock.learnDay().toString()); // Der Suite-Tag, nicht das Datum aus dem Zeitstempel
		            psLog.execute();
		        }
		        conn.commit();
		    } catch (Exception e) {
		        throw new RuntimeException("Probleme beim Speichern des Fortschritts", e);
		    }
		}
		
		/**
		 * Wie viele Karten dieses Decks heute zum ersten Mal gespielt wurden — also wie viel vom
		 * Tagesbudget für neue Karten schon verbraucht ist.
		 *
		 * <p>{@code first_played} trägt den Tag des allerersten Spielens: Beim Speichern steht es
		 * nur im INSERT-Zweig, das {@code ON CONFLICT DO UPDATE} fasst es nicht an.</p>
		 */
		int getNewLearnedToday(Deck type) {
		    Connection conn = DB.getConnection();
		    String sql = "select count(*) "
		            + "from card_learn_stat "
		            + "where deck = '" + type.getId() + "' "
		            + "and date(first_played) = '" + AppClock.learnDay() + "'";
		    try (Statement statement = conn.createStatement();
		         ResultSet rs = statement.executeQuery(sql)) {
		        rs.next();
		        return rs.getInt(1);
		    } catch (Exception e) {
		        throw new RuntimeException("Problem beim Zählen der heute neu gelernten Karten...", e);
		    }
		}

		/**
		 * Wie viele Karten dieses Decks heute im Stapel stehen: die fälligen plus die, die heute schon
		 * gespielt wurden — damit die Anzeige „3 von 12" nicht schrumpft, während man lernt.
		 *
		 * <p>Die Regel steht damit zweimal da: die erste Bedingung ist, was {@code Card.isDueToday()}
		 * über {@code LearnStat.getDueDate()} entscheidet, und dieselbe Kombination aus beiden
		 * Bedingungen formuliert {@code RegionDeckService.getDueGameInfos} in Java. Wer an der
		 * Fälligkeit dreht, muss beide anfassen.</p>
		 */
		int getInitialDue(Deck type) {
		    Connection conn = DB.getConnection();
		    String sql = "select count(*) "
		            + "from card_learn_stat "
		            + "where deck = '" + type.getId() + "' "
		            + "and (date(last_played, '+' || level || ' days') <= '" + AppClock.learnDay() + "' "
		            + "or date(last_played) = '" + AppClock.learnDay() + "')";
		    try (Statement statement = conn.createStatement();
		         ResultSet rs = statement.executeQuery(sql)) {
		        rs.next();
		        return rs.getInt(1);
		    } catch (Exception e) {
		        throw new RuntimeException("Problem beim Berechnen des initial due counts...", e);
		    }
		}
		
		/**
		 * Wie oft jede Karte dieses Decks seit einem Tag falsch war. Karten ohne Fehler fehlen.
		 *
		 * <p>Der Zeitraum hängt am {@code played_day}. Bei alten Zeilen ist er leer, dort zählt das Datum
		 * aus {@code played_timestamp}.</p>
		 */
		Map<Integer, Integer> countMistakesSince(Deck type, LocalDate since) {
		    Connection conn = DB.getConnection();
		    String sql = "select card_id, count(*) "
		            + "from card_log "
		            + "where deck = '" + type.getId() + "' "
		            + "and correct_flag = 0 "
		            + "and coalesce(played_day, substr(played_timestamp, 1, 10)) >= '" + since + "' "
		            + "group by card_id";
		    Map<Integer, Integer> result = new HashMap<>();
		    try (Statement statement = conn.createStatement();
		         ResultSet rs = statement.executeQuery(sql)) {
		        while (rs.next())
		            result.put(rs.getInt(1), rs.getInt(2));
		    } catch (SQLException e) {
		        throw new RuntimeException("Problem beim Zählen der Fehler je Karte", e);
		    }
		    return result;
		}

		int getNoOfLearnedCards() {
			Connection conn = DB.getConnection();
		    String sql = "select count(*) "
		            + "from card_learn_stat ";
		    try (Statement statement = conn.createStatement();
		         ResultSet rs = statement.executeQuery(sql)) {
		        rs.next();
		        return rs.getInt(1);
		    } catch (Exception e) {
		        throw new RuntimeException("Problem beim Berechnen der Anzahl aller Ankikarten", e);
		    }
		}
}