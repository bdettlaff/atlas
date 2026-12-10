---
project: "Atlas"
product_type: desktop
target_scale:
  users: small
  qps: low
  data_volume: small
context_type: greenfield
created: 2026-11-24
updated: 2026-11-25
timeline_budget:
  mvp_weeks: 2
  hard_deadline: null
  after_hours_only: false
checkpoint:
  current_phase: 8
  phases_completed: [1, 2, 3, 4, 5, 6, 7]
  gray_areas_resolved:
    - topic: "pain category"
      decision: "czas (~45 min/stanowisko), ryzyko błędu, brak internetu"
    - topic: "zasięg działania"
      decision: "aplikacja uruchamiana osobno na każdym stanowisku, jedno kliknięcie"
    - topic: "persona scope"
      decision: "kilku nauczycieli korzystających z jednej sali egzaminacyjnej"
    - topic: "insight vs obraz dysku"
      decision: "przywracanie obrazu/systemu grozi awarią dysku w trakcie egzaminu; lekka aplikacja jest bezpieczniejsza"
    - topic: "access control"
      decision: "wspólne hasło/PIN nauczycieli; brak ról — wszyscy nauczyciele równi"
    - topic: "MVP scope"
      decision: "pełny zakres w v1 (w tym weryfikacja buildów offline i edycja nazw); koszt zaakceptowany"
    - topic: "nazwy projektów"
      decision: "stałe, definiowane przez nauczyciela w aplikacji; są wartości domyślne"
    - topic: "projekt Java"
      decision: "projekt Java z GUI w JavaFX (szablon z kreatora IntelliJ) dla INF.04; Java 21 (LTS; wymóg egzaminu: ≥ 17); biblioteki JavaFX (org.openjfx) pobrane wcześniej do lokalnego cache na koncie „egzamin” (zmiana 2026-11-25)"
    - topic: "screeny"
      decision: "czyszczone przy obu egzaminach"
    - topic: "zmiana PIN"
      decision: "PIN otwiera aplikację; zmiana PIN wymaga dodatkowo hasła głównego (master password)"
    - topic: "React"
      decision: "projekt React 19 z narzędziem Vite (zamiast create-react-app, dopuszczalne na egzaminie — zmiana 2026-11-25), powstaje jako kopia gotowego szablonu (z node_modules) ze zmianą nazwy"
    - topic: "folder roboczy"
      decision: "usuwane i tworzone od nowa są tylko projekty zaznaczonych części INF.04 (foldery o nazwach z ustawień); pozostałe projekty zostają (zmiana 2026-11-25)"
    - topic: "business rule"
      decision: "wybrany egzamin i zaznaczone części INF.04 wyznaczają zestaw kroków przygotowania (workflow)"
    - topic: "części INF.04"
      decision: "INF.04 = część konsolowa + jedna z: desktopowa, mobilna, webowa; nauczyciel zaznacza checkboxami dowolne części do odtworzenia; czyszczenie baz, screenów i folder bootstrap zawsze wykonywane"
    - topic: "projekt konsolowy"
      decision: "osobny projekt konsolowy Java z szablonu; Java 21 (LTS; wymóg egzaminu: ≥ 17)"
    - topic: "limit czasu"
      decision: "brak twardego limitu czasu (wcześniej ≤ 5 min); wystarczy, że jest szybciej niż ręcznie z podłączaniem internetu"
    - topic: "konto Windows"
      decision: "zdający zawsze pracuje na koncie „egzamin”, nauczyciel ma na nim admina; cache Gradle przygotowany raz ręcznie na tym koncie; FR-016 usunięte"
    - topic: "wersja Javy"
      decision: "Java 21 (LTS) dla projektów konsolowego i JavaFX; spełnia wymóg egzaminu ≥ 17 i pokrywa się z JDK wbudowanym w Android Studio (2026-11-25)"
  frs_drafted: 17
  quality_check_status: accepted
---

# Shape notes

## Seed idea (verbatim)

> Desktopowa aplikacja (Windows) przygotowująca stanowiska w klasie do egzaminów zawodowych: czyści bazy danych w XAMPP (MySQL), czyści folder ze screenami, tworzy nowy projekt Android (odpowiednik kreatora Android Studio) i projekt React w wersji z create-react-app. Oba projekty muszą działać bez internetu.
> Ustalone: generatory kopiują przygotowane wcześniej online szablony i podmieniają nazwy. Android: cache Gradle przygotowany wcześniej, kopia buduje się offline na koncie nauczyciela. Aplikacja zmienia nazwę, pakiet, applicationId i sdk.dir. React: szablon CRA z node_modules i zamrożonymi wersjami. Aplikacja zmienia name w package.json.
> Do sprawdzenia: build Androida offline na koncie ucznia i po restarcie. Czas kopiowania szablonu React na stanowisku.
> Otwarte pytania: które bazy i foldery czyścić, a których nie ruszać; które wersje Gradle/AGP, Node i react-scripts zamrozić.

## Vision & Problem Statement

Nauczyciel przygotowujący salę do egzaminu zawodowego musi między kolejnymi sesjami egzaminu ręcznie przywrócić każde stanowisko do stanu startowego: wyczyścić bazy danych w XAMPP (MySQL), wyczyścić folder ze screenami, utworzyć nowy projekt Android (taki jak z kreatora Android Studio) i nowy projekt React (Vite, React 19). Na egzaminie nie ma internetu, więc projekty muszą budować się offline. Dziś zajmuje to ok. 45 minut na stanowisko, a ręczna praca niesie ryzyko pominięcia kroku lub projektu, który nie zbuduje się w trakcie egzaminu.

Cel: jedno kliknięcie na stanowisku i przygotowanie szybsze niż ręczna konfiguracja z podłączaniem internetu (bez twardego limitu czasu). Alternatywa w postaci przywracania obrazu dysku lub systemu jest odrzucona, bo niesie ryzyko awarii dysku, na które nie można sobie pozwolić w trakcie egzaminu; lekka aplikacja wykonująca tylko potrzebne kroki jest bezpieczniejsza.

## User & Persona

**Nauczyciel przygotowujący salę egzaminacyjną.** Kilku nauczycieli korzysta z tej samej sali. Zdający pracuje na koncie Windows „egzamin”, na którym nauczyciel ma uprawnienia administratora; Atlas działa na tym samym koncie. Sięga po aplikację w przerwie między sesjami egzaminu zawodowego, podchodząc kolejno do każdego stanowiska i uruchamiając przygotowanie lokalnie na danym komputerze.

## Access Control

Wspólne hasło/PIN znane nauczycielom. Bez kont i bez ról: każdy nauczyciel znający hasło może uruchomić przygotowanie stanowiska i zmieniać ustawienia. Cel zabezpieczenia: zdający nie może uruchomić czyszczenia (i stracić swojej pracy) w trakcie egzaminu. Bez poprawnego hasła żadna operacja czyszcząca ani tworząca projekty nie zostaje wykonana.

Zmiana PIN-u: zalogowany nauczyciel może zmienić PIN wyłącznie po podaniu dodatkowego hasła głównego (master password).

## MVP flow

1. Nauczyciel uruchamia aplikację na stanowisku i wpisuje PIN.
2. Wybiera egzamin: INF.03 albo INF.04. Przy INF.04 zaznacza (checkboxy), które części odtworzyć: konsolowa, desktopowa, mobilna, webowa (egzamin INF.04 = część konsolowa + jedna z trzech pozostałych).
3. Klika „Przygotuj” i potwierdza.
4. Aplikacja wykonuje kroki właściwe dla wyboru:
   - INF.03 i INF.04 (zawsze): czyszczenie baz danych MySQL w XAMPP, czyszczenie folderu ze screenami, odtworzenie folderu „bootstrap” na pulpicie.
   - INF.04, tylko dla zaznaczonych części: usunięcie dotychczasowego projektu tej części i utworzenie nowego z szablonu, pod nazwą z ustawień — konsolowa: projekt konsolowy Java (21); desktopowa: projekt Java (21) z GUI; mobilna: projekt Android; webowa: projekt React 19 (Vite). Projekty niezaznaczonych części zostają bez zmian.
5. Aplikacja sprawdza, czy utworzone projekty budują się offline.
6. Nauczyciel widzi raport: każdy krok OK albo błąd z przyczyną.

Osobno: ustawienia, w których nauczyciel definiuje nazwy projektów (aplikacja ma wartości domyślne).

## Success Criteria

### Primary
- Jedno kliknięcie przygotowuje stanowisko (szybciej niż ręczna konfiguracja z podłączaniem internetu); raport pokazuje każdy krok jako OK lub błąd z przyczyną, a utworzone projekty budują się bez internetu.

### Secondary
- Cała sala jest przygotowana w czasie jednej przerwy między sesjami egzaminu.

### Guardrails
- Systemowe bazy MySQL (mysql, information_schema, performance_schema, phpmyadmin, sys), użytkownicy i konfiguracja XAMPP pozostają nietknięte.
- Nic poza wskazanymi folderami nie zostaje usunięte ani zmienione na dysku.
- Szablony projektów i cache offline (Gradle, biblioteki JavaFX, node_modules) nie zostają uszkodzone przez przygotowanie stanowiska.

## Timeline budget

Cel użytkownika: pierwsza działająca wersja „jak najszybciej, maks. 1,5 tygodnia” (zapisane jako mvp_weeks: 2, bo pole przyjmuje liczbę całkowitą). Brak twardego terminu. Tryb pracy mieszany (częściowo po godzinach, częściowo w ramach pracy w szkole) — zapisane jako after_hours_only: false.

## Timeline acknowledgment

Acknowledged on 2026-11-24: pełny zakres v1 (trzy generatory, dwa czyszczenia, weryfikacja buildów offline, PIN, profile egzaminów, ustawienia nazw) jest większy niż typowo mieści się w 1,5 tygodnia; użytkownik wybrał pełny zakres, rozumiejąc, że wymaga to intensywnej pracy i może potrwać dłużej.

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
- FR-018: Nauczyciel może przy INF.04 zaznaczyć dowolne części do odtworzenia: konsolowa, desktopowa, mobilna, webowa; część konsolowa jest domyślnie zaznaczona. Priority: must-have
  > Socrates: Counter-argument considered: "łatwo zapomnieć zaznaczyć część konsolową, obecną na każdym INF.04 — zdający dostanie projekt poprzednika." Resolution: revised — część konsolowa domyślnie zaznaczona (można odznaczyć).
- FR-007: Nauczyciel może usunąć projekt poprzedniego zdającego dla każdej zaznaczonej części INF.04 przed utworzeniem nowego; projekty niezaznaczonych części pozostają nietknięte. Priority: must-have
  > Socrates: Counter-argument considered: "rozpoznanie projektów poprzedniego zdającego może usunąć coś innego." Resolution: revised twice — najpierw „czyszczona cała zawartość folderu roboczego”; po wprowadzeniu wyboru części (2026-11-25) usuwane są tylko foldery projektów zaznaczonych części, o nazwach z ustawień, w skonfigurowanej lokalizacji (zob. FR-014).
- FR-017: Nauczyciel może utworzyć projekt konsolowy Java 21 z szablonu (INF.04, część konsolowa). Priority: must-have
  > Socrates: Counter-argument considered: "konsola i desktop w Javie to dwa szablony — podwójne utrzymanie." Resolution: kept; egzamin wymaga osobnych projektów konsolowego i desktopowego.
- FR-008: Nauczyciel może utworzyć projekt JavaFX (Java 21) z szablonu, budujący się offline dzięki bibliotekom JavaFX pobranym wcześniej do lokalnego cache (INF.04, część desktopowa). Priority: must-have
  > Socrates: Counter-argument considered: "GUI z bibliotekami spoza JDK to trzeci cache offline i trzecie źródło awarii." Resolution: kept; szablon wymaga zależności — użytkownik przygotuje dla nich cache offline.
- FR-009: Nauczyciel może utworzyć projekt Android z szablonu (INF.04, część mobilna). Priority: must-have
  > Socrates: Counter-argument considered: "szablon zbudowany na koncie nauczyciela może nie budować się na koncie zdającego." Resolution: kept; zdający zawsze pracuje na koncie Windows „egzamin” (nauczyciel ma na nim uprawnienia administratora) — cache Gradle przygotowywany jest raz, ręcznie, na tym koncie. FR-016 usunięte (2026-11-25).
- FR-010: Nauczyciel może utworzyć projekt React 19 (Vite) jako kopię gotowego szablonu pod nazwą z ustawień, bez internetu (INF.04, część webowa). Priority: must-have
  > Socrates: Counter-argument considered: "kopiowanie node_modules może zjeść limit 5 minut." Resolution: revised twice — test na stanowisku (2026-11-25) wykazał, że create-react-app wymaga internetu; projekt powstaje jako kopia szablonu CRA utworzonego wcześniej online (z node_modules), ze zmianą nazwy. Limit czasu zniesiony (2026-11-25) — czas kopiowania akceptowany, jakikolwiek wyjdzie. Następnie (2026-11-25) CRA zastąpione przez Vite z React 19 — dopuszczalne na egzaminie; wzorzec kopii szablonu bez zmian.
- FR-015: Nauczyciel może przy obu egzaminach otrzymać odtworzony od nowa folder „bootstrap” na pulpicie z lokalną wersją Bootstrapa. Priority: must-have
  > Socrates: Counter-argument considered: "czyszczenie pulpitu/folderu roboczego może usunąć folder bootstrap." Resolution: folder jest odtwarzany przy każdym przygotowaniu, przy INF.03 i INF.04.

### Wynik
- FR-011: Nauczyciel może zobaczyć potwierdzenie, że utworzone projekty budują się offline. Priority: must-have
  > Socrates: Counter-argument considered: "build Gradle + start projektu React mogą przekroczyć 5 minut i zostawić pliki build." Resolution: kept; weryfikacja nie wlicza się do limitu 5 minut (limit zniesiony 2026-11-25).
- FR-012: Nauczyciel może zobaczyć raport kroków (OK / błąd z przyczyną). Priority: must-have
  > Socrates: Counter-argument considered: "raport tylko na ekranie znika po zamknięciu." Resolution: kept; wystarczy na ekranie.

### Ustawienia
- FR-013: Nauczyciel może zdefiniować nazwy projektów; aplikacja ma wartości domyślne. Priority: must-have
  > Socrates: Counter-argument considered: "ustawienia per stanowisko — ryzyko niespójności w sali." Resolution: kept; ustawianie na każdym komputerze zaakceptowane.
- FR-014: Nauczyciel może skonfigurować ścieżki (XAMPP, folder screenów, szablony, folder roboczy); aplikacja odrzuca niebezpieczne ścieżki. Priority: must-have
  > Socrates: Counter-argument considered: "błędna ścieżka (np. C:\ jako folder roboczy) może skasować system." Resolution: revised — aplikacja odrzuca niebezpieczne ścieżki.

## User Stories

### US-01: Nauczyciel przygotowuje stanowisko do INF.04

- **Given** aplikacja odblokowana PIN-em i stanowisko po poprzednim zdającym
- **When** nauczyciel wybiera INF.04, zaznacza części do odtworzenia (np. tylko webową), klika „Przygotuj” i potwierdza
- **Then** bazy (poza systemowymi) i screeny są wyczyszczone, folder „bootstrap” odtworzony, projekty zaznaczonych części usunięte i utworzone od nowa pod nazwami z ustawień i budują się offline, projekty niezaznaczonych części pozostają bez zmian, a raport pokazuje każdy krok jako OK lub błąd z przyczyną

#### Acceptance Criteria
- Zaznaczenie tylko części webowej nie zmienia istniejących projektów konsolowego, desktopowego ani mobilnego
- Bazy systemowe MySQL i pliki spoza skonfigurowanych ścieżek pozostają nietknięte
- Błąd jednego kroku jest widoczny w raporcie z przyczyną

## Business Logic

Wybrany egzamin i zaznaczone części wyznaczają zestaw kroków przygotowania stanowiska: INF.03 to czyszczenie baz MySQL i folderu ze screenami oraz odtworzenie folderu „bootstrap”, a INF.04 to te same kroki plus odtworzenie od nowa projektów tylko tych części (konsolowa, desktopowa, mobilna, webowa), które nauczyciel zaznaczył, gotowych do pracy offline.

Egzamin INF.04 składa się z części konsolowej i jednej z trzech: desktopowej, mobilnej albo webowej. Ponieważ kolejne sesje mogą używać różnych części, nauczyciel odtwarza tylko te, których zdający potrzebuje lub które zostały zużyte; projekty pozostałych części zostają bez zmian.

Wejścia: wybór egzaminu i części dokonany przez nauczyciela przy stanowisku oraz ustawienia zapisane na stanowisku (nazwy projektów, ścieżki). Wyjście: stanowisko w stanie startowym dla kolejnego zdającego i raport, który dla każdego kroku z zestawu pokazuje OK albo błąd z przyczyną.

Nauczyciel spotyka regułę w momencie wyboru egzaminu: od tego wyboru zależy, co zostanie usunięte i co powstanie na stanowisku.

## Non-Functional Requirements

- Przygotowanie stanowiska trwa krócej niż ręczna konfiguracja z podłączaniem internetu (dziś ok. 45 minut); brak twardego limitu czasu.
- Żadna funkcja aplikacji ani żaden utworzony projekt nie wymaga połączenia z internetem.
- Nauczyciel przez cały czas przygotowania widzi, który krok jest wykonywany.
- Błąd jednego kroku nie przerywa pozostałych kroków i nie pozostawia stanowiska w stanie gorszym niż przed startem przygotowania.

## Product framing

- Typ produktu: aplikacja desktopowa (Windows).
- Skala: kilku nauczycieli jednej sali egzaminacyjnej; aplikacja działa lokalnie na każdym stanowisku sali.

## Non-Goals

- Brak zdalnego sterowania salą — przygotowanie wyłącznie lokalnie, stanowisko po stanowisku; brak obsługi wielu komputerów z jednego miejsca przez sieć.
- Brak zbierania i archiwizacji prac zdających — screeny, projekty i bazy są zabezpieczane osobno, przed użyciem aplikacji.
- Brak instalowania środowiska — Android Studio, Android SDK, XAMPP, Node i JDK 21 muszą już być na stanowisku.
- Brak innych egzaminów niż INF.03 i INF.04 — w v1 nie ma definiowania własnych profili egzaminów.

## Open Questions

1. **Jakie zależności ma szablon projektu konsolowego Java (FR-017) i czy buduje się offline?** — Owner: użytkownik.
2. **Czy kopia szablonu Android buduje się offline (`gradlew assembleDebug --offline`) na koncie „egzamin” po jednorazowym buildzie online na tym koncie i po restarcie komputera?** — Owner: użytkownik. Ustalone 2026-11-25: pierwszy build wymaga internetu (Gradle pobiera wrapper, AGP i biblioteki do cache konta); zdający zawsze używa konta „egzamin”.
3. **Czy kopia szablonu JavaFX buduje się offline na koncie „egzamin” po jednorazowym buildzie online (biblioteki org.openjfx w cache Maven `.m2` lub Gradle `.gradle`)?** — Owner: użytkownik. Wpływa na FR-008. Ustalone 2026-11-25: GUI w JavaFX; biblioteki JavaFX pobierane wcześniej do cache dla bezpieczeństwa.
4. **Które wersje zamrozić (Gradle/AGP, JDK 21 dla projektów Java, Node, Vite, React 19, Bootstrap, JavaFX)?** — Owner: użytkownik.
5. **Lista „niebezpiecznych ścieżek” odrzucanych przez FR-014** — Owner: użytkownik; doprecyzowanie przy planowaniu.

## Forward: tech-stack

- W katalogu projektu istnieje pusty szkielet Maven (Java) z IntelliJ (`pom.xml`, `org.example.Main`). Użytkownik nie zadeklarował jeszcze wyboru technologii — do rozstrzygnięcia na etapie wyboru stacku.
