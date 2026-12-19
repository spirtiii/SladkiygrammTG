# SladkiyGram — заметки для Claude

SladkiyGram — мод официального Telegram для Android (форк DrKLO/Telegram 13.4.6), плюс веб-версия.
Автор и владелец — tapokCLD (GitHub: spirtiii). Пишет по-русски, компьютера нет, только телефон
(Nothing Phone 2a, Android 14). Отвечай по-русски и коротко, как для экрана телефона.
Локально собрать APK нельзя (у владельца только телефон, а в облачной песочнице нет Android SDK):
всё проверяется сборкой в GitHub Actions.

## Как собирается и выпускается
- `.github/workflows/build.yml` собирается на каждый push в `main` (кроме путей из `paths-ignore`).
  Команда: `./gradlew :TMessagesProj_AppStandalone:assembleAfatStandalone`, только arm64-v8a.
  Сборка идёт 20–45 минут.
- Результат — релиз `build-<run_number>` с файлом `SladkiyGram.apk`. Текст релиза берётся из `sladkiy/release-notes.md`:
  обновляй его перед каждым пушем, который должен попасть к пользователю.
- Номер сборки записывается в `TMessagesProj/src/main/assets/sladkiy_build.txt`.
  По нему встроенный апдейтер (`SladkiyUpdater`) сравнивает версию с последним релизом
  и показывает окно «Обновить / Позже / Пропустить». Поэтому каждый релиз пользователи
  увидят как обновление: не пушь в `main` мелочи, которые не стоят обновления.
  Для коммитов без сборки пиши в сообщении `[skip ci]`.
- Подпись: свой ключ (alias `sladkiy`) лежит зашифрованным в `sladkiy/release.keystore.enc`.
  Пароль хранится в секрете `SIGN_PASSWORD`. Ещё есть секреты `API_ID` и `API_HASH`.
  **Никогда не меняй ключ, секреты и подпись**: иначе обновление поверх старой версии не встанет.
- Пакет `com.spirtiii.sladkiygram` (в `gradle.properties`), поэтому мод живёт рядом с обычным Telegram.
- Веб-версия: `web/sladkiy-web.patch` накладывается поверх Ajaxy/telegram-tt
  (коммит 37a8b9bbb9e62ca712076eb5a40799ebfd5405e9). `web.yml` выкладывает её на
  https://spirtiii.github.io/SladkiygrammTG/ (Node 24, `npx -y npm@12 install`).

## Перенос на новые версии Telegram
- `sladkiy/UPSTREAM` хранит коммит и версию upstream, на которых основан мод.
- `sladkiy/sladkiy.patch` — все изменения мода относительно upstream. Его накладывает
  `sladkiy/update.sh` (потом `finish.sh`). Раз в 3 дня это запускает задача по расписанию
  «Обновление SladkiyGram».
- **После любых изменений кода пересоздай патч**, иначе следующее автообновление их потеряет.
  Нужна ветка `master` с чистым upstream-коммитом из `UPSTREAM`; история `main` своя, сиротская:
  ```
  git fetch --depth 1 https://github.com/DrKLO/Telegram <коммит из UPSTREAM> && git branch -f master FETCH_HEAD
  git diff --binary master HEAD -- . ':(exclude)gradle.properties' ':(exclude)sladkiy' > sladkiy/sladkiy.patch
  ```
  Потом добавь патч в тот же коммит (`git commit --amend`) и пушь.

## Где что в коде
Все правки в файлах Telegram помечены комментарием `SladkiyGram`: `grep -rn SladkiyGram`.
Свои классы:

- `TMessagesProj/src/main/java/org/telegram/messenger/`:
  - `SladkiyConfig`: флаги — призрак, удалённые, реклама, снег, конфеты, ID, бесплатный перевод и голосовые.
  - `SladkiyCustom`: кастомизация — шапка, поле ввода, время с секундами, прозрачность и пометка удалённых, размер текста, частицы.
  - `SladkiyMotion`: размытие в движении и стиль/скорость переходов. Хуки стоят в `ActionBarLayout.startLayoutAnimation` и `setInnerTranslationX`.
  - `SladkiyUpdater`: проверка GitHub Releases, скачивание и установка APK.
  - `SladkiyThemes`: 10 сладких тем.
  - `SladkiyEdits`: «было:» под изменёнными сообщениями.
  - `SladkiyExtras`: скрытые чаты с PIN, `.hide`, `.stats`, шрифты, звуки, пузыри.
  - `SladkiyParticles`: живой фон.
  - `SladkiyBackup`: резервная копия и значки 🍬.
  - `SladkiyTranslate`: ML Kit с запасным онлайн-переводом.
  - `SladkiyLogoDrawable`: надпись в шапке.
  - `SladkiyPlugins`, `SladkiyJs` (Rhino, плагины .js), `SladkiyPython`: плагины.
  - `SladkiyPluginHooks`: хуки плагинов .plugin (запросы в `ConnectionsManager.sendRequestInternal`,
    обновления в `MessagesController.processUpdates/processUpdateArray`, отправка в `SendMessagesHelper.sendMessage`).
  - `SladkiyFeatures`: функции 6.0 и их флаги (prefs `sladkiy_features`): паника, размытие, PIN на чат, стили текста,
    повтор свайпом, проверка перед отправкой, счётчик, 3x, фото HQ, GIF→видео, профиль, панель, стекло, вибрация,
    эффекты на слова, питомец, форма аватарок, компактный список, анимация сообщений, своя тема (id 71/72).
  - `SladkiyEffects` (салют, сердечки, конфетти, снег), `SladkiyPet` (питомец).
  - `SladkiyVoice`: войсченджер (сдвиг высоты, робот, эхо, рация) на PCM с микрофона. Хуки: звонки —
    `JavaAudioDeviceModule.sgCaptureProcessor` в `TMessagesProj_Modules/webrtc` (вызов в `WebRtcAudioRecord`),
    при включённом эффекте `CallAudioDevice.getMode` форсирует Java-модуль; голосовые — `MediaController` и
    `AudioCapture`; кружки — `RoundVideoCodecRecorder` и `CameraView`.
- `TMessagesProj/src/main/java/org/telegram/ui/`:
  - `SladkiySettingsActivity`: настройки. Главный экран с разделами, раздел задаётся параметром `page`.
  - `SladkiyPluginsActivity`, `SladkiyStoreActivity`, `SladkiyHiddenActivity`.
- `TMessagesProj_AppStandalone/src/main/python/`:
  - `sladkiy_host.py`: Python-плагины через Chaquopy, проверка файла через AST без запуска.
  - `base_plugin.py`, `client_utils.py`, `android_utils.py`, `hook_utils.py`, `file_utils.py`, `markdown_utils.py`, `ui/`:
    совместимость с плагинами exteraGram `.plugin`. `hook_method` работает через Pine (`SladkiyHookBridge` в AppStandalone),
    хуки запросов/обновлений/отправки — через `SladkiyPluginHooks`. Поэтому в `proguard-rules.pro` стоит `-dontobfuscate`
    и `-keep class org.telegram.**`: без них плагины не найдут классы Telegram по именам.
- Встроенные плагины лежат в `TMessagesProj/src/main/assets/sladkiy_plugins/`. Магазин плагинов —
  `plugins/catalog.json` и файлы рядом, их приложение берёт через raw.githubusercontent.
  Список значков 🍬 — `plugins/sg_users.json`.
- Удалённые сообщения: `MessagesController` вызывает `SladkiyConfig.onDeleted`. Он шлёт
  `NotificationCenter.sladkiyMarkedDeleted`, а `ChatActivity` перерисовывает ячейки.
  Полупрозрачность — `sgFadeMul` в `ChatMessageCell`.

## Решения и ограничения
- Сохранять исчезающие и одноразовые фото и видео **не делаем**: это нарушает ожидания отправителя.
  Владелец просил дважды, ответ остаётся тем же.
- Реализовано на устройстве не всё проверено. Бесплатная расшифровка голосовых зависит от моделей,
  которые выдаёт сервер. Размытие в движении работает только на Android 12+.
- В песочнице `gh secret` недоступен через прокси, а запуск и просмотр сборок работают.
- В песочнице можно проверить компиляцию: Android SDK в /opt/android-sdk, нужны `local.properties` (sdk.dir, в .gitignore)
  и сабмодули `git submodule update --init --depth 1 TMessagesProj_Modules/media TMessagesProj_Modules/jlatexmath`. Команда:
  `ANDROID_HOME=/opt/android-sdk ./gradlew --no-daemon -Dorg.gradle.jvmargs="-Xmx8g" :TMessagesProj_AppStandalone:compileAfatStandaloneJavaWithJavac`.

## Предложено, но ещё не сделано (ждёт выбора владельца)
1. Действие на двойной тап по сообщению (ответить / копировать / переслать).
2. Таймер самоуничтожения своих сообщений.
3. Прослушать голосовое без отметки «прослушано».
4. Свои вкладки-папки с эмодзи.
5. Автосмена тёмной и светлой темы по времени.
6. Тема дня.
7. Шаблоны быстрых ответов.
8. Поиск по удалённым и изменённым.
9. Счётчик сообщений за день.
10. Конфетная анимация при отправке.
11. Пароль на приложение (отпечаток пальца).

Последний выпуск: 6.1 (войсченджер), сборка build-14.
