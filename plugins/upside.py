# Перевёртыш — плагин SladkiyGram
meta = {
    "name": "Перевёртыш",
    "description": ".ud text → ʇxǝʇ вверх ногами (латиница)",
    "author": "tapokCLD",
    "version": "1.0",
}

_SRC = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,!?'\"()[]{}<>_&"
_DST = "ɐqɔpǝɟƃɥᴉɾʞlɯuodbɹsʇnʌʍxʎz∀ᗺƆᗡƎℲ⅁HIſʞ˥WNOԀΌᴚS⊥∩ΛMX⅄Z0ƖᄅƐㄣϛ9ㄥ86˙'¡¿,„)(][}{><‾⅋"
_MAP = dict(zip(_SRC, _DST))


def on_command(cmd, args, chat_id):
    if cmd != "ud":
        return None
    return "".join(_MAP.get(c, c) for c in reversed(args))
