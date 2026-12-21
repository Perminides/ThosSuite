# Übergabe: ThosSuite online auf dem Dienst-Laptop

**Stand:** 21.12.2026
**Status:** Analyse und Tests abgeschlossen, **Umsetzung noch nicht begonnen**. In der Codebasis wurde nichts geändert. Dieses Dokument hält fest, was gemessen wurde, was entschieden ist und was vor dem Bauen noch geklärt werden muss.

Interne Hostnamen, Benutzer- und Domänennamen sind bewusst weggelassen.

## 1. Ziel

ThosSuite soll auch auf dem Dienst-Laptop Online-Features nutzen können (Fitbit-API für die täglichen Punkte, TMDB-Einträge direkt auf Festivals). Auf dem privaten PC läuft alles bereits. Der einzige Grund für den ganzen Aufwand ist der Laptop.

Es müssen **drei Szenarien** laufen, mit **einem** Build und **einem** Code, ohne maschinenspezifische Fallunterscheidung im Code:

| Szenario | Offline-Eintrag | Proxy-Eintrag |
|---|---|---|
| Zuhause (PC) | aus | leer, direkter Zugriff |
| Laptop mit Internet | aus | `127.0.0.1:3128` (px) |
| Offline | an | egal |

Der **Offline-Eintrag existiert bereits** in der Config. Der **Proxy-Eintrag kommt neu dazu**. Beide bleiben unabhängig (kein Dreifach-Schalter), damit "Proxy eingetragen, aber gerade offline" ausdrückbar bleibt.

## 2. Umgebung auf dem Laptop

- Zugang über Handy-Hotspot mit Always-on-VPN. Ohne VPN geht nichts.
- Der Windows-Systemproxy ist per Richtlinie gesetzt (fester Proxy plus PAC-Datei). Browser und Electron-Apps (z. B. VS Code) lesen das automatisch, einfache Clients (curl, Bruno, Java) nicht.
- Der Firmenproxy ist laut `Via`-Header ein **Skyhigh Secure Web Gateway**. Er bietet bei der Anmeldung **Negotiate, NTLM und Basic** an.
- Der Proxy bricht **TLS auf** und signiert mit einer Firmen-CA. Diese CA (Wurzel: "Landeshauptstadt Hannover 2024 NET Root CA") liegt im Windows-Zertifikatsspeicher des Benutzers, aber nicht in Javas `cacerts`.
- Der private PC hat nichts davon: kein Proxy, keine Interception.

## 3. Befunde (alle am Laptop gemessen)

### 3.1 Warum nicht einfach Java

- `java.net.http.HttpClient` kann Proxy-Authentifizierung mit NTLM/Negotiate nicht.
- Apache HttpClient 5: NTLM ist seit 5.3 deprecated und standardmäßig deaktiviert, in 6.x geplant entfernt. Verworfen.
- Apache HttpClient 4.5.x hat noch funktionierendes NTLM, wäre aber eine abgekündigte Legacy-Dependency mit expliziten Domänen-Credentials (Passwort in Config oder Abfrage beim Start). Verworfen.
- Kein reiner Java-Client kann die angemeldete Windows-Session für die Proxy-Anmeldung nutzen (SSPI). Waffle liefert zwar das Primitiv, aber keine Integration für ausgehende Proxy-Auth. Den Handshake selbst zu bauen wäre unverhältnismäßig.

### 3.2 Lösung: px als lokaler Relay

px (portable Windows-Exe, Version **v0.13.2**, Datei `px-v0.13.2-windows-amd64.zip`) läuft lokal und authentifiziert sich per Windows-SSPI mit der angemeldeten Session am Firmenproxy. ThosSuite spricht aus Java-Sicht nur mit einem ganz normalen, auth-freien Proxy auf `127.0.0.1:3128`. Es werden keine Credentials gespeichert.

Relevante Einstellungen in der `px.ini`, Abschnitt `[proxy]`:

- `server = <Firmenproxy-Host>:8080`
- `auth = NTLM` (**nötig**, siehe 3.3)
- `listen = 127.0.0.1`, `port = 3128`, `gateway = 0` (Standard, nur lokal erreichbar)

Für Tests starten mit `px --foreground --verbose` (ohne `--foreground` läuft die Exe im Hintergrund ohne Konsole). Beenden mit Strg+C oder `px --quit`.

### 3.3 Warum `auth = NTLM` nötig ist

Ohne den Eintrag wählt px von selbst Negotiate (Kerberos). Das scheitert mit `SEC_E_NO_CREDENTIALS`, und die gebündelte libcurl fällt nicht mehr auf NTLM zurück. Ursache laut Messung:

- `setspn -F -Q HTTP/<Proxy-Name>*` findet in der Gesamtstruktur **keinen SPN**.
- `klist get HTTP/<Proxy-Name>` scheitert mit `0xc000018b`. Das ist laut Microsoft-Doku die Meldung für einen unbekannten SPN, kein Problem der Vertrauensbeziehung. `nltest /dsgetdc` und `/sc_query` waren in Ordnung.
- Unter dem Namen, den px verwendet, kann Kerberos also nicht funktionieren. Ob das Gateway Kerberos unter einem anderen Namen anbietet, ist **ungeprüft**.

### 3.4 Gemessene Ergebnisse

1. `curl -v -x http://127.0.0.1:3128 "https://api.ipify.org?format=json"` über px: **durchgegangen** (mit `auth = NTLM`). Falls ein Zertifikatsfehler kommt, `-k` anhängen, das trennt Auth- und Zertifikatsfrage. Läuft in cmd oder Git Bash.
2. Wegwerf-Testklasse `ProxyTlsTest` (reines JDK, `java.net.http`, Proxy `127.0.0.1:3128`, SSLContext nur aus Windows-Stores, **scharfe Zertifikatsprüfung**): **Status 200**, Body mit Public-IP.
   - `Windows-ROOT`: 93 Zertifikate geladen.
   - `Windows-ROOT-LOCALMACHINE`: "Zugriff verweigert" (stark eingeschränkter Laptop). Unkritisch, die Wurzel lag im Benutzer-Store. Der Fehler muss im Code abgefangen werden.
   - Das präsentierte Zertifikat war von der Proxy-Interception-CA ausgestellt, die Wurzel stammte aus dem Windows-Store. Java vertraut der Firmen-CA also über `Windows-ROOT`.
   - **Einschränkung:** Der Test lief auf dem JRE, das Eclipse mitbringt (Java 17.0.5), **nicht** auf der Runtime, die jpackage einpackt.

## 4. Entscheidungen und Plan

1. **Ein neuer Config-Eintrag** für den Proxy (`Host:Port`, leer = direkt). Er gehört in das bestehende Config-System (Dreiklassen-System), nicht daneben.
2. **Truststore immer vereinigt**: Standard-`cacerts` plus `Windows-ROOT`, ohne Config-Schalter. Rein additiv, der Heim-Pfad kann nicht schlechter werden. Fehler beim Laden von Windows-ROOT abfangen, Warnung loggen, auf reines `cacerts` zurückfallen. Begründung: Windows-ROOT zieht Änderungen der Firmen-CA automatisch mit, ein eingefrorenes eigenes Bundle nicht.
3. **Zentrale HttpClient-Factory**, und **nirgends sonst** wird ein Client erstellt. Die Factory setzt immer den vereinigten SSLContext und hängt den Proxy nur an, wenn der Config-Eintrag gesetzt ist. Sie macht **keine Authentifizierung**, sie zeigt nur auf px. Bisher baut jeder Importer seinen Client selbst, die Importer müssen darauf umgestellt werden.
4. Ist der Proxy konfiguriert, aber px nicht gestartet, soll eine verständliche Meldung erscheinen ("Proxy konfiguriert, aber nicht erreichbar") statt eines rohen "Connection refused".
5. px wird nur gestartet, wenn die Suite online gehen soll, kein Dauerdienst.

## 5. Offene Punkte vor der Umsetzung

1. **Offline-Schalter:** Wo wird er heute ausgewertet, an den Call-Sites oder zentral (PreTask)? Das entscheidet, ob die Factory ihn kennen muss.
2. **Modulliste der jpackage-Runtime:** Enthält sie `jdk.crypto.mscapi`? Prüfen mit `java --list-modules` der **gebündelten** Runtime. Fehlt das Modul, greift der Fallback still, und auf dem Laptop gäbe es PKIX-Fehler, obwohl es in Eclipse läuft. Dann ins Modulset aufnehmen.
3. **Alle Netzzugriffe finden**, auch die an Factory, Proxy und Truststore vorbei. Besonders JavaFX `new Image("http…")` nutzt einen eigenen Stack. In Git Bash:
   `grep -rnE "HttpClient|HttpURLConnection|openStream|openConnection|new Image\(" src`
   (alternativ Eclipse File Search mit demselben Muster).
4. **Config-Klassen** ansehen: Wohin gehört der neue Eintrag nach dem bestehenden Muster?
5. **Factory auf der gebündelten Runtime testen**, auf dem Laptop, nicht nur im Eclipse-JRE.

## 6. Bewusst nicht gemacht

- **Kerberos.** Es gibt keinen registrierten SPN für den Proxy-Namen. Eine Anfrage an die Admins wurde bewusst nicht gestellt (Entscheidung, um nicht auf sich aufmerksam zu machen).
- **NTLM-Authentifizierung in Java** (Passwort in Config oder Abfrage beim Start). Siehe 3.1.
- **Anki-Desktop** auf dem Laptop (uv-Launcher scheitert an der Zertifikatswand). Browser reicht dort nicht für Bildkarten, Karten mit Bildern entstehen auf einem anderen Gerät.

## 7. Lebensdauer von NTLM (drei unabhängige Uhren)

1. **NTLMv1 in Windows:** Das Update vom 13.10.2026 blockiert SSO mit NTLMv1-abgeleiteten Credentials standardmäßig (Windows 11 ab 24H2, Server 2025, ohne Credential Guard). NTLMv2 ist nicht betroffen. Welche Version der Proxy-Login nutzt und welchen Build der Laptop hat, wurde nicht geprüft. Hinweise liefern `winver` und das Ereignisprotokoll `Microsoft-Windows-NTLM/Operational` (IDs 4024/4025).
2. **NTLM in Windows insgesamt:** Laut Microsofts Roadmap soll Netzwerk-NTLM in der nächsten großen Windows-Server-Version und den passenden Clients standardmäßig aus sein, per Richtlinie wieder einschaltbar, kein Termin genannt. Eine Schätzung (nicht belegt): auf dem Laptop nicht vor 2029.
3. **libcurl in px:** NTLM ist in libcurl seit 8.20.0 opt-in, die Entfernung ist geplant. **px v0.13.2 behält sein NTLM**, solange nicht aktualisiert wird. Die Zip aufheben, px nicht blind updaten.

Bricht NTLM, ändern sich nur `auth`/`server` in der `px.ini` bzw. px selbst, **nicht** die Suite. Ungeprüfte Kandidaten für den Ersatz:

- Kerberos unter einem anderen Proxy-Namen. Die PAC-Datei nennt die echten Proxy-Hostnamen, Test mit `setspn -F -Q` und `klist get HTTP/<Name>`.
- Basic-Auth: Der Proxy bietet sie an, aber das Passwort liefe unverschlüsselt über `http://…:8080` durchs interne Netz.
- Online-Features nur am PC.
