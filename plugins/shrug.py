# Пожимашки — плагин SladkiyGram
meta = {
    "name": "Пожимашки",
    "description": "Заменяет /shrug, /tableflip, /lenny на смайлы из символов",
    "author": "tapokCLD",
    "version": "1.0",
}

FACES = {
    "/shrug": "¯\\_(ツ)_/¯",
    "/tableflip": "(╯°□°)╯︵ ┻━┻",
    "/unflip": "┬─┬ノ( º _ ºノ)",
    "/lenny": "( ͡° ͜ʖ ͡°)",
    "/love": "(づ｡◕‿‿◕｡)づ💜",
}


def on_send(text, chat_id):
    out = text
    for k, v in FACES.items():
        out = out.replace(k, v)
    return out if out != text else None
