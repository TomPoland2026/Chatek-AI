# Wersja próbna wyglądu na bazie 2.6

Tylko kolory, obramowania i czytelność. Układ i funkcje bez zmian. [Pakiet testowy](https://github.com/TomPoland2026/Chatek-AI/releases/tag/v2.6.1-ui-preview). APK z oryginalnym podpisem, aktualizacja bez utraty ustawień; powrót do starszego APK może wymagać odinstalowania i utraty danych. [Wersja stabilna](https://github.com/TomPoland2026/Chatek-AI/releases/tag/v2.6-android).

# Chatek AI

> **Wersja stabilna (zalecana): Android 2.6 / Windows 1.0.** [Pobierz sprawdzone wydanie](https://github.com/TomPoland2026/Chatek-AI/releases/tag/v2.6-android).
>
> Odświeżony interfejs (Android 2.7 / Windows 1.1) pozostaje [wydaniem do testów](https://github.com/TomPoland2026/Chatek-AI/releases/tag/v2.7-android), ponieważ użytkownik zgłosił problemy. Kod jest w gałęzi [experimental-ui](https://github.com/TomPoland2026/Chatek-AI/tree/experimental-ui).


**Polski asystent głosowy na Androida i Windows — bez generatywnego modelu językowego i bez obowiązkowego płatnego API.**

[English documentation](README.en.md) · [Android — instrukcja](android/README_PL.md) · [Windows — instrukcja](windows/PRZECZYTAJ_PL.txt)

## Pobierz

| Platforma | Wersja | Pakiet |
| --- | --- | --- |
| Android 8.0+ (API 26) | 2.6 | [APK 2.6](downloads/Chatek_AI_2.6.apk) · [Kod ZIP](downloads/Chatek_AI_2.6_Android_Studio.zip) |
| Windows 10/11 x64 | 1.0 | [Chatek_AI_Windows_1.0.zip](downloads/Chatek_AI_Windows_1.0.zip) |

Windows: wypakuj ZIP do folderu i uruchom `START.bat`. Launcher może poprosić o zgodę na instalację Python 3.12 i zależności. Android: pobierz APK przez przycisk Download raw file na GitHubie. Wersja podpisana jak poprzednie aktualizacje Chatka; zweryfikuj sumę SHA-256 w [SHA256SUMS.txt](downloads/SHA256SUMS.txt). Do własnej kompilacji pobierz kod i otwórz folder `android/` w Android Studio (JDK 17 i Android SDK 35), lub uruchom `gradlew.bat assembleDebug`. Instalacje samodzielnie podpisane mogą nie aktualizować istniejącego APK.

## Co potrafi?

- Głosowe wywołanie wybranym imieniem, np. „Busia” → „Słucham” → pytanie.
- Lokalne rozpoznawanie mowy Vosk, regulowane wzmocnienie i czułość mikrofonu, okno na pytanie 5–120 s.
- Krótkie odpowiedzi z linkami do źródeł; polecenie „więcej” rozwija szczegóły. Wikipedia PL/EN, tłumaczenie i wyszukiwanie stron; historia rozmów.
- Kalkulator, procenty, jednostki, daty, rzut monetą, losowanie, ciekawostka dnia, horoskop rozrywkowy, pogoda.
- Android 2.6: budzik, minutnik, przypomnienia, praca w tle, GPS na żądanie, miejsca w pobliżu i trasy; przepisy, sport, wydarzenia, filmy, seriale, muzyka, gry, kraje i kultury.

### Przykładowe polecenia

| Polecenie | Funkcja |
| --- | --- |
| „Busia” | Wywołanie asystenta |
| „Co warto zobaczyć w Łodzi?” | Wyszukiwanie informacji |
| „Więcej” | Rozwinięcie odpowiedzi |
| „Ile procent stanowi 25 z 200?” | Kalkulator |
| „Ustaw budzik jutro o siódmej” | Budzik (Android) |
| „Przypomnij mi za 10 minut o herbacie” | Przypomnienie (Android) |
| „Znajdź apteki w pobliżu” | GPS (Android) |

## Pierwsze uruchomienie

1. Pobierz lokalny polski model mowy Vosk w aplikacji.
2. Zezwól na mikrofon. Ustaw imię i uruchom nasłuch.
3. Na Androidzie, włącz „W tle”, aby nasłuch działał przy zablokowanym ekranie. Dla budzików zezwól osobno na dokładne alarmy i powiadomienia, a dla miejsc w pobliżu włącz lokalizację GPS i ponownie uruchom tryb tła.
4. Najpierw przetestuj minutnik na zablokowanym ekranie. Odgórne ograniczenia systemu, głośność/DND i wymuszone zatrzymanie mogą wpływać na działanie.

## Technologia i prywatność

Android: Java 17, Vosk, Jsoup, Android TTS, AlarmManager. Windows: Python, Tkinter, Vosk, SAPI. Rozpoznawanie odbywa się lokalnie i nie wymaga LLM. Funkcje internetowe wysyłają tekst zapytania do publicznych usług; tłumaczenie może wykorzystywać publiczne serwisy, a zapytania mapowe mogą zawierać współrzędne po wyraźnym żądaniu. Historia i ustawienia są lokalne. Patrz [szczegółowa instrukcja Androida](android/README_PL.md) i [Windows](windows/PRZECZYTAJ_PL.txt).

## Status i ograniczenia

Rozwijany prototyp, nie publikacja w Google Play. Windows 1.0 nie zawiera wszystkich modułów Androida 2.6. Odpowiedzi są oparte na regułach i źródłach, nie na generatywnym modelu. Internet jest potrzebny do pobrania modeli i aktualnych danych. Wyniki nie są wyczerpujące, a trasy samochodowe nie uwzględniają korków. Automatyczne testy logiki i syntetycznej mowy przeszły w środowisku budowania; brak potwierdzenia wszystkich funkcji na fizycznym Androidzie 16 i Windows.

## Struktura

- `android/` — projekt Android Studio, kod Java, testy i instrukcja.
- `windows/` — kod Python, launcher i testy.
- `downloads/` — dostępne pakiety gotowe do pobrania i sumy SHA-256.

Projekt: [TomPoland2026](https://github.com/TomPoland2026). Zgłoszenia funkcji i błędów: [Issues](https://github.com/TomPoland2026/Chatek-AI/issues). Nie publikuj w zgłoszeniach prywatnych danych, kluczy API ani historii rozmów. Kod udostępniony publicznie; licencja kodu własnego nie została jeszcze wybrana. Zależności i dane zewnętrzne pozostają na warunkach ich dostawców (m.in. Vosk, OpenStreetMap).
