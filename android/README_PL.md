# Wariant odświeżonego wyglądu

Wersja próbna wyglądu na bazie stabilnego wydania. Zmiany ograniczone do kolorów, obramowania i czytelności tekstu. Układ i funkcje bez zmian.

# Chatek AI 2.6 — alarmy, GPS i nowe wyszukiwanie

Aktualizacja: versionCode 17, aplikacja pl.chatek.ai.v17, ten sam podpis co wersja 2.5. Zainstaluj APK bez odinstalowywania poprzedniej wersji. Zachowano historię, lokalny model Vosk, ustawienia mikrofonu, imię i czas nasłuchu.

## Budzik, minutnik i przypomnienia
Wybierz na pasku skrótów lub w menu **Alarmy i przypomnienia**.
1. Włącz powiadomienia i kanały alarmów.
2. Zezwól na dokładne alarmy w Androidzie (przycisk otwiera ustawienie systemowe).
3. Uruchom Asystent / W tle, wywołaj imię i zadaj polecenie lub wpisz je w czacie. Aplikacja potwierdza ustawiony termin i jego numer dopiero po przyjęciu przez system.

Przykłady:
- Ustaw budzik jutro o siódmej trzydzieści.
- Budzik codziennie o 6:00.
- Ustaw minutnik na pięć minut.
- Minutnik na godzinę i dwadzieścia minut (jeśli nie rozpoznano jednostki, powiedz „jedną godzinę i dwadzieścia minut” lub „80 minut”).
- Przypomnij mi za 10 minut o herbacie.
- Przypomnij mi jutro o 7:30 żeby wyjść.
- Pokaż budziki / pokaż minutniki / moje terminy.
- Anuluj minutnik / anuluj termin numer 3 / anuluj wszystkie przypomnienia.

AlarmManager z dokładnymi alarmami niezależnymi od nasłuchu; budziki/timery uruchamiają własny jawny serwis dźwiękowy (do 120 sekund, powiadomienie Zatrzymaj). Przypomnienia dźwięczą przez kanał powiadomień. Opcjonalne „Czytaj treść przypomnień na głos” domyślnie wyłączone ze względu na prywatność; po włączeniu lokalny polski lektor może przeczytać treść również na zablokowanym ekranie. Po zdarzeniu codziennym budzik zaplanuje kolejny dzień. W czasie dzwonienia dekoder wstrzymuje rozpoznawanie, żeby nie interpretować własnych dźwięków. Finisz nie wymaga internetu. Alarmy są przywracane po normalnym restarcie i odblokowaniu urządzenia, jeżeli uprawnienia są nadal dostępne; stare, przegapione terminy nie dzwonią nagle po uruchomieniu, tylko są oznaczane jako nieodebrane.

Android 14+ może domyślnie odmówić zgody na dokładne alarmy. Jeśli jej nie ma, aplikacja nie potwierdzi fikcyjnego terminu. Urządzenie wyłączone, wymuszone zatrzymanie aplikacji, cofnięcie zgody, tryb Nie przeszkadzać, głośność alarmu, ograniczenia producenta i limity alarmów w Doze mogą wpływać na działanie, zwłaszcza wielu bliskich alarmów. Nie używaj pierwszej próby jako jedynego ważnego budzika. Przetestuj minutnik z zablokowanym ekranem. Aplikacja nie omija polityk systemu.

## Lokalizacja na żądanie
Wybierz „Lokalizacja GPS”, zezwól na przybliżoną lub dokładną lokalizację, następnie uruchom ponownie „W tle”, jeśli GPS ma działać na zablokowanym ekranie. Nie ma uprawnienia ACCESS_BACKGROUND_LOCATION, stałego śledzenia ani automatycznego uruchamiania mikrofonu po restarcie. Lokalizacja jest dostępna na żądanie dzięki jawnej usłudze pierwszoplanowej z typami mikrofonu i lokalizacji.

- Gdzie jestem?
- Restauracje / apteki / stacje paliw w pobliżu.
- Znajdź w pobliżu aptekę.
- Apteki w promieniu 5 km.
- Wydarzenia w pobliżu.
- Jak dojechać z Łodzi do Warszawy?
- Jak dojechać do Krakowa?
- Jak dojechać do Warszawy pociągiem / pieszo / rowerem?

Współrzędne mogą trafić do publicznych usług map tylko po zadaniu odpowiedniego pytania w trybie Internet. Ograniczony, pojedynczy wynik wyszukiwarki miejsc nie jest kompletną listą wszystkich obiektów. Dane mapowe © OpenStreetMap contributors (ODbL), https://www.openstreetmap.org/copyright. Wyszukiwanie Nominatim i Overpass jest na żądanie, bez ciągłego pobierania danych. Trasy samochodowe oblicza OSRM, a miejscowości Open-Meteo. Szacunki nie uwzględniają korków. Transport publiczny, pieszy i rowerowy otwierają odpowiednią trasę w Mapach; aplikacja nie generuje własnych rozkładów i turn-by-turn. Linki do map mogą zawierać współrzędne i zostawać w historii. Usuń historię w aplikacji, jeżeli nie chcesz ich zachowywać. Dla dowolnego nieobsługiwanego typu miejsca lub błędu źródła dostępny jest link do map.

## Przepisy, mecze, wydarzenia i kultura
- Przepis na naleśniki — wyszukuje źródła, odczytuje składniki, porcje i czas, gdy strona je udostępnia. Pełny sposób przygotowania jest pod linkiem do autora przepisu.
- Mecze dzisiaj, kiedy gra Widzew, mecze Premier League, NBA — dostępne terminarze i wyniki z ESPN; gdy brak danych, wyszukiwanie w źródłach. Obsługa wybranych lig, nie pełna baza wszystkich rozgrywek.
- Wydarzenia w Łodzi / wokół mnie — wyszukiwanie aktualnych zapowiedzi; jeśli użytkownik skonfigurował własny klucz Ticketmaster, używany jest także katalog wydarzeń.
- Najnowsze filmy — najnowsze daty wydania w aktualnej liście popularnych filmów Apple PL i źródła zapowiedzi; nie jest to kompletna lista premier kinowych wszystkich platform.
- Najnowsze seriale — dzisiejsze odcinki z TVmaze (PL lub, gdy brak danych, USA z oznaczeniem dostępności) i zapowiedzi.
- Nowa muzyka / albumy Metallica — daty wydań w katalogu iTunes/Apple Music, aktualny ranking i źródła premier. Ranking popularności nie jest rankingiem najnowszych wydań.
- Najnowsze gry / nadchodzące gry — katalog Steam i wyszukiwanie wiadomości.
- Informacje o kraju Japonia / kultura Japonii / tradycje Niemiec — polska Wikipedia, dane ogólne i dostępne sekcje kultury, w razie potrzeby wyszukiwanie źródeł. Zachowano dotychczasowe wyszukiwanie angielskiej Wikipedii i tłumaczenie.

Źródła są publiczne, bez płatnych kluczy (opcjonalny wcześniej dostępny Ticketmaster). Ich limity, dostępność i dokładność mogą się zmieniać. Gdy nie ma wyników, pokazujemy informację, link lub źródła zastępcze, a nie wygenerowaną odpowiedź. Brak lokalnego LLM.

## Weryfikacja
Testy procesu Java, parserów czasu i źródeł oraz danych rzeczywiście pobranych z publicznych źródeł: ESPN, Steam, iTunes, Apple, TVmaze, OSRM, Nominatim, Kwestia Smaku i Wikipedia. Testy GPS używały przykładowych, publicznych współrzędnych centrum Łodzi. Nie testowano dzwonienia, powiadomień i fizycznego GPS na prawdziwym telefonie z Androidem 16. Testy z pobranymi zewnętrznymi fixture są opcjonalne w projekcie; bez parametrów test Assistant26Test działa na danych sztucznych. Poprzednie testy logiki i mowy syntetycznej zostały uruchomione ponownie.

---

## Dokumentacja wersji wcześniejszych

# Chatek AI 2.5 — wywołanie, kalkulator i narzędzia offline

Aktualizacja: versionCode 16, identyfikator pl.chatek.ai.v17; certyfikat zgodny z 2.4. Instaluj na poprzednią wersję bez odinstalowywania. Nie trzeba ponownie pobierać zainstalowanego modelu mowy.

## Rozpoznawanie
- Rozpoznawanie wariantów Chatek/Busia (oraz pozostałych imion) także przed pytaniem. Drugi dekoder Vosk wykorzystuje słownik wybranego imienia, krótką próbkę początkowych dźwięków i confidence z pierwszego dekodera.
- Gdy imię jest rozpoznane, lecz granica lub treść pytania niepewna, aplikacja mówi „Słucham” i oczekuje na pytanie. Najpewniejszy sposób: powiedz imię, poczekaj na „Słucham”, zadaj pytanie. Zachowano suwak 5–120 s, tryb tła i wszystkie poprzednie ustawienia mikrofonu.
- W Ustawieniach → Naucz / sprawdź wymowę hasła można zatwierdzać usłyszane warianty. Nie dodaje już przypadkowo usłyszanych słów bez potwierdzenia.
- Rozpoznawanie pozostaje lokalne; dźwięk jest przechowywany krótkotrwale w pamięci, nie zapisuje się plików audio. Dekoder drugiego przebiegu może zwiększyć zużycie CPU/baterii w głośnym otoczeniu. Nazwy i mowa syntetyczna to nie gwarancja skuteczności na konkretnym mikrofonie.

## Kalkulator offline
- Liczby słowne do miliardów, odmiany polskie, liczby dziesiętne (w tym „dwa przecinek zero pięć”), spacje tysięczne, nawiasy, potęgi, pierwiastki, ułamki, kolejność działań, rabaty i zmiany procentowe. Dla prostego „100 + 20%” przyjęto konwencję zwiększenia podstawy o 20%, czyli 120.
- „Ile procent stanowi 25 z 200” → 12,5%.
- „500 zł po rabacie 15 procent” → 425 zł; oszczędzasz 75 zł.
- „Przelicz trzy kilometry na metry” → 3000 m; jednostki masy, czasu, temperatury, objętości i inne.
- Jeżeli pierwsza transkrypcja po wywołaniu imienia lub w trybie Pytanie zawiera wyraźne polecenie kalkulatora, ale niekompletne działanie, dodatkowa gramatyka liczb i operatorów może odzyskać działanie. Nigdy nie zastępuje poprawnie rozpoznanego działania. Sprawdź treść rozpoznanego pytania w historii przed użyciem wyniku w ważnych obliczeniach. Kalkulator używa arytmetyki zmiennoprzecinkowej, nie jest kalkulatorem księgowym.

## Nowe polecenia
Menu → Tematy i narzędzia → Losowanie i daty:
- „Rzuć dwiema kostkami”
- „Wylosuj liczbę od 1 do 100”
- „Ile dni do 25 grudnia 2026”
- „Ile dni między 1 grudnia 2026 a 19 grudnia 2026”
- „Jaki dzień tygodnia 25.12.2026”
- „Jaka będzie data za trzy tygodnie”

## Testy
Testy JVM oraz lokalny model Vosk z wygenerowaną mową syntetyczną (nie nagrania użytkownika). Poprzednie testy krótkich wywołań 23/23, a w nowym zbiorze 10/12 prób z imieniem przed pytaniem wykrytych (poprzednia metoda 1/12), wszystkie 9 negatywnych odrzucone. To test wykrycia imienia, nie bezbłędności transkrypcji całego pytania. Nie testowano na fizycznym telefonie z Androidem 16. Testy przykładowych stron internetowych wymagające zewnętrznych plików fixture nie były w tej aktualizacji powtórzone.

---

## Dokumentacja wersji wcześniejszych

# Chatek AI 2.4 — regulowane okno pytania

Aktualizacja: versionCode 15, identyfikator pl.chatek.ai.v17; certyfikat podpisu zgodny z 2.3. Instaluj APK na poprzednią wersję bez odinstalowywania.

## Czas oczekiwania
W aplikacji: Ustawienia → Czas na pytanie po „Słucham”. Suwak 5–120 sekund (co 5 s), domyślnie 20 sekund. Zapis działa także w trybie tła i przy zablokowanym ekranie. Po upływie ustawionego czasu bez pytania aplikacja wraca do oczekiwania na imię, jeżeli hasło jest wymagane. Wypowiedź rozpoczęta w tym oknie może zostać dokończona.
Poprzednie ustawienia imienia, modelu mowy, historii i czułości pozostają bez zmian. Czas ciszy kończącej wypowiedź i 30-sekundowe okno „więcej” to oddzielne opcje.

## Weryfikacja
611 kontroli JVM, w tym 5 nowych kontroli zakresu czasu; 23/23 przypadki poprzedniego testu na danych z mowy syntetycznej. APK skompilowany i zweryfikowany; nie testowano na fizycznym telefonie.

---

## Dokumentacja wersji wcześniejszych

# Chatek AI 2.3 — „Słucham” i poprawione wywołanie

Aktualizacja: versionCode 14, identyfikator pl.chatek.ai.v17; certyfikat podpisu zgodny z 2.2. Instaluj APK na poprzednią wersję bez odinstalowywania, żeby zachować historię, ustawienia, imię i lokalny model rozpoznawania mowy.

## Rozmowa głosowa
1. W Ustawieniach wybierz imię, np. Busia lub Chatek.
2. Uruchom Asystent albo W tle (także przy zablokowanym ekranie).
3. Powiedz samo wybrane imię, najlepiej w normalnym tempie, z krótką pauzą.
4. Asystent odtwarza głosowo „Słucham”. Mikrofon jest wstrzymany na czas komunikatu, aby nie rozpoznawał własnego głosu.
5. Po komunikacie odczekaj chwilę i zadaj pytanie. Okno na rozpoczęcie pytania trwa 20 sekund; rozpoczętą wypowiedź można dokończyć. W razie upływu czasu asystent wraca do oczekiwania na imię (w trybie z hasłem).
6. Jeśli powiesz od razu imię i pytanie, a zwykły dekoder je rozpozna, asystent odpowie bez dodatkowego „Słucham”. Krótki, wyspecjalizowany dekoder nie wykonuje zapytań z tekstu rozpoznanego w jego ograniczonym słowniku – służy wyłącznie otwieraniu okna rozmowy.
7. Po odpowiedzi nadal działa obsługa „więcej” i ustawienia z poprzednich wersji.

## Co poprawiono w wykrywaniu imion
- Dwa etapy rozpoznania krótkiego hasła: otwarta transkrypcja i dodatkowy lokalny dekoder ze słownikiem wybranego imienia, odmianami i wariantami wymowy. Jest to mechanizm rozpoznawania mowy, nie model generatywny.
- Wykryto w rzeczywistym słowniku vosk-model-small-pl-0.22, że forma Busia nie występuje jako pojedyncze słowo; Buzia, Busza oraz inne zbliżone formy są dostępne. Warianty pomagają przy mylnej transkrypcji.
- Dekoder odrzuca nierozpoznane dźwięki, długie wypowiedzi i mało wiarygodne wyniki. Tylko wybrane imię i jego warianty mogą wywołać asystenta. Nie wysyła dźwięku do internetu.
- Szybsze kończenie fragmentów z samym imieniem, także wtedy, gdy zwykły dekoder nie zwrócił słów.
- Zachowane suwaki wzmocnienia do 16× i czułości 0–100%. Zacznij od 6–10× i 95–100%, potem przetestuj. Nadmierne wzmocnienie wzmacnia również szum; może pogorszyć skuteczność.

## Weryfikacja
- 606 automatycznych kontroli Java, w tym 52 nowe kontrole mechanizmu wywołania, okna pytania i odrzucania niepewnego wyniku.
- Uruchomiono gramatyki dla wszystkich 36 imion na rzeczywistym polskim modelu Vosk; każda miała dostępne formy w słowniku i nie rozpoznała testowej ciszy.
- Test z 23 syntetycznymi polskimi wypowiedziami (Linux, eSpeak i Vosk): 9/9 prób wywołania zaakceptowanych, 14/14 niepasujących wypowiedzi odrzuconych przez reguły z aplikacji. Dane do testu zapisano w tests/fixtures/wake23-synthetic-results.json.
- To niewielka próbka syntetyczna, a nie pomiar skuteczności w rzeczywistym otoczeniu. Nie wykonano testu na fizycznym telefonie z Androidem ani nagrania rzeczywistego użytkownika. Lokalny test Linux nie weryfikuje zachowania audio, TTS i uprawnień Androida.
- APK skompilowany i zweryfikowany; podpis zgodny z 2.2. 

---

## Dokumentacja wersji wcześniejszych

# Chatek AI 2.2 — 16× i imię asystenta

Aktualizacja: versionCode 13, identyfikator pl.chatek.ai.v17; certyfikat podpisu taki sam jak w 2.1. Instaluj APK na poprzednią wersję bez odinstalowywania, aby zachować historię, model mowy i ustawienia.

## Szybka regulacja mikrofonu
Na ekranie głównym obok przycisku Historia rozmów jest przycisk **Czułość**, pokazujący bieżące maksymalne wzmocnienie. Otwórz go, ustaw suwaki, zrób test i zapisz:
- Wzmocnienie programowe 0,5–16× (wersja 2.1: maks. 6×).
- Czułość cichej mowy 0–100%, z obniżonym progiem wykrywania przy najwyższej czułości.
- Presety: Cichy głos 6× / 95%, Bardzo cicho 10× / 100%, Maksymalna 16× / 100%.
- Zostają automatyczne wzmocnienie, ogranicznik przesterowania, test mikrofonu, wybór źródła dźwięku.
- Poprzednio zapisane ustawienia nie są nadpisywane przez aktualizację. Nasłuch w tle lub tryb Asystent zostanie wznowiony po zamknięciu ustawień, jeśli aplikacja nadal jest widoczna.
- Wzmocnienie dotyczy sygnału cyfrowego, a nie fizycznej czułości mikrofonu. Duże wzmocnienie wzmacnia również szum; zacznij od 6×, potem sprawdź 10× i 16×. Wynik rozpoznawania słów zależy od mikrofonu, otoczenia i lokalnego modelu Vosk.

## Imię asystenta
Wybierz kartę **Imię asystenta** lub Ustawienia → Wybierz imię. Lista 36 gotowych propozycji obejmuje m.in. Chatek, Busia, Ania, Basia, Kasia, Ola, Zosia, Maja, Lena, Luna, Emma, Alex, Jarvis i Alexa.
- Nadal można wpisać własne imię i nauczyć wymowy.
- Aktywne jest tylko jedno wybrane imię z jego odmianami i dodatkowymi wariantami (np. Busia, Busiu, Buzia, Buziu); nie uruchamiamy wszystkich imion jednocześnie.
- Można powiedzieć lub napisać „Busiu, jaka jest pogoda?”. Wpisanie samego wybranego imienia daje krótką odpowiedź lokalną bez wyszukiwania. Głosowe wywołanie samym imieniem otwiera okno nasłuchu na pytanie. Na „jak masz na imię?” asystent podaje wybrane imię.
- W tle nadal wymagane jest wybrane hasło; dostępna jest krótka kontynuacja „więcej” po odpowiedzi.
- Nowe polecenia w czacie i w widocznym trybie głosowym: „czułość mikrofonu”, „imię asystenta”. 

## Weryfikacja
Przeprowadzono 554 automatycznych kontroli JVM (363 nowe dotyczące ustawień, próbek syntetycznych i imion, 191 dotychczasowych). Testy integracyjne starszych funkcji wymagające zewnętrznych zestawów danych pominięto. APK zbudowany, zweryfikowany; brak prób na fizycznym telefonie i nagraniach prawdziwego głosu.

---

## Dokumentacja wersji wcześniejszych

# Chatek AI 2.1 — ulepszone wykrywanie cichej mowy

Aktualizacja: versionCode 12, identyfikator pl.chatek.ai.v17, podpis zgodny z 2.0. Instaluj APK na poprzednią wersję bez odinstalowywania.

## Czułość głosu
- Ustawienia → Czułość mikrofonu: wzmocnienie programowe 0,5–6× (domyślnie 2,5×, wcześniej maks. 1,5× w ustawieniach).
- Oddzielny suwak czułości cichej mowy 0–100% (domyślnie 85%). Wyższy poziom obniża próg aktywności dźwięku przed zakończeniem wypowiedzi.
- Automatyczne wzmocnienie, adaptacyjny próg szumu oraz ograniczanie szczytów chronią sygnał przed dodatkowym przesterowaniem cyfrowym. Wszystkie próbki trafiają do lokalnego Vosk, bez bramkowania cichej mowy.
- Preset Cichy głos: 3,5× i 95%; Maksymalna: 6× i 100%. Jeśli asystent reaguje na szum, zmniejsz wzmocnienie lub czułość.
- Wybór źródła dźwięku: Rozpoznawanie mowy albo Zwykły mikrofon. Efekt zależy od telefonu i jego ustawień audio.
- Test cichej mowy mierzy sygnał przed i po wzmocnieniu przez 3 sekundy, również przed zapisaniem zmian. Nie nagrywa pliku, nie wysyła dźwięku i nie sprawdza poprawności rozpoznawania słów.
- Ustawienia działają w trybie Pytanie, Asystent, test hasła i W tle. Hasła i warianty wymowy pozostają bez zmian.
- Przeprowadzono 191 kontroli JVM, w tym 24 nowe kontrole z sygnałem syntetycznym i migracją ustawień. APK skompilowany i zweryfikowany; brak testu na fizycznym telefonie. Wzmocnienie nie zmienia fizycznej czułości mikrofonu — może też wzmacniać szum i nie gwarantuje rozpoznania szeptu.

---

## Dokumentacja dotychczasowych funkcji

# Chatek AI 2.0 — asystent głosowy w tle

## Aktualizacja
VersionCode 11, identyfikator pl.chatek.ai.v17 i certyfikat podpisu zgodny z wersją 1.9. Instaluj APK bez odinstalowywania poprzedniej wersji, aby zachować historię, ustawienia, aliasy hasła i model Vosk.

## Jak uruchomić
1. Otwórz aplikację i naciśnij **W tle** obok Pytanie oraz Asystent.
2. Jeśli pojawi się pytanie, zezwól na mikrofon i powiadomienia. Jeśli trzeba, pobierz model Vosk. Poczekaj na powiadomienie asystenta z przyciskiem Zatrzymaj.
3. Zminimalizuj aplikację lub zablokuj ekran. Powiedz skonfigurowane hasło (np. „Busia”) i pytanie. Rozpoznawanie dźwięku działa lokalnie; internet jest potrzebny do pobierania nowych informacji i tłumaczenia.
4. Po odpowiedzi nadal można powiedzieć samo „więcej” przez 30 sekund, jeśli ta opcja jest włączona. Hasło jest zawsze wymagane do nowych pytań w tle. Mikrofon jest wstrzymywany podczas wyszukiwania i odczytu.
5. Zatrzymaj asystenta przyciskiem **Zatrzymaj** w powiadomieniu, przyciskiem W tle w aplikacji albo poleceniem „Busia, zakończ rozmowę”. Nie trzeba otwierać aplikacji, aby nacisnąć przycisk w powiadomieniu.

## Właściwości
- Usługa pierwszoplanowa typu microphone (Android 8+, API target 35), nieeksportowana, uruchamiana przez świadomą akcję użytkownika w widocznym oknie. Nie uruchamia się automatycznie po restarcie telefonu ani po zabiciu procesu. Stałe powiadomienie nie wyświetla treści wypowiedzi.
- Częściowy wakelock CPU utrzymuje rozpoznawanie przy wyłączonym ekranie; zwalniany po zatrzymaniu usługi. Ciągłe użycie mikrofonu i CPU zwiększa zużycie baterii. Zatrzymanie procesu, wymuszone zatrzymanie aplikacji, odebranie uprawnienia, tryb prywatności mikrofonu, ograniczenia baterii i polityki producenta mogą zakończyć sesję. Powiadomienia muszą być dozwolone. Android nie zezwala na dowolny automatyczny start mikrofonu z tła.
- Obsługiwane są wyszukiwanie w Wikipedii PL/EN i tłumaczenia, historia, odpowiedzi z zapisanych źródeł, polecenia kontynuacji, podstawowe narzędzia (kalkulator, moneta, horoskop, ciekawostka, pogoda, wiadomości, wyspecjalizowane fakty) i skonfigurowane hasło. Rozmowy z tła są zapisywane w tym samym lokalnym archiwum. Zapytania wprowadzane tekstowo podczas pracy usługi mogą być obsługiwane przez usługę.
- Operacje wymagające interfejsu (ustawienia, odtwarzanie radia, test mikrofonu, wybrane działania na źródłach) pozostają dostępne w otwartej aplikacji; podczas takich operacji tryb tła bywa zatrzymywany, aby nie uruchamiać jednocześnie dwóch sesji mikrofonu. W ustawieniach po zakończeniu edycji wznowiony zostanie wcześniej aktywny tryb tła. Wariant jednorazowy "wyłącz mikrofon po odpowiedzi" pozostaje respektowany. Do stabilnej pracy należy używać ustawienia powrotu do nasłuchu.
- Nie rejestruje ani nie zapisuje niezwiązanych z hasłem fragmentów audio; audio analizowane przez lokalny model rozpoznawania mowy. Po rozpoznaniu polecenia zapisuje pytanie i odpowiedź; pytania internetowe wysyłane do dostawców wyszukiwania/tłumaczenia, jak w poprzednich wersjach.

## Zweryfikowane
17 nowych kontroli JVM mechanizmu bez interfejsu i 150 kontroli regresji. Wszystkie przeszły. Java 17, D8, AAPT2, analiza manifestu w zbudowanym APK, deklaracje usługi microphone i wymagane uprawnienia, podpis zgodny z 1.9, prawidłowe wyrównanie ZIP. Nie wykonano testów na fizycznym telefonie z Androidem 16, w szczególności pracy przy blokadzie ekranu, realnego nasłuchu Vosk, TTS i reakcji producenta na zarządzanie baterią.

Dokumentacja Android:
- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start

## Poprzednie wersje (informacje archiwalne)

# Chatek AI 1.9 — własne hasło wywołania i rozmowa kontekstowa

## Aktualizacja
APK posiada identyfikator pl.chatek.ai.v17 i ten sam certyfikat podpisu co 1.7 i 1.8; versionCode 10, Android 8+. Instaluj bez odinstalowywania 1.8, aby zachować historię, ustawienia i model Vosk.

## Zmiany w asystencie
- Własne hasło można zapisać w Ustawieniach. Dla nazwy „Busia” dodatkowo akceptowane są typowe zapisy „buzia”, „bu sia”, „bu zia”, „busja” i kilka przybliżonych wariantów. Dla innych haseł akceptowane są zapis podstawowy, konserwatywne warianty fonetyczne i zapisane przez użytkownika aliasy. Po zmianie hasła włączany jest przełącznik wymagania hasła (można go wyłączyć). Jeśli ciągły nasłuch działał przed otwarciem ustawień, aplikacja ponawia go po zamknięciu ustawień.
- **Naucz / sprawdź wymowę hasła**: powiedz samo hasło, a Vosk lokalnie wyświetli rozpoznany zapis i doda go do pola wariantów. Przejrzyj zapis i zapisz ustawienia. W razie potrzeby można ręcznie dodać aliasy, rozdzielając je przecinkiem. Wymaga pobranego polskiego modelu i zgody na mikrofon. Nie jest to trenowanie nowego modelu akustycznego; nie gwarantuje rozpoznawania dowolnego dźwięku lub nazwy.
- Polecenia „więcej”, „opowiedz mi coś więcej”, „rozwiń odpowiedź”, „możesz powiedzieć więcej?”, „co jeszcze”, „kontynuuj” i „więcej o [temacie]” odnoszą się do ostatniego kontekstu. Dopasowanie odbywa się przed wyszukiwaniem ogólnym, aby nie szukać samego wyrazu „więcej”. Powtórne polecenia wybierają kolejne pasujące zdania z zachowanych źródeł i starają się nie powtarzać już przedstawionych fragmentów; gdy zabraknie treści i Internet jest dostępny, mogą pobrać dodatkową treść z kilku źródeł.
- W trybie ciągłego asystenta po odpowiedzi można przez 30 sekund powiedzieć samo „więcej” lub podobne polecenie bez powtarzania imienia. Następnie przywracany jest nasłuch tylko hasła wywołania. Dowolne dźwięki i zwykłe pytania bez hasła nie mają aktywować tej kontynuacji. Mikrofon jest domyślnie zatrzymywany podczas TTS; opcjonalne przerywanie lektora nadal wymaga hasła.
- **Czytaj: „Mam więcej informacji. Powiedz więcej”** — domyślnie włączona opcja w Ustawieniach. Lektor dodaje komunikat, gdy w źródłach jest jeszcze pasująca, niepokazana treść. Nie informuje, że ma więcej danych, jeśli nie znalazł dodatkowych fragmentów. Osobno można wyłączyć 30-sekundowy tryb kontynuacji. Jeśli wybrano wyłączenie mikrofonu po odpowiedzi, trzeba go ponownie uruchomić.
- Zachowano wyszukiwanie w polskiej i angielskiej Wikipedii z tłumaczeniem, źródła, historię rozmów i wszystkie narzędzia. Dodatkowe informacje mogą wymagać internetu; regułowy wybór zdań może przeoczyć istotną treść.

## Testy
37 nowych kontroli JVM (hasło Busia, aliasy, polecenia kontekstowe, wybór nowych fragmentów i brak fałszywej obietnicy po wyczerpaniu treści); 113 kontroli regresji. Wszystkie przeszły. Kompilacja Java/D8/AAPT2, sprawdzenie sygnatury i zgodności certyfikatu z 1.8, wyrównanie ZIP i poprawność APK. Nie wykonano testów na fizycznym telefonie z Androidem ani rzeczywistej wymowy użytkownika; weryfikacja Vosk/TTS na urządzeniu jest konieczna.

## Poprzednie wersje (informacje archiwalne)

# Chatek AI 1.8 — dwujęzyczna Wikipedia i asystent głosowy

## Instalacja — aktualizacja 1.7
Ten sam identyfikator pl.chatek.ai.v17 i certyfikat podpisu co 1.7. VersionCode 9, Android 8.0+. Zainstaluj APK bez odinstalowania 1.7, aby zachować ustawienia, pobrany model mowy i archiwum rozmów. Zachowaj prywatny klucz aktualizacji z poprzedniej wersji.

## Nowości
- Ogólne zapytania wyszukują równolegle także angielską Wikipedię. Zapytanie jest tłumaczone na angielski, a wybrane fragmenty maksymalnie dwóch artykułów — na polski. Wyniki oznaczone są jako tłumaczenie automatyczne i zachowują oryginalny adres. Wpisz „Wyszukaj w angielskiej Wikipedii historię Islandii”, aby skorzystać konkretnie z EN. Jeśli tłumaczenie zawiedzie, aplikacja nie przedstawia tekstu angielskiego jako polskiej odpowiedzi.
- Tłumaczenie wykorzystuje MyMemory REST API (https://mymemory.translated.net/doc/spec.php), a zapasowo nieoficjalny publiczny endpoint Google Translate. Nie wymaga podawania klucza API, usługi mają jednak limity i mogą stać się niedostępne. By ograniczyć zużycie limitów, tłumaczone są krótsze fragmenty, nie całe artykuły. Zapytania i fragmenty trafiają do usług zewnętrznych. Opcję EN można wyłączyć w Ustawieniach.
- Przycisk Asystent: domyślnie aktywne hasło „Chatek”. Obsługiwane są „Chatek”, „Czatek”, „Hej Chatek”, „Czat ek” i niektóre inne warianty. Można wypowiedzieć hasło razem z pytaniem lub osobno, po czym jest około 12 sekund na pytanie. Rozpoznawanie Vosk pozostaje lokalne.
- Po zakończeniu pytania mikrofon jest zatrzymywany na czas odpowiedzi. Po zakończonym odczycie (także po błędzie lektora) Asystent ponownie oczekuje na hasło. Poprawiono synchronizację zatrzymywania i otwierania mikrofonu, ponowne otwieranie po chwilowym błędzie, obsługę błędu i zatrzymania lektora oraz timeout inicjalizacji TTS. Przycisk Stop kończy nasłuch. W Ustawieniach można wybrać alternatywny tryb „Wyłącz mikrofon” po odpowiedzi. Asystent działa, gdy aplikacja jest otwarta na ekranie; nie jest stałą usługą tła.
- Przykładowe polecenie „Chatek, największe i najmniejsze rzeczy” podaje rekordy kilku kategorii wraz z kryteriami. Pytania o inne kategorie typu „największe i najmniejsze zwierzęta” powodują dwa niezależne wyszukiwania. Stabilne fakty dotyczące państw, planet Układu Słonecznego, oceanów i kontynentów są dostępne także offline. Pytania o rekordy zależne od innej miary, miejsca lub momentu nie korzystają z tych wartości.
- Zachowano pozostałe funkcje 1.7: Wikipedia PL, wyszukiwanie wieloźródłowe, historia, źródła, głos, narzędzia asystenta. Odpowiedzi są dobierane regułowo, bez modelu generatywnego; nie gwarantują kompletności ani poprawności.

## Kontrola wersji 1.8
24 nowe testy JVM (hasło, tłumaczenie, parsowanie, rekordy) oraz 89 kontroli regresji (historia, odpowiedzi, parser, regex, narzędzia), wszystkie przeszły. Próbne odpowiedzi API angielskiej Wikipedii oraz MyMemory pobrane na żywo; zapasowy endpoint Google nie odpowiedział podczas próby. Kompilacja Java 17, D8, AAPT2, podpis v2/v3 oraz zgodność certyfikatu z 1.7 sprawdzone. Nie wykonano testów na fizycznym telefonie (w szczególności mikrofonu i TTS).

## Poprzednie wersje (informacje archiwalne)

# Chatek AI 1.7 — rozszerzone wyszukiwanie i archiwum

## Nowości w 1.7
- Równoległe wyszukiwanie w Wikipedii PL, Brave i DuckDuckGo, w tym alternatywne zapytanie. Do 18 wyników, bez duplikatów, do 5 stron odczytywanych równolegle. Opcjonalny Worker nadal działa. Pytania o konkretne dane encyklopedyczne zachowują wyspecjalizowany mechanizm Wikipedii.
- „Historia Polski”, „Cała historia Poznania”, „Co wydarzyło się w 966 roku?” — tryb badań historycznych, szersze streszczenie z różnych sekcji artykułu, obsługa wczesnych dat i dat p.n.e. „Więcej informacji” czyta dłuższy zapisany fragment; oryginalny artykuł można otworzyć w źródłach.
- Przycisk **Historia rozmów** przeszukuje wszystkie wiadomości zachowane od instalacji 1.7, niezależnie od rozmowy. „Szukaj w całej historii Łódź” otwiera tę samą wyszukiwarkę. Bez konieczności wpisywania polskich znaków. Starsze/nowsze wyniki, pełny tekst, źródła, kopiowanie i ponowne pytanie.
- „Nowa rozmowa” zachowuje archiwum; wyraźne „Wyczyść historię” usuwa je. Historia lokalna w SQLite nie ma sztywnego limitu 80 wiadomości (bieżący widok to ostatnie 80, ograniczenie przechowywania wynika z miejsca na telefonie). Eksport całego archiwum jako TXT. W trybie offline aplikacja próbuje odnaleźć wcześniej pobrane źródła także z archiwum.
- Bez generatywnego modelu językowego i płatnego API. Nadal nie ma gwarancji kompletności ani poprawności odpowiedzi; niektóre serwisy blokują pobieranie. Dłuższy przegląd zależy od sekcji artykułu; do 14 sekcji w jednym przeglądzie, a pełny zapis zależy od dostępnej treści. Nie jest to kompletna historia wszystkich wydarzeń na świecie.

## Instalacja
VersionCode 8, Android 8.0+, target SDK 35. **Nowy identyfikator pl.chatek.ai.v17 i nowy klucz podpisu**: poprzedni klucz nie był dostępny. APK instaluje się obok Chatek 1.6. Nie odinstalowuj starej wersji, jeśli chcesz zachować jej historię. Archiwum 1.7 zaczyna się od nowa i starych prywatnych danych nie importuje automatycznie. Jeśli korzystasz z Vosk, pobierz model na nowo. Zabezpiecz osobny plik z kluczem aktualizacji; jest prywatny, nigdy nie publikuj go wraz z APK.

## Kontrola wersji 1.7
Java 17: kompilacja wszystkich klas, D8 oraz AAPT2. Zweryfikowany podpis APK v2/v3 oraz wyrównanie ZIP; package i version sprawdzone przez AAPT2. Testy JVM: 11 nowych kontroli historii, 11 pytań, 11 parsera, 32 regex i 24 narzędzi. Dodatkowo 4 kontrole zapytań SQLite na bazie testowej (Python, nie urządzenie Android). Nie wykonano testów na fizycznym telefonie ani pełnego zestawu testów ze starymi zewnętrznymi fixture, których nie było w archiwum. Dostępność wyszukiwarek na telefonie wymaga praktycznej weryfikacji.

## Informacje o wcześniejszych wersjach (archiwalne)
Poniższe opisy instalacji i wyników testów dotyczą dawnych wersji, nie aktualnej 1.7.

# Chatek AI 1.3 — inteligentny asystent bez generatywnego modelu językowego

Aktualizacja natywnej aplikacji Android 8.0+ (Java), zainspirowana funkcjami strony https://torsteinwiking.pl/bot/. Zachowuje wyszukiwanie internetu i treści przypiętej strony, lokalne rozpoznawanie głosu Vosk, odczyt na głos oraz zakładki. Ma ten sam identyfikator i podpis testowy co 1.1.

## Poprawki w wersji 1.3

- Naprawiono błąd "Invalid value for match mode flags near index 6", zgłoszony na Androidzie. Wbudowany w Android silnik ICU nie akceptuje flagi U w wyrażeniach regularnych; wszystkie jej wystąpienia usunięto z kalkulatora oraz modułów pogody i wiadomości.
- Dopasowywanie polskich słów wykorzystuje jawne granice Unicode, dzięki czemu rozpoznaje także liczby kończące się znakami diakrytycznymi (np. pięć, sześć). Złożone liczby są przetwarzane jednym wzorcem zamiast setek operacji.
- Oddzielono błędy rachunkowe od obsługi zwykłych pytań. Błędne działanie daje czytelny komunikat, a niepowiązane zapytanie trafia do właściwego modułu lub wyszukiwarki.
- Wykonano 82 kontrole na JVM (50 dotychczasowych + 32 regresje) i dodatkowo 35 kontroli w systemowym silniku ICU 76. Odtworzono błąd pierwotnego wzorca w ICU, a poprawione wzorce przeszły kontrolę. To nie jest test na fizycznym telefonie z Androidem.
- APK pozostaje zgodny z podpisem wcześniejszych wersji. Instaluj aktualizację bez odinstalowywania, aby zachować ustawienia i model mowy.

## Funkcje wprowadzone w wersji 1.2

- Wiadomości: Google News RSS oraz opcjonalnie Polsat News RSS. Powiedz „Wiadomości z Polski”, „Wiadomości ze świata”, „Najnowsze o Ukrainie”, „dalej” albo „więcej o drugiej”. Aplikacja pokazuje nagłówki, wydawców, daty i źródła, nie fabrykuje artykułów. W kolejnej odpowiedzi próbuje odczytać wybrane źródło lub znaleźć artykuł po tytule. Jeśli Polsat nie ma pasujących nagłówków, korzysta z Google News. Nie weryfikuje prawdziwości wiadomości.
- Pogoda: Open-Meteo — bieżące warunki, temperatura odczuwalna, wiatr, wilgotność i prognoza na trzy dni. Powiedz „Pogoda w Warszawie”, „Pogoda jutro w Łodzi”, „pogoda na jutro”. Domyślna miejscowość to Łódź (zmień w ustawieniach). Dane nie są pobierane z GPS.
- Kalkulator i przelicznik: działają offline. Obsługują nawiasy, podstawowe działania, potęgi, procenty, część polskich liczb słownie oraz osiem grup jednostek. Przykładowe pytania „ile to dwa plus trzy”, „20% z 150”, „przelicz 3 km na m”. Rozpoznawanie nazw jednostek wymaga skrótów z listy albo użycia osobnego formularza.
- Wydarzenia: wpisz „Koncerty w Łodzi”. Bez własnego klucza Ticketmaster Chatek wyszukuje związane z miejscem nagłówki wiadomości. W ustawieniach możesz podać swój Consumer Key; aplikacja korzysta z Discovery API i pokaże daty, miejsca, ceny (jeśli źródło je udostępnia) i linki. Nie kupuje biletów.
- Radio: Polskie Radio Jedynka, Trójka i własny adres HTTPS strumienia audio. Dostępność zależy od nadawcy i obsługi formatu w Androidzie. Radio działa w otwartej aplikacji; zatrzymuje się przed rozpoznawaniem mowy i przy wyjściu.
- Ciekawostki: kilka wbudowanych informacji oraz czas/data telefonu.
- Ustawienia głosu i rozmowa na żywo: własne hasło wywołania, wybór zainstalowanego polskiego głosu lokalnego, tempo 0,6–1,6×, odczyt odpowiedzi również po wpisaniu pytania, regulowana cisza (wymusza zakończenie częściowej wypowiedzi; Vosk może zakończyć wcześniej), regulowana czułość jako wzmocnienie sygnału, opcja niewygaszania ekranu, test mikrofonu. Opcjonalne przerywanie odczytu hasłem, zalecane słuchawki; domyślnie wyłączone, aby nie reagować na własny głos.
- Diagnostyka: stan sieci, modelu i mikrofonu, test kalkulatora, kopiowalny raport oraz test połączeń dostawców.
- Opcjonalny Worker: wyłączony domyślnie. Podaj własny publiczny HTTPS endpoint i opcjonalny Bearer token. Aplikacja wysyła POST JSON z polami query, q, max_results i oczekuje obiektu JSON z results albo items, zawierającego title, url lub link oraz content lub snippet. Nie zakłada kompatybilności z dowolnym istniejącym Workerem; przy braku wyników wraca do dotychczasowej wyszukiwarki Brave/DuckDuckGo/Wikipedia. Nie wysyła tokenu do innych serwisów. Nie podawaj kluczy w cudzym, niezaufanym endpointcie.
- Nowa rozmowa, tematy i narzędzia dostępne z menu i paska skrótów. Nowa rozmowa czyści bieżącą historię po potwierdzeniu, pozostawiając zakładki.
- Kamera i gesty: osobny moduł WWW otwiera istniejący bot użytkownika na torsteinwiking.pl/bot/ wewnątrz aplikacji. Zezwolenia na kamerę lub mikrofon są proszone oddzielnie i ograniczone do tego pochodzenia HTTPS. Moduł nie steruje natywnym czatem, nie jest natywną implementacją rozpoznawania gestów ani mimiki. W razie braku wsparcia WebView użyj przycisku „Otwórz w przeglądarce”. Funkcjonalność i prywatność modułu zależą od kodu oraz zewnętrznych usług samej witryny. Chatek nie przesyła natywnych nagrań do tej strony.

## Używanie

1. Zainstaluj APK jako aktualizację bez odinstalowywania 1.1; Android może prosić o zgodę na instalację spoza sklepu.
2. Ustaw tryb Internet lub Offline. Tryb Offline nie pobiera nowych wiadomości, pogody, wydarzeń ani radia, ale przeszukuje zapisane treści i liczy.
3. Naciśnij Pytanie lub Rozmowa na żywo. Jeżeli nie ma modelu Vosk, aplikacja poprosi o pobranie ok. 50 MB. Rozpoznawanie działa lokalnie przy otwartej aplikacji. Jeśli nie ma polskiego głosu offline, zainstaluj go w ustawieniach Androida.
4. Ustaw stronę internetową, aby pytać o jej treść. Chatek pobiera publiczny HTML oraz do trzech pasujących podstron tej domeny. Funkcje takie jak pogoda czy kalkulator rozpoznaje jako osobne polecenia. Usuń przypiętą witrynę przez ×.
5. Odpowiedzi oparte na fragmentach stron są dobierane regułowo według słów pytania, nie są swobodnymi odpowiedziami AI. Aplikacja potrafi przeoczyć istotną treść i nie potrafi rzetelnie zweryfikować informacji. Zawsze sprawdź źródło.

## Prywatność i ograniczenia

- Internet wymagany jest do nowych danych. Rozpoznany tekst ogólnego zapytania trafia do publicznych wyszukiwarek lub do wybranego Workera, a zapytania informacyjne do odpowiednich dostawców. Dźwięk natywnego mikrofonu jest przetwarzany lokalnie. Zakładki, historia i podane klucze przechowywane są prywatnie w danych aplikacji; nie są synchronizowane.
- Nie wykonuje JavaScript w natywnym czytniku stron; materiały za logowaniem, paywallem lub zabezpieczeniami mogą być niedostępne. Nie omija ograniczeń wyszukiwarek. Moduł WWW jest odrębną świadomie otwieraną sesją witryny.
- Brak płatnego API i generatywnego modelu językowego w podstawowym trybie. Opcjonalne usługi mają własne zasady, dostępność, limity i cenniki.
- Mikrofon, głos, odtwarzanie radia i moduł kamery/gestów wymagają testu na fizycznym telefonie. Nie testowano prawdziwego klucza Ticketmaster ani własnego Workera; przetestowano ich formaty odpowiedzi na fixture JSON.

## Budowanie i testy

Android Studio: Java 17, AGP 8.7.3, Gradle 8.9, Android SDK 35. Uruchom gradlew.bat assembleDebug albo ./gradlew assembleDebug. Biblioteki: jsoup 1.18.3, Vosk 0.3.75, JNA 5.18.1.

Przeprowadzono 82 kontrole na JVM: 12 parserów podstawowych, 11 dopasowań pytań i treści, 27 narzędzi i 32 kontrole regresji oraz dodatkowe 35 testów ICU. Wykorzystano również rzeczywiste pobrane XML RSS Google News i Polsat News oraz JSON Open-Meteo; użyto przykładowego JSON dla Ticketmaster i Workera. Kompilację APK i zgodność podpisu zweryfikowano. Nie wykonano testów na fizycznym urządzeniu.

## 1.4 — krótkie odpowiedzi i tryb asystenta
- Każde pytanie wyszukiwawcze otrzymuje domyślnie jedno pasujące zdanie, bez nagłówków typu „Fragmenty pasujące do pytania”. Źródła pozostają dostępne pod przyciskiem; „Więcej” pokazuje dodatkowe pasujące informacje lub opisy miejsc.
- „Co warto zobaczyć w Łodzi?” — siedem nazw atrakcji z oficjalnego portalu https://lodz.travel/turystyka/co-zobaczyc/, dostępnych offline. Dla pozostałych miast aplikacja korzysta z Wikipodróży, o ile istnieje czytelna lista atrakcji.
- „Więcej”, „więcej o drugiej”, „więcej o Manufakturze” — kontekst ostatniej odpowiedzi; przycisk Więcej działa przy konkretnym dymku.
- „Mam na imię Tomek”, „mieszkam w Łodzi”, „zanotuj…”, „notatki”, „dodaj mleko do listy zakupów”, „lista zakupów”, „dodaj zadanie…”, „zadania”. Pozycje można usunąć numerem, np. „usuń zakup 1”, „usuń notatkę 2”, „odhacz zadanie 1”. Dane w ustawieniach lokalnych.
- Zachowano wszystkie pozostałe funkcje, w tym wyszukiwanie i przypinanie witryn, nasłuch, odczyt, obliczenia oraz opcjonalne integracje.
- Odpowiedzi dobierane są algorytmicznie; nie jest to model generatywny. Możliwe są niedopasowane lub niepełne wyniki. Bieżące informacje zależą od dostępności publicznych usług.
- Wariant 1.4 ma identyfikator pl.chatek.ai.v14. Instaluje się obok starszej wersji (podpis nowym kluczem deweloperskim), więc nie usuwa jej historii ani uprawnień, ale też ich automatycznie nie przenosi. Pobierz model Vosk w nowej aplikacji, jeśli potrzebujesz nasłuchu.

## 1.5 — Wikipedia i ludzki lektor
- Bez klucza API i bez LLM. Dla pytań encyklopedycznych aplikacja wyszukuje pasujący artykuł w Wikipedii PL i odczytuje jego tabelę (ludność wraz z datą w źródle, powierzchnia, gęstość, stolica, język urzędowy, waluta) lub rozdział Historia. Nie wszystkie artykuły mają te pola; wówczas działa wyszukiwanie zapasowe.
- Przykłady: „Historia Poznania”, „Ile mieszkańców ma Polska?”, „A powierzchnia?”, „Ile ludzi mieszka w Niemczech?”, „Stolica Japonii”, „Opowiedz o Łodzi”, „Polska ludność i powierzchnia”.
- „Więcej” pokazuje więcej treści z zachowanego źródła, „przeczytaj zapisaną treść” pozwala przeczytać dłuższy pobrany fragment. Źródła są rozwijane niezależnie.
- Lektor usuwa oznaczenia przypisów, linki, zbędne znaki i znaczniki; zamienia km², procenty oraz podstawowe jednostki na słowa. Dłuższy tekst dzieli na części.
- Dane Wikipedii nie są zawsze aktualne, dlatego przy ludności pokazywana jest dostępna data. Źródło znajduje się pod odpowiedzią. W trybie offline działają wcześniejsze zapisane dane i funkcje lokalne.
- Używa identycznego applicationId (pl.chatek.ai.v14) i klucza jak wersja 1.4, dzięki czemu instalacja APK 1.5 jest aktualizacją, a nie osobną kopią.

## 1.6 — horoskopy, moneta i ciekawostka dnia
- Horoskop dnia: wybór wszystkich 12 znaków z menu, pojedynczy znak głosowo/tekstowo (np. „horoskop dla Barana”). Autorskie treści rozrywkowe generowane lokalnie na podstawie daty i znaku. Działają offline, nie stanowią realnych prognoz ani danych pobranych z horoskopowego serwisu.
- „Rzuć monetą”, „orzeł czy reszka”, „rzuć monetą pięć razy”: niezależne losowania 1–20 razy, bez internetu.
- „Ciekawostka dnia”: pobieranie z rubryki „Czy wiesz?” polskiej Wikipedii lub, gdy potrzebne, losowanie nowego hasła. Pierwsze zapytanie danego dnia pobiera wynik online i zapisuje go w telefonie wraz ze źródłami; ponowne zapytania tego dnia pokazują tę samą ciekawostkę. Zapamiętuje poprzednie tematy, żeby unikać powtórek (do 400 dni). Bez internetu pokazuje ostatni zapisany wynik z jego datą, zamiast wymyślać nowy. Nie wykonuje pobrania automatycznie w tle.
- Przyciski nowych narzędzi znajdują się na górnym pasku i w menu Tematy i narzędzia. Poprzednie funkcje wyszukiwania, pamięci i syntezy mowy pozostają.
- APK używa tego samego identyfikatora oraz podpisu, co wersje 1.4 i 1.5.
