# Atlas

Aplikacja desktopowa (Java 21, JavaFX) do przygotowania stanowiska egzaminacyjnego, chroniona PIN-em.

## Instalacja na stanowisku

Gotowy program to folder `target\dist\Atlas` (ok. 480 MB), który tworzy `mvn package`. W środku są `Atlas.exe`, pełne JDK 21 i wszystkie szablony, w tym paczka offline Androida. Na stanowisku nie trzeba instalować Javy ani mieć internetu.

1. Skopiuj cały folder `Atlas` na stanowisko, np. do `C:\Atlas`, i zostaw go tam na stałe. IntelliJ używa jego folderu `runtime` jako JDK „21”.
2. Uruchom `Atlas.exe` (raz, bez dwuklików). Pierwszy start trwa do minuty: Atlas tworzy folder szablonów (domyślnie `C:\AtlasSzablony`) i kopiuje do niego wszystkie szablony. Jeśli coś się nie uda, pokaże okno z listą problemów.

Opcja „Sprawdź, czy projekty się budują” (domyślnie włączona) po utworzeniu każdego projektu buduje go offline narzędziami stanowiska, bez zmian w projekcie. Build Androida trwa 1–2 minuty, a za pierwszym razem rozpakowuje Gradle do `%USERPROFILE%\.gradle` (to samo zrobiłby pierwszy sync Android Studio).

Na stanowisku muszą już być: Android Studio z Android SDK i emulatorem API 36, Node.js ≥ 20.19, Python ≥ 3.10 (dla backendu Django), IntelliJ IDEA i XAMPP.

## Uruchomienie (programista)

```
mvn javafx:run
```

Budowanie wymaga Node.js i npm w PATH (pierwszy build z dostępem do internetu lub z cache npm): Maven pobiera Bootstrapa i instaluje `node_modules` wbudowanego szablonu webowego. Uruchamiaj i testuj przez Maven (`javafx:run`, `test`) — zwykły build IntelliJ nie tworzy wbudowanych szablonów.

Paczka offline dla Androida (lokalne repozytorium Maven + dystrybucja Gradle, ok. 260 MB) jest w repozytorium, w `offline\android` (dystrybucja Gradle w dwóch częściach poniżej 100 MB; build je skleja i sprawdza SHA-256). Nic nie trzeba przygotowywać. Tylko po zmianie zależności szablonu `mobilna` odśwież ją na komputerze z internetem i Android SDK: `py tools\prepare_android_offline.py`, potem wpisz nową sumę do `gradle.dist.sha256` w `pom.xml` i zatwierdź `offline\android`.

Przy starcie Atlas instaluje wbudowane szablony (konsolowa, desktopowa\javafx, desktopowa\swing, android-offline, mobilna, webowa, webowa-backend\node, webowa-backend\django, python-offline, bootstrap) do folderu szablonów tam, gdzie ich brakuje lub są puste; szablonów z jakimkolwiek plikiem nie zmienia.

Przy pierwszym uruchomieniu Atlas prosi o ustawienie PIN-u (6–8 cyfr) i hasła głównego. Kolejne uruchomienia zaczynają się od ekranu blokady.

## Reset zabezpieczeń

Jeśli Atlas pokazuje komunikat „Brak lub uszkodzony plik zabezpieczeń”, nauczyciel lub administrator może zresetować stanowisko:

1. Zamknij Atlas.
2. Usuń plik `%PROGRAMDATA%\Atlas\security.properties` (jeśli istnieje).
3. Usuń znacznik konfiguracji z rejestru:

   ```
   reg delete "HKCU\Software\JavaSoft\Prefs\pl\atlas" /f
   ```

4. Uruchom Atlas ponownie — pojawi się ekran konfiguracji nowego PIN-u i hasła głównego.

## Ograniczenia zabezpieczeń

Zdający pracuje na tym samym koncie Windows co Atlas, więc PIN chroni przed przypadkowym lub prostym uruchomieniem czyszczenia, a nie przed zdeterminowanym atakiem:

- Plik `security.properties` zawiera tylko skróty PBKDF2, ale da się go odczytać i próbować odgadnąć PIN offline (6 cyfr to ok. kilkanaście godzin na jednym rdzeniu CPU, z GPU znacznie szybciej). Zalecany jest PIN 8-cyfrowy.
- Podmiana pliku na inny jest wykrywana (odcisk pliku w rejestrze), ale osoba, która usunie lub zmieni wpis w rejestrze, może przejść konfigurację od nowa.
