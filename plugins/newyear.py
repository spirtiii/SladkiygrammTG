# До Нового года — плагин SladkiyGram
import datetime

meta = {
    "name": "До Нового года",
    "description": ".ny — сколько осталось до Нового года 🎄",
    "author": "tapokCLD",
    "version": "1.0",
}


def on_command(cmd, args, chat_id):
    if cmd != "ny":
        return None
    now = datetime.datetime.now()
    ny = datetime.datetime(now.year + 1, 1, 1)
    left = ny - now
    hours = left.seconds // 3600
    return f"🎄 До Нового года {left.days} дн. {hours} ч. 🍬"
