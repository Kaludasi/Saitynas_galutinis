# CI/CD demo gynimui

Šiame aplanke esantys failai **nekompiliuojami ir nepaleidžiami** (jie ne `src/` aplanke),
todėl master pipeline'as lieka žalias. Gynimo metu jie kopijuojami į `src/` ir push'inami,
kad būtų parodyta, kaip GitHub Actions sustabdo blogą kodą.

Abu scenarijai daromi atskiroje demo šakoje, **nemerginant jos į master**.

```powershell
git checkout master
git pull
git checkout -b demo/ci-failure
```

## 1. Nepraeinantis testas

```powershell
mkdir src\test\java\lt\viko\eif\ksimokaitis\saitynas_galutinis\demo
copy demo\failing-test\CiDemoFailingTest.java src\test\java\lt\viko\eif\ksimokaitis\saitynas_galutinis\demo\
git add src
git commit -m "DEMO: add failing test"
git push -u origin demo/ci-failure
```

Tikėtinas rezultatas: GitHub Actions → raudonas žingsnis **Run tests**
(`CiDemoFailingTest > exchangeAmountIsRoundedToTwoDecimals FAILED`, tikėtasi `108.50`, gauta `108.55`).
Artifact'e `test-report` matosi, kuris testas nepraėjo.

## 2. Per mažas padengimas

Pašalinamas nepraeinantis testas ir pridedama nauja funkcija be testų:

```powershell
git rm -r src\test\java\lt\viko\eif\ksimokaitis\saitynas_galutinis\demo
copy demo\low-coverage\AccountStatementService.java src\main\java\lt\viko\eif\ksimokaitis\saitynas_galutinis\application\service\
git add src
git commit -m "DEMO: add statement service without tests"
git push
```

Tikėtinas rezultatas: visi testai praeina, bet krenta žingsnis **Run tests** ties
`jacocoTestCoverageVerification`: eilučių padengimas nukrenta nuo ~89 % iki ~77 %,
o minimali riba yra 80 % (`build.gradle`). Padengimo lentelė matosi run'o **Summary** skiltyje.

## 3. Sutvarkymas

```powershell
git checkout master
git branch -D demo/ci-failure
git push origin --delete demo/ci-failure
```
