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
- Движок VPN `libsgvpn.so` собирает шаг «Движок VPN» из `sladkiy/vpn` (Go, версии закреплены в `go.mod` и `go.sum`). В git его нет.
  Локально: `ANDROID_HOME=/opt/android-sdk bash sladkiy/vpn/build.sh`.
- Пакет `com.spirtiii.sladkiygram` (в `gradle.properties`), поэтому мод живёт рядом с обычным Telegram.
- Веб-версия: `web/sladkiy-web.patch` накладывается поверх Ajaxy/telegram-tt
  (коммит 37a8b9bbb9e62ca712076eb5a40799ebfd5405e9). `web.yml` выкладывает её на
  https://spirtiii.github.io/SladkiygrammTG/ (Node 24, `npx -y npm@12 install`).
  Свои модули лежат в `src/sladkiy` (config, apply, ghost, candy, live, motion.scss, themes, sounds) и `public/sg-intro.js` (заставка).
  Панель — `sections.ts` (что в ней есть, названия как в приложении) и `panel.ts` (как рисуется). `watch.ts` следит за входом, блокировкой, паникой и размытием.
  Хранение: `saved.ts` (удалённые и изменённые, при код-пароле зашифровано), `privacy.ts` (скрытые, PIN, «Двойное дно»; в копию `backup.ts` не попадают).
  Звонок: `callFx.ts`, `mic.ts`, `voiceWorklet.js`, `camera.ts`, `people.ts` (фон), `CallPanel.tsx`. Новый список чатов или людей проверяй через `isConcealed`.
  Окна мода открывают сигналы из `ui.ts`, рисует `SladkiyLayers`: `LookModal`/`look.ts` — конструктор и файл `.sglook` (формат общий с `SladkiyLook.java`),
  `FindModal`/`find.ts` — «Найди мне» (сначала загруженное, потом до 14 запросов к поиску Telegram), `Timeline` — «Машина времени» (`sladkiyTime.ts`).
  Разбор запроса `findQuery.ts` повторяет `SladkiyFindQuery.java`, словарь переносит `python3 sladkiy/words.py <telegram-tt>/src/sladkiy/findWords.json`.
  Новый запрос к серверу: добавь метод в `src/lib/gramjs/tl/static/api.json` и запусти `npm run gramjs:tl`.
  `components/common/helpers/waveform.ts` грузится и в фоновом потоке, где нет `window`: код мода туда не импортируй, рисование передаётся опцией `sweet`.
  Проверка типов: `node --max-old-space-size=8192 node_modules/typescript/bin/tsc -p tsconfig.app.json --noEmit` (без лимита памяти падает).
  Веб можно выложить отдельно от приложения: в `main` должны попасть только `web/**` и `web.yml`, тогда APK не собирается.
- Программа для Windows: папка `tauri` в патче веба, `desktop.yml` собирает страницы, кладёт их внутрь программы, ставит её на Windows и проверяет
  (`web/desktop/check.ps1`). Страницы отдаёт свой сервер на `localhost:47823`: порт не меняй, за ним хранится вход в аккаунт.
  С сайта программа не грузится: Microsoft SmartScreen пометил `spirtiii.github.io` как фишинг. Защиту в программе не отключай, обходи только через жалобу в Microsoft.
  Из `claude/**` только проверка, из `main` (или руками) — релиз с тегом `windows` и постоянной ссылкой, номер `1.0.<сборка>` ищет `src/sladkiy/desktopUpdate.ts`.
  После изменений веба запускай `desktop.yml` из `main` руками, сама программа с сайтом не обновляется. Снимок сайта в Edge и Chrome — артефакт `site`.
  Этот релиз **не latest**: по последнему приложение на Android ищет обновление. Ссылки `tg://` у обычного Telegram не забираем.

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
  - `SladkiyConfig`: флаги — призрак (`allow(req)` пропускает запрос мимо него: одноразовые отмечаем открытыми всегда), удалённые, реклама, снег, конфеты, ID, бесплатный перевод и голосовые.
  - `SladkiyCustom`: кастомизация — шапка, поле ввода, время с секундами, прозрачность и пометка удалённых, размер текста, частицы.
  - `SladkiyMotion`: размытие в движении и стиль/скорость переходов. Хуки стоят в `ActionBarLayout.startLayoutAnimation` и `setInnerTranslationX`.
    Там же каскад строк списков (`cascade`, хуки в `UniversalRecyclerView` и `DialogsRecyclerView`).
  - `SladkiyCandy`: конфета с иконки кодом и её движения. Её рисуют `SladkiySplash` и `SladkiyIntroCandy` (экран входа);
    системная заставка `res/drawable/sg_splash_icon.xml` повторяет те же пропорции: меняешь одно — меняй и другое.
    Одноцветный силуэт для крутилок — `drawFlat`/`spin` (хуки в `RadialProgressView`, `MediaActionDrawable`, `PullForegroundDrawable`).
  - `SladkiyCrash`: отчёт о вылете (`files/sladkiy_crash.txt`), окно при следующем запуске. Если приложение падает два раза подряд
    в первые 20 секунд, отчёт открывает `SladkiyCrashActivity` в процессе `:sgcrash`, где клиент не запускается.
    Таблица имён R8 для чтения отчётов — артефакт `mapping` у сборки в Actions.
  - `SladkiyArchive`: собирает удалённые и изменённые из базы Telegram по сохранённым номерам. Экран — `SladkiyArchiveActivity`.
    Скрытые чаты, чаты под PIN и исчезающие сообщения туда не попадают.
  - `SladkiyBurst`: взрыв конфет, сердечек или искр (отправка, заставка). С новогодней темой вместо конфет мандарины и снежинки.
  - `SladkiyUpdater`: проверка GitHub Releases, скачивание и установка APK.
  - `SladkiyThemes`: 29 сладких тем (новогодняя, id 75, стоит отдельной широкой карточкой) — рисованный фон (`assets/sladkiy_themes`) и палитра на всё приложение. Хуки в `Theme.java`:
    `fillAccentColors` (серые цвета стандартной темы переходят на палитру), `createBackgroundDrawable` и `getThemedWallpaper` (фон
    узнаётся по цветам, свои обои пользователя главнее). Выбор — `Components/SladkiyThemePicker`.
    Исходники рисунков и цветов — `sladkiy/art`: `themes.json`, `art.js`, `node render.js out` рисует WebP,
    `python3 check.py` проверяет контраст и сверяет цвета с Java. Меняешь тему — меняй её и в приложении, и в вебе.
    Сцены семи тем 10.0 лежат в `more.js`, шести тем 11.0 — в `summer.js`, пяти тем 13.0 — в `dream.js`, питомцы — в `pets.js` (`node render.js pets`), значки, круглые кнопки и «печатает…» — в `icons.js` (`node render.js icons`, порядок значков общий с `SladkiyIcons.java` и `skins.scss`).
    Для новой темы нужно всё сразу: рисунок, живой слой, украшения, значки, кнопка, окно профиля, цвета заставки, вуаль, фон для камеры, питомец и звук, в приложении и в вебе, а в приложении ещё иконка.
  - Иконки приложения под темы: конфета темы из `sladkiy/art/launcher.js`, `node render.js launcher` пишет их сразу в `res/mipmap-*`.
    В манифесте у каждой свой `activity-alias` (`Sg<Тема>Icon`), список и включение — `LauncherIconController`, выбор — `Components/SladkiyIconSheet`.
    `setIcon` сначала включает новую и только потом гасит старую: иначе приложение пропадёт с экрана телефона. Имена `activity-alias` не меняй: у кого иконка выбрана, та исчезнет.
  - `SladkiyLive`: живой фон темы поверх рисунка (огоньки, звёзды, капли, неон, снег), 30 кадров в секунду, хук в `SizeNotifierFrameLayout`.
    Выключатель — `liveBg` в `SladkiyFeatures`, при энергосбережении замирает сам. Точки и картинки (`live.json`, `*-live.webp`) делает
    `node render.js live`: запускай сразу для всех тем, он перезаписывает `live.json` целиком. В вебе то же самое в `live.ts` и `LiveLayer.tsx`.
    Касание и наклон (`liveTouch`): предметы из `toys` качаются, по небу летят звёзды, снег сносит. Касание только подслушивается, списку и кнопкам оно не мешает; в вебе — `liveTouch.ts`.
  - «В цвет темы» (каждое выключается отдельно, работает только со сладкой темой): `SladkiyIcons` (значки вкладок и кнопок чата, «печатает…»), `SladkiyLock` (экран блокировки: только вид,
    код проверяет `PasscodeView`, поэтому «Двойное дно» он не выдаёт), `SladkiyVoiceWaves` (волны и искры, общие у звонка и записи голосового), `SladkiyProfileArt` (рисунок за аватаркой).
    В вебе: `skins.scss`, `useSkin.ts`, `TypingBits`, `LockBackdrop`, `LockKeys`, `RecordWaves`, `ProfileArt`; общий холст — `backdrop.ts`, волны — `voiceWaves.ts`, цвета — `colors.ts`.
    Меню и шапку чата не перерисовываем ни там, ни там. Под замком панель мода в вебе спрятана (`sg-locked`).
  - Из материала темы (11.0, каждое выключается во «Внешнем виде»): `SladkiyScatter` (удалённое рассыпается), `SladkiyVoiceFill` (полоска голосового).
    `SladkiyBeat`: живой фон под музыку, такт берёт из звука плеера. В вебе — `scatter.ts`, `voiceFill.ts`, `beat.ts`.
  - `SladkiyAmbient`: тихий звук темы в открытом чате (`assets/sladkiy_sounds`, в вебе `ambient.ts` и `public/sg-amb`). Молчит при музыке, голосовом, записи и звонке, по умолчанию выключен. Файлы раскрывает `SladkiyPcm` (общий со звуками в звонке).
  - `SladkiyPet`, `Components/SladkiyPetPreview`: питомец темы, картинки из `pets.js`. В «Картинке из переписки» питомцы заменяют людей, когда имена спрятаны.
  - `SladkiyShot` (рисует), `SladkiyShotActivity` (экран): «Картинка из переписки», вход из выделения и из меню «SladkiyGram» в чате. В вебе — `shot.ts`, `shotData.ts`, `ShotModal.tsx`.
    Что можно брать, решают `forbidden` и `allowed` (в вебе `getShotBan`, `isShotAllowed`): исчезающие, одноразовые, защищённые сообщения и секретные чаты не попадают никогда.
  - `SladkiyYear`: итоги года по своим сообщениям из базы телефона (в январе — за прошлый год). Скрытые, секретные чаты, чаты под PIN
    и «Избранное» не входят. Открытка — `Components/SladkiyYearCard`, экран — `SladkiyYearActivity`, фон `year.webp` из `art.js`. В вебе их нет: там нет базы сообщений.
  - `SladkiyEdits`: «было:» под изменёнными сообщениями.
  - `SladkiyExtras`: скрытые чаты с PIN, `.hide`, `.stats`, шрифты, пузыри, звуки (мелодии `res/raw/sg_n_*`, наборы чата `sg_c_*_in/out`).
  - `SladkiyParticles`: живой фон.
  - `SladkiyBackup`: резервная копия и значки 🍬. Новый файл настроек (prefs) добавляй в `PREFS`, иначе он не попадёт в копию.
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
  - `SladkiyChatTools`: единый пункт «SladkiyGram» в меню ⋮ чата (новое для чата добавляй туда, а не отдельными пунктами),
    шаблоны ответов, действие на двойной тап.
  - `SladkiySummary`: пересказ на устройстве, расшифровку голосовых берёт через `TranscribeButton.requestForSummary`.
  - `SladkiyCamera`: фильтры (матрица цвета через uniform `sgMatrix`/`sgOffset`) и маски (`GlOverlay` вызывает `SladkiyMaskEngine`).
    Хуки: `CameraView` (только при `sgEffects`), `RoundVideoOverlayRenderer`, `ChatAttachAlertPhotoLayout`, `InstantCameraView2`.
  - `SladkiyMaskEngine`: маски по сетке лица (468 точек ML Kit плюс кольцо вокруг), до четырёх людей сразу: грим, мех, 3D-детали, искажения, частицы изо рта.
    Кружок рисуется дважды (в видео и на экран, размеры разные): `Found` хранит точки в пикселях уменьшенного кадра, `size()` переводит лица под нужный размер. Без этого маски летают мимо лица.
    ML Kit отдаёт до двух лиц и не видит мелких и лежащих: остальных ищет `Finder` по вырезкам и поворотам.
    Сюда приходит только готовый кадр, уже с фоном: сбой движка не должен показать комнату. Близнец в вебе — `maskEngine.ts`: файлы, шейдеры и порядок общие.
    Маски описаны в `sladkiy/art/masks`: `list.js` (список), `shapes.js` (детали), `paint.js` (грим), `shaders.js`. `node build.js` собирает `assets/sladkiy_masks`,
    их же копируй в `public/sg-masks` веба. Смотреть — `look.js` на нарисованных лицах из `doll.js`, фото людей не бери. Имена в `SladkiyCamera.MASKS` и `masks.ts` должны совпадать со списком.
    Маски из Snapchat взять нельзя: они закрыты.
  - `SladkiyPins`: закрепы сверх лимита, хранятся локально. `SladkiyMonet`: тема Material You.
  - `SladkiyHome`: рисунок темы за списком чатов и украшения у чатов (по желанию, «Внешний вид»). Рисунки делает `node render.js home`,
    насколько их прикрыть — `sladkiy/art/veil.py`. Пример в настройках — `Components/SladkiyHomePreview`. В вебе то же: `themes.ts`, `decor.ts`, `motion.scss`.
  - `SladkiySplashColors`: системная заставка в цвет темы. Стили `values-v31/sg_splash.xml` пишет `sladkiy/art/splash.py`: после правки цветов запусти его.
  - Тема слетала из-за ночного режима Telegram («как в системе» по умолчанию): при запуске он ставил свою. Выбор сладкой темы выключает
    его и сохраняется сразу (`SladkiyThemes`, закрепление выбора рядом с `AUTO_NIGHT_TYPE_NONE`).
  - `SladkiyMusic`, `SladkiyEqualizer` (обработчик звука в ExoPlayer), `SladkiyMusicActivity`, `Components/SladkiyPlayerSheet`, `SladkiyEqualizerSheet`,
    `SladkiyTrackCell`, `SladkiyCover`: плеер музыки из чатов. Играет обычный `MediaController`.
  - `SladkiyCall` (звуки в микрофон звонка), `SladkiyCallCamera` (маски, фильтры, фон между камерой и WebRTC), `Components/voip/SladkiyCallPanel`:
    панель звонка. Камера ни при каком сбое не должна показать комнату, если выбран фон: картинка просто замирает.
  - `SladkiyCallScene`: живой экран звонка (рисунок темы, волны и искры от голоса). Живёт внутри `VoIpGradientLayout`, громкость получает из `VoIPFragment`.
    Надписи звонка белые, поэтому светлые рисунки умножаются на тёмный тон темы. В вебе то же самое в `callScene.ts`.
  - `SladkiyCaptions`, `Components/voip/SladkiyCaptionsView`: субтитры в личном звонке и их перевод. Звук собеседника берётся на пути в динамик, распознаёт движок самого Telegram
    (`ui/Dictation`, модели раздаёт его сервер). Ничего не сохраняется и не отправляется.
  - `SladkiyPhotoText`: перевод надписей поверх фото, пункт в меню `PhotoViewer`. ML Kit читает только латиницу.
  - `SladkiyClean`, `Components/SladkiyCleanSheet`: «Чистое фото». Пятно собирается из горстки цветов со случайным сдвигом, поэтому обратно его не восстановить: обычным размытием не заменяй.
    `withoutPlace` убирает место съёмки и номера камеры из фото, которые уходят файлом. В вебе — `cleanPhoto.ts` (байты снимка, картинка не пережимается); закрывать лица там не умеем.
  - `SladkiyGuard` (окна и хуки), `SladkiyGuardText` (правила, чистая Java): «Антимошенник». В вебе — `guard.ts`, `guardText.ts`: правила должны давать одинаковые ответы.
    Только предупреждает, никогда не запрещает. Лишняя тревога хуже пропуска: новый настоящий сайт, на который ругается зря, добавляй в `KNOWN`. Спрятанные чаты в предупреждение не попадают.
  - `SladkiyLyrics` (загрузка), `SladkiyLyricsText` (разбор LRC и названий, чистая Java, в вебе `lyricsText.ts`), `Components/SladkiyLyricsView`: текст песни в плеере.
    Берём из самого файла, потом из открытой базы LRCLIB: туда уходят только название, исполнитель и длина, и только пока текст открыт.
  - `SladkiyDouble`: «Двойное дно», экран `SladkiyDoubleActivity`. Свой файл `sladkiy_double` в `SladkiyBackup.PREFS` не добавляй: копия выдала бы второй код.
    Новый экран со списком чатов или людей проверяй через `SladkiyDouble`, иначе спрятанные чаты всплывут.
  - VPN: `SladkiyVpn` (список серверов, включение при входе, вызовы из интерфейса), `SladkiyVpnService` (сам VPN в процессе `:sgvpn`), `SladkiyVpnCore` (вход в `libsgvpn.so`),
    `SladkiyVpnKey` (разбор ключей в настройки Xray или AmneziaWG), `SladkiyVpnStore`, `SladkiyVpnTile` (плитка), `SladkiyVpnRoad` (рисунок), экран — `SladkiyVpnActivity`.
    Своих серверов нет и публичные «бесплатные» не вшивай: ключ приносит человек. Ключи — секрет: лежат в `noBackupFilesDir`, не должны попасть в `SladkiyBackup`, отчёты и логи.
    Чужой VPN сами не выключаем (`foreign`). Android не рвёт старые соединения, когда VPN включился: это делает `sgReconnect` в `ConnectionsManager.java` и `.cpp`.
  - `SladkiyLight`: лёгкий режим, вручную или от заряда. Работает через `LiteMode.getValue`, свои настройки человека не меняет. Новый постоянно двигающийся эффект проверяй через `LiteMode`.
    В вебе — `light.ts`: `calmDown` подменяет настройки анимаций клиента, эффекты мода спрашивают `isLight`/`isStill`.
  - `SladkiyPluginGuard`: если вылет случился из-за плагина, следующий запуск идёт без плагинов. Виновника ищет по стеку и по метке `files/sladkiy_plugin_now`,
    которую ставит `sg_guard.py` на время работы плагина. Вылеты без плагина в стеке и без метки плагины не трогают. `SladkiyTombstone` читает отчёты о падениях нативного кода.
    Новый вызов кода плагина оборачивай в `sg_guard.running(pid)`, а отложенный — в `sg_guard.bind`.
  - `SladkiyDelivery`: служба фоновой доставки (по желанию).
  - `SladkiyVibration`: ритмы вибрации (чаты, звонки, события), экран `SladkiyVibrationActivity`, свой ритм — `Components/SladkiyVibrationSheet`.
    Хуки: `NotificationsController`, `VoIPService`, `VoIPPreNotificationService`, `ChatActivity`.
  - `SladkiyRules`: правила «если → то» и режимы (плитка в шторке — `SladkiyModeTile`). Хуки: `MessagesController`, `NotificationsController`.
    Экран — `SladkiyRulesActivity`, карточка — `Components/SladkiyRuleCard`.
  - `SladkiyLook`: «Собери свой Telegram» — порядок вкладок, кнопок шапки, меню сообщения и вложений (prefs `sladkiy_look`) и файл вида `.sglook`.
    Пересобираешь экран через `clearViews()` — верни ему окно (`setParentLayout`), как в `ViewPagerActivity.sgRebuildAt`: иначе жест «назад» роняет приложение.
    Файл друга проверяет `check`, незнакомое отбрасывается. Доска — `Components/SladkiyLookBoard`, экран — `SladkiyLookActivity`.
    Хуки: `MainTabsActivity`, `ViewPagerActivity.sgRebuildAt`, `GlassTabView.sgButton`, `ChatAttachAlert`, `ChatActivity.fillMessageMenu`/`sgAddHeaderButtons`, `AndroidUtilities.openDocument`.
  - `SladkiyFind`, `SladkiyFindQuery` (разбор запроса, чистая Java), `SladkiyFindPhotos` (метки фото через ML Kit, своя база `sladkiy_find.db`):
    «Найди мне», экран — `SladkiyFindActivity`. Скрытые, секретные чаты, чаты под PIN и исчезающие сообщения не ищутся.
- `TMessagesProj/src/main/java/org/telegram/ui/`:
  - `SladkiyPluginEditorActivity`: редактор плагинов. `SladkiySplash`: заставка, на Android 12+ подхватывает системную и красит волну в цвет темы (`SladkiyCandy.palette`). `Components/SladkiyCameraPicker`: панель фильтров и масок. `Components/SladkiyAnimPreview`: живой пример анимаций.
  - `SladkiySettingsActivity`: настройки. Главный экран с разделами, раздел задаётся параметром `page`.
  - `SladkiyPluginsActivity`, `SladkiyStoreActivity`, `SladkiyHiddenActivity`.
  - `Components/SladkiyTimeline`: «Машина времени», полоска месяцев поверх чата.
  - `SladkiySplitActivity`: «Два чата сразу» — второе окно на системном разделении экрана (Android 12L+), перетаскивание сообщений между чатами.
    Сообщение только встаёт в пересылку (`ChatActivity.sgForwardHere`), отправляет сам человек.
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
- Звуки **сами не генерируем**, так решил владелец: только готовые из открытых библиотек. Сейчас это akx/Notifications
  (CC BY 3.0 / CC0), UISFX (CC0) и Freesound через FSD50K (CC0, звуки в звонке и звуки тем), указаны в README. bencho.dev не подходит: скачивание только в платной версии.
- Реализовано на устройстве не всё проверено. Бесплатная расшифровка голосовых зависит от моделей,
  которые выдаёт сервер. Размытие в движении работает только на Android 12+.
- В песочнице `gh secret` недоступен через прокси, а запуск и просмотр сборок работают.
- Рисование можно посмотреть и без телефона: Robolectric с `GraphicsMode.NATIVE` запускает наши классы (темы, живой фон, открытка, взрыв)
  настоящим рендером Android. Классы берутся из `TMessagesProj/build/intermediates/javac`, `AndroidUtilities` и `SladkiyFeatures` подменяются заглушками.
- Экраны тоже: с `@Config(instrumentedPackages={"org.telegram.tgnet","org.telegram.SQLite","org.telegram.messenger"})` нативные методы становятся пустыми,
  и настоящие `ActionBarLayout` с `MainTabsActivity` и экранами настроек запускаются без телефона (поля `R` заполни сам, `ResLottieMeta` подмени).
- В песочнице можно проверить компиляцию: Android SDK в /opt/android-sdk, нужны `local.properties` (sdk.dir, в .gitignore)
  и сабмодули `git submodule update --init --depth 1 TMessagesProj_Modules/media TMessagesProj_Modules/jlatexmath`. Команда:
  `ANDROID_HOME=/opt/android-sdk ./gradlew --no-daemon -Dorg.gradle.jvmargs="-Xmx8g" :TMessagesProj_AppStandalone:compileAfatStandaloneJavaWithJavac`.

## Что дальше
13.0 и веб 5.1: субтитры в звонке, перевод текста на фото, антимошенник, чистое фото, пять тем, иконка под каждую тему.
На телефоне не проверено, жди отзывов владельца: субтитры в настоящем звонке (языки речи раздаёт сервер Telegram, мод их может не получить), перевод настоящих фото,
чистое фото перед отправкой, смена иконки на Nothing OS, новые звуки тем на слух, VPN с настоящим ключом (включение при входе, смена Wi‑Fi и мобильной сети, плитка, запасной сервер, подписка),
лёгкий режим при севшей батарее, безопасный режим после настоящего вылета плагина, маски на живых лицах (одно и несколько), звук темы на слух, сохранение и отправка картинки из переписки,
касание и наклон фона, экран блокировки, запись голосового, фон в видеозвонке (может греть телефон),
звуки в звонке у собеседника, эквалайзер на слух, «Двойное дно» в быту, поиск и «Машина времени» в вебе на настоящем аккаунте.
13.0.2: вылет `DecorView contains null child` — `SladkiyEffects` убирал себя прямо в `onDraw`. Слой, который рисует сам себя, убирай только через `post`.
13.0.1: предупреждение о двойнике терялось, пока чат открывался (`SladkiyGuard.warnTwin` ждёт конца перехода); «Чистое фото» не закрывало пароль строкой ниже подписи (`SladkiyClean.isLabel`).
В ролике про 13.0 субтитров нет: на настоящем звонке не проверены.
От живых обоев телефона (рабочий стол) владелец отказался.

Владельцу не понравилось, не предлагай снова: серии общения, уровни и достижения (копия Snapchat), «Кто ждёт ответа», чат в наушниках,
свои пузыри, тема из фото и своя тема на каждый чат, книга переписки, дела и напоминания из чатов,
лента каналов, общие настройки телефона и компьютера, кружок и голосовое из файла, уборка каналов, «Слушать вместе»,
сообщение в фантике, конструктор масок, «Персонажи» (маска + голос + фон), жесты в видеозвонке, караоке, погода в обоях.
Предлагал, но не выбрал: рисунок, который рисуется сам, голосовое с музыкой, маскировка под калькулятор, рамки аватарок, игры в чате,
новогоднее обновление, стикеры с питомцами, кружок в рамке темы, маски под темы, реакции из темы, уведомления и виджет в теме.
Не предлагай пароль с отпечатком и смену темы по времени: это уже есть в самом Telegram.

Последний выпуск: 13.0.2 (build-31), веб 5.1, программа для Windows 1.0.13. Вход и чаты в программе на живом аккаунте не проверены.
