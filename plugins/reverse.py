# Наоборот — плагин SladkiyGram
meta = {
    "name": "Наоборот",
    "description": ".rev привет → тевирп",
    "author": "tapokCLD",
    "version": "1.0",
}


def on_command(cmd, args, chat_id):
    if cmd == "rev":
        return args[::-1]
    return None
