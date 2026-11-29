# DJ-KATALOG Android 4.2.1 — ETAP 1, zbiorczy FIX

Baza: Android 4.2.0 — ONE DJ PANEL, oryginalny certyfikat V3. Kod w tej gałęzi nie zawiera kluczy, haseł ani podpisanego APK.

## Zmiany w zakresie APK
- Samodzielny Android UI — jeden DJ panel, sesja DJKATALOGSID tylko na /djkatalog/, prawdziwe uprawnienia backendu.
- Dolne Dodaj dostępne wyłącznie po potwierdzonym logowaniu; ikona Czat zamiast telefonu.
- Zapytania i booking: first-party android_v421_lists.php, tylko własne rekordy, bez zmiany sesji przy błędzie.
- Kalendarz — gest poziomy, małe przyciski, osobna prywatna notatka (PRIVATE/public_event=0), kontrola CSRF.
- Katalog: nazwa DJ-a, miasto i województwo (w tym lubuskie), grafika zastępcza zamiast pustego obrazu.
- Panel: przycisk Wyloguj (oryginalny backend POST i CSRF), odświeżenie potwierdzenia stanu konta.
- Czat: wyszukiwarka, odświeżanie co 15 s podczas przebywania na ekranie czatu.
- Promocje: lista usług z istniejącej tabeli (tylko własne zamówienia), bezpieczny pojedynczy przycisk „Sprawdź potwierdzenie Paynow”.

## Ochrona płatności
Nowy endpoint android_v421_payments.php NIE zmienia statusu samodzielnie i NIE tworzy płatności. Wywołuje wyłącznie istniejące dk4_verify() dla uwierzytelnionego właściciela zamówienia, z CSRF dla POST. Funkcja serwerowa wymaga niezależnego potwierdzenia API i podpisanego webhooka; bez podpisanego webhooka nie aktywuje. Powtórne odpytywanie nie wydłuża drugi raz ACTIVE.

## Chronione pliki i moduły
promotions.php, promotions_lib.php, meta_service_lib.php, core.php, index.php, agenda.php, agenda_lib.php, api.php, api_v301.php, chat_v302.php, slider_v310.php, istniejący Paynow, WWW/iPhone, SQL, prowizje, R2, klucze API, instalator certyfikatu — bez zmian.

## Niezakończone funkcje / jawne ograniczenia
- Pełny edytor CMS/galerii/cennika i formularze zakupu PRO/META nadal korzystają z istniejących ekranów zaplecza (z dostosowanym CSS). Nie uznawać za 100% natywnego UX.
- Zmiana adresu e-mail/loginu nie jest ukończona i nie jest zastąpiona atrapą.
- Stare zamówienia REGISTERED bez podpisanego webhooka nie będą aktywowane, nawet jeśli operator pokazuje CONFIRMED. Najpierw osobny audyt webhooka.
- Wykonane: build CI, oryginalny podpis v2, PHP lint, JS syntax, integralność ZIP.
- Niewykonane: E2E na telefonie, płatność BLIK TEST na produkcji, test wszystkich formularzy i CRUD na rzeczywistych kontach.

## Instalacja i odbiór
Prywatna paczka FTP + WWW instalatora jest dostarczana **poza publicznym GitHub**. Instalator blokuje instalację, jeśli bieżące SHA-256 istotnych produkcyjnych plików nie odpowiadają wynikowi audytu. Wymaga ADMIN, HTTPS, CSRF, hasła instalatora. Backup i rollback 4.2.0.

Nie umieszczać w repo .p12, .jks, podpisanych APK, haseł, tokenów operatora, SMTP, R2 czy danych użytkowników.
