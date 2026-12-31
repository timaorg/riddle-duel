# DuoVersus — нативный Android (Kotlin + Jetpack Compose)

Перенос одностраничного веб-приложения `v5_4_13.html` (Capacitor) на нативный стек.
Полный функциональный паритет: Firebase Auth/Firestore (вход, регистрация, профиль,
друзья, заявки, чаты, приглашения), комнаты и WebSocket-синхронизация
(`https://riddle-duel.onrender.com`), 5 режимов (загадки, слова, шашки,
«Правда или действие», «Смотреть вместе»), музыка меню, иконка, название DuoVersus.

## Сборка

Локально: `./gradlew assembleDebug` (нужен Android SDK, JDK 17).
CI: GitHub Actions `build-apk.yml` — собирает debug APK и публикует артефакт
`DuoVersus-debug-apk`.

Подпись: `app/keystore/debug.keystore` (тот же ключ, что у прежних сборок v14,
SHA-256 `70:27:30:...:02:06`) — новый APK ставится поверх старого Capacitor-приложения.

## Состав пакета

- `ru.tima.duelzagadok` — applicationId сохранён от прежней версии.
- `ui/` — Compose UI: тема, навигация, экраны.
- `game/` — платформенно-независимые движки режимов (проверяются JVM-тестами).
- `core/` — Firebase, WebSocket, хранилище, модели протокола.
- `audio/` — музыка и звуковые эффекты.
