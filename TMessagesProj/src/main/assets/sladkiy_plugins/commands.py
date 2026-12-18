# Сладкие команды — встроенный плагин SladkiyGram
import ast
import operator
import random
import time

meta = {
    "name": "Сладкие команды",
    "description": ".help .calc .rand .flip .time .len — пиши прямо в чате",
    "author": "tapokCLD",
    "version": "2.0",
}

HELP = """🍬 Команды SladkiyGram:
.calc 2+2*2 — калькулятор
.rand 1 100 — случайное число
.flip — орёл или решка
.time — сколько времени
.len текст — длина текста
.zb текст — ЗаБоРчИк
.tr текст — транслит
.hide — скрыть этот чат
.stats — статистика этого чата"""

_OPS = {
    ast.Add: operator.add, ast.Sub: operator.sub, ast.Mult: operator.mul,
    ast.Div: operator.truediv, ast.Mod: operator.mod, ast.Pow: operator.pow,
    ast.FloorDiv: operator.floordiv, ast.USub: operator.neg, ast.UAdd: operator.pos,
}


def _calc(node):
    if isinstance(node, ast.Expression):
        return _calc(node.body)
    if isinstance(node, ast.Constant) and isinstance(node.value, (int, float)):
        return node.value
    if isinstance(node, ast.BinOp) and type(node.op) in _OPS:
        left, right = _calc(node.left), _calc(node.right)
        if isinstance(node.op, ast.Pow) and abs(right) > 100:
            raise ValueError("слишком большая степень")
        return _OPS[type(node.op)](left, right)
    if isinstance(node, ast.UnaryOp) and type(node.op) in _OPS:
        return _OPS[type(node.op)](_calc(node.operand))
    raise ValueError("не пример")


def on_command(cmd, args, chat_id):
    if cmd == "help":
        return HELP
    if cmd == "calc":
        expr = args.replace(",", ".").replace("×", "*").replace("÷", "/").replace("^", "**")
        try:
            r = _calc(ast.parse(expr, mode="eval"))
        except Exception:
            return "🧮 Не понял пример"
        if isinstance(r, float):
            r = round(r, 10)
            if r == int(r):
                r = int(r)
        return f"🧮 {args} = {r}"
    if cmd == "rand":
        nums = [int(x) for x in args.split() if x.lstrip("-").isdigit()]
        a, b = (nums + [1, 100])[:2] if len(nums) != 1 else (1, nums[0])
        if a > b:
            a, b = b, a
        return f"🎲 {random.randint(a, b)}"
    if cmd == "flip":
        return random.choice(["🪙 Орёл", "🪙 Решка"])
    if cmd == "time":
        return "🕒 " + time.strftime("%H:%M")
    if cmd == "len":
        return f"📏 {len(args)} символов"
    return None
