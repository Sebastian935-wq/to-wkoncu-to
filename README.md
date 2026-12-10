# NovaRynek 1.4.0 — Fabric 1.21.4 / Java 21

Lokalna symulacja, niezależna od EasyCzek i /ah. Zawiera 2800 przykładowych ofert (100 stron po 28). Migracja zastępuje stary katalog przykładowy, tworzy kopię fakerynek-before-v4.json i zachowuje dotychczasowe saldo i własne wpisy (netherytowe są ukrywane). Nowy katalog to inspirowane serwerem lokalne modele, nie autentyczne przedmioty. Zakup nie wysyła komunikatu na czat. Liczba stron może być inna po migracji, filtrach lub błędnych ofertach.

- /fr i /rynek: rynek DEMO z przyciemnionym tłem i nowym układem lore.
- Czerwony/jasnozielony barwnik: poprzednia/następna strona; Shift+LPM: pierwsza/ostatnia.
- H: portfel, dodawanie środków, wydatki; /novaportfel działa awaryjnie.
- H → FAKE SCOREBOARD: ON/OFF. ON podmienia wyłącznie renderowaną kwotę przy „Stan konta:” na saldo lokalne; OFF przywraca oryginalny widok. Domyślnie OFF, ustawienie zapisuje się w config/novarynek-wallet.json. Brak pasującego wiersza = brak zmian. Nie zmienia danych serwera.
- /ah i EasyCzek: bez zmian.

Rozpakuj ZIP, prześlij cały folder src, pliki Gradle i .github/workflows/main.yml na GitHub. Actions → Build NovaRynek → najnowszy run → Artifacts → NovaRynek. Rozpakuj artefakt i wgraj wewnętrzny NovaRynek-1.4.0.jar do mods (usuń poprzedni JAR, zachowaj config). Wymaga Fabric API 1.21.4. Nie wykonano pełnej kompilacji ani testu w grze.

## Synchronizacja ofert /ah
H → Synchronizacja ON. Otwórz /ah i przeglądaj strony normalnie; mod zapisuje stabilne, już odebrane sloty (około pół sekundy) bez wysyłania komend ani kliknięć. /fr pokazuje zapisany katalog zamiast demonstracyjnego; OFF przywraca katalog demonstracyjny. Brak danych oznacza fallback do katalogu przykładowego. Cache config/novarynek-sync.json zachowuje ostatni odczyt do 500 stron, nie gwarantuje aktualności ani identycznej numeracji przy brakujących ofertach. Obsługiwany jest tytuł Rynek (X/Y), 6 rzędów, 28 slotów ofert, lore Wystawił/Sprzedawca i Koszt/Cena z całkowitą ceną. Pełne komponenty zachowuje ItemStack.CODEC; modele zależą od aktywnej paczki zasobów. Nie skanuje stron samodzielnie, nie kupuje na serwerze.
