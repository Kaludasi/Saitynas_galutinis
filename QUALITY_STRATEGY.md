# Kokybės užtikrinimo strategija

Projektas: **Saitynas_galutinis** – internetinės bankininkystės sistema (Spring Boot 4, Java 17, PostgreSQL),
kurioje vartotojas registruojasi, atsidaro sąskaitas skirtingomis valiutomis, atlieka mokėjimų pervedimus
ir valiutos keitimą. Sistema turi REST API (su HATEOAS ir Bearer tokenų autentifikacija) ir Thymeleaf vartotojo sąsają.

Šiame dokumente aprašyta, **kas** sistemoje testuojama, **kodėl** būtent tai ir **kaip** testų kokybė
užtikrinama automatiškai per CI/CD.

---

## 1. Rizika remtas testavimas (Risk-Based Testing)

Rizika vertinta pagal dvi ašis: **poveikį** (kas nutinka, jei sugenda) ir **tikimybę** (kiek sudėtinga logika,
kiek išorinių priklausomybių). Didžiausias testavimo dėmesys skirtas trims sritims, kuriose klaida reiškia
pinigų praradimą arba neteisėtą prieigą prie svetimų duomenų.

| # | Kritinė sritis | Poveikis | Tikimybė | Pagrindinės klasės |
|---|---|---|---|---|
| R1 | Mokėjimų pervedimai | Labai didelis | Didelė | `PaymentTransferService`, `PaymentController` |
| R2 | Valiutos keitimas | Labai didelis | Didelė | `CurrencyExchangeService`, `ExchangeRateService`, `CurrencyController` |
| R3 | Autentifikacija ir prieigos kontrolė | Labai didelis | Vidutinė | `ApiTokenService`, `ApiBearerAuthenticationFilter`, `ApiAuthenticationService` |

### R1. Mokėjimų pervedimai

**Kodėl rizikinga:** pervedimas keičia dviejų sąskaitų likučius. Klaida gali sukurti arba „pamesti“ pinigus,
leisti išleisti daugiau nei turima arba nuskaityti lėšas iš svetimos sąskaitos. Jei valiutos skiriasi,
papildomai dalyvauja išorinis valiutų kursų API ir apvalinimas.

**Kaip testuojama** (`PaymentTransferServiceTest` – 15 unit testų, `PaymentControllerIntegrationTest` – 4 integraciniai testai):

| Tipas | Tikrinami atvejai |
|---|---|
| Happy path | Pervedimas ta pačia valiuta perkelia lėšas ir pažymi mokėjimą `COMPLETED`; pervedimas skirtingomis valiutomis konvertuoja sumą |
| Ribinės reikšmės | Leidžiama pervesti **visą** likutį; atmetama suma, **1 centu** viršijanti likutį; 0,01 sumos apvalinimas (HALF_UP) |
| Negatyvūs | Trūksta sumos; suma 0; neigiama suma; trūksta siuntėjo / gavėjo; ta pati sąskaita; nežinoma siuntėjo / gavėjo sąskaita; siuntėjo sąskaita priklauso kitam vartotojui; valiutų kursas nepasiekiamas |
| Integraciniai (API + DB) | Prisijungęs vartotojas sukuria mokėjimą per `POST /api/payments/transfer`; svetimos sąskaitos naudojimas grąžina 400; mokėjimų istorija ir `GET /api/payments/{id}` rodo tik vartotojo matomus mokėjimus |

### R2. Valiutos keitimas

**Kodėl rizikinga:** keitimas priklauso nuo išorinio API (gali neveikti arba grąžinti netikėtą atsakymą),
naudoja `BigDecimal` skaičiavimus su apvalinimu ir keičia dviejų sąskaitų likučius vienu metu.

**Kaip testuojama** (`CurrencyExchangeServiceTest` – 15, `ExchangeRateServiceTest` – 7 unit testai,
`CurrencyControllerIntegrationTest` – 3 integraciniai testai):

| Tipas | Tikrinami atvejai |
|---|---|
| Happy path | Keitimas pritaiko naujus likučius abiem sąskaitoms ir sukuria audito įrašus; kursas grąžinamas prašomai valiutai |
| Ribinės reikšmės | Leidžiama iškeisti visą likutį; atmetama suma, 1 centu viršijanti likutį; 0,01 sumos apvalinimas; labai mažas kursas (daug skaitmenų po kablelio) išlaiko tikslumą |
| Negatyvūs | Ta pati sąskaita; abi sąskaitos ta pačia valiuta; trūksta / 0 / neigiama suma; trūksta sąskaitos ID; nežinomas vartotojas; sąskaita nerasta arba priklauso kitam vartotojui; kursas nepasiekiamas |
| Išorinis API (mock) | Nėra atsakymo; nėra `data` lauko; tuščias `data`; nėra prašomos valiutos; HTTP užklausa nepavyksta |
| Integraciniai (API + DB) | Palaikomų valiutų sąrašas; keitimų istorija rodo tik prisijungusio vartotojo keitimus; tuščia istorija grąžinama kaip tuščia kolekcija |

Išorinis valiutų API **niekada nekviečiamas testuose** – jis pakeičiamas Mockito mock'u, todėl testai
yra deterministiniai ir veikia CI be interneto prieigos prie API ar API rakto.

### R3. Autentifikacija ir prieigos kontrolė

**Kodėl rizikinga:** REST API yra be būsenos (stateless) ir remiasi pačių sukurtais HMAC-SHA256 pasirašytais tokenais.
Klaida tokeno validacijoje leistų suklastoti tapatybę ir pasiekti kito vartotojo sąskaitas bei mokėjimus.

**Kaip testuojama** (`ApiTokenServiceTest` – 12, `ApiBearerAuthenticationFilterTest` – 6,
`ApiAuthenticationServiceTest` – 4, `DatabaseUserDetailsServiceTest` – 3 unit testai,
`AuthApiAcceptanceTest` ir `AccountControllerIntegrationTest` – integraciniai testai):

| Tipas | Tikrinami atvejai |
|---|---|
| Happy path | Sugeneruotas tokenas validuojamas ir grąžina tą patį vartotoją; galiojantis `Bearer` tokenas prijungia vartotoją su `ROLE_USER`; registracija per API ir tokeno išdavimas veikia nuo pradžios iki galo |
| Ribinės reikšmės | Tokenas su 0 s galiojimu galioja tą pačią sekundę; vartotojo vardas su specialiais ir lietuviškais simboliais |
| Negatyvūs | Pasibaigęs tokenas; tokenas pasirašytas kitu raktu; suklastotas payload (pvz. `admin`) su originaliu parašu; blogas formatas (1 arba 3 dalys, tuščias); payload be galiojimo laiko; ne Base64; blogas / tuščias slaptažodis; nežinomas ar išjungtas vartotojas |
| Filtras | Užklausa be `Authorization` antraštės ir su `Basic` schema praleidžiama neautentifikuota; `Bearertoken` (be tarpo) neatpažįstamas kaip tokenas; esama autentifikacija neperrašoma |
| Prieigos kontrolė (integraciniai) | Sąskaitų, mokėjimų ir keitimų endpoint'ai grąžina **tik prisijungusio vartotojo** duomenis; svetimos sąskaitos ID grąžina 400 |

**Žinomas trūkumas:** neteisingas arba pasibaigęs `Bearer` tokenas filtre sukelia `IllegalArgumentException`,
kurio `ApiExceptionHandler` nepagauna, todėl klientas gauna 500, o ne 401. Testas
`invalidBearerTokenStopsRequestWithException` užfiksuoja, kad užklausa yra sustabdoma (prieiga nesuteikiama);
atsakymo kodo pataisymas numatytas kaip atskira užduotis.

---

## 2. Testų piramidė

```
                 ▲
                / \        UI / E2E: nėra (žr. 2.3)
               /---\
              /  13 \      Integraciniai / API testai
             /-------\     (@SpringBootTest + MockMvc + H2)
            /         \
           /    106    \   Unit testai
          /_____________\  (JUnit 5 + Mockito, be Spring konteksto)
```

| Lygis | Testų | Failai | Įrankiai |
|---|---|---|---|
| **Unit (privaloma)** | **106** | 16 | JUnit 5, Mockito, AssertJ |
| **Integraciniai / API** | **13** | 5 | Spring Boot Test, MockMvc, H2 (PostgreSQL režimas) |
| UI / E2E | 0 | – | – |
| **Iš viso** | **119** | 21 | |

### 2.1. Unit testai (106)

Testuoja vieną klasę izoliuotai: visos priklausomybės (repozitorijos, išorinis API, kiti servisai) pakeičiamos
Mockito mock'ais, Spring kontekstas nekeliamas. Todėl jie greiti ir tiksliai parodo, kur yra klaida.

| Sluoksnis | Testų | Testuojamos klasės |
|---|---|---|
| Verslo logika (`application/service`) | 61 | `PaymentTransferService` (15), `CurrencyExchangeService` (15), `ExchangeRateService` (7), `AccountService` (16), `PaymentService` (2), `RegistrationService` (6) |
| Saugumas (`infrastructure/security`) | 25 | `ApiTokenService` (12), `ApiBearerAuthenticationFilter` (6), `ApiAuthenticationService` (4), `DatabaseUserDetailsService` (3) |
| REST HATEOAS (`interfaces/rest/assembler`) | 17 | 5 assembler'iai: laukų perkėlimas į DTO ir teisingos `_links` nuorodos |
| Validacija (`interfaces/validator`) | 3 | `RegistrationRequestValidator` |

Kiekvienai kritinei klasei taikoma ta pati taisyklė: **happy path + ribinės reikšmės + negatyvūs atvejai**
(žr. 1 skyrių).

### 2.2. Integraciniai / API testai (13)

Testuoja kelių sluoksnių sąveiką: HTTP užklausa → Spring Security filtrų grandinė → controller'is → servisas →
JPA → duomenų bazė. Naudojamas `@SpringBootTest` su `MockMvc` ir H2 atminties duomenų baze PostgreSQL
suderinamumo režimu, todėl testams nereikia paleisti Docker ar PostgreSQL – nei lokaliai, nei CI.

| Failas | Testų | Ką tikrina |
|---|---|---|
| `AccountControllerIntegrationTest` | 4 | Sąskaitų sąrašas tik savo, naujos sąskaitos atidarymas, valiuta pagal IBAN, svetima sąskaita → 400 |
| `PaymentControllerIntegrationTest` | 4 | Pervedimas, mokėjimų istorija ir mokėjimas pagal ID rodo tik matomus mokėjimus, svetima sąskaita → 400 |
| `CurrencyControllerIntegrationTest` | 3 | Palaikomos valiutos, keitimų istorija tik savo, tuščia istorija |
| `AuthApiAcceptanceTest` | 1 | Pilnas srautas: `POST /api/auth/register` → `POST /api/auth/token` grąžina tokeną |
| `SaitynasGalutinisApplicationTests` | 1 | Visas Spring kontekstas pasikrauna |

Bendra testų paruošimo logika (vartotojų, sąskaitų, mokėjimų ir keitimų sukūrimas DB, tokeno gavimas, `Bearer` antraštė) iškelta į `ApiIntegrationTestSupport`.

Papildomai rankiniam API tikrinimui naudojama Postman aplinka (`postman/Saitynas Local.postman_environment.json`),
bet ji nėra automatizuoto testų rinkinio dalis.

### 2.3. Kas sąmoningai netestuojama

- **UI / E2E testai** (Selenium, Playwright) – nerašyti. Thymeleaf puslapiai yra plonas sluoksnis virš tų pačių
  servisų, kurie jau padengti unit ir integraciniais testais, todėl E2E testų kaina būtų didelė, o nauda maža.
- **Thymeleaf controller'iai** (`interfaces/web`) – padengta 49 %. Juose nėra verslo logikos, tik modelio užpildymas.
- **Tikras valiutų API** – testuose visada mock'inamas, kad testai nepriklausytų nuo interneto, API limitų ir rakto.

---

## 3. Kodo padengimas (Code Coverage)

Padengimas matuojamas **JaCoCo** įrankiu ir tikrinamas automatiškai kiekvieno build'o metu.

| Rodiklis | Reikšmė |
|---|---|
| **Minimali riba** | **80 % eilučių** (`LINE COVEREDRATIO`), `build.gradle` → `jacocoTestCoverageVerification` |
| **Dabartinis padengimas** | **89,7 % eilučių** (674 / 751), 86,8 % šakų, 87,1 % metodų, 100 % klasių |

Padengimas pagal paketus (paskutinis master CI paleidimas):

| Paketas | Eilučių padengimas |
|---|---|
| `interfaces/rest/assembler` | 100 % |
| `infrastructure/persistence` | 100 % |
| `infrastructure/security` | 98 % |
| `interfaces/rest` | 94 % |
| `application/service` | 93 % |
| `interfaces/rest/dto` | 91 % |
| `interfaces/validator` | 88 % |
| `domain/model` | 75 % |
| `interfaces/web` | 49 % |

Riba (80 %) atitinka 3 studentų komandos minimalų reikalavimą (≥ 80 % Code Coverage arba ≥ 50 prasmingų
Unit testų). Projektas tenkina abi sąlygas: 89,7 % eilučių padengimas ir 106 unit testai. CI riba nustatyta
lygiai ties reikalavimu, todėl bet koks pakeitimas, nukeliantis padengimą žemiau privalomo minimumo,
nepatenka į `master`.

---

## 4. CI/CD (GitHub Actions)

Konfigūracija: `.github/workflows/ci.yml`.

**Kada paleidžiama:** kiekvieną kartą padarius `git push` į bet kurią šaką ir sukūrus / atnaujinus Pull Request.

**Žingsniai:**

1. Kodo parsisiuntimas (`actions/checkout`)
2. Java 17 (Temurin) ir Gradle cache paruošimas
3. `./gradlew check` – paleidžia **visus** unit ir integracinius testus, sugeneruoja JaCoCo ataskaitą ir
   patikrina 80 % padengimo ribą
4. Padengimo lentelė įrašoma į run'o **Summary**
5. Testų ataskaita (`test-report`) ir padengimo ataskaita (`coverage-report`) įkeliamos kaip artifacts

**Kada pipeline'as krenta (raudonas):**

- bent vienas testas nepraeina → krenta `test` užduotis;
- eilučių padengimas mažesnis nei 80 % → krenta `jacocoTestCoverageVerification`.

Darbo eiga: kiekviena užduotis (`SCRUM-N`) daroma atskiroje šakoje, į `master` patenka tik per Pull Request,
kurio CI rezultatas žalias. Nesėkmės scenarijų demonstracija gynimui aprašyta `demo/README.md`.

---

## 5. Testų rašymo taisyklės

- Testo pavadinimas apibūdina elgesį: `veiksmas` + `rezultatas` + `sąlyga`, pvz.
  `transferRejectsAmountOneCentOverBalance`, `validateRejectsTokenSignedWithDifferentSecret`.
- Kiekviena kritinė klasė turi happy path, ribinių reikšmių ir negatyvių atvejų testus.
- Klaidų testai tikrina ne tik išimties tipą, bet ir **pranešimą** bei tai, kad **nebuvo šalutinio poveikio**
  (pvz. `verify(..., never()).save(...)`, tokenas nesugeneruotas).
- Pinigų sumos lyginamos su `isEqualByComparingTo`, kad `BigDecimal` mastelis (`10.0` vs `10.00`) nesukeltų klaidingų rezultatų.
- Unit testai nekelia Spring konteksto; integraciniai testai naudoja H2, o ne tikrą PostgreSQL.
- Testai nepriklauso nuo interneto, laiko zonos ar vykdymo tvarkos.

## 6. Kaip paleisti lokaliai

```bash
./gradlew test                  # visi testai + JaCoCo ataskaita
./gradlew check                 # testai + padengimo ribos patikrinimas (kaip CI)
```

Ataskaitos:

- testai: `build/reports/tests/test/index.html`
- padengimas: `build/reports/jacoco/test/html/index.html`
