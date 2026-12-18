# ЗаБоРчИк — встроенный плагин SladkiyGram
meta = {
    "name": "ЗаБоРчИк",
    "description": ".zb текст → ТеКсТ зАбОрЧиКоМ",
    "author": "tapokCLD",
    "version": "2.0",
}


def on_command(cmd, args, chat_id):
    if cmd != "zb":
        return None
    out, up = [], True
    for c in args:
        if c.isalpha():
            out.append(c.upper() if up else c.lower())
            up = not up
        else:
            out.append(c)
    return "".join(out)
