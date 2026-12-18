# Сладкая подпись — встроенный плагин SladkiyGram
meta = {
    "name": "Сладкая подпись",
    "description": "Добавляет 🍬 в конец каждого сообщения",
    "author": "tapokCLD",
    "version": "2.0",
}


def on_send(text, chat_id):
    if text.startswith("."):
        return None
    return text + " 🍬"
