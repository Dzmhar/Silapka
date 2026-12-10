# Test end-to-end API Siłapki (świeża baza). Uruchom: python3 test_api.py
import json, sqlite3, sys, urllib.request
B = "http://localhost:8080/api"
def req(m, p, body=None, tok=None):
    r = urllib.request.Request(B + p, method=m, data=json.dumps(body).encode() if body is not None else None)
    r.add_header("Content-Type", "application/json")
    if tok: r.add_header("Authorization", "Bearer " + tok)
    try:
        with urllib.request.urlopen(r) as o: t = o.read(); return o.status, (json.loads(t) if t else None)
    except urllib.error.HTTPError as e: t = e.read(); return e.code, (json.loads(t) if t else None)
ok = True
def check(name, cond, info=""):
    global ok; ok &= bool(cond); print(("OK  " if cond else "BŁĄD"), name, info)
s, r = req("POST", "/auth/rejestracja", dict(email="alex@test.pl", haslo="tajne123", nazwaUzytkownika="alex_lifts", imieNazwisko="Alex Morgan", wzrostCm=180, masaKg=78.4))
check("rejestracja 201", s == 201, r["uzytkownik"]); T = r["token"]
check("duplikat e-maila 409", req("POST", "/auth/rejestracja", dict(email="alex@test.pl", haslo="tajne123", nazwaUzytkownika="xyz1", wzrostCm=180, masaKg=78))[0] == 409)
check("duplikat nazwy 409", req("POST", "/auth/rejestracja", dict(email="z@test.pl", haslo="tajne123", nazwaUzytkownika="alex_lifts", wzrostCm=180, masaKg=78))[0] == 409)
check("ujemna masa 400", req("POST", "/auth/rejestracja", dict(email="b@test.pl", haslo="tajne123", nazwaUzytkownika="bbb", wzrostCm=180, masaKg=-5))[0] == 400)
check("zerowy wzrost 400", req("POST", "/auth/rejestracja", dict(email="b@test.pl", haslo="tajne123", nazwaUzytkownika="bbb", wzrostCm=0, masaKg=70))[0] == 400)
s, r = req("POST", "/auth/logowanie", dict(login="alex_lifts", haslo="tajne123")); check("logowanie nazwą", s == 200)
s, r = req("POST", "/auth/logowanie", dict(login="ALEX@test.pl", haslo="tajne123")); check("logowanie e-mailem", s == 200)
check("złe hasło 401", req("POST", "/auth/logowanie", dict(login="alex_lifts", haslo="zle"))[0] == 401)
s, r = req("GET", "/pomiary", tok=T); check("pierwszy pomiar z rejestracji", len(r) == 1 and r[0]["masaKg"] == 78.4, r)
req("POST", "/pomiary", dict(masaKg=77.8), T)
s, r = req("GET", "/uzytkownik", tok=T); check("aktualna masa = ostatni pomiar", r["aktualnaMasaKg"] == 77.8)
check("brak tokenu 401", req("GET", "/uzytkownik")[0] == 401)
_, r2 = req("POST", "/auth/rejestracja", dict(email="ola@test.pl", haslo="tajne123", nazwaUzytkownika="ola", wzrostCm=165, masaKg=60)); T2 = r2["token"]
_, c2 = req("POST", "/cwiczenia", dict(nazwa="Tajne ćwiczenie Oli", partiaMiesniowa="nogi", sprzet="gumy"), T2)
_, c1 = req("POST", "/cwiczenia", dict(nazwa="Moje ćwiczenie", partiaMiesniowa="klatka", sprzet="hantle"), T)
_, l1 = req("GET", "/cwiczenia", tok=T); _, l2 = req("GET", "/cwiczenia", tok=T2)
globalne = [c for c in l1 if not c["wlasne"]]
check("widoczność ćwiczeń (biblioteka globalna + tylko własne)", len(globalne) >= 40 and len(l1) == len(globalne) + 1 and len(l2) == len(globalne) + 1 and c2["idCwiczenia"] not in [c["idCwiczenia"] for c in l1] and c1["idCwiczenia"] not in [c["idCwiczenia"] for c in l2], f"{len(globalne)} globalnych; {len(l1)}/{len(l2)}")
check("biblioteka ma wszystkie partie", {"Klatka", "Plecy", "Nogi", "Barki", "Biceps", "Triceps", "Brzuch", "Kardio"} <= {c["partiaMiesniowa"] for c in globalne})
el = lambda cid, n, a, b, **k: dict(idCwiczenia=cid, liczbaSerii=n, powtorzeniaMin=a, powtorzeniaMax=b, **k)
check("plan z cudzym ćwiczeniem 404", req("POST", "/plany", dict(nazwa="X", rodzaj="SILA", elementy=[el(c2["idCwiczenia"], 3, 8, 10)]), T)[0] == 404)
check("plan min>max 400", req("POST", "/plany", dict(nazwa="X", rodzaj="SILA", elementy=[el(1, 3, 10, 8)]), T)[0] == 400)
check("plan min=0 400", req("POST", "/plany", dict(nazwa="X", rodzaj="SILA", elementy=[el(1, 3, 0, 8)]), T)[0] == 400)
check("plan serie=0 400", req("POST", "/plany", dict(nazwa="X", rodzaj="SILA", elementy=[el(1, 0, 8, 10)]), T)[0] == 400)
check("plan rodzaj KARDIO 400", req("POST", "/plany", dict(nazwa="X", rodzaj="KARDIO"), T)[0] == 400)
s, p = req("POST", "/plany", dict(nazwa="Klatka i triceps", rodzaj="HIPERTROFIA", elementy=[el(1, 3, 8, 10, obciazenieKg=80, przerwaSek=120), el(2, 2, 10, 12, obciazenieKg=48), el(c1["idCwiczenia"], 1, 12, 15)]), T)
check("plan utworzony, kolejność 1..3", s == 201 and [e["kolejnosc"] for e in p["elementy"]] == [1, 2, 3], [(e["kolejnosc"], e["nazwaCwiczenia"]) for e in p["elementy"]])
PID = p["idPlanu"]
check("zajęta kolejność 409", req("POST", f"/plany/{PID}/elementy", el(3, 3, 8, 10, kolejnosc=2), T)[0] == 409)
_, pe = req("POST", "/plany", dict(nazwa="Pusty", rodzaj="SILA"), T)
check("start z pustego planu 400", req("POST", "/treningi", dict(idPlanu=pe["idPlanu"]), T)[0] == 400)
check("start z cudzego planu 404", req("POST", "/treningi", dict(idPlanu=PID), T2)[0] == 404)
s, t = req("POST", "/treningi", dict(idPlanu=PID), T)
serie = [x for c in t["cwiczenia"] for x in c["serie"]]
check("start z planu kopiuje nazwę/rodzaj/ćwiczenia/serie", s == 201 and t["nazwa"] == "Klatka i triceps" and t["rodzaj"] == "HIPERTROFIA" and t["status"] == "W_TRAKCIE" and len(serie) == 6 and not any(x["czyZakonczona"] for x in serie) and serie[0]["powtorzenia"] == 8 and serie[0]["ciezarKg"] == 80.0 and t["cwiczenia"][0]["przerwaSek"] == 120,
      [(c["kolejnosc"], c["nazwaCwiczenia"], [(x["numerSerii"], x["ciezarKg"], x["powtorzenia"]) for x in c["serie"]]) for c in t["cwiczenia"]])
TID = t["idTreningu"]; S = [x["idSerii"] for x in serie]
check("drugi aktywny trening 409", req("POST", "/treningi", dict(nazwa="Bieg", rodzaj="KARDIO"), T)[0] == 409)
check("zakończenie bez zatwierdzonych serii 400", req("POST", f"/treningi/{TID}/zakoncz", {}, T)[0] == 400)
check("zatwierdzenie bez powtórzeń 400", req("PUT", f"/serie/{S[0]}", dict(ciezarKg=80, czyZakonczona=True), T)[0] == 400)
check("ujemny ciężar 400", req("PUT", f"/serie/{S[0]}", dict(ciezarKg=-1, powtorzenia=8, czyZakonczona=True), T)[0] == 400)
for i in S[:3]: req("PUT", f"/serie/{i}", dict(ciezarKg=80, powtorzenia=8, czyZakonczona=True), T)
req("PUT", f"/serie/{S[3]}", dict(ciezarKg=48, powtorzenia=10, czyZakonczona=True), T)
_, t = req("PUT", f"/serie/{S[4]}", dict(ciezarKg=48, powtorzenia=10, czyZakonczona=False), T)
check("przykład 7.1: 4 zatwierdzone serie, objętość 2400 kg", t["liczbaSeriiZatwierdzonych"] == 4 and t["objetoscKg"] == 2400.0, (t["liczbaSeriiZatwierdzonych"], t["objetoscKg"]))
check("dystans w siłowym 400", req("POST", f"/treningi/{TID}/zakoncz", dict(dystansKm=5), T)[0] == 400)
s, t = req("POST", f"/treningi/{TID}/zakoncz", {}, T); check("zakończenie", s == 200 and t["status"] == "ZAKONCZONY" and t["dataZakonczenia"])
check("edycja serii po zakończeniu 409", req("PUT", f"/serie/{S[4]}", dict(ciezarKg=48, powtorzenia=10, czyZakonczona=True), T)[0] == 409)
_, k = req("POST", "/treningi", dict(nazwa="Bieg na bieżni", rodzaj="KARDIO"), T)
check("ćwiczenie w kardio 400", req("POST", f"/treningi/{k['idTreningu']}/cwiczenia", dict(idCwiczenia=1), T)[0] == 400)
check("ujemny dystans 400", req("POST", f"/treningi/{k['idTreningu']}/zakoncz", dict(dystansKm=-1), T)[0] == 400)
s, k = req("POST", f"/treningi/{k['idTreningu']}/zakoncz", dict(dystansKm=5.2), T); check("kardio zakończone z dystansem", s == 200 and k["dystansKm"] == 5.2, (k["dystansKm"], k["tempoMinNaKm"]))
_, a = req("POST", "/treningi", dict(nazwa="Nogi", rodzaj="SILA"), T)
s, a = req("POST", f"/treningi/{a['idTreningu']}/anuluj", None, T); check("anulowanie", a["status"] == "ANULOWANY")
s, st = req("GET", "/statystyki", tok=T)
check("statystyki (tylko zakończone, objętość 2400, 2 treningi, seria 1 dzień, rekord 80x8)", st["tydzien"]["objetoscKg"] == 2400.0 and st["tydzien"]["liczbaTreningow"] == 2 and st["aktualnaSeriaDni"] == 1 and any(r["ciezarKg"] == 80.0 and r["powtorzenia"] == 8 for r in st["rekordy"]) and st["masa"]["aktualnaKg"] == 77.8,
      dict(tydzien={k: v for k, v in st["tydzien"].items() if k != "dni"}, dni=[d["skrot"] + ("*" if d["trening"] else "") for d in st["tydzien"]["dni"]], masa=(st["masa"]["aktualnaKg"], st["masa"]["zmianaWTymTygodniuKg"]), rekordy=[(r["nazwaCwiczenia"], r["ciezarKg"], r["powtorzenia"]) for r in st["rekordy"]]))
check("usunięcie planu 204", req("DELETE", f"/plany/{PID}", tok=T)[0] == 204)
_, t = req("GET", f"/treningi/{TID}", tok=T); check("trening po usunięciu planu: idPlanu = null, serie zostały", t["idPlanu"] is None and t["liczbaSeriiZatwierdzonych"] == 4)
# bezpośrednio w SQLite: klucze obce i CHECK-i odrzucają złe dane
db = sqlite3.connect(sys.argv[1] if len(sys.argv) > 1 else "/tmp/silapka_test.db"); db.execute("PRAGMA foreign_keys=ON")
for name, sql in [("FK: pomiar dla nieistniejącego użytkownika", "INSERT INTO pomiar_masy_ciala(id_uzytkownika,masa_kg,data_pomiaru) VALUES (999,70,'2026-12-10T10:00:00Z')"),
                  ("FK: usunięcie ćwiczenia użytego w historii", "DELETE FROM cwiczenie WHERE id_cwiczenia=1"),
                  ("CHECK: zatwierdzona seria bez danych", f"INSERT INTO seria_treningowa(id_cwiczenia_w_treningu,numer_serii,czy_zakonczona) VALUES (1,99,1)"),
                  ("UNIQUE: numer serii", "INSERT INTO seria_treningowa(id_cwiczenia_w_treningu,numer_serii,czy_zakonczona) VALUES (1,1,0)"),
                  ("CHECK: dystans w treningu siłowym", "INSERT INTO trening(id_uzytkownika,nazwa,rodzaj,data_rozpoczecia,status,dystans_km) VALUES (2,'x','SILA','2026-12-10T10:00:00Z','W_TRAKCIE',5)"),
                  ("CHECK: koniec przed początkiem", "INSERT INTO trening(id_uzytkownika,nazwa,rodzaj,data_rozpoczecia,data_zakonczenia,status) VALUES (2,'x','SILA','2026-12-10T10:00:00Z','2026-12-09T10:00:00Z','ZAKONCZONY')"),
                  ("CHECK: zły status", "INSERT INTO trening(id_uzytkownika,nazwa,rodzaj,data_rozpoczecia,status) VALUES (2,'x','SILA','2026-12-10T10:00:00Z','COS')")]:
    try: db.execute(sql); check(name, False, "PRZESZŁO")
    except sqlite3.Error as e: check(name, True, f"({e})")
db.execute("INSERT INTO trening(id_uzytkownika,nazwa,rodzaj,data_rozpoczecia,status) VALUES (2,'a','SILA','2026-12-10T10:00:00Z','W_TRAKCIE')")
try: db.execute("INSERT INTO trening(id_uzytkownika,nazwa,rodzaj,data_rozpoczecia,status) VALUES (2,'b','SILA','2026-12-10T10:00:00Z','W_TRAKCIE')"); check("UNIQUE: jeden aktywny trening", False)
except sqlite3.Error as e: check("UNIQUE: jeden aktywny trening", True, f"({e})")
db.rollback()
ola_id = req("GET", "/uzytkownik", tok=T2)[1]["idUzytkownika"]
s, _ = req("DELETE", "/uzytkownik", tok=T2); n = db.execute("select count(*) from cwiczenie where id_autora=?", (ola_id,)).fetchone()[0]
check("usunięcie konta kasuje dane zależne (kaskada)", s == 204 and n == 0)
print("\nWYNIK:", "WSZYSTKO OK" if ok else "SĄ BŁĘDY")
