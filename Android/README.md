# DuoVersus — нативный Android (Kotlin + Jetpack Compose)

Перенос одностраничного веб-приложения `v5_4_13.html` (Capacitor) на нативный стек.
Приложение работает **без HTML/Capacitor/WebView**: весь интерфейс — Compose, логика — Kotlin.

## Что перенесено

- **Аккаунт Firebase** (проект `zagadki-2b560`, инициализация без `google-services.json`):
  вход/регистрация по email, сброс пароля, подтверждение почты, смена пароля, выход.
- **Профиль**: ник, юзернейм, аватар (сжатие в JPEG 128px, data-URL — как в вебе),
  публичная визитка `publicProfiles`.
- **Друзья и заявки**: поиск по ID/username/нику, добавление, принятие/отклонение,
  удаление, приглашения в комнаты (`invites`), личные чаты (`chats`) в реальном времени.
- **Комнаты и WebSocket-синхронизация** с `wss://riddle-duel.onrender.com`:
  роль хост/гость, reconnect, watchdog, resync, общий чат комнаты, единые ID комнат режимов.
- **5 режимов**:
  - Загадки — 6 раундов, 3 попытки, 4 уровня, таймер, очки, пауза, оверлей результата, реванш;
  - Шашки — русские шашки, обязательное взятие, турецкий удар, серии взятий, дамки, гость ходит сам;
  - Слова — очередь ходов, буква по последнему слову, словарь (175 слов + любые буквенные), красная тревога + вибрация;
  - Правда или действие — бутылочка, фазы, пресеты, РП-чат;
  - Смотреть вместе — YouTube (android-youtube-player) и прямые видео (ExoPlayer), синхронизация, чат.
- **Музыка меню** — `raw/piano.mp3`, громкость 0.16, зацикливание.
- **Иконка** DuoVersus (адаптивная + legacy), название `DuoVersus`, сплэш.
- Подпись тем же ключом, что у прежних сборок Capacitor
  (SHA-256 `70:27:30:...:02:06`) — APK ставится поверх v14 с сохранением данных.
- applicationId сохранён: `ru.tima.duelzagadok`.

## Сборка

GitHub Actions `.github/workflows/build-apk.yml` (`workflow_dispatch` и push в `main`):
- Java 17, Android SDK platform 35, build-tools 35.0.0;
- `./gradlew testDebugUnitTest` и `./gradlew assembleDebug` в каталоге `Android`;
- артефакт `DuoVersus-debug-apk`.

Локально: `cd Android && ./gradlew assembleDebug` (нужны JDK 17 и Android SDK).

## Тесты

23 JVM-теста логики режимов (`Android/app/src/test/.../GameLogicTest.kt`):
нормализация ответов, выбор загадок, правила шашек (взятие, дамки, турецкий удар, серии),
слова (буква, повтор, словарь), бутылочка и РП, разбор YouTube/видео-ссылок.

## Структура

- `ui/` — Compose: тема, компоненты, навигация, экраны.
- `ui/screens/` — Menu, Riddle, Checkers, Words, Tod, Watch, Account, Friends/Requests/Chat.
- `game/` — платформенно-независимые движки и встроенные данные (`GameData`).
- `core/` — FirebaseInit, AccountRepository, FriendsRepository, RoomSocket, RoomModels,
  RoomStore, GameController.
- `audio/` — музыка меню.
