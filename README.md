# Saitynas_galutinis – internetinės bankininkystės sistema

[![CI](https://github.com/Kaludasi/Saitynas_galutinis/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/Kaludasi/Saitynas_galutinis/actions/workflows/ci.yml)

## Sistemos aprašymas

Spring Boot internetinės bankininkystės aplikacija, kurioje vartotojas gali:

- užsiregistruoti ir prisijungti (registracijos metu automatiškai atidaroma pirmoji sąskaita);
- atsidaryti papildomas sąskaitas skirtingomis valiutomis ir matyti jų likučius;
- atlikti mokėjimų pervedimus kitoms sąskaitoms (ta pačia arba skirtinga valiuta) ir matyti mokėjimų istoriją;
- keisti valiutą tarp savo sąskaitų pagal realų kursą iš išorinio valiutų API ir matyti keitimų istoriją.

Sistema turi dvi sąsajas:

- **Vartotojo sąsaja** (Thymeleaf + Bootstrap): `/login`, `/register`, `/main`, `/accounts`, `/payment`, `/currency`.
- **REST API** (`/api/...`) be būsenos (stateless), su HATEOAS nuorodomis ir `Bearer` tokenų autentifikacija.
  Dokumentacija – Swagger UI: `/swagger-ui.html`.

Architektūra suskirstyta sluoksniais: `domain` (modeliai, repozitorijos), `application` (verslo logika),
`infrastructure` (saugumas, JPA), `interfaces` (REST, web controller'iai, validacija).
Duomenų bazės schema valdoma Liquibase migracijomis.

Testavimo strategija, rizikos analizė ir testų piramidė aprašytos [QUALITY_STRATEGY.md](QUALITY_STRATEGY.md).

## Komanda

| Narys | Atsakomybės |
|---|---|
| Klaudijus Simokaitis | Projekto pradinė struktūra ir Liquibase; Spring Security, registracija ir API tokenų autentifikacija; perėjimas prie JPA; REST API architektūra (stateless, HATEOAS, DTO, cache taisyklės, OpenAPI / Swagger); sąskaitų susiejimas su vartotojais; REST integraciniai testai; saugumo ir HATEOAS assembler'ių unit testai; CI/CD pipeline (GitHub Actions); kodo refaktorinimas (SOLID, pavadinimai, JavaDoc); `QUALITY_STRATEGY.md` |
| Evelina Furmanova | Vartotojo sąsaja (Thymeleaf, Bootstrap): pagrindinis puslapis, navigacija, mokėjimų sąrašo ir pervedimo puslapiai, valiutos keitimo puslapis ir API; mokėjimų pervedimo ir konvertavimo logikos taisymai; valiutos keitimo ir valiutų kursų serviso unit testai |
| Tomas Čepukas | Mokėjimų (Payment) API ir jo integracinis testas; sąskaitų (Account) API ir testai; JaCoCo kodo padengimo ataskaita ir minimali riba; mokėjimų pervedimo unit testai (ribinės reikšmės ir negatyvūs atvejai) |

Komandą sudaro 3 studentai, todėl taikomas reikalavimas: **≥ 80 % Code Coverage arba ≥ 50 prasmingų Unit testų**.
Projektas tenkina abu reikalavimus: 89,7 % eilučių padengimas ir 106 unit testai.

## Reikalavimai

| Įrankis | Versija | Kam reikalingas |
|---|---|---|
| Java (JDK) | **17** | Programai ir testams (nustatyta `build.gradle` toolchain) |
| Gradle | 9.4.1 | Įdiegti nereikia – naudojamas projekto `gradlew` wrapper'is |
| Docker + Docker Compose | bet kuri naujesnė | PostgreSQL 16 duomenų bazei paleisti programą (testams **nereikia**) |
| Git | bet kuri | Projektui parsisiųsti |

Pagrindinės bibliotekos: Spring Boot 4.0.6 (Web, Security, Data JPA, HATEOAS, Thymeleaf), Liquibase,
springdoc-openapi, PostgreSQL; testams – JUnit 5, Mockito, AssertJ, Spring Boot Test (MockMvc), H2, JaCoCo.

## Paleidimas

### 1. Projekto parsisiuntimas

```bash
git clone https://github.com/Kaludasi/Saitynas_galutinis.git
cd Saitynas_galutinis
```

### 2. Priklausomybių įdiegimas

Visas priklausomybes Gradle parsisiunčia automatiškai. Norint jas parsisiųsti ir sukompiliuoti projektą iš anksto:

```bash
# Linux / macOS
./gradlew build -x test

# Windows (PowerShell)
.\gradlew.bat build -x test
```

### 3. Duomenų bazės paleidimas

```bash
docker compose up -d
```

Paleidžiamas PostgreSQL 16 (`localhost:5432`, DB `saitynas_db`, vartotojas `saitynas_user`, slaptažodis `saitynas_pass`).
Lentelės sukuriamos automatiškai per Liquibase pirmo programos paleidimo metu.

### 4. Programos paleidimas

```bash
# Linux / macOS
./gradlew bootRun

# Windows (PowerShell)
.\gradlew.bat bootRun
```

Programa pasiekiama adresu **http://localhost:8080**. Prisijungti galima su sukurtu demonstraciniu vartotoju
`admin` / `admin123` arba užsiregistravus nauju vartotoju per `/register`.

Swagger UI: **http://localhost:8080/swagger-ui.html**

### 5. Darbo pabaiga

```bash
docker compose down          # sustabdo DB (duomenys išlieka)
docker compose down -v       # sustabdo DB ir ištrina duomenis
```

## Testai ir kodo padengimas

Testams **nereikia** Docker ar PostgreSQL – integraciniai testai naudoja H2 atminties duomenų bazę,
o išorinis valiutų API testuose pakeičiamas mock'u.

| Komanda (Linux / macOS) | Windows (PowerShell) | Ką daro |
|---|---|---|
| `./gradlew test` | `.\gradlew.bat test` | Paleidžia visus unit ir integracinius testus ir sugeneruoja JaCoCo padengimo ataskaitą |
| `./gradlew check` | `.\gradlew.bat check` | Tas pats + patikrina, ar eilučių padengimas ≥ 80 % (lygiai taip pat kaip CI) |
| `./gradlew test --tests "*PaymentTransferServiceTest"` | `.\gradlew.bat test --tests "*PaymentTransferServiceTest"` | Paleidžia vieną testų klasę |

Ataskaitos po paleidimo:

- testų rezultatai: `build/reports/tests/test/index.html`
- kodo padengimas (HTML): `build/reports/jacoco/test/html/index.html`
- kodo padengimas (XML, CI): `build/reports/jacoco/test/jacocoTestReport.xml`

### Testų rinkinys

| Lygis | Testų | Įrankiai |
|---|---|---|
| Unit | 106 | JUnit 5, Mockito, AssertJ |
| Integraciniai / API | 13 | `@SpringBootTest`, MockMvc, H2 |
| **Iš viso** | **119** | |

Testų struktūra atitinka pagrindinio kodo paketus:

```
src/test/java/lt/viko/eif/ksimokaitis/saitynas_galutinis/
├── application/service/          # verslo logikos unit testai
├── infrastructure/security/      # tokenų, filtro ir autentifikacijos unit testai
├── interfaces/rest/              # REST API integraciniai testai (MockMvc + H2)
├── interfaces/rest/assembler/    # HATEOAS assembler'ių unit testai
└── interfaces/validator/         # validacijos unit testai
```

## CI/CD (GitHub Actions)

Konfigūracija: [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

Pipeline'as automatiškai paleidžiamas po kiekvieno `git push` (į bet kurią šaką) ir kiekvieno Pull Request:

1. paruošia Java 17 ir Gradle cache;
2. vykdo `./gradlew check` – visus testus, JaCoCo ataskaitą ir 80 % padengimo ribos patikrinimą;
3. įrašo padengimo lentelę į run'o **Summary**;
4. įkelia `test-report` ir `coverage-report` kaip artifacts.

Pipeline'as krenta, jei nepraeina bent vienas testas arba eilučių padengimas nukrenta žemiau 80 %.

### Paskutinio CI vykdymo rezultatas

| | |
|---|---|
| Šaka | `SCRUM-47` (Pull Request #52) |
| Commit | `0ad6517` (SCRUM-47: extend unit tests for account and registration) |
| Data | 2026-12-23 |
| Rezultatas | ✅ **success** – visi 119 testų praėjo, 0 klaidų |
| Eilučių padengimas | **89,7 %** (674 / 751), riba 80 % |
| Nuoroda | [GitHub Actions run #51367574650](https://github.com/Kaludasi/Saitynas_galutinis/actions/runs/51367574650) |



Aktualią būseną visada rodo ženklelis šio failo viršuje ir
[Actions skiltis](https://github.com/Kaludasi/Saitynas_galutinis/actions/workflows/ci.yml).

## Darbo eiga

Kiekviena užduotis daroma atskiroje `SCRUM-N` šakoje, commit'o žinutė rašoma formatu
`SCRUM-N: <aprašymas>`, o į `master` pakeitimai patenka tik per Pull Request su žaliu CI rezultatu.
