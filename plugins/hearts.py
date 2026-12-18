# Сердечки — плагин SladkiyGram
import random

meta = {
    "name": "Сердечки",
    "description": ".love — радуга из сердечек, .love имя — признание",
    "author": "tapokCLD",
    "version": "1.0",
}

H = ["❤️", "🧡", "💛", "💚", "💙", "💜", "🩷", "🤍"]


def on_command(cmd, args, chat_id):
    if cmd != "love":
        return None
    line = "".join(random.sample(H, len(H)))
    if args.strip():
        return f"{line}\n{args.strip()}, ты самая сладкая 🍬\n{line}"
    return line
