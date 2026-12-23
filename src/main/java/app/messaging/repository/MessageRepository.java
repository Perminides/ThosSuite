package app.messaging.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import app.shared.DB;

/**
 * Datenbankzugriffe auf die ThosSuite-DB für alle Messaging-Quellen (Signal, WhatsApp, …).
 * Jede Methode erwartet die Quellkennung ("signal", "whatsapp") als Parameter.
 * Die Verbindung zur jeweiligen Quell-DB wird in den quellspezifischen SourceRepositories gekapselt.
 */
public class MessageRepository {
	
	private static final DateTimeFormatter DB_FORMAT =
		    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

	/**
	 * Der Anzeigename für alle Kontakte, deren Person nicht bekannt ist. Er steht an vielen
	 * Kontakten gleichzeitig und identifiziert deshalb niemanden.
	 */
	public static final String PLATZHALTER_NAME = "Unbekannt";

    // -------------------------------------------------------------------------
    // Lesen
    // -------------------------------------------------------------------------

    /**
     * Gibt die source_id der zuletzt importierten Nachricht der angegebenen Quelle zurück,
     * oder null wenn noch keine Nachrichten dieser Quelle importiert wurden.
     * <p>
     * Bei Signal wird diese ID genutzt, um in der Signal-DB den zugehörigen sent_at-Timestamp
     * abzuleiten und das Importfenster zu bestimmen.
     * </p>
     */
    public String getLastImportedSourceId(String source) {
        String sql = "SELECT source_id FROM msg_messages WHERE source = ? ORDER BY sent_at DESC LIMIT 1";
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, source);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("source_id") : null;
            }
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Ermitteln der letzten importierten Nachricht für source='" + source + "'", e);
        }
    }

    /**
     * Gibt den gespeicherten sent_at-Wert (yyyy-MM-ddTHH:mm:ss) einer Nachricht
     * anhand ihrer source_id zurück.
     * <p>
     * Liefert beim WhatsApp-Import die untere Zeitgrenze: den sent_at der zeitlich neuesten
     * importierten Nachricht aus {@link #getLastImportedSourceId(String)}.
     * </p>
     *
     * @throws IllegalStateException [FAILFAST] wenn die sourceId nicht in der Suite-DB gefunden wird
     */
    public LocalDateTime getSentAtForSourceId(String source, String sourceId) {
        String sql = "SELECT sent_at FROM msg_messages WHERE source = ? AND source_id = ?";
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, source);
            ps.setString(2, sourceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next())
                    throw new IllegalStateException("[FAILFAST] source_id='" + sourceId
                        + "' für source='" + source + "' nicht in Suite-DB — Datenkonsistenzproblem");
                return LocalDateTime.parse(rs.getString("sent_at"), DB_FORMAT);
            }
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Laden des Timestamps für source_id='" + sourceId + "'", e);
        }
    }

    /**
     * Gibt die numerisch höchsten source_ids einer Quelle mit ihrem sent_at zurück, höchste zuerst.
     * Nur für Quellen mit numerischen source_ids (WhatsApp).
     */
    public Map<Long, LocalDateTime> loadHighestNumericSourceIds(String source, int limit) {
        String sql = "SELECT source_id, sent_at FROM msg_messages WHERE source = ? "
                   + "ORDER BY CAST(source_id AS INTEGER) DESC LIMIT ?";
        Map<Long, LocalDateTime> result = new LinkedHashMap<>();
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, source);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    result.put(Long.parseLong(rs.getString("source_id")), LocalDateTime.parse(rs.getString("sent_at"), DB_FORMAT));
            }
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Laden der höchsten source_ids für source='" + source + "'", e);
        }
        return result;
    }

    /**
     * Gibt alle raw_identifiers zurück, die in msg_chats für die angegebene Quelle
     * als blacklisted markiert sind.
     */
    public Set<String> loadBlacklistedChatIds(String source) {
        String sql = "SELECT raw_identifier FROM msg_chats WHERE source = ? AND blacklisted = 1";
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, source);
            try (ResultSet rs = ps.executeQuery()) {
                Set<String> result = new HashSet<>();
                while (rs.next())
                    result.add(rs.getString("raw_identifier"));
                return result;
            }
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Laden der Blacklist für source='" + source + "'", e);
        }
    }

    /**
     * Gibt alle bekannten, nicht-blacklisted Chats der angegebenen Quelle zurück
     * als Map von raw_identifier → chat_id.
     */
    public Map<String, Integer> loadKnownChats(String source) {
        String sql = "SELECT raw_identifier, chat_id FROM msg_chats WHERE source = ? AND blacklisted = 0";
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, source);
            try (ResultSet rs = ps.executeQuery()) {
                Map<String, Integer> result = new LinkedHashMap<>();
                while (rs.next())
                    result.put(rs.getString("raw_identifier"), rs.getInt("chat_id"));
                return result;
            }
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Laden der bekannten Chats für source='" + source + "'", e);
        }
    }

    /**
     * Gibt alle bekannten Kontakt-Mappings der angegebenen Quelle zurück
     * als Map von raw_identifier → contact_id.
     */
    public Map<String, Integer> loadKnownContacts(String source) {
        String sql = "SELECT raw_identifier, contact_id FROM msg_contact_mapping WHERE source = ?";
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, source);
            try (ResultSet rs = ps.executeQuery()) {
                Map<String, Integer> result = new LinkedHashMap<>();
                while (rs.next())
                    result.put(rs.getString("raw_identifier"), rs.getInt("contact_id"));
                return result;
            }
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Laden der bekannten Kontakte für source='" + source + "'", e);
        }
    }

    /**
     * Gibt für jeden Chat die Menge seiner bereits eingetragenen Mitglieder zurück
     * ({@code chat_id → contact_ids}).
     *
     * <p>Ohne Quellen-Parameter, weil {@code msg_chat_members} keine Quelle kennt: Die
     * {@code chat_id} ist bereits die Id der Suite und damit quellenübergreifend eindeutig.</p>
     */
    public Map<Integer, Set<Integer>> loadChatMembers() {
        String sql = "SELECT chat_id, contact_id FROM msg_chat_members";
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            Map<Integer, Set<Integer>> result = new LinkedHashMap<>();
            while (rs.next())
                result.computeIfAbsent(rs.getInt("chat_id"), _ -> new HashSet<>())
                      .add(rs.getInt("contact_id"));
            return result;
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Laden der Chat-Mitglieder", e);
        }
    }

    /**
     * Gibt die bekannten Nachrichtentypen der angegebenen Quelle zurück
     * als Map von {@code type_id → ignorieren?}.
     */
    public Map<Integer, Boolean> loadMessageTypes(String source) {
        String sql = "SELECT type_id, ignore FROM msg_message_types WHERE source = ?";
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, source);
            try (ResultSet rs = ps.executeQuery()) {
                Map<Integer, Boolean> result = new LinkedHashMap<>();
                while (rs.next())
                    result.put(rs.getInt("type_id"), rs.getInt("ignore") == 1);
                return result;
            }
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Laden der Nachrichtentypen für source='" + source + "'", e);
        }
    }

    /**
     * Prüft ob eine Nachricht der angegebenen Quelle bereits in der Suite-DB vorhanden ist.
     * Wird in der Filterkette genutzt, um Duplikate im Überlappungsbereich zu überspringen.
     */
    public boolean isAlreadyImported(Connection thos, String source, String sourceId) throws SQLException {
        try (var ps = thos.prepareStatement(
                "SELECT 1 FROM msg_messages WHERE source = ? AND source_id = ?")) {
            ps.setString(1, source);
            ps.setString(2, sourceId);
            try (var rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * Gibt die Anzahl der heute importierten Nachrichten aller Quellen zurück.
     */
    public int getMessageCountToday() {
        String sql = "SELECT count(*) FROM msg_messages WHERE date(sent_at) = ?";
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, LocalDate.now().toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Laden der Nachrichten von heute.", e);
        }
    }

    // -------------------------------------------------------------------------
    // Schreiben (alle innerhalb einer extern verwalteten Transaktion)
    // -------------------------------------------------------------------------

    /**
     * Legt einen neuen Kontakt an und gibt die generierte contact_id zurück.
     */
    public int insertContact(Connection thos, String displayName) throws SQLException {
        try (var ps = thos.prepareStatement(
                "INSERT INTO msg_contacts (display_name) VALUES (?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, displayName);
            ps.executeUpdate();
            try (var rs = ps.getGeneratedKeys()) {
                if (!rs.next())
                    throw new IllegalStateException("[FAILFAST] Kein generated key nach INSERT contact '" + displayName + "'");
                return rs.getInt(1);
            }
        }
    }

    /**
     * Verknüpft einen raw_identifier (z.B. serviceId bei Signal, JID bei WhatsApp)
     * mit einem bestehenden Kontakt in msg_contact_mapping.
     */
    public void insertContactMapping(Connection thos, String source, String rawIdentifier,
                                     int contactId) throws SQLException {
        try (var ps = thos.prepareStatement(
                "INSERT INTO msg_contact_mapping (source, raw_identifier, contact_id) VALUES (?, ?, ?)")) {
            ps.setString(1, source);
            ps.setString(2, rawIdentifier);
            ps.setInt(3, contactId);
            ps.executeUpdate();
        }
    }

    /**
     * Legt einen neuen Chat an und gibt die generierte chat_id zurück.
     */
    public int insertChat(Connection thos, String source, String rawIdentifier,
                          boolean isGroup, String displayName, boolean blacklisted) throws SQLException {
        try (var ps = thos.prepareStatement(
                "INSERT INTO msg_chats (source, raw_identifier, is_group, display_name, blacklisted) VALUES (?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, source);
            ps.setString(2, rawIdentifier);
            ps.setInt(3, isGroup ? 1 : 0);
            ps.setString(4, displayName);
            ps.setInt(5, blacklisted ? 1 : 0);
            ps.executeUpdate();
            try (var rs = ps.getGeneratedKeys()) {
                if (!rs.next())
                    throw new IllegalStateException("[FAILFAST] Kein generated key nach INSERT chat '" + displayName + "'");
                return rs.getInt(1);
            }
        }
    }

    /**
     * Trägt einen Kontakt als Chat-Mitglied ein, falls noch nicht vorhanden.
     * Verwendet INSERT OR IGNORE, da Duplikate erwartet werden können.
     */
    public void insertChatMemberIfAbsent(Connection thos, int chatId, int contactId) throws SQLException {
        try (var ps = thos.prepareStatement(
                "INSERT OR IGNORE INTO msg_chat_members (chat_id, contact_id) VALUES (?, ?)")) {
            ps.setInt(1, chatId);
            ps.setInt(2, contactId);
            ps.executeUpdate();
        }
    }

    /**
     * Fügt eine Nachricht in msg_messages ein.
     *
     * @param sourceId           Quellspezifische Nachrichten-ID (Signal: UUID, WhatsApp: _id als String)
     * @param sentAt             Formatierter Zeitstempel (yyyy-MM-ddTHH:mm:ss)
     * @param fromContact        contact_id des Absenders
     * @param chatId             chat_id des zugehörigen Chats
     * @param content            Nachrichtentext, darf null sein
     * @param resolvedQuoteMsgId source_id der gequoteten Nachricht, oder null
     */
	public void insertMessage(Connection thos, String source, String sourceId, LocalDateTime sentAt, int fromContact, int chatId, String content,
			String resolvedQuoteMsgId) throws SQLException {
		try (var ps = thos.prepareStatement(
				"INSERT INTO msg_messages (source, source_id, sent_at, from_contact, chat_id, content, quote_message_id) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
			ps.setString(1, source);
			ps.setString(2, sourceId);
			ps.setString(3, sentAt.format(DB_FORMAT));
			ps.setInt(4, fromContact);
			ps.setInt(5, chatId);
			ps.setString(6, content);
			ps.setString(7, resolvedQuoteMsgId);
			ps.executeUpdate();
		}
	}

    /**
     * Fügt einen Anhang in msg_message_attachment ein.
     *
     * @param sourceId      Quellspezifische Nachrichten-ID, auf die sich der Anhang bezieht
     * @param relativePath  Relativer Pfad zur Anhangsdatei im konfigurierten Attachment-Verzeichnis
     * @param available     true wenn die Datei physisch vorhanden ist
     */
    public void insertAttachment(Connection thos, String source, String sourceId,
                                 String relativePath, boolean available) throws SQLException {
        try (var ps = thos.prepareStatement(
                "INSERT INTO msg_message_attachment (source, source_id, path, thumb_path, available) VALUES (?, ?, ?, NULL, ?)")) {
            ps.setString(1, source);
            ps.setString(2, sourceId);
            ps.setString(3, relativePath);
            ps.setInt(4, available ? 1 : 0);
            ps.executeUpdate();
        }
    }
    
    /**
     * Gibt alle Kontakte als Map von display_name → contact_id zurück, quellenübergreifend.
     * Wird für die Autocomplete-Vorschlagsliste im Kontakt-Dialog genutzt.
     *
     * <p><b>Quellenübergreifend.</b> Ein Kontakt ist eine Person, keine Kennung — dieselbe Person
     * kann über Signal und über WhatsApp erreichbar sein und hat trotzdem genau einen Eintrag.
     * Deshalb sieht der Dialog alle Kontakte, egal aus welcher Quelle sie stammen. Die Zuordnung
     * Kennung → Kontakt liefert {@link #loadKnownContacts(String)}, und die ist quellen-skopiert.</p>
     *
     * <p><b>{@link #PLATZHALTER_NAME} bleibt draußen.</b> Der Name steht an vielen Kontakten
     * gleichzeitig; in einer Map {@code display_name → contact_id} gewönne davon einer nach
     * Zeilenreihenfolge. Stünde er in der Vorschlagsliste, würde ein getipptes „Unbekannt" per
     * Enter oder Tab als Auswahl gelten und die neue Kennung stillschweigend an einen beliebigen
     * alten Unbekannten hängen. Ohne ihn bleibt das Popup leer und es entsteht ein neuer Kontakt —
     * genau das ist bei einer unbekannten Person gewollt.</p>
     */
    public Map<String, Integer> loadAllContactsByDisplayName() {
        String sql = "SELECT display_name, contact_id FROM msg_contacts WHERE display_name <> ?";
        Connection con = DB.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, PLATZHALTER_NAME);
            try (ResultSet rs = ps.executeQuery()) {
                Map<String, Integer> result = new LinkedHashMap<>();
                while (rs.next())
                    result.put(rs.getString("display_name"), rs.getInt("contact_id"));
                return result;
            }
        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Laden der Kontakte nach Anzeigename", e);
        }
    }
    
	/** Wann zuletzt eine Nachricht dieser Quelle gesendet wurde — für die Dashboard-Kachel. */
	public LocalDate getLastMessageDate(String source) {
		String sql = "select max(sent_at) from msg_messages where source = ?";
		Connection con = DB.getConnection();
		try (PreparedStatement ps = con.prepareStatement(sql)) {
			ps.setString(1, source);
			try (ResultSet rs = ps.executeQuery()) {
				String letzte = rs.next() ? rs.getString(1) : null;
				if (letzte == null)
					throw new IllegalStateException(
							"[FAILFAST] Noch keine Nachricht aus '" + source + "' importiert.");
				return LocalDateTime.parse(letzte, DB_FORMAT).toLocalDate();
			}
		} catch (SQLException e) {
			throw new RuntimeException("Problem beim Holen der letzten Nachricht aus '" + source + "'", e);
		}
	}
}