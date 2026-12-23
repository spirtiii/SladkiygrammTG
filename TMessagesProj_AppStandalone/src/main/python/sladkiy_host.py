# SladkiyGram: загрузчик Python-плагинов.
#
# 1) Свой формат — файл .py. В нём можно определить:
#   meta = {"name": "...", "description": "...", "author": "...", "version": "1.0"}
#   def on_command(cmd, args, chat_id): return "ответ", None (не моя команда) или False (выполнено, не отправлять)
#   def on_send(text, chat_id): return новый текст, None (не менять) или False (не отправлять)
#   def on_message(text, chat_id, sender_id): входящее сообщение; return текст ответа или None
#   menu = [("id", "Название")]  +  def on_menu(item_id, text, chat_id): пункт в меню сообщения; return результат
#   Внутри плагина доступен объект sg: sg.toast(t), sg.log(t), sg.get(k, default), sg.set(k, v), sg.version, sg.author
#
# 2) Формат exteraGram — файл .plugin с классом-наследником BasePlugin (см. base_plugin.py).
import importlib.machinery
import importlib.util
import json
import re
import sys
import traceback

import sg_guard


def validate_source(source):
    """Compile only. Never import or execute the editor buffer."""
    try:
        compile(source, "<plugin>", "exec")
    except SyntaxError as exc:
        return f"Строка {exc.lineno}, позиция {exc.offset} — {exc.msg}"
    except (TypeError, ValueError, OverflowError) as exc:
        return str(exc)
    return ""

try:
    from java import jclass, jarray
    _J = jclass("org.telegram.messenger.SladkiyPython")
except Exception:  # запуск вне Android (тесты)
    jclass = jarray = None
    _J = None

import base_plugin as bp

if jclass is not None:
    try:
        sg_guard.open_mark(str(jclass("org.telegram.messenger.SladkiyPluginGuard").markPath()))  # SladkiyGram 12.0
    except Exception:
        pass

_plugins = {}   # pid -> модуль
_enabled = {}   # pid -> bool


class SG:
    author = "tapokCLD"

    def __init__(self, pid):
        self._pid = pid
        self.version = str(_J.version()) if _J else "12.0"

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
    return msg[-300:]


def _ext(pid):
    mod = _plugins.get(pid)
    return getattr(mod, "_extera", None) if mod else None


def _jarr(items):
    if jarray is None:
        return list(items)
    return jarray(jclass("java.lang.Object"))(list(items))


# ===================== загрузка =====================

def load(pid, path):
    with sg_guard.running(pid):
        return _load(pid, path)


def _load(pid, path):
    try:
        unload(pid)
        name = "sgplugin_" + re.sub(r"\W", "_", pid)
        spec = importlib.util.spec_from_file_location(name, path, loader=importlib.machinery.SourceFileLoader(name, path))
        mod = importlib.util.module_from_spec(spec)
        mod.sg = SG(pid)
        sys.modules[name] = mod  # чтобы работали dataclass, pickle и т.п. внутри плагина
        spec.loader.exec_module(mod)
        extera = pid.lower().endswith(".plugin") or _find_plugin_class(mod) is not None
        if extera:
            _wrap_extera(pid, mod)
        _plugins[pid] = mod
        meta = getattr(mod, "meta", None) or {}
        inst = _ext(pid)
        return ["",
                str(meta.get("name", pid)),
                str(meta.get("description", "")),
                str(meta.get("author", "")),
                str(meta.get("version", "")),
                "1" if callable(getattr(mod, "on_send", None)) else "0",
                "1" if callable(getattr(mod, "on_command", None)) else "0",
                "1" if callable(getattr(mod, "on_message", None)) else "0",
                _menu_lines(pid, "message"),
                "1" if inst is not None else "0",
                "1" if inst is not None and _has_settings(inst) else "0"]
    except Exception as e:
        _plugins.pop(pid, None)
        return [_err(e)]


def _find_plugin_class(mod):
    cls = None
    for v in list(mod.__dict__.values()):
        if isinstance(v, type) and issubclass(v, bp.BasePlugin) and v is not bp.BasePlugin \
                and getattr(v, "__module__", None) == mod.__name__:
            cls = v
    return cls


def _extera_meta(d, pid):
    """Метаданные плагина exteraGram: __id__, __name__, __description__, __author__, __version__, __min_version__."""
    name = d.get("__name__")
    if not isinstance(name, str) or name.startswith("sgplugin_"):
        name = d.get("__id__") or pid
    return {"name": str(name), "description": str(d.get("__description__", "")),
            "author": str(d.get("__author__", "")), "version": str(d.get("__version__", "")),
            "id": str(d.get("__id__", pid)), "icon": str(d.get("__icon__", "") or ""),
            "min_version": str(d.get("__min_version__", "") or "")}


def _wrap_extera(pid, mod):
    """Плагин exteraGram: создаём экземпляр класса BasePlugin. Запуск (on_plugin_load) — при включении."""
    cls = _find_plugin_class(mod)
    if cls is None:
        raise Exception("в файле нет класса плагина (наследника BasePlugin)")
    meta = _extera_meta(mod.__dict__, pid)
    mod.meta = meta
    inst = cls()
    inst.id = meta["id"]
    inst.name = meta["name"]
    inst.description = meta["description"]
    inst.author = meta["author"]
    inst.version = meta["version"]
    inst.min_version = meta["min_version"]
    inst.icon = meta["icon"]
    inst._sg = mod.sg
    inst._pid = pid
    mod._extera = inst
    bp.active[pid] = inst


def set_enabled(pid, on):
    """Включить/выключить плагин. Для .plugin вызывает on_plugin_load / on_plugin_unload."""
    on = bool(on)
    _enabled[pid] = on
    inst = _ext(pid)
    if inst is None:
        return ""
    if on and not inst.enabled:
        inst.enabled = True
        inst.error_message = None
        try:
            with sg_guard.running(pid):
                inst.on_plugin_load()
            inst.initialized = True
        except Exception as e:
            inst._report(e)
            inst.enabled = False
            inst._unhook_all()
            bp._sync_hooks()
            return "Ошибка при запуске: " + _err(e)
    elif not on and inst.enabled:
        inst.enabled = False
        try:
            with sg_guard.running(pid):
                inst.on_plugin_unload()
        except Exception as e:
            inst._report(e)
        inst._unhook_all()
        inst._menu = []
        inst._hooks = {}
        inst._send_hook = False
        inst.initialized = False
    bp._sync_hooks()
    return ""


def unload(pid):
    if _ext(pid) is not None:
        set_enabled(pid, False)
    bp.active.pop(pid, None)
    _plugins.pop(pid, None)
    _enabled.pop(pid, None)
    bp._sync_hooks()


def error(pid):
    inst = _ext(pid)
    return (inst.error_message or "") if inst is not None else ""


# ===================== меню =====================

_MENU_TYPES = {"message": bp.MenuItemType.MESSAGE_CONTEXT_MENU, "drawer": bp.MenuItemType.DRAWER_MENU,
               "chat": bp.MenuItemType.CHAT_ACTION_MENU, "profile": bp.MenuItemType.PROFILE_ACTION_MENU}


def _menu_lines(pid, kind):
    """Строки "id\tназвание\tиконка" для меню нужного вида."""
    mod = _plugins.get(pid)
    if mod is None:
        return ""
    out = []
    inst = getattr(mod, "_extera", None)
    if inst is not None:
        want = _MENU_TYPES.get(kind)
        for m in inst._menu:
            mt = m.menu_type
            if mt == want or (mt is None and kind == "message") or (isinstance(mt, str) and mt == kind):
                out.append("%s\t%s\t%s" % (str(m.item_id).replace("\t", " "), str(m.text).replace("\n", " ").replace("\t", " "),
                                            m.icon or ""))
    elif kind == "message":
        for it in getattr(mod, "menu", None) or []:
            try:
                out.append("%s\t%s\t" % (str(it[0]).replace("\t", " "), str(it[1]).replace("\n", " ")))
            except Exception:
                pass
    return "\n".join(out)


def menu(pid, kind):
    if _ext(pid) is not None and not _enabled.get(pid):
        return ""
    return _menu_lines(pid, kind)


def menu_click(pid, item_id, account, dialog_id, message, fragment):
    """Нажат пункт плагина exteraGram. Контекст — как в exteraGram."""
    inst = _ext(pid)
    if inst is None:
        return ""
    item = next((m for m in inst._menu if str(m.item_id) == str(item_id)), None)
    if item is None or not callable(item.on_click):
        return ""
    ctx = {"account": int(account), "dialog_id": int(dialog_id), "message": message, "fragment": fragment}
    try:
        ctx["context"] = fragment.getParentActivity() if fragment is not None else None
    except Exception:
        ctx["context"] = None
    try:
        mc = jclass("org.telegram.messenger.MessagesController").getInstance(int(account))
        did = int(dialog_id)
        if did > 0:
            ctx["userId"] = did
            ctx["user"] = mc.getUser(did)
            ctx["userFull"] = mc.getUserFull(did)
        elif did < 0:
            ctx["chatId"] = -did
            ctx["chat"] = mc.getChat(-did)
            ctx["chatFull"] = mc.getChatFull(-did)
    except Exception:
        pass
    try:
        with sg_guard.running(pid):
            item.on_click(ctx)
    except Exception as e:
        inst._report(e)
        return _err(e)
    return ""


def on_menu(pid, item, text, chat_id):
    mod = _plugins.get(pid)
    fn = getattr(mod, "on_menu", None) if mod else None
    if not callable(fn):
        return ["none"]
    try:
        with sg_guard.running(pid):
            r = fn(str(item), str(text), int(chat_id))
    except Exception as e:
        return ["error", _err(e)]
    if r is None or r is False or r is True:
        return ["none"]
    return ["text", str(r)]


# ===================== хуки exteraGram =====================

def _ordered():
    return [p for p in bp.active.values() if p.enabled]


def pre_request(name, account, request):
    """@return False — отменить, Java-объект — заменить запрос, None — как есть."""
    cur = request
    for p in _ordered():
        if not p._matches(name):
            continue
        try:
            with sg_guard.running(p._pid):
                r = p.pre_request_hook(name, account, cur)
        except Exception as e:
            p._report(e)
            continue
        if r is None or r.strategy == bp.HookStrategy.DEFAULT:
            continue
        if r.strategy == bp.HookStrategy.CANCEL:
            return False
        if r.request is not None:
            cur = r.request
        if r.strategy == bp.HookStrategy.MODIFY_FINAL:
            break
    return cur if cur is not request else None


def post_request(name, account, response, error):
    cur_r, cur_e, changed = response, error, False
    for p in _ordered():
        if not p._matches(name):
            continue
        try:
            with sg_guard.running(p._pid):
                r = p.post_request_hook(name, account, cur_r, cur_e)
        except Exception as e:
            p._report(e)
            continue
        if r is None or r.strategy in (bp.HookStrategy.DEFAULT, bp.HookStrategy.CANCEL):
            continue
        if r.response is not None:
            cur_r, changed = r.response, True
        if r.error is not None:
            cur_e, changed = r.error, True
        if r.strategy == bp.HookStrategy.MODIFY_FINAL:
            break
    if not changed:
        return None
    return _jarr([cur_r, cur_e])


def _update_like(fn_name, attr, name, account, obj):
    cur = obj
    for p in _ordered():
        if not p._matches(name):
            continue
        try:
            with sg_guard.running(p._pid):
                r = getattr(p, fn_name)(name, account, cur)
        except Exception as e:
            p._report(e)
            continue
        if r is None or r.strategy == bp.HookStrategy.DEFAULT:
            continue
        if r.strategy == bp.HookStrategy.CANCEL:
            return False
        v = getattr(r, attr, None)
        if v is not None:
            cur = v
        if r.strategy == bp.HookStrategy.MODIFY_FINAL:
            break
    return cur if cur is not obj else None


def on_update(name, account, update):
    return _update_like("on_update_hook", "update", name, account, update)


def on_updates(name, account, updates):
    return _update_like("on_updates_hook", "updates", name, account, updates)


def send_hook(account, params):
    """on_send_message_hook с настоящими SendMessageParams. False — не отправлять."""
    cur = params
    for p in _ordered():
        if not p._send_hook:
            continue
        try:
            with sg_guard.running(p._pid):
                r = p.on_send_message_hook(account, cur)
        except Exception as e:
            p._report(e)
            continue
        if r is None or r.strategy == bp.HookStrategy.DEFAULT:
            continue
        if r.strategy == bp.HookStrategy.CANCEL:
            return False
        if r.params is not None:
            cur = r.params
        if r.strategy == bp.HookStrategy.MODIFY_FINAL:
            break
    return cur if cur is not params else None


def app_event(name):
    try:
        ev = bp.AppEvent(str(name))
    except Exception:
        return None
    for p in _ordered():
        try:
            with sg_guard.running(p._pid):
                p.on_app_event(ev)
        except Exception as e:
            p._report(e)
    return None


# ===================== настройки плагина =====================

def _has_settings(inst):
    try:
        return len(inst.create_settings() or []) > 0
    except Exception:
        return False


def _items(inst, path):
    items = list(inst.create_settings() or [])
    if path:
        for part in str(path).split("/"):
            if part == "":
                continue
            it = items[int(part)]
            items = list(it.create_sub_fragment() or [])
    return items


def _type(it):
    n = type(it).__name__.lower()
    return {"edittext": "edit"}.get(n, n)


def settings(pid, path):
    """Описание экрана настроек в JSON."""
    inst = _ext(pid)
    if inst is None:
        return "[]"
    try:
        with sg_guard.running(pid):
            items = _items(inst, path)
    except Exception as e:
        inst._report(e)
        return json.dumps([{"t": "error", "text": _err(e)}], ensure_ascii=False)
    out = []
    for it in items:
        t = _type(it)
        d = {"t": t}
        for k in ("text", "subtext", "icon", "hint", "key"):
            v = getattr(it, k, None)
            if isinstance(v, str):
                d[k] = v
        if t in ("switch", "selector", "input", "edit"):
            d["value"] = inst.get_setting(it.key, getattr(it, "default", None))
        if t == "selector":
            d["items"] = [str(x) for x in (getattr(it, "items", None) or [])]
        if t == "edit":
            d["multiline"] = bool(getattr(it, "multiline", False))
            d["max"] = int(getattr(it, "max_length", 0) or 0)
        if t == "text":
            d["accent"] = bool(getattr(it, "accent", False))
            d["red"] = bool(getattr(it, "red", False))
            d["click"] = callable(getattr(it, "on_click", None))
            d["sub"] = callable(getattr(it, "create_sub_fragment", None))
        out.append(d)
    return json.dumps(out, ensure_ascii=False, default=str)


def setting_set(pid, path, index, value):
    inst = _ext(pid)
    if inst is None:
        return ""
    try:
        it = _items(inst, path)[int(index)]
        t = _type(it)
        v = str(value)
        if t == "switch":
            val = v == "true"
        elif t == "selector":
            val = int(v)
        else:
            val = v
        inst.set_setting(it.key, val)
        cb = getattr(it, "on_change", None)
        if callable(cb):
            with sg_guard.running(pid):
                cb(val)
    except Exception as e:
        inst._report(e)
        return _err(e)
    return ""


def setting_click(pid, path, index, view):
    inst = _ext(pid)
    if inst is None:
        return ""
    try:
        it = _items(inst, path)[int(index)]
        cb = getattr(it, "on_click", None)
        if callable(cb):
            with sg_guard.running(pid):
                cb(view)
    except Exception as e:
        inst._report(e)
        return _err(e)
    return ""


# ===================== проверка без запуска =====================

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
            if isinstance(node, ast.FunctionDef) and node.name == "create_settings":
                hooks.append("settings")
            attr = getattr(getattr(node, "func", None), "attr", None) if isinstance(node, ast.Call) else None
            if attr == "add_menu_item":
                hooks.append("menu")
            if attr in ("hook_method", "hook_all_methods", "hook_all_constructors"):
                hooks.append("hook_method")
            if attr == "add_hook":
                hooks.append("add_hook")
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


# ===================== свой формат .py =====================

def on_send(pid, text, chat_id):
    mod = _plugins.get(pid)
    fn = getattr(mod, "on_send", None) if mod else None
    if not callable(fn):
        return ["none"]
    try:
        with sg_guard.running(pid):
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
        with sg_guard.running(pid):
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
        with sg_guard.running(pid):
            r = fn(str(cmd), str(args), int(chat_id))
    except Exception as e:
        return ["error", _err(e)]
    if r is False:
        return ["cancel"]  # команда выполнена, сообщение не отправлять
    if r is None or r is True:
        return ["none"]
    return ["text", str(r)]
