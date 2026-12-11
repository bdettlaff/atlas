# Atlas

Aplikacja desktopowa (Java 21, JavaFX) do przygotowania stanowiska egzaminacyjnego, chroniona PIN-em.

## Uruchomienie

```
mvn javafx:run
```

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
