# Транслит — встроенный плагин SladkiyGram
meta = {
    "name": "Транслит",
    "description": ".tr привет → privet",
    "author": "tapokCLD",
    "version": "2.0",
}

MAP = {"а": "a", "б": "b", "в": "v", "г": "g", "д": "d", "е": "e", "ё": "yo", "ж": "zh", "з": "z",
       "и": "i", "й": "y", "к": "k", "л": "l", "м": "m", "н": "n", "о": "o", "п": "p", "р": "r",
       "с": "s", "т": "t", "у": "u", "ф": "f", "х": "h", "ц": "ts", "ч": "ch", "ш": "sh",
       "щ": "sch", "ъ": "", "ы": "y", "ь": "", "э": "e", "ю": "yu", "я": "ya"}


def on_command(cmd, args, chat_id):
    if cmd != "tr":
        return None
    out = []
    for c in args:
        t = MAP.get(c.lower())
        if t is None:
            out.append(c)
        elif c != c.lower() and t:
            out.append(t[0].upper() + t[1:])
        else:
            out.append(t)
    return "".join(out)


# Пункт в меню сообщения
menu = [("tr", "🔤 В транслит")]


def on_menu(item, text, chat_id):
    if item == "tr":
        return on_command("tr", text, chat_id)
    return None
