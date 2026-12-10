-- =====================================================================
-- Schemat bazy Siłapka – 1:1 z dokumentem "Silapka_Model_Danych_Aktualny.docx"
-- 8 tabel modelu + 1 tabela techniczna (tokeny logowania, poza modelem).
-- Daty trzymamy jako tekst ISO-8601 w UTC, np. 2026-12-11T09:30:00Z.
-- Klucze obce działają tylko gdy PRAGMA foreign_keys = ON (ustawiamy w BazaDanych.kt).
-- =====================================================================

-- 3.1 Użytkownik
CREATE TABLE IF NOT EXISTS uzytkownik (
    id_uzytkownika     INTEGER PRIMARY KEY AUTOINCREMENT,
    email              VARCHAR(255) NOT NULL UNIQUE,
    hash_hasla         VARCHAR(255) NOT NULL,
    nazwa_uzytkownika  VARCHAR(50)  NOT NULL UNIQUE,
    imie_nazwisko      VARCHAR(100) NULL,
    wzrost_cm          SMALLINT     NOT NULL CHECK (wzrost_cm > 0),
    data_rejestracji   DATETIME     NOT NULL
);

-- 3.2 Pomiar masy ciała (FK 1: użytkownik, usunięcie konta usuwa pomiary)
CREATE TABLE IF NOT EXISTS pomiar_masy_ciala (
    id_pomiaru      INTEGER PRIMARY KEY AUTOINCREMENT,
    id_uzytkownika  INTEGER NOT NULL REFERENCES uzytkownik(id_uzytkownika) ON DELETE CASCADE,
    masa_kg         DECIMAL(5,2) NOT NULL CHECK (masa_kg > 0),
    data_pomiaru    DATETIME NOT NULL
);

-- 3.3 Ćwiczenie (FK 2: autor opcjonalny, NULL = ćwiczenie wbudowane)
CREATE TABLE IF NOT EXISTS cwiczenie (
    id_cwiczenia      INTEGER PRIMARY KEY AUTOINCREMENT,
    id_autora         INTEGER NULL REFERENCES uzytkownik(id_uzytkownika) ON DELETE CASCADE,
    nazwa             VARCHAR(120) NOT NULL,
    partia_miesniowa  VARCHAR(50)  NOT NULL,
    sprzet            VARCHAR(50)  NOT NULL
);

-- 3.4 Plan treningowy (FK 3: właściciel)
CREATE TABLE IF NOT EXISTS plan_treningowy (
    id_planu        INTEGER PRIMARY KEY AUTOINCREMENT,
    id_uzytkownika  INTEGER NOT NULL REFERENCES uzytkownik(id_uzytkownika) ON DELETE CASCADE,
    nazwa           VARCHAR(120) NOT NULL,
    rodzaj          VARCHAR(20)  NOT NULL CHECK (rodzaj IN ('SILA', 'HIPERTROFIA'))
);

-- 3.5 Element planu (FK 5: plan – kaskada, FK 6: ćwiczenie – nie wolno usunąć używanego)
CREATE TABLE IF NOT EXISTS element_planu (
    id_elementu      INTEGER PRIMARY KEY AUTOINCREMENT,
    id_planu         INTEGER NOT NULL REFERENCES plan_treningowy(id_planu) ON DELETE CASCADE,
    id_cwiczenia     INTEGER NOT NULL REFERENCES cwiczenie(id_cwiczenia) ON DELETE NO ACTION,
    kolejnosc        SMALLINT NOT NULL CHECK (kolejnosc > 0),
    liczba_serii     SMALLINT NOT NULL CHECK (liczba_serii > 0),
    powtorzenia_min  SMALLINT NOT NULL,
    powtorzenia_max  SMALLINT NOT NULL,
    obciazenie_kg    DECIMAL(6,2) NULL CHECK (obciazenie_kg IS NULL OR obciazenie_kg >= 0),
    przerwa_sek      SMALLINT NULL CHECK (przerwa_sek IS NULL OR przerwa_sek >= 0),
    CHECK (1 <= powtorzenia_min AND powtorzenia_min <= powtorzenia_max),
    UNIQUE (id_planu, kolejnosc)
);

-- 3.7 Trening (FK 4: użytkownik, FK 7: plan – po usunięciu planu SET NULL, historia zostaje)
CREATE TABLE IF NOT EXISTS trening (
    id_treningu       INTEGER PRIMARY KEY AUTOINCREMENT,
    id_uzytkownika    INTEGER NOT NULL REFERENCES uzytkownik(id_uzytkownika) ON DELETE CASCADE,
    id_planu          INTEGER NULL REFERENCES plan_treningowy(id_planu) ON DELETE SET NULL,
    nazwa             VARCHAR(120) NOT NULL,
    rodzaj            VARCHAR(20)  NOT NULL CHECK (rodzaj IN ('SILA', 'HIPERTROFIA', 'KARDIO')),
    data_rozpoczecia  DATETIME NOT NULL,
    data_zakonczenia  DATETIME NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'W_TRAKCIE'
                      CHECK (status IN ('W_TRAKCIE', 'ZAKONCZONY', 'ANULOWANY')),
    dystans_km        DECIMAL(7,3) NULL,
    -- 5.2: w trakcie nie ma daty końca, a zakończony/anulowany musi ją mieć
    CHECK ((status = 'W_TRAKCIE' AND data_zakonczenia IS NULL)
        OR (status <> 'W_TRAKCIE' AND data_zakonczenia IS NOT NULL)),
    -- 5.2: koniec nie może być przed początkiem
    CHECK (data_zakonczenia IS NULL OR data_zakonczenia >= data_rozpoczecia),
    -- 5.4: dystans tylko dla kardio i tylko dodatni
    CHECK (dystans_km IS NULL OR (rodzaj = 'KARDIO' AND dystans_km > 0))
);

-- 5.2: najwyżej jeden aktywny trening na użytkownika (indeks częściowy SQLite)
CREATE UNIQUE INDEX IF NOT EXISTS ux_trening_jeden_aktywny
    ON trening(id_uzytkownika) WHERE status = 'W_TRAKCIE';

-- 3.8 Ćwiczenie w treningu (FK 8: trening – kaskada, FK 9: ćwiczenie – blokada usunięcia)
CREATE TABLE IF NOT EXISTS cwiczenie_w_treningu (
    id_cwiczenia_w_treningu  INTEGER PRIMARY KEY AUTOINCREMENT,
    id_treningu              INTEGER NOT NULL REFERENCES trening(id_treningu) ON DELETE CASCADE,
    id_cwiczenia             INTEGER NOT NULL REFERENCES cwiczenie(id_cwiczenia) ON DELETE NO ACTION,
    kolejnosc                SMALLINT NOT NULL CHECK (kolejnosc > 0),
    przerwa_sek              SMALLINT NULL CHECK (przerwa_sek IS NULL OR przerwa_sek >= 0),
    UNIQUE (id_treningu, kolejnosc)
);

-- 3.9 Seria treningowa (FK 10: ćwiczenie w treningu – kaskada)
CREATE TABLE IF NOT EXISTS seria_treningowa (
    id_serii                 INTEGER PRIMARY KEY AUTOINCREMENT,
    id_cwiczenia_w_treningu  INTEGER NOT NULL
                             REFERENCES cwiczenie_w_treningu(id_cwiczenia_w_treningu) ON DELETE CASCADE,
    numer_serii              SMALLINT NOT NULL CHECK (numer_serii > 0),
    ciezar_kg                DECIMAL(6,2) NULL CHECK (ciezar_kg IS NULL OR ciezar_kg >= 0),
    powtorzenia              SMALLINT NULL CHECK (powtorzenia IS NULL OR powtorzenia > 0),
    czy_zakonczona           BOOLEAN NOT NULL DEFAULT 0,
    -- seria zatwierdzona musi mieć wpisany ciężar i powtórzenia
    CHECK (czy_zakonczona = 0 OR (ciezar_kg IS NOT NULL AND powtorzenia IS NOT NULL)),
    UNIQUE (id_cwiczenia_w_treningu, numer_serii)
);

-- Tabela techniczna (POZA modelem z dokumentu): tokeny sesji logowania w aplikacji.
CREATE TABLE IF NOT EXISTS tokeny (
    token             VARCHAR(64) PRIMARY KEY,
    id_uzytkownika    INTEGER NOT NULL REFERENCES uzytkownik(id_uzytkownika) ON DELETE CASCADE,
    data_utworzenia   DATETIME NOT NULL
);
