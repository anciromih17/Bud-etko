# Budžetko – funkcionalno testiranje mobilne aplikacije

Okolje je Budzetko_API_36 z Androidom 16, slovenskim vmesnikom in valuto EUR. Ločena gradnja uporablja paket si.um.feri.budzetko.mobiletest, lokalno bazo Room in namenska emulatorja Firebase Auth ter Firestore. Vsak primer pripravi svoj račun in svoje podatke. Ob izvedbi zabeležimo datum in različico aplikacije.

## TP-01 – Strošek brez omrežja preživi ponovni zagon

Cilj je preveriti obstojnost lokalnih podatkov po zaključku procesa. Prijavljen testni uporabnik ima kategorijo Hrana in prazen seznam. Datum stroška je današnji datum emulatorja.

| Korak | Dejanje | Pričakovani rezultat |
|---|---|---|
| 1 | Onemogočimo omrežje na napravi. Dodamo Kosilo, 12,50 EUR, kategorija Hrana. Odpremo Transakcije. | En zapis Kosilo, skupna poraba 12,50 EUR. |
| 2 | Ustavimo proces aplikacije in jo znova odpremo ob izklopljenem omrežju. Odpremo Transakcije. | Prijavljena seja omogoči dostop do transakcij. Prikazan je natanko en zapis Kosilo in skupna poraba 12,50 EUR. |

Po izvedbi povrnemo omrežno stanje naprave.

## TP-02 – Zavrnitev dovoljenja za kamero omogoča ročni vnos

Cilj je preveriti prehod iz Androidovega dialoga za dovoljenje nazaj v obrazec. Prijavljen testni uporabnik ima kategorijo Hrana in prazen seznam. Dovoljenje CAMERA še ni odobreno.

| Korak | Dejanje | Pričakovani rezultat |
|---|---|---|
| 1 | Odpremo dodajanje stroška in izberemo »Skeniraj račun«. | Android prikaže poziv za dovoljenje za kamero. |
| 2 | Zavrnemo dovoljenje. | Ostane obrazec za strošek in prikaže se pojasnilo »Za skeniranje računa dovoli dostop do kamere.« Predogled kamere se ne odpre. |
| 3 | Ročno shranimo Malico za 8 EUR v kategoriji Hrana in odpremo Transakcije. | Prikazan je natanko en zapis Malica, skupaj 8 EUR. |

## TP-03 – Razporeditev proračuna z drsnikom na dotik

Cilj je preveriti povezavo med premikom drsnika, preračunom drugega limita in shranjevanjem. Prijavljen testni uporabnik ima le kategoriji Hrana in Prevoz. Za tekoči mesec še nima proračuna.

| Korak | Dejanje | Pričakovani rezultat |
|---|---|---|
| 1 | V nastavitvah mesečnega proračuna vnesemo 1.000 EUR in tapnemo »Predlagaj limit«. | Prikažeta se limita za obe kategoriji. |
| 2 | Odpremo urejanje limita Hrana in s potegom premaknemo drsnik na 100 %. | Hrana ima 100 % oziroma 1.000 EUR, Prevoz 0 % oziroma 0 EUR. |
| 3 | S potegom nastavimo Hrano na 60 % in potrdimo urejanje. | Hrana ima 60 % oziroma 600 EUR, Prevoz 40 % oziroma 400 EUR. |
| 4 | Shranimo, zapremo nastavitve proračuna in znova odpremo isti mesec. | Dohodek je 1.000 EUR, shranjena limita sta 600 EUR in 400 EUR. |

## Poročilo izvedbe

Izvedba 13. 12. 2026 na emulatorju Budzetko_API_36 (Pixel 6, API 36). Izhodišče aplikacije je commit f78943c z lokalno testno konfiguracijo, označevalci kontrolnikov in Gradlom 9.6.0. Testi uporabljajo JUnit 4 ter Compose UI Test. UI Automator izbere zavrnitev v Androidovem dialogu in vklopi letalski način.

### Evidenca izvedb

Obe izvedbi sta potekali na emulatorju Budzetko_API_36. Prvi poskus v tej evidenci je zagon, pri katerem je odpovedal TP-03. Drugi poskus je ponovitev po popravku, za katero je shranjen izpis.

| Testni primer | 1. poskus pred popravkom | 2. poskus po popravku |
|---|---|---|
| TP-01 – Strošek brez omrežja preživi ponovni zagon | **Uspešen.** Uspeli sta shranjevanje brez povezave in preverjanje po ponovnem zagonu. | **Uspešen.** Kosilo za 12,50 EUR je bilo po ponovnem zagonu brez povezave prikazano natanko enkrat. |
| TP-02 – Zavrnitev dovoljenja za kamero omogoča ročni vnos | **Uspešen.** Test je zaključil potek zavrnitve dovoljenja in ročnega vnosa. | **Uspešen.** Po zavrnitvi Androidovega dovoljenja se je pojavilo pojasnilo. Ročno vnesena Malica za 8 EUR se je shranila in prikazala. |
| TP-03 – Razporeditev proračuna z drsnikom na dotik | **Neuspešen.** Takoj po kliku »Shrani« iskalnik še ni našel sporočila »Proračun je shranjen.«. Test se je ustavil pred preverjanjem shranjenih limitov. | **Uspešen.** Potrditev se je prikazala v času čakanja. Po ponovnem odprtju je aplikacija prikazala limita 600 EUR in 400 EUR. |
| **Skupaj** | **2 od 3 uspešna** | **3 od 3 uspešni** |

**Dokaza.** Prvi poskus je dokumentiran z izpisom iz uporabničinega terminala v pogovoru. Za drugi poskus je priložen [izpis izvedbe po popravku](dokazi/mobilni-testi-po-popravku.txt).

### TP-03 – padec pri potrditvi shranjevanja in ponovni zagon

Pri uporabničinem zagonu je TP-03 po kliku »Shrani« takoj poskusil poiskati sporočilo »Proračun je shranjen.«. Shranjevanje poteka asinhrono, zato sporočila v trenutku preverjanja še ni našel. Izpis sam ne pove, ali bi se proračun shranil po tem, ko se je test že ustavil.

Test zdaj do 15 sekund ponavlja iskanje in pomik do sporočila ter nadaljuje takoj, ko je sporočilo vidno. Nato zapre in ponovno odpre proračun ter preveri shranjena limita 600 EUR in 400 EUR.

Po popravku smo na Budzetko_API_36 znova izvedli celoten sklop. Uspeli so **TP-01, TP-02 in TP-03**. Novi izpis vsebuje štiri vrstice `OK (1 test)`, ker TP-01 uporablja dve instrumentirani izvedbi. [Izpis po popravku](dokazi/mobilni-testi-po-popravku.txt)

## Ponovitev

Zaženi Budzetko_API_36 s serijsko oznako emulator-5580 ali nastavi ANDROID_SERIAL na njegovo dejansko oznako. Iz korena projekta zaženi lokalni Firebase in ga pusti delovati v ločenem terminalu. Uporabi Firebase CLI in JDK, združljiv z emulatorjem Firestore.

```bash
firebase emulators:start --only auth,firestore --project demo-budzetko --config firebase.mobile.json
```

V drugem terminalu z nastavljenima JAVA_HOME in ANDROID_HOME zgradi testno različico in zaženi celoten sklop.

```bash
./gradlew -PmobileUiTest :app:assembleDebug :app:assembleDebugAndroidTest
bash testing/run-mobile.sh
```

Skripta pred zagonom počisti podatke samo paketa si.um.feri.budzetko.mobiletest. Ob koncu povrne začetno nastavitev letalskega načina in Wi-Fi. Lokalna računa in podatke lahko odstraniš z ustavitvijo emulatorjev Firebase, zagnanih brez izvoza podatkov.

### Izvedba v GitHub Actions

Ob vsakem potisku na vejo `master` cevovod zgradi ločena testna APK-ja in na emulatorju Android API 36 zažene isti testni skript kot lokalno. Firebase Auth in Firestore tečeta na izvajalcu GitHub Actions za čas izvedbe. Izpis je na voljo v opravilu in kot artefakt `mobile-test-results`. [Konfiguracija cevovoda](../.github/workflows/mobile-tests.yml)
