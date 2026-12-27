---
project: "Atlas"
version: 1
status: draft
created: 2026-11-25
context_type: greenfield
product_type: desktop
target_scale:
  users: small
  qps: low
  data_volume: small
timeline_budget:
  mvp_weeks: 2
  hard_deadline: null
  after_hours_only: false
---

# Atlas — PRD

## Vision & Problem Statement

Nauczyciel przygotowujący salę do egzaminu zawodowego musi między kolejnymi sesjami egzaminu ręcznie przywrócić każde stanowisko do stanu startowego: wyczyścić bazy danych w XAMPP (MySQL), wyczyścić folder ze screenami, utworzyć nowy projekt Android (taki jak z kreatora Android Studio) i nowy projekt React (Vite, React 19). Na egzaminie nie ma internetu, więc projekty muszą budować się offline. Dziś zajmuje to ok. 45 minut na stanowisko, a ręczna praca niesie ryzyko pominięcia kroku lub projektu, który nie zbuduje się w trakcie egzaminu.

Cel: jedno kliknięcie na stanowisku i przygotowanie szybsze niż ręczna konfiguracja z podłączaniem internetu (bez twardego limitu czasu). Alternatywa w postaci przywracania obrazu dysku lub systemu jest odrzucona, bo niesie ryzyko awarii dysku, na które nie można sobie pozwolić w trakcie egzaminu; lekka aplikacja wykonująca tylko potrzebne kroki jest bezpieczniejsza.

## User & Persona

**Nauczyciel przygotowujący salę egzaminacyjną.** Kilku nauczycieli korzysta z tej samej sali. Zdający pracuje na koncie Windows „egzamin”, na którym nauczyciel ma uprawnienia administratora; Atlas działa na tym samym koncie. Sięga po aplikację w przerwie między sesjami egzaminu zawodowego, podchodząc kolejno do każdego stanowiska i uruchamiając przygotowanie lokalnie na danym komputerze.

## Success Criteria

### Primary
- Jedno kliknięcie przygotowuje stanowisko (szybciej niż ręczna konfiguracja z podłączaniem internetu); raport pokazuje każdy krok jako OK lub błąd z przyczyną, a utworzone projekty budują się bez internetu.

### Secondary
- Cała sala jest przygotowana w czasie jednej przerwy między sesjami egzaminu.

### Guardrails
- Systemowe bazy MySQL (mysql, information_schema, performance_schema, phpmyadmin, sys), użytkownicy i konfiguracja XAMPP pozostają nietknięte.
- Nic poza wskazanymi folderami nie zostaje usunięte ani zmienione na dysku — z jednym wyjątkiem: wpis SDK „21” w konfiguracji IntelliJ IDEA konta (FR-019, kopia zapasowa pliku przed pierwszą zmianą).
- Szablony projektów i cache offline (Gradle, biblioteki JavaFX, node_modules) nie zostają uszkodzone przez przygotowanie stanowiska.

## User Stories

### US-01: Nauczyciel przygotowuje stanowisko do INF.04

- **Given** aplikacja odblokowana PIN-em i stanowisko po poprzednim zdającym
- **When** nauczyciel wybiera INF.04, zaznacza części do odtworzenia (np. tylko webową), klika „Przygotuj” i potwierdza
- **Then** bazy (poza systemowymi) i screeny są wyczyszczone, folder „bootstrap” odtworzony, projekty zaznaczonych części usunięte i utworzone od nowa pod nazwami z ustawień i budują się offline, projekty niezaznaczonych części pozostają bez zmian, a raport pokazuje każdy krok jako OK lub błąd z przyczyną

#### Acceptance Criteria
- Zaznaczenie tylko części webowej nie zmienia istniejących projektów konsolowego, desktopowego ani mobilnego
- Bazy systemowe MySQL i pliki spoza skonfigurowanych ścieżek pozostają nietknięte
- Błąd jednego kroku jest widoczny w raporcie z przyczyną

## Functional Requirements

### Dostęp
- FR-001: Nauczyciel może odblokować aplikację wspólnym PIN-em. Priority: must-have
  > Socrates: Counter-argument considered: "wspólny PIN może wyciec do uczniów, wtedy ochrona jest pozorna." Resolution: kept as written; PIN wystarcza.
- FR-002: Zalogowany nauczyciel może zmienić PIN po podaniu hasła głównego. Priority: must-have
  > Socrates: Counter-argument considered: "zapomniane hasło główne blokuje zmianę PIN-u." Resolution: ryzyko zaakceptowane; hasło główne przechowuje dyrekcja/administrator; brak mechanizmu odzyskiwania.

### Przygotowanie stanowiska
- FR-003: Nauczyciel może wybrać egzamin (INF.03 / INF.04). Priority: must-have
  > Socrates: Counter-argument considered: "w sesji jest jeden egzamin, wybór przy każdym stanowisku to zbędny krok i ryzyko pomyłki." Resolution: kept; na sali bywają różne egzaminy, wybór jest potrzebny.
- FR-004: Nauczyciel może jednym kliknięciem uruchomić przygotowanie stanowiska dla wybranego egzaminu, po potwierdzeniu, że dane poprzedniego zdającego zostaną usunięte. Priority: must-have
  > Socrates: Counter-argument considered: "jedno kliknięcie uruchamia nieodwracalne usuwanie; pomyłka kasuje pracę zdającego." Resolution: revised — dodane potwierdzenie przed startem.
- FR-005: Nauczyciel może wyczyścić bazy danych MySQL w XAMPP z pominięciem baz systemowych. Priority: must-have
  > Socrates: Counter-argument considered: "usunięte zostaną też bazy potrzebne nauczycielowi." Resolution: kept; na tych komputerach nie ma innych baz.
- FR-006: Nauczyciel może wyczyścić folder ze screenami. Priority: must-have
  > Socrates: Counter-argument considered: "screeny to materiał egzaminacyjny; usunięcie przed zebraniem = utrata." Resolution: kept; wyniki są zbierane wcześniej, osobno — zabezpieczenie prac poza zakresem aplikacji.
- FR-018: Nauczyciel może przy INF.04 zaznaczyć dowolne części do odtworzenia: konsolowa, desktopowa, mobilna, webowa frontend, webowa backend; część konsolowa jest domyślnie zaznaczona. Priority: must-have
  > Socrates: Counter-argument considered: "łatwo zapomnieć zaznaczyć część konsolową, obecną na każdym INF.04 — zdający dostanie projekt poprzednika." Resolution: revised — część konsolowa domyślnie zaznaczona (można odznaczyć).
- FR-007: Nauczyciel może usunąć projekt poprzedniego zdającego dla każdej zaznaczonej części INF.04 przed utworzeniem nowego; projekty niezaznaczonych części pozostają nietknięte. Priority: must-have
  > Socrates: Counter-argument considered: "rozpoznanie projektów poprzedniego zdającego może usunąć coś innego." Resolution: revised twice — najpierw „czyszczona cała zawartość folderu roboczego”; po wprowadzeniu wyboru części (2026-11-25) usuwane są tylko foldery projektów zaznaczonych części, o nazwach z ustawień, w skonfigurowanej lokalizacji (zob. FR-014).
- FR-017: Nauczyciel może utworzyć projekt konsolowy Java 21 z szablonu (INF.04, część konsolowa). Priority: must-have
  > Socrates: Counter-argument considered: "konsola i desktop w Javie to dwa szablony — podwójne utrzymanie." Resolution: kept; egzamin wymaga osobnych projektów konsolowego i desktopowego.
- FR-019: Aplikacja przy INF.04 (część konsolowa lub desktopowa) rejestruje dostarczane z nią JDK 21 w IntelliJ IDEA jako SDK „21”, tak aby projekty otwierały się i uruchamiały bez ręcznej konfiguracji. Priority: must-have
  > Socrates: Counter-argument considered: "zmiana konfiguracji IntelliJ wykracza poza skonfigurowane foldery." Resolution: kept (decyzja użytkownika 2026-12-25) — aplikacja ma zapewniać pełną konfigurację; zmieniany jest tylko wpis „21”, przy zamkniętym IntelliJ, z kopią zapasową.
- FR-008: Nauczyciel może utworzyć projekt JavaFX (Java 21) z szablonu, budujący się offline dzięki bibliotekom JavaFX pobranym wcześniej do lokalnego cache (INF.04, część desktopowa). Priority: must-have
  > Socrates: Counter-argument considered: "GUI z bibliotekami spoza JDK to trzeci cache offline i trzecie źródło awarii." Resolution: kept; szablon wymaga zależności — użytkownik przygotuje dla nich cache offline.
- FR-020: Nauczyciel może przy części desktopowej INF.04 wybrać technologię projektu: JavaFX albo Swing; projekt powstaje z odpowiedniego szablonu (`desktopowa\javafx` lub `desktopowa\swing`), bez internetu. Priority: must-have
  > Socrates: Counter-argument considered: "dwa szablony desktopowe to podwójne utrzymanie." Resolution: kept (decyzja użytkownika 2026-12-27) — zdający wybiera technologię na egzaminie; szablon Swing nie ma zależności, więc utrzymanie jest minimalne.
- FR-022: Aplikacja przy uruchomieniu tworzy folder szablonów z wbudowanymi szablonami części konsolowej, desktopowej (JavaFX, Swing), mobilnej (Android, Java), webowej frontend (React z `node_modules`), webowej backend (Node.js z `node_modules`, Django z paczkami wheel) oraz lokalnym Bootstrapem (`bootstrap-5.3.9-dist`, kopiowanym jako osobna biblioteka na pulpit) tam, gdzie ich brakuje; istniejące szablony nauczyciela nie są zmieniane. Priority: must-have
  > Socrates: Counter-argument considered: "nauczyciel może chcieć własnego szablonu, a aplikacja go nadpisze." Resolution: kept (decyzja użytkownika 2026-12-27) — instalowany jest tylko szablon brakujący lub pusty; folder z jakimkolwiek plikiem pozostaje nietknięty.
- FR-009: Nauczyciel może utworzyć projekt Android z szablonu (INF.04, część mobilna). Priority: must-have
  > Socrates: Counter-argument considered: "szablon zbudowany na koncie nauczyciela może nie budować się na koncie zdającego." Resolution: kept; zdający zawsze pracuje na koncie Windows „egzamin” (nauczyciel ma na nim uprawnienia administratora) — cache Gradle przygotowywany jest raz, ręcznie, na tym koncie. FR-016 usunięte (2026-11-25).
  > Ustalenia (2026-12-27): szablon `mobilna` = odpowiednik kreatora Android Studio „Empty Views Activity” w Javie (uczniowie piszą w Javie; CKE zabrania Jetpack Compose), widoki XML, Android 16 „Baklava” (API 36, minSdk 24), AGP 8.12.3 / Gradle 8.13, pakiet `com.example.mobile`, bez `local.properties` (Android Studio wpisuje SDK stanowiska); szablon wbudowany w aplikację (FR-022), kopia bez zmian. Zawiera GridLayout (`androidx.gridlayout` 1.1.0). Stanowisko nie ma internetu w ogóle (decyzja użytkownika 2026-12-27, zastępuje wcześniejszy „jednorazowy build online”): aplikacja dostarcza paczkę `android-offline` (lokalne repozytorium Maven ze wszystkimi zależnościami + dystrybucja Gradle 8.13), a szablon wskazuje ją w `settings.gradle.kts` i `gradle-wrapper.properties`; build działa z pustym katalogiem Gradle. Paczka jest częścią repozytorium i każdego buildu Atlasa (FR-024, 2026-12-27) — nikt nie uruchamia skryptu przygotowującego.
- FR-010: Nauczyciel może utworzyć projekt React 19 (Vite) jako kopię gotowego szablonu pod nazwą z ustawień, bez internetu (INF.04, część webowa frontend). Priority: must-have
  > Socrates: Counter-argument considered: "kopiowanie node_modules może zjeść limit 5 minut." Resolution: revised twice — test na stanowisku (2026-11-25) wykazał, że create-react-app wymaga internetu; projekt powstaje jako kopia szablonu CRA utworzonego wcześniej online (z node_modules), ze zmianą nazwy. Limit czasu zniesiony (2026-11-25) — czas kopiowania akceptowany, jakikolwiek wyjdzie. Następnie (2026-11-25) CRA zastąpione przez Vite z React 19 — dopuszczalne na egzaminie; wzorzec kopii szablonu bez zmian.
  > Ustalenia (2026-12-27): szablon `webowa` = create-vite 9.4.2 (szablon `react`, JavaScript), React 19.3.1 + Vite 8.4.6, dokładne wersje w `package.json` i `package-lock.json`, `node_modules` zainstalowane; kopia bez zmian (tylko nazwa folderu). Na stanowisku wymagany Node ≥ 20.19 (Vite 8).
- FR-025: Nauczyciel może przy INF.04 utworzyć projekt części webowa backend z wbudowanego szablonu, wybierając technologię Node.js albo Django (wybór zapamiętywany), bez internetu. Priority: must-have
  > Ustalenia (2026-12-27): dawna część „webowa” nazywa się „webowa frontend” (folder szablonu, klucz ustawień i identyfikator kroku bez zmian). Node.js: Express 5.3.0, Underscore.js 1.13.9, sqlite3 6.0.1 (binarka N-API), `node_modules` zainstalowane, serwer `node index.js` na porcie 3000. Django: 5.2 LTS (`startproject backend`); Atlas tworzy w projekcie `.venv` Pythonem stanowiska (`py -3`, awaryjnie `python`) i instaluje Django z wbudowanych paczek wheel (`python-offline`, pip `--no-index`). Domyślna nazwa projektu: `backend`.
- FR-015: Nauczyciel może przy obu egzaminach otrzymać odtworzony od nowa folder „bootstrap” na pulpicie z lokalną wersją Bootstrapa. Priority: must-have
  > Socrates: Counter-argument considered: "czyszczenie pulpitu/folderu roboczego może usunąć folder bootstrap." Resolution: folder jest odtwarzany przy każdym przygotowaniu, przy INF.03 i INF.04.

### Wynik
- FR-011: Nauczyciel może zobaczyć potwierdzenie, że utworzone projekty budują się offline. Priority: must-have
  > Socrates: Counter-argument considered: "build Gradle + start projektu React mogą przekroczyć 5 minut i zostawić pliki build." Resolution: kept; weryfikacja nie wlicza się do limitu 5 minut (limit zniesiony 2026-11-25).
  > Ustalenia (2026-12-28): po każdym kroku „Utwórz projekt” krok „Sprawdź build” (opcja na ekranie głównym, domyślnie włączona, zapamiętywana): Java — `javac` z JDK Atlasa do folderu tymczasowego (JavaFX z `lib`), Android — Gradle `--offline` na kopii w folderze tymczasowym (SDK z `ANDROID_HOME` lub ustawień Android Studio), React — `vite build` do folderu tymczasowego, Node.js — załadowanie Express, Underscore.js i sqlite3, Django — `manage.py check`. Projekt ucznia pozostaje nietknięty; błąd pokazuje pierwszy błąd kompilatora lub przyczynę.
- FR-012: Nauczyciel może zobaczyć raport kroków (OK / błąd z przyczyną). Priority: must-have
  > Socrates: Counter-argument considered: "raport tylko na ekranie znika po zamknięciu." Resolution: kept; wystarczy na ekranie.

### Ustawienia
- FR-013: Nauczyciel może zdefiniować nazwy projektów; aplikacja ma wartości domyślne. Priority: must-have
  > Socrates: Counter-argument considered: "ustawienia per stanowisko — ryzyko niespójności w sali." Resolution: kept; ustawianie na każdym komputerze zaakceptowane.
- FR-014: Nauczyciel może skonfigurować ścieżki (XAMPP, folder screenów, szablony, folder roboczy); aplikacja odrzuca niebezpieczne ścieżki. Priority: must-have
  > Socrates: Counter-argument considered: "błędna ścieżka (np. C:\ jako folder roboczy) może skasować system." Resolution: revised — aplikacja odrzuca niebezpieczne ścieżki.

## Non-Functional Requirements

- Przygotowanie stanowiska trwa krócej niż ręczna konfiguracja z podłączaniem internetu (dziś ok. 45 minut); brak twardego limitu czasu.
- Żadna funkcja aplikacji ani żaden utworzony projekt nie wymaga połączenia z internetem.
- Nauczyciel przez cały czas przygotowania widzi, który krok jest wykonywany.
- Błąd jednego kroku nie przerywa pozostałych kroków i nie pozostawia stanowiska w stanie gorszym niż przed startem przygotowania.

## Business Logic

Wybrany egzamin i zaznaczone części wyznaczają zestaw kroków przygotowania stanowiska: INF.03 to czyszczenie baz MySQL i folderu ze screenami oraz odtworzenie folderu „bootstrap”, a INF.04 to te same kroki plus odtworzenie od nowa projektów tylko tych części (konsolowa, desktopowa, mobilna, webowa frontend, webowa backend), które nauczyciel zaznaczył, gotowych do pracy offline.

Egzamin INF.04 składa się z części konsolowej i jednej z trzech: desktopowej, mobilnej albo webowej. Ponieważ kolejne sesje mogą używać różnych części, nauczyciel odtwarza tylko te, których zdający potrzebuje lub które zostały zużyte; projekty pozostałych części zostają bez zmian.

Wejścia: wybór egzaminu i części dokonany przez nauczyciela przy stanowisku oraz ustawienia zapisane na stanowisku (nazwy projektów, ścieżki). Wyjście: stanowisko w stanie startowym dla kolejnego zdającego i raport, który dla każdego kroku z zestawu pokazuje OK albo błąd z przyczyną.

Nauczyciel spotyka regułę w momencie wyboru egzaminu: od tego wyboru zależy, co zostanie usunięte i co powstanie na stanowisku.

## Access Control

Wspólne hasło/PIN znane nauczycielom. Bez kont i bez ról: każdy nauczyciel znający hasło może uruchomić przygotowanie stanowiska i zmieniać ustawienia. Cel zabezpieczenia: zdający nie może uruchomić czyszczenia (i stracić swojej pracy) w trakcie egzaminu. Bez poprawnego hasła żadna operacja czyszcząca ani tworząca projekty nie zostaje wykonana.

Zmiana PIN-u: zalogowany nauczyciel może zmienić PIN wyłącznie po podaniu dodatkowego hasła głównego (master password).

## Non-Goals

- Brak zdalnego sterowania salą — przygotowanie wyłącznie lokalnie, stanowisko po stanowisku; brak obsługi wielu komputerów z jednego miejsca przez sieć.
- Brak zbierania i archiwizacji prac zdających — screeny, projekty i bazy są zabezpieczane osobno, przed użyciem aplikacji.
- Brak instalowania środowiska — Android Studio, Android SDK, XAMPP, Node, Python (≥ 3.10, dla Django) i IntelliJ IDEA muszą już być na stanowisku. JDK 21 jest dostarczany razem z aplikacją (instalator używa pełnego JDK 21 jako środowiska uruchomieniowego; zmiana 2026-12-25, FR-019). Aplikacja jest dostarczana jako gotowy folder (jpackage app image: `Atlas.exe` + pełne JDK 21 + wszystkie szablony z paczką offline Androida), kopiowany na stanowisko — bez instalatora MSI i bez żadnych przygotowań (FR-024, 2026-12-27).
- Brak innych egzaminów niż INF.03 i INF.04 — w v1 nie ma definiowania własnych profili egzaminów.

## Open Questions

1. **Jakie zależności ma szablon projektu konsolowego Java (FR-017) i czy buduje się offline?** — Owner: użytkownik.
2. **Czy kopia szablonu Android buduje się offline (`gradlew assembleDebug --offline`) na koncie „egzamin” po jednorazowym buildzie online na tym koncie i po restarcie komputera?** — Owner: użytkownik. Ustalone 2026-11-25: pierwszy build wymaga internetu (Gradle pobiera wrapper, AGP i biblioteki do cache konta); zdający zawsze używa konta „egzamin”.
3. **Czy kopia szablonu JavaFX buduje się offline na koncie „egzamin” po jednorazowym buildzie online (biblioteki org.openjfx w cache Maven `.m2` lub Gradle `.gradle`)?** — Owner: użytkownik. Wpływa na FR-008. Ustalone 2026-11-25: GUI w JavaFX; biblioteki JavaFX pobierane wcześniej do cache dla bezpieczeństwa.
4. **Które wersje zamrozić (Gradle/AGP, JDK 21 dla projektów Java, Node, Vite, React 19, Bootstrap, JavaFX)?** — Owner: użytkownik.
5. **Lista „niebezpiecznych ścieżek” odrzucanych przez FR-014** — Owner: użytkownik; doprecyzowanie przy planowaniu.
