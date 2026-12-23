# CI/CD demo gynimui (šaka `SCRUM-51`)

Ši šaka **nemerginama į master**. Ji specialiai turi du „blogus“ pakeitimus, kad gynimo metu
būtų galima parodyti, kaip GitHub Actions sustabdo blogą kodą:

| Failas | Problema | Kur krenta pipeline'as |
|---|---|---|
| `src/test/java/.../demo/CiDemoFailingTest.java` | Testas tikisi `108.50`, nors teisingas rezultatas `108.55` | **Run tests** → `test` |
| `src/main/java/.../application/service/AccountStatementService.java` | Nauja funkcija be jokių testų (~115 eilučių) | **Run tests** → `jacocoTestCoverageVerification` (padengimas ~77 % < 80 %) |

Gradle sustoja ties pirma klaida, todėl iš pradžių matomas tik nepraeinantis testas.

## Demonstracijos eiga

### 1. Nepraeinantis testas (šaka jau raudona)

GitHub → **Actions** → paskutinis `SCRUM-51` run'as:

- raudonas žingsnis **Run tests**, `CiDemoFailingTest > exchangeAmountIsRoundedToTwoDecimals FAILED`;
- artifact'e `test-report` matosi, kuris testas ir kodėl nepraėjo.

### 2. Per mažas padengimas

Testas „pataisomas“ (ištrinamas), bet funkcija be testų lieka:

```powershell
git checkout SCRUM-51
git pull
git rm src\test\java\lt\viko\eif\ksimokaitis\saitynas_galutinis\demo\CiDemoFailingTest.java
git commit -m "SCRUM-51: remove failing demo test"
git push
```

Rezultatas: visi testai praeina, bet pipeline'as vis tiek raudonas – krenta
`jacocoTestCoverageVerification`, o run'o **Summary** lentelėje matosi, kad eilučių padengimas žemiau 80 %.

### 3. (Nebūtina) Grąžinti į žalią

```powershell
git rm src\main\java\lt\viko\eif\ksimokaitis\saitynas_galutinis\application\service\AccountStatementService.java
git commit -m "SCRUM-51: remove untested demo service"
git push
```

Rezultatas: pipeline'as vėl žalias.
