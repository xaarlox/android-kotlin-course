# Завдання 27: підготовка до релізу (просунутий рівень)

Реліз готується для підсумкового застосунку **MicrogridEMS**.

* Репозиторій: https://github.com/xaarlox/MicrogridEMS
* Покроковий опис збірки, підпису, перевірки й публікації: [RELEASE.md](https://github.com/xaarlox/MicrogridEMS/blob/main/RELEASE.md)

Що зроблено:
* `targetSdk` 34 → 36: з 31.08.2026 це обов'язкова вимога Google Play;
* R8 через DSL AGP 9.3+ (`optimization { enable = true }`) і keep-правила для Gson-DTO;
* `signingConfigs.release` з `keystore.properties` або GitHub Secrets (секрети не в Git);
* build flavors `dev` / `prod`, окрема назва й логування для dev;
* `.github/workflows/release.yml`: тести → підписані AAB і APK → перевірка `apksigner` → артефакти з `mapping.txt`;
* метадані для Google Play (`fastlane/metadata/android/uk`, `en-US`), політика конфіденційності, відповіді для Data safety;
* план перевірки на пристроях (матриця API 24–36) і презентація проєкту.
