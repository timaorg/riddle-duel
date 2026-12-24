Пакет «Дуэль загадок» — RoomBus + server.js + Capacitor APK

Файлы в архиве:
1. server.js — готовый WebSocket-сервер (Node.js + ws), лимит 2 игрока, проверка раунда/хода, чат, ping/pong.
2. package.json — зависимости для запуска сервера (npm install && npm start).
3. capacitor.config.ts — конфиг Capacitor с androidScheme: 'https'.
4. build-apk.yml — GitHub Actions workflow (.github/workflows/build-apk.yml) для сборки app-debug.apk в облаке.

Примечание по HTML:
Присланный файл v5_4_3_3.html в контексте обрывается внутри RIDDLES_BY_LEVEL.logic[0].h (не хватает остатка объекта загадок, части renderCheckers и обработчиков событий). В ответе приведён полный список недостающих функций/ID, готовый RoomBus + newWordsRoom, server.js и инструкции по APK.
