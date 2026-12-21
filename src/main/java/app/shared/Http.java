package app.shared;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.Socket;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.Enumeration;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * Der einzige Weg der Suite ins Netz. Kein Client baut sich seinen {@link HttpClient} selbst.
 *
 * <p><b>Truststore.</b> Vertraut wird den Wurzeln aus Javas {@code cacerts} und zusätzlich denen
 * aus dem Windows-Zertifikatsspeicher des Benutzers ({@code Windows-ROOT}). Auf dem Dienst-Laptop
 * bricht der Firmenproxy TLS auf und signiert mit einer Firmen-CA, die nur dort liegt. Ein eigenes
 * Zertifikatsbündel wäre die Alternative, würde aber einen Wechsel der Firmen-CA nicht mitziehen.
 * Ohne {@code jdk.crypto.mscapi} in der Runtime gibt es {@code Windows-ROOT} nicht; deshalb steht
 * das Modul in der pom.</p>
 *
 * <p><b>Proxy.</b> Ist der Config-Eintrag {@code proxy} ({@code Host:Port}) gesetzt, läuft alles
 * über ihn, sonst direkt. Gemeint ist px auf dem Laptop, ein lokaler Relay, der sich mit der
 * Windows-Anmeldung am Firmenproxy ausweist. Die Suite selbst authentifiziert sich nie.</p>
 *
 * <p><b>FailFast.</b> {@link #init()} baut beides beim Start auf und prüft, ob der Proxy lauscht.
 * Scheitert das, endet die Suite: entweder px starten oder {@code offline=true} setzen.</p>
 */
public final class Http {

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(20);
	private static final int PROXY_CHECK_MILLIS = 2000;

	private static HttpClient client;
	private static InetSocketAddress proxy;

	private Http() {}

	/** Baut den Client. Nur im Online-Betrieb, vor dem ersten {@link #send}. */
	public static void init() {
		proxy = readProxy();
		HttpClient.Builder builder = HttpClient.newBuilder()
				.connectTimeout(CONNECT_TIMEOUT)
				.sslContext(buildSslContext());
		if (proxy != null) {
			checkProxyListens();
			builder.proxy(ProxySelector.of(proxy));
		}
		client = builder.build();
		Log.info(Http.class, proxy == null ? "Online ohne Proxy" : "Online über Proxy " + proxy.getHostString() + ":" + proxy.getPort());
	}

	/**
	 * Wie {@link HttpClient#send}. Ein HTTP-Status ist kein Fehler, die Antwort geht unverändert zurück;
	 * Statuscodes wertet der Aufrufer aus.
	 *
	 * @throws ConnectException mit lesbarem Text, wenn ein Proxy eingetragen ist und nicht antwortet
	 */
	public static <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler)
			throws IOException, InterruptedException {
		if (client == null)
			throw new IllegalStateException("Http.init() wurde nicht aufgerufen (offline?)");
		try {
			return client.send(request, handler);
		} catch (ConnectException e) {
			if (proxy == null)
				throw e;
			// Mit Proxy verbindet sich Java nur mit ihm, ein Verbindungsfehler heißt also immer: px ist weg.
			ConnectException readable = new ConnectException(proxyUnreachable());
			readable.initCause(e);
			throw readable;
		}
	}

	/** @return die Proxy-Adresse oder {@code null}, wenn kein Proxy eingetragen ist */
	private static InetSocketAddress readProxy() {
		String value = Config.get("proxy", null);
		if (value == null || value.isBlank())
			return null;
		String[] parts = value.trim().split(":");
		if (parts.length != 2 || parts[0].isBlank() || !parts[1].matches("\\d+"))
			throw new IllegalStateException("Config-Eintrag proxy muss Host:Port sein, ist aber: " + value);
		return InetSocketAddress.createUnresolved(parts[0], Integer.parseInt(parts[1]));
	}

	private static void checkProxyListens() {
		try (Socket socket = new Socket()) {
			socket.connect(new InetSocketAddress(proxy.getHostString(), proxy.getPort()), PROXY_CHECK_MILLIS);
		} catch (IOException e) {
			throw new IllegalStateException(proxyUnreachable(), e);
		}
	}

	private static String proxyUnreachable() {
		return "Proxy " + proxy.getHostString() + ":" + proxy.getPort()
				+ " nicht erreichbar – läuft px? Sonst offline=true setzen.";
	}

	private static SSLContext buildSslContext() {
		try {
			KeyStore trusted = KeyStore.getInstance(KeyStore.getDefaultType());
			trusted.load(null, null);

			int fromJava = 0;
			for (X509Certificate cert : defaultTrustManager().getAcceptedIssuers())
				trusted.setCertificateEntry("java-" + fromJava++, cert);

			KeyStore windows = KeyStore.getInstance("Windows-ROOT");
			windows.load(null, null);
			int fromWindows = 0;
			Enumeration<String> aliases = windows.aliases();
			while (aliases.hasMoreElements()) {
				Certificate cert = windows.getCertificate(aliases.nextElement());
				if (cert != null)
					trusted.setCertificateEntry("windows-" + fromWindows++, cert);
			}
			Log.info(Http.class, "Truststore: " + fromJava + " Wurzeln aus cacerts, " + fromWindows + " aus Windows-ROOT");

			TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
			factory.init(trusted);
			SSLContext context = SSLContext.getInstance("TLS");
			context.init(null, factory.getTrustManagers(), null);
			return context;
		} catch (GeneralSecurityException | IOException e) {
			throw new IllegalStateException("Truststore aus cacerts und Windows-ROOT ließ sich nicht aufbauen", e);
		}
	}

	private static X509TrustManager defaultTrustManager() throws GeneralSecurityException {
		TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
		factory.init((KeyStore) null);
		for (TrustManager manager : factory.getTrustManagers())
			if (manager instanceof X509TrustManager x509)
				return x509;
		throw new IllegalStateException("Kein X509TrustManager für cacerts gefunden");
	}
}
