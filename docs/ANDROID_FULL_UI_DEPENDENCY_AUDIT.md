# DJ-KATALOG Android — FULL UI / wymagania przed publikacją

Status: **PRECHECK, NIE WDRAŻAĆ nowego APK**. Baza źródeł: `release/android-v410-unified-app`, archiwum FULL MEGA 42, wcześniejsze raporty wdrożeniowe.

## Ustalenia i przyczyny

1. APK 4.1.0 ładuje `/app-djkatalog/android_v410.php`; ten plik włącza `ios_safari_v111.php` i nadpisuje jego nawigację CSS/JS. Powstały konkurencyjne historie Android WebView i `routeStack`.
2. Logowanie WWW POST `/djkatalog/index.php?a=login` używa CSRF, rate-limit i `djsec04_auth`, a po poprawnym logowaniu przekierowuje do `index.php?a=panel`. Nie można globalnie zmieniać WWW/iPhone.
3. `dk_session()` ustawia `DJKATALOGSID` dla `/djkatalog/`; `dk_user()` weryfikuje `auth_version`. `api.php?mode=me` i `api_v301.php?mode=dashboard` różnią się wymaganiami (zatwierdzony DJ, zweryfikowany e-mail). Czat może trwać w osobnej sesji po wylogowaniu panelu. Brak dowodu, że Android Wstecz usuwa serwerową sesję; trzeba to rozstrzygnąć testem.
4. Slider `slider_v310.php` udostępnia portalowy banner, administracyjne bannery i aktywne opłacone BANNER; przy błędzie API nie wolno maskować ich atrapą.
5. Aktualne formularze zapisu profilu, galerii R2, kalendarza, zapytań, cenników, ofert i historii PRO/META działają w backendzie WWW. Nowy interfejs potrzebuje w pełni autoryzowanych, zweryfikowanych kontraktów CRUD dla każdego formularza.

## Hierarchia dostępu

| Stan | Front | Panel DJ | Edycja | Czat | PRO/META |
|---|---|---|---|---|---|
| Gość | Tak | Wymagane logowanie | Nie | Wymagane uprawnienia | Wymagane logowanie |
| DJ niezatwierdzony / bez weryfikacji e-mail | Tak | Komunikat zgodny z backendem | Tylko to, na co pozwala WWW | Backend decyduje | Backend decyduje |
| DJ zatwierdzony i zalogowany | Tak | Jedno wspólne zaplecze | Własne dane | Według uprawnień | Tak |
| Tylko sesja czatu | Tak | Login | Nie | Zależnie od preferencji | Nie |
| ADMIN | Publiczny front | Brak automatycznych uprawnień DJ | Wyłącznie uprawnienia backendu | Według backendu | Według backendu |

## Cel Android

Jeden interfejs granat/turkus według zaakceptowanego wzoru Vinted. Nawigacja **Start · Szukaj · Dodaj · Czat · Panel DJ**, cofanie rzeczywiście do poprzedniego ekranu bez ponownej autentykacji. Panel DJ to **to samo zaplecze funkcjonalne co WWW**, nie drugi system kont. Po zalogowaniu ekran Panel DJ, nigdy nagłówek portalu WWW. Promocje PRO/META łatwo dostępne z panelu. Realne dane i media R2.

## Nie dotykać

Paynow/BLIK, signed webhook, potwierdzenie API, `continueUrl`, Deep Link, podpis APK V3, SQL, salda, przedłużanie META, iPhone i WWW. Nie aktywować usług na podstawie `paymentStatus` w URL.

## Blokujące testy

- Logowanie → Panel DJ → zapytania → terminarz → Wstecz → aktywna pełna sesja.
- Gość, DJ oczekujący, DJ zatwierdzony, wylogowany DJ z aktywną tylko sesją czatu, ADMIN.
- Tworzenie/edycja/archiwizacja zapytań, terminów, kalendarza, galerii R2, cennika, ustawień — właściwe CSRF/ownership.
- Slider: banner portalowy, ADMIN i opłacony BANNER; prawidłowy link i statystyki.
- Zakup i przedłużenie PRO/META; powtórzone webhooki nie przedłużają drugi raz.
- Chrome Custom Tabs, BLIK TEST, automatyczny powrót do APK i zachowana sesja, brak regresji WWW/iPhone.
- Testy na fizycznym Androidzie i odczyt aktualnych hashy produkcyjnych **przed** wydaniem instalatora.

## Sekrety i repozytorium

GitHub jest publiczne. Nie commitować keystore, .p12/.jks, haseł, tokenów Paynow/SMTP/R2, credentials, produkcyjnych danych klientów, ani APK podpisanego prywatnym kluczem. Używać odrębnego podpisywania poza repo. Narzędzie audytowe tylko odczytuje hashe/markery, nie odczytuje ani nie wypisuje danych klientów.

**Warunek:** aktualne źródła Hostido muszą być uzgodnione z repozytorium. Samo archiwum FULL MEGA 42 nie jest dowodem aktualnej wersji produkcyjnej. Do tego czasu instalacja FULL UI jest zablokowana.
