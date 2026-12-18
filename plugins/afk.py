# Автоответчик — плагин SladkiyGram
meta = {
    "name": "Автоответчик",
    "description": ".afk текст — включить, .afk off — выключить. Отвечает в личке, пока ты офлайн",
    "author": "tapokCLD",
    "version": "1.0",
}


def on_command(cmd, args, chat_id):
    if cmd != "afk":
        return None
    if args.strip().lower() in ("off", "выкл", "нет"):
        sg.set("text", "")
        sg.toast("Автоответчик выключен")
        return False  # ничего не отправлять
    text = args.strip() or "Я сейчас не в сети, отвечу позже 🍬"
    sg.set("text", text)
    sg.toast("Автоответчик включён")
    return False


def on_message(text, chat_id, sender_id):
    reply = sg.get("text", "")
    if not reply or chat_id <= 0:  # только личные чаты
        return None
    return "🤖 " + reply
