# Счётчик — плагин SladkiyGram
meta = {
    "name": "Счётчик сообщений",
    "description": "Считает, сколько ты отправил сообщений. .count — показать",
    "author": "tapokCLD",
    "version": "1.0",
}


def on_send(text, chat_id):
    n = int(sg.get("n", "0")) + 1
    sg.set("n", n)
    return None


def on_command(cmd, args, chat_id):
    if cmd == "count":
        return f"📨 Я отправил {sg.get('n', '0')} сообщений через SladkiyGram"
    return None
