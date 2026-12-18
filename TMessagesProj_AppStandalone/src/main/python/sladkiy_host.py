# SladkiyGram: загрузчик Python-плагинов.
# Плагин — файл .py. В нём можно определить:
#   meta = {"name": "...", "description": "...", "author": "...", "version": "1.0"}
#   def on_command(cmd, args, chat_id): return "ответ", None (не моя команда) или False (выполнено, не отправлять)
#   def on_send(text, chat_id): return новый текст, None (не менять) или False (не отправлять)
#   def on_message(text, chat_id, sender_id): входящее сообщение; return текст ответа или None
#   menu = [("id", "Название")]  +  def on_menu(item_id, text, chat_id): пункт в меню сообщения; return результат
# Внутри плагина доступен объект sg: sg.toast(t), sg.log(t), sg.get(k, default), sg.set(k, v), sg.version, sg.author
import importlib.util
import re
import traceback

try:
    from java import jclass
    _J = jclass("org.telegram.messenger.SladkiyPython")
except Exception:  # запуск вне Android (тесты)
    _J = None

_plugins = {}


class SG:
    author = "tapokCLD"

    def __init__(self, pid):
        self._pid = pid
        self.version = str(_J.version()) if _J else "2.0"

    def toast(self, text):
        if _J:
            _J.toast(str(text))

    def log(self, text):
        if _J:
            _J.log(self._pid, str(text))

    def get(self, key, default=None):
        v = _J.get(self._pid, str(key)) if _J else None
        return default if v is None else str(v)

    def set(self, key, value):
        if _J:
            _J.set(self._pid, str(key), str(value))


def _err(e):
    msg = "".join(traceback.format_exception_only(type(e), e)).strip()
    return msg[-200:]


def load(pid, path):
    try:
        name = "sgplugin_" + re.sub(r"\W", "_", pid)
        import importlib.machinery
        spec = importlib.util.spec_from_file_location(name, path, loader=importlib.machinery.SourceFileLoader(name, path))
        mod = importlib.util.module_from_spec(spec)
        mod.sg = SG(pid)
        spec.loader.exec_module(mod)
        if pid.lower().endswith(".plugin"):
            _wrap_extera(pid, mod)
        _plugins[pid] = mod
        meta = getattr(mod, "meta", None) or {}
        return ["",
                str(meta.get("name", pid)),
                str(meta.get("description", "")),
                str(meta.get("author", "")),
                str(meta.get("version", "")),
                "1" if callable(getattr(mod, "on_send", None)) else "0",
                "1" if callable(getattr(mod, "on_command", None)) else "0",
                "1" if callable(getattr(mod, "on_message", None)) else "0",
                _menu(mod)]
    except Exception as e:
        _plugins.pop(pid, None)
        return [_err(e)]


def _extera_meta(d, pid):
    """Метаданные плагина exteraGram: __name__, __description__, __author__, __version__."""
    name = d.get("__name__")
    if not isinstance(name, str) or name.startswith("sgplugin_"):
        name = d.get("__id__") or pid
    return {"name": str(name), "description": str(d.get("__description__", "")),
            "author": str(d.get("__author__", "")), "version": str(d.get("__version__", ""))}


def _wrap_extera(pid, mod):
    """Плагин exteraGram: находим класс BasePlugin, запускаем и подключаем к нашим хукам."""
    import base_plugin as bp
    mod.meta = _extera_meta(mod.__dict__, pid)
    cls = None
    for v in list(mod.__dict__.values()):
        if isinstance(v, type) and issubclass(v, bp.BasePlugin) and v is not bp.BasePlugin:
            cls = v
    if cls is None:
        raise Exception("в файле нет класса плагина (BasePlugin)")
    inst = cls()
    inst.id = str(mod.__dict__.get("__id__", pid))
    inst._sg = mod.sg
    inst.on_plugin_load()
    mod._extera = inst

    def on_send(text, chat_id):
        if not inst._send_hook:
            return None
        params = bp.SendMessageParams(text, chat_id)
        r = inst.on_send_message_hook(0, params)
        if r is None or r.strategy == bp.HookStrategy.DEFAULT:
            return None
        if r.strategy == bp.HookStrategy.CANCEL:
            return False
        p = r.params or params
        return str(p.message if p.message is not None else text)

    mod.on_send = on_send
    if inst._menu:
        mod.menu = [(str(i), m.text) for i, m in enumerate(inst._menu)]

        def on_menu(item_id, text, chat_id):
            m = inst._menu[int(item_id)]
            if callable(m.on_click):
                msg = bp.SendMessageParams(text, chat_id)
                m.on_click({"message": msg, "text": text, "chat_id": chat_id, "dialog_id": chat_id})
            return None

        mod.on_menu = on_menu


def _menu(mod):
    items = getattr(mod, "menu", None) or []
    out = []
    for it in items:
        try:
            iid, title = it[0], it[1]
            out.append(str(iid).replace("\t", " ") + "\t" + str(title).replace("\n", " "))
        except Exception:
            pass
    return "\n".join(out)


def on_menu(pid, item, text, chat_id):
    mod = _plugins.get(pid)
    fn = getattr(mod, "on_menu", None) if mod else None
    if not callable(fn):
        return ["none"]
    try:
        r = fn(str(item), str(text), int(chat_id))
    except Exception as e:
        return ["error", _err(e)]
    if r is None or r is False or r is True:
        return ["none"]
    return ["text", str(r)]


_RISKY = {
    "os": "доступ к файлам и системе", "subprocess": "запуск программ", "socket": "свои сетевые соединения",
    "requests": "запросы в интернет", "urllib": "запросы в интернет", "http": "запросы в интернет",
    "shutil": "копирование и удаление файлов", "ctypes": "низкоуровневый доступ", "java": "доступ к приложению (Java)",
    "pickle": "небезопасная загрузка данных", "sqlite3": "чтение баз данных",
}


def inspect(path):
    """Проверка плагина БЕЗ запуска: метаданные, функции, подозрительные места."""
    import ast
    try:
        with open(path, encoding="utf-8") as f:
            src = f.read()
        tree = ast.parse(src)
    except SyntaxError as e:
        return ["Ошибка в коде: строка %s: %s" % (e.lineno, e.msg)]
    except Exception as e:
        return [_err(e)]
    meta, hooks, risks = {}, [], []
    dunders = {}
    for node in tree.body:
        if isinstance(node, ast.Assign) and len(node.targets) == 1 and isinstance(node.targets[0], ast.Name) \
                and node.targets[0].id.startswith("__") and node.targets[0].id.endswith("__"):
            try:
                dunders[node.targets[0].id] = ast.literal_eval(node.value)
            except Exception:
                pass
    extera = path.lower().endswith(".plugin") or "__name__" in dunders and "__description__" in dunders
    if extera:
        meta = _extera_meta(dunders, "")
        for node in ast.walk(tree):
            if isinstance(node, ast.FunctionDef) and node.name == "on_send_message_hook":
                hooks.append("on_send")
            if isinstance(node, ast.Call) and getattr(node.func, "attr", None) == "add_menu_item":
                hooks.append("menu")
            if isinstance(node, ast.Call) and getattr(node.func, "attr", None) in ("hook_method", "hook_all_methods", "add_hook"):
                risks.append("%s — перехват кода Telegram (в SladkiyGram не работает)" % node.func.attr)
    for node in tree.body:
        if not extera and isinstance(node, ast.Assign) and any(getattr(t, "id", None) == "meta" for t in node.targets):
            try:
                meta = ast.literal_eval(node.value)
            except Exception:
                pass
        if isinstance(node, ast.FunctionDef) and node.name in ("on_send", "on_command", "on_message", "on_menu"):
            hooks.append(node.name)
        if isinstance(node, ast.Assign) and any(getattr(t, "id", None) == "menu" for t in node.targets):
            hooks.append("menu")
    for node in ast.walk(tree):
        names = []
        if isinstance(node, ast.Import):
            names = [a.name.split(".")[0] for a in node.names]
        elif isinstance(node, ast.ImportFrom) and node.module:
            names = [node.module.split(".")[0]]
        for n in names:
            if n in _RISKY:
                risks.append("import %s — %s" % (n, _RISKY[n]))
        if isinstance(node, ast.Call) and getattr(node.func, "id", None) in ("eval", "exec", "__import__", "compile", "open"):
            risks.append("%s() — %s" % (node.func.id, "выполнение чужого кода" if node.func.id != "open" else "работа с файлами"))
    if not isinstance(meta, dict):
        meta = {}
    hooks = list(dict.fromkeys(hooks))
    return ["",
            str(meta.get("name", "")), str(meta.get("description", "")), str(meta.get("author", "")),
            str(meta.get("version", "")), ",".join(hooks), "\n".join(sorted(set(risks))),
            str(len(src.splitlines()))]


def unload(pid):
    _plugins.pop(pid, None)


def on_send(pid, text, chat_id):
    mod = _plugins.get(pid)
    fn = getattr(mod, "on_send", None) if mod else None
    if not callable(fn):
        return ["none"]
    try:
        r = fn(str(text), int(chat_id))
    except Exception as e:
        return ["error", _err(e)]
    if r is False:
        return ["cancel"]
    if r is None or r is True:
        return ["none"]
    return ["text", str(r)]


def on_message(pid, text, chat_id, sender_id):
    mod = _plugins.get(pid)
    fn = getattr(mod, "on_message", None) if mod else None
    if not callable(fn):
        return ["none"]
    try:
        r = fn(str(text), int(chat_id), int(sender_id))
    except Exception as e:
        return ["error", _err(e)]
    if r is None or r is False or r is True:
        return ["none"]
    return ["text", str(r)]


def on_command(pid, cmd, args, chat_id):
    mod = _plugins.get(pid)
    fn = getattr(mod, "on_command", None) if mod else None
    if not callable(fn):
        return ["none"]
    try:
        r = fn(str(cmd), str(args), int(chat_id))
    except Exception as e:
        return ["error", _err(e)]
    if r is False:
        return ["cancel"]  # команда выполнена, сообщение не отправлять
    if r is None or r is True:
        return ["none"]
    return ["text", str(r)]
