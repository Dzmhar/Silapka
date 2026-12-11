# SIŁAPKA

**Aplikacja do monitorowania treningów siłowych — projekt studencki**

Siłapka to aplikacja mobilna zaprojektowana z myślą o wygodnym planowaniu i monitorowaniu treningów na siłowni.

Umożliwia zapisywanie wykonanych ćwiczeń, śledzenie postępów siłowych, kontrolowanie pomiarów ciała oraz analizowanie historii aktywności.

Projekt stawia na **minimalistyczny interfejs, intuicyjną obsługę i przejrzystą prezentację danych**.

---

## Podgląd aplikacji

<img width="732" alt="Siłapka — Onboarding i ekran główny" src="https://github.com/user-attachments/assets/af3e57e5-c23d-4a14-9385-2f716156d8d0" />

<img width="703" alt="Siłapka — Historia treningów i profil" src="https://github.com/user-attachments/assets/99f3d5ec-1495-4861-afbe-f8b4dfb40340" />

<img width="681" alt="Siłapka — Kalendarz i aktywny trening" src="https://github.com/user-attachments/assets/6ccd15c3-1edd-44da-bf1f-af33fa603a60" />

---

## Funkcjonalności

- **Rejestrowanie treningów** — zapisywanie ćwiczeń, serii, powtórzeń i obciążenia.
- **Aktywny trening** — monitorowanie aktualnej sesji i oznaczanie ukończonych serii.
- **Historia treningów** — przegląd wykonanych treningów oraz ich statystyk.
- **Kalendarz aktywności** — wizualizacja regularności i częstotliwości treningów.
- **Monitorowanie postępów** — śledzenie masy ciała, objętości treningowej i osiągnięć.
- **Rekordy osobiste** — zapisywanie najlepszych wyników w poszczególnych ćwiczeniach.
- **Profil użytkownika** — statystyki, serie kolejnych dni treningowych i podstawowe informacje o użytkowniku.

## Interfejs użytkownika

Aplikacja wykorzystuje minimalistyczny, monochromatyczny system wizualny, którego głównym założeniem jest czytelność i wygoda użytkowania.

- Ciemny motyw z kontrastowymi elementami.
- Przejrzysta typografia i spójne odstępy.
- Karty prezentujące statystyki i podsumowania treningów.
- Układ zaprojektowany z myślą o urządzeniach mobilnych.
- Intuicyjna nawigacja pomiędzy głównymi widokami.

## Ekrany aplikacji

| Ekran | Opis |
|---|---|
| Onboarding | Konfiguracja profilu i wprowadzenie podstawowych pomiarów |
| Ekran główny | Podsumowanie aktywności, postępów i statystyk tygodniowych |
| Historia | Lista poprzednich treningów i ich szczegółów |
| Profil | Rekordy osobiste, statystyki i ustawienia konta |
| Kalendarz | Historia aktywności w układzie kalendarza |
| Aktywny trening | Rejestrowanie ćwiczeń, serii, powtórzeń i obciążeń |

---

## Jak uruchomić

### 1. Backend (Ktor + SQLite)
```bash
cd backend
./gradlew run          # Windows: gradlew.bat run
```
Serwer wstaje na porcie **8080** na wszystkich interfejsach. Baza to plik `backend/silapka.db` (albo ścieżka ze zmiennej `SILAPKA_DB`).

> **Nowa baza:** schemat jest zgodny z dokumentem `Silapka_Model_Danych_Aktualny.docx`. Jeżeli serwer znajdzie stary plik `silapka.db` (stary model z tabelą `users`), sam go usunie i założy bazę od nowa. **Stare konta testowe znikają – załóż konto jeszcze raz w aplikacji.**

### 2. Aplikacja (Android Studio)
Jedyna linijka do zmiany to adres serwera w `app/src/main/java/com/example/silapka/siec/Konfiguracja.kt`:
```kotlin
const val ADRES_SERWERA = "http://192.168.0.155:8080"
```
- telefon: IP laptopa z backendem w tej samej sieci Wi-Fi (`ipconfig` → IPv4),
- emulator: `http://10.0.2.2:8080`.

### 3. Test API
Przy działającym backendzie (na świeżej bazie): `python3 backend/testy/test_api.py <ścieżka do pliku bazy>` – sprawdza rejestrację, klucze obce, CHECK-i, start treningu z planu, statystyki itd.

## Model danych w kodzie

Schemat SQL: `backend/src/main/resources/schemat.sql` (CREATE TABLE 1:1 z dokumentem), tabele Exposed: `Tabele.kt`. Klucze obce są włączone (`PRAGMA foreign_keys = ON`) na każdym połączeniu (`BazaDanych.kt`).

| Dokument | Tabela w bazie | Klucze obce (ON DELETE) |
|---|---|---|
| 3.1 Użytkownik | `uzytkownik` | – |
| 3.2 Pomiar masy ciała | `pomiar_masy_ciala` | `id_uzytkownika` → uzytkownik (CASCADE) |
| 3.3 Ćwiczenie | `cwiczenie` | `id_autora` → uzytkownik, NULL = wbudowane (CASCADE) |
| 3.4 Plan treningowy | `plan_treningowy` | `id_uzytkownika` → uzytkownik (CASCADE) |
| 3.5 Element planu | `element_planu` | `id_planu` → plan (CASCADE), `id_cwiczenia` → cwiczenie (blokada) |
| 3.7 Trening | `trening` | `id_uzytkownika` → uzytkownik (CASCADE), `id_planu` → plan (SET NULL) |
| 3.8 Ćwiczenie w treningu | `cwiczenie_w_treningu` | `id_treningu` → trening (CASCADE), `id_cwiczenia` → cwiczenie (blokada) |
| 3.9 Seria treningowa | `seria_treningowa` | `id_cwiczenia_w_treningu` → cwiczenie_w_treningu (CASCADE) |
| *(techniczna, poza modelem)* | `tokeny` | token logowania → uzytkownik (CASCADE) |

Reguły z rozdziału 5 (rejestracja z pierwszym pomiarem, widoczność ćwiczeń, jeden aktywny trening, start z planu kopiujący ćwiczenia i niepotwierdzone serie, zatwierdzanie serii, kardio z dystansem) są w repozytoriach (`UzytkownikRepo`, `CwiczenieRepo`, `PlanRepo`, `TreningRepo`) i dodatkowo jako CHECK/UNIQUE w bazie. Statystyki z rozdziału 6 liczy `Statystyki.kt` (endpoint `GET /api/statystyki`). Hasła: PBKDF2-HMAC-SHA256 z solą (`Hasla.kt`).

### Struktura aplikacji (MVVM)
- `siec/` – `Konfiguracja.kt` (adres serwera), `KlientApi.kt`, `ModeleApi.kt`
- `SesjaViewModel.kt` – token zalogowanego użytkownika (przeżywa obrót ekranu)
- `ekrany/logowanie/` – `EkranLogowania.kt` + `LogowanieViewModel.kt`
- `ekrany/glowny/` – `EkranGlowny.kt` + `EkranGlownyViewModel.kt`
- `motyw/MotywAplikacji.kt` – ciemny, monochromatyczny motyw

---

## Informacje o projekcie

**Nazwa:** Siłapka  
**Rodzaj:** Projekt studencki  
**Kategoria:** Fitness / Monitorowanie treningów  
**Platforma:** Aplikacja mobilna  
**Język interfejsu:** Polski

---
## View models
https://github.com/Dzmhar/Silapka/blob/main/Silapka_ViewModele(1).docx

*Projekt realizowany w ramach studiów, skupiający się na projektowaniu intuicyjnego interfejsu użytkownika oraz wygodnym monitorowaniu aktywności fizycznej.*
