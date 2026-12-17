# SladkiyGram 🍬

Неофициальный клиент Telegram для Android на основе [исходников Telegram](https://github.com/DrKLO/Telegram) (GPL-2.0).

**Фишки:**
- 👻 Режим призрака: без «в сети», «печатает…», «прочитано» и незаметный просмотр историй
- 🗑 Сохранение удалённых сообщений с пометкой «удалено»
- 🚫 Без рекламы в каналах, без пунктов Premium и Business в настройках
- 💜 Фиолетовая тема по умолчанию и своя иконка
- 🧩 Плагины на JavaScript: команды прямо в чате (`.help`, `.calc`, `.rand`, `.zb`, `.tr`) и свои плагины по ссылке
- 🍬 Конфетный дождь: напиши 🍬 в чате — и на экран посыплется конфетти

Настройки мода: **Настройки → SladkiyGram**.

## Сборка
APK собирается в GitHub Actions («Собрать SladkiyGram»). Нужны секреты репозитория `API_ID` и `API_HASH` с [my.telegram.org](https://my.telegram.org).
Готовый APK появляется в разделе **Releases**.

## Плагины
Плагин — файл `.js`:
```js
var meta = { name: "Мой плагин", description: "Что делает", author: "tapokCLD", version: "1.0" };
function onCommand(cmd, args, chatId) { if (cmd == "hi") return "Привет! 🍬"; return null; }
function onSend(text, chatId) { return text; } // null — не менять, false — не отправлять
```
Есть `SG.toast()`, `SG.get()`, `SG.set()`. Плагины работают в песочнице без доступа к Java.

---
Создатель: **tapokCLD** · 2026. Это не официальное приложение Telegram.
