# Завдання 25: тестування застосунку (просунутий рівень)

Завдання виконано на підсумковому застосунку **MicrogridEMS**, бо комплексне тестування має сенс для готового продукту, а не для окремої демонстрації.

* Репозиторій: https://github.com/xaarlox/MicrogridEMS
* Опис тестів, сценаріїв, запуску й звітів: [TESTING.md](https://github.com/xaarlox/MicrogridEMS/blob/main/TESTING.md)

Що додано:
* `app/src/test/.../domain/edge/`: параметризовані тести граничних значень (валідатори, межі EN 50160), property-based перевірка інваріантів EMS-диспетчера на 20 000 випадкових ситуацій, стрес-тест симуляції на 30 діб для 16 комбінацій аварій;
* `MicrogridEngineVirtualTimeTest`: асинхронний рушій у віртуальному часі (`runTest`, `advanceTimeBy`), зокрема нестандартна умова «диск заповнено»;
* `app/src/androidTest/`: `EngineRoomIntegrationTest` (рушій → реальний Room) та `AppEndToEndTest` (повний застосунок через `MainActivity`);
* покриття коду JaCoCo (`enableUnitTestCoverage` / `enableAndroidTestCoverage`);
* автоматизація: `.github/workflows/tests.yml` (JVM-тести + емулятор, публікація звітів).

Разом: 213 JVM-тестів і 18 інструментальних.
