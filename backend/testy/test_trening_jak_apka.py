# Symuluje wywołania, które robi aplikacja na ekranie treningu (start -> ćwiczenie -> serie -> ✓ -> zakończ -> statystyki).
# Uruchom przy działającym backendzie na świeżej bazie: python3 backend/testy/test_trening_jak_apka.py
import json, urllib.request, urllib.error
B = "http://localhost:8080/api"
def req(m, p, body=None, tok=None):
    r = urllib.request.Request(B + p, method=m, data=json.dumps(body).encode() if body is not None else None)
    r.add_header("Content-Type", "application/json")
    if tok: r.add_header("Authorization", "Bearer " + tok)
    try:
        with urllib.request.urlopen(r) as o: t = o.read(); return o.status, (json.loads(t) if t else None)
    except urllib.error.HTTPError as e: t = e.read(); return e.code, (json.loads(t) if t else None)
ok = True
def check(n, c, info=""):
    global ok; ok &= bool(c); print(("OK  " if c else "BŁĄD"), n, info)
s, r = req("POST", "/auth/rejestracja", dict(email="app@test.pl", haslo="tajne123", nazwaUzytkownika="app_user", wzrostCm=180, masaKg=80)); T = r["token"]
check("brak aktywnego treningu -> 204", req("GET", "/treningi/aktywny", tok=T) == (204, None))
s, t = req("POST", "/treningi", dict(nazwa="Trening 11.12", rodzaj="SILA"), T); check("start treningu", s == 201 and t["status"] == "W_TRAKCIE", t["nazwa"])
TID = t["idTreningu"]
s, a = req("GET", "/treningi/aktywny", tok=T); check("aktywny trening zwraca ten sam", s == 200 and a["idTreningu"] == TID)
check("drugi start -> 409", req("POST", "/treningi", dict(nazwa="X", rodzaj="SILA"), T)[0] == 409)
_, lib = req("GET", "/cwiczenia", tok=T); check("biblioteka >= 40", len(lib) >= 40, len(lib))
klatka = [c for c in lib if c["partiaMiesniowa"] == "Klatka"]
s, t = req("POST", f"/treningi/{TID}/cwiczenia", dict(idCwiczenia=klatka[0]["idCwiczenia"]), T); check("dodanie ćwiczenia z biblioteki", s == 201 and len(t["cwiczenia"]) == 1)
CWT = t["cwiczenia"][0]["idCwiczeniaWTreningu"]
for _ in range(2): s, t = req("POST", f"/cwiczenia-w-treningu/{CWT}/serie", {}, T)
check("dwie puste serie", s == 201 and [x["numerSerii"] for x in t["cwiczenia"][0]["serie"]] == [1, 2] and t["cwiczenia"][0]["serie"][0]["ciezarKg"] is None)
S = [x["idSerii"] for x in t["cwiczenia"][0]["serie"]]
check("✓ bez powtórzeń -> 400", req("PUT", f"/serie/{S[0]}", dict(ciezarKg=60, czyZakonczona=True), T)[0] == 400)
s, t = req("PUT", f"/serie/{S[0]}", dict(ciezarKg=60, powtorzenia=10, czyZakonczona=True), T); check("✓ serii 1", s == 200 and t["objetoscKg"] == 600.0)
s, t = req("PUT", f"/serie/{S[1]}", dict(ciezarKg=62.5, powtorzenia=8, czyZakonczona=True), T); check("✓ serii 2, objętość 1100", t["objetoscKg"] == 1100.0 and t["liczbaSeriiZatwierdzonych"] == 2, t["objetoscKg"])
s, t = req("PUT", f"/serie/{S[1]}", dict(ciezarKg=62.5, powtorzenia=8, czyZakonczona=False), T); check("cofnięcie ✓", t["liczbaSeriiZatwierdzonych"] == 1)
req("PUT", f"/serie/{S[1]}", dict(ciezarKg=62.5, powtorzenia=8, czyZakonczona=True), T)
s, t = req("POST", "/treningi", dict(nazwa="X", rodzaj="KARDIO"), T); check("nie można startować drugiego", s == 409)
s, t = req("POST", f"/treningi/{TID}/zakoncz", {}, T); check("zakończenie", s == 200 and t["status"] == "ZAKONCZONY")
check("po zakończeniu brak aktywnego", req("GET", "/treningi/aktywny", tok=T)[0] == 204)
_, st = req("GET", "/statystyki?strefa=Europe/Warsaw", tok=T)
check("statystyki pokazują trening", st["tydzien"]["liczbaTreningow"] == 1 and st["tydzien"]["objetoscKg"] == 1100.0 and st["aktualnaSeriaDni"] == 1, (st["tydzien"]["liczbaTreningow"], st["tydzien"]["objetoscKg"]))
_, hist = req("GET", "/treningi?status=ZAKONCZONY", tok=T); check("historia ma 1 trening", len(hist) == 1)
# kardio + anulowanie
s, k = req("POST", "/treningi", dict(nazwa="Bieg", rodzaj="KARDIO"), T)
s, k = req("POST", f"/treningi/{k['idTreningu']}/zakoncz", dict(dystansKm=5.2), T); check("kardio z dystansem", s == 200 and k["dystansKm"] == 5.2)
s, n = req("POST", "/treningi", dict(nazwa="Do anulowania", rodzaj="HIPERTROFIA"), T)
s, n = req("POST", f"/treningi/{n['idTreningu']}/anuluj", None, T); check("anulowanie", s == 200 and n["status"] == "ANULOWANY")
_, st = req("GET", "/statystyki", tok=T); check("anulowany nie wlicza się do statystyk", st["tydzien"]["liczbaTreningow"] == 2)
print("\nWYNIK:", "WSZYSTKO OK" if ok else "SĄ BŁĘDY")
