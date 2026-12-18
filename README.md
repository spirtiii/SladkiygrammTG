# SladkiyGram 🍬

Неофициальный клиент Telegram для Android на основе [исходников Telegram](https://github.com/DrKLO/Telegram) (GPL-2.0).

**Фишки:**
- 👻 Режим призрака: без «в сети», «печатает…», «прочитано» и незаметный просмотр историй
- 🗑 Сохранение удалённых сообщений с пометкой «удалено»
- 🚫 Без рекламы в каналах, без пунктов Premium и Business в настройках
- 💜 Фиолетовая тема по умолчанию и своя иконка
- 🧩 Плагины на Python: команды прямо в чате (`.help`, `.calc`, `.rand`, `.zb`, `.tr`) и свои плагины по ссылке
- ✨ Эффекты: размытие (стекло), жидкое стекло, снегопад
- 🍬 Конфетный дождь: напиши 🍬 в чате — и на экран посыплется конфетти

Настройки мода: **Настройки → SladkiyGram**.

## Сборка
APK собирается в GitHub Actions («Собрать SladkiyGram»). Нужны секреты репозитория `API_ID` и `API_HASH` с [my.telegram.org](https://my.telegram.org).
Готовый APK появляется в разделе **Releases**.

## Плагины
Плагин — файл `.py`:
```python
meta = {"name": "Мой плагин", "description": "Что делает", "author": "tapokCLD", "version": "1.0"}

def on_command(cmd, args, chat_id):
    if cmd == "hi":
        return "Привет! 🍬"

def on_send(text, chat_id):
    return text  # None — не менять, False — не отправлять
```
Внутри плагина есть объект `sg`: `sg.toast()`, `sg.get()`, `sg.set()`. Python работает через Chaquopy. Старые плагины на JavaScript (`.js`) тоже поддерживаются.

---
Создатель: **tapokCLD** · 2026. Это не официальное приложение Telegram.
