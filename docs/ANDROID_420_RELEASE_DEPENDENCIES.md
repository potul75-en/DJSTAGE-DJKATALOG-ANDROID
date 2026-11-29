# DJ-KATALOG Android 4.2.0 — ONE DJ PANEL

**Status:** pakiet źródłowy gotowy do kontrolowanej instalacji, **NIEODEBRANY funkcjonalnie**. Bazowy APK: 4.1.0, nowa wersja: 4.2.0, versionCode 440.

## Zakres i założenia

- Jeden portalowy backend / jedna sesja DJKATALOGSID i istniejące uprawnienia `dk_user`, `api_v301`.
- Niezależna powłoka Androida `/djkatalog/app/android_v420.php`, bez `ios_safari_v111.php` i bez `android_v410.php`.
- Zakładki Start / Szukaj / Dodaj / Czat / Panel DJ. Jedna historia WebView/History API z Wstecz.
- Powłoka korzysta z aktualnych `api.php`, `api_v301.php`, `chat_v302.php`, `slider_v310.php`, `dj_fullui402_api.php`; bez kopii tabel i nowych kont.
- Login wysyła ten sam formularz POST `/djkatalog/index.php?a=login`, z oryginalnym tokenem CSRF; przy wyświetleniu panelu WWW APK kieruje do pojedynczego pulpitu Androida.
- Interfejs ma czytelną drogę do PRO/META i rzeczywistego slidera, bez sztucznych banerów.
- Formularze edycji, zapytań i galerii R2 korzystają z *oryginalnych operacji i uprawnień serwera*, z dopasowanym CSS ładowanym jako same-origin stylesheet (bez naruszenia CSP). Te formularze nie są jeszcze samodzielnymi ekranami CRUD; nie deklarować ukończonej przebudowy 100%.
- Zmiany wyłącznie Android. Nie modyfikować WWW, Safari iPhone, Paynow/BLIK, signed webhook, continueUrl, SQL, prowizji, sald, naliczania PRO/META.

## Kontrole przed instalacją

Instalator ma sprawdzać 16 SHA-256 obecnych zależności z odczytu produkcji 2026-11-29, aktualny APK SHA-256 4.1.0 `bf47002eba05662bea649b9cc61d05407b30899bd6d0ec7bc0ccead2188e84e6` oraz podpis nowego Androida 4.2.0. Jeśli dowolna zależność się zmieni — STOP (bez nadpisania).

Nowe podpisane APK 4.2.0: `d431f983722ecb7a3f71bea924bbd2152057784251b110f4585b6a1e92eb648a`.

**Źródła w repo:** `app/src/main/java/pl/djstage/djkatalog/MainActivity.java`, `server/djkatalog/app/android_v420.php`, `android_v420.js`, `android_v420.css`, `android_v420_legacy.css`, `android_v420_state.php`.

**Prywatne:** nie dodawać do GitHub żadnych kluczy .p12/.jks, haseł keystore, tokenów Paynow/SMTP/R2, podpisanego APK ani pliku instalatora z lokalnym hasłem. Podpisywanie i instalator dystrybuowane poza publicznym repozytorium.

## Kontrole już wykonane

- GitHub Actions: kompilacja Android SUCCESS.
- Oryginalny certyfikat v3: podpis APK v2 cryptographic VERIFIED.
- PHP lint: PASS; JS `node --check`: PASS.
- Integralność ZIP: PASS.
- Próba testu przeglądarkowego lokalnie: zablokowana przez politykę środowiska, **NIE zaliczona**.
- E2E na fizycznym Androidzie, logowanie do Hostido, zakup BLIK TEST, powrót po Paynow i wszystkie zapisy formularzy: **NIE WYKONANO**.

## Obowiązkowe testy odbiorowe

1. Gość → Start, slider realne R2, wyszukiwanie, profile.
2. Panel DJ jako gość → login → dashboard, bez górnego menu WWW.
3. Status APPROVED/VERIFIED, PENDING, BLOCKED, expired session, chat-only session.
4. Dashboard → zapytania → terminarz → Wstecz → sesja nadal aktywna.
5. Profil, edycja, galeria R2, cennik, rezerwacje: aktualne formularze i CSRF, własne uprawnienia, prawidłowy zapis.
6. Czat prywatny i ogólny, niezależna sesja po wylogowaniu zgodnie z ustawieniem.
7. PRO/META: zakup, przedłużanie, historia, bez blokady PREPARED/REGISTERED, bez podwójnego naliczania.
8. BLIK TEST z kodem 111111, Paynow Chrome Custom Tabs, automatyczny powrót do APK, brak utraty DJ session.
9. WWW oraz iPhone: regresja brak zmian, kontrola tych samych endpointów.
10. Rollback i kontrola SHA-256 po przywróceniu.

**Instalacja:** prywatny plik FTP+WWW dostarczony osobno. Hasło instalatora nie jest publikowane w GitHub. Jeżeli preflight nie pokazuje READY, NIE instalować.
