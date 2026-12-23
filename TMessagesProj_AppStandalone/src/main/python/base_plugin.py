# SladkiyGram: совместимость с плагинами exteraGram (.plugin).
# Повторяет API exteraGram: метаданные, настройки, хуки запросов/обновлений/отправки,
# перехват методов (hook_method через Pine), пункты меню, события приложения.
import json
import traceback
from dataclasses import dataclass, field
from enum import Enum
from typing import Any, Callable, Optional

import sg_guard

try:
    from java import jclass, dynamic_proxy
    _HOOKS = jclass("org.telegram.messenger.SladkiyPluginHooks")
    _SP = jclass("org.telegram.messenger.SladkiyPython")
except Exception:  # вне Android (тесты)
    jclass = dynamic_proxy = None
    _HOOKS = _SP = None

_BRIDGE = None


def _bridge():
    global _BRIDGE
    if _BRIDGE is None and jclass is not None:
        try:
            _BRIDGE = jclass("org.telegram.messenger.SladkiyHookBridge")
        except Exception:
            _BRIDGE = False
    return _BRIDGE or None


@dataclass
class PluginMetadata:
    id: str
    name: str
    description: str
    author: str
    version: str
    icon: str
    min_version: str


class HookStrategy(Enum):
    DEFAULT = 0
    CANCEL = 1
    MODIFY = 2
    MODIFY_FINAL = 3


@dataclass
class HookResult:
    strategy: HookStrategy = HookStrategy.DEFAULT
    request: Any = None
    response: Any = None
    update: Any = None
    updates: Any = None
    error: Any = None
    params: Any = None


class PluginError(Exception):
    def __init__(self, message, plugin_id=None):
        super().__init__(message)
        self.plugin_id = plugin_id


class XposedHook:
    pass


class MethodHook(XposedHook):
    def before_hooked_method(self, param):
        pass

    def after_hooked_method(self, param):
        pass


class MethodReplacement(XposedHook):
    def replace_hooked_method(self, param):
        return None


class AppEvent(Enum):
    START = "START"
    STOP = "STOP"
    PAUSE = "PAUSE"
    RESUME = "RESUME"


class MenuItemType(Enum):
    MESSAGE_CONTEXT_MENU = "message"
    DRAWER_MENU = "drawer"
    CHAT_ACTION_MENU = "chat"
    PROFILE_ACTION_MENU = "profile"


@dataclass
class MenuItemData:
    menu_type: MenuItemType
    text: str
    on_click: Callable = None
    item_id: Optional[str] = None
    icon: Optional[str] = None
    subtext: Optional[str] = None
    condition: Optional[str] = None
    priority: int = 0


# ---- фильтры хуков (упрощённо: проверяются в Python) ----
@dataclass
class HookFilterData:
    filter_type: str
    arg_index: Optional[int] = None
    or_filters: Any = None
    mvel_expression: Optional[str] = None
    instance_of: Any = None
    object: Any = None

    def check(self, param, after):
        t = self.filter_type
        try:
            if t == "or":
                return any(f.check(param, after) for f in self.or_filters)
            if t.startswith("result"):
                if not after:
                    return True
                r = param.getResult()
                if t == "result_null": return r is None
                if t == "result_not_null": return r is not None
                if t == "result_true": return r is True
                if t == "result_false": return r is False
                if t == "result_instance": return r is not None and self.instance_of.isInstance(r)
                if t == "result_eq": return r == self.object
                if t == "result_ne": return r != self.object
            if t.startswith("arg"):
                a = param.args[self.arg_index]
                if t == "arg_null": return a is None
                if t == "arg_not_null": return a is not None
                if t == "arg_true": return a is True
                if t == "arg_false": return a is False
                if t == "arg_instance": return a is not None and self.instance_of.isInstance(a)
                if t == "arg_eq": return a == self.object
                if t == "arg_ne": return a != self.object
        except Exception:
            return True
        return True  # Condition (MVEL) не поддерживается — пропускаем


class HookFilter(Enum):
    RESULT_IS_NULL = "result_null"
    RESULT_IS_TRUE = "result_true"
    RESULT_IS_FALSE = "result_false"
    RESULT_NOT_NULL = "result_not_null"

    @property
    def filter_data(self):
        return HookFilterData(self.value)

    @staticmethod
    def ResultIsInstanceOf(clazz): return HookFilterData("result_instance", instance_of=clazz)
    @staticmethod
    def ResultEqual(value): return HookFilterData("result_eq", object=value)
    @staticmethod
    def ResultNotEqual(value): return HookFilterData("result_ne", object=value)
    @staticmethod
    def ArgumentIsNull(index): return HookFilterData("arg_null", index)
    @staticmethod
    def ArgumentIsTrue(index): return HookFilterData("arg_true", index)
    @staticmethod
    def ArgumentIsFalse(index): return HookFilterData("arg_false", index)
    @staticmethod
    def ArgumentNotNull(index): return HookFilterData("arg_not_null", index)
    @staticmethod
    def ArgumentIsInstanceOf(index, clazz): return HookFilterData("arg_instance", index, instance_of=clazz)
    @staticmethod
    def ArgumentEqual(index, value): return HookFilterData("arg_eq", index, object=value)
    @staticmethod
    def ArgumentNotEqual(index, value): return HookFilterData("arg_ne", index, object=value)
    @staticmethod
    def Condition(condition, object=None): return HookFilterData("condition", mvel_expression=condition, object=object)
    @staticmethod
    def Or(*filters): return HookFilterData("or", or_filters=[f.filter_data if isinstance(f, HookFilter) else f for f in filters])


def hook_filters(*filters):
    """Декоратор для before_hooked_method/after_hooked_method: метод вызывается, только если все фильтры прошли."""
    data = [f.filter_data if isinstance(f, HookFilter) else f for f in filters]

    def deco(fn):
        after = fn.__name__.startswith("after")

        def wrapper(self, param, *a, **kw):
            if all(d.check(param, after) for d in data):
                return fn(self, param, *a, **kw)
        wrapper.__name__ = fn.__name__
        return wrapper
    return deco


def _as_class(c):
    """jclass(...) или java.lang.Class → java.lang.Class."""
    if c is None:
        return None
    if isinstance(c, str):
        import hook_utils
        c = hook_utils.find_class(c)
        if c is None:
            return None
    if isinstance(c, type):  # Python-класс из jclass
        return c.getClass()
    return c


# ---- обёртка Python-хука в Java-колбэк ----
_proxy_cls = None


def _make_callback(hook, owner):
    global _proxy_cls
    if _proxy_cls is None:
        cb_iface = jclass("org.telegram.messenger.SladkiyHookBridge$Callback")

        class _Cb(dynamic_proxy(cb_iface)):
            def __init__(self, h, o):
                super().__init__()
                self.h = h
                self.o = o

            def before(self, frame):
                if not self.o.enabled:
                    return
                try:
                    with sg_guard.running(self.o._pid):
                        if isinstance(self.h, MethodReplacement):
                            frame.setResult(self.h.replace_hooked_method(frame))
                        elif hasattr(self.h, "before_hooked_method"):
                            self.h.before_hooked_method(frame)
                except Exception as e:
                    self.o._report(e)

            def after(self, frame):
                if not self.o.enabled or isinstance(self.h, MethodReplacement):
                    return
                try:
                    if hasattr(self.h, "after_hooked_method"):
                        with sg_guard.running(self.o._pid):
                            self.h.after_hooked_method(frame)
                except Exception as e:
                    self.o._report(e)
        _proxy_cls = _Cb
    return _proxy_cls(hook, owner)


class BasePlugin:
    def __init__(self):
        self.id = ""
        self.name = ""
        self.description = ""
        self.author = ""
        self.version = ""
        self.min_version = ""
        self.icon = None
        self.error_message = None
        self.enabled = False
        self.initialized = False
        self._send_hook = False
        self._hooks = {}  # name -> match_substring
        self._menu = []
        self._unhooks = []
        self._sg = None
        self._pid = None

    # --- жизненный цикл ---
    def on_plugin_load(self):
        pass

    def on_plugin_unload(self):
        pass

    def on_app_event(self, event_type):
        pass

    def create_settings(self):
        return []

    # --- хуки сервера ---
    def pre_request_hook(self, request_name, account, request):
        return HookResult()

    def post_request_hook(self, request_name, account, response, error):
        return HookResult()

    def on_update_hook(self, update_name, account, update):
        return HookResult()

    def on_updates_hook(self, container_name, account, updates):
        return HookResult()

    def on_send_message_hook(self, account, params):
        return HookResult()

    def add_hook(self, name, match_substring=False, priority=0):
        self._hooks[str(name)] = bool(match_substring)
        _sync_hooks()

    def remove_hook(self, name):
        self._hooks.pop(str(name), None)
        _sync_hooks()

    def add_on_send_message_hook(self, priority=0):
        self._send_hook = True
        _sync_hooks()

    def remove_on_send_message_hook(self):
        self._send_hook = False
        _sync_hooks()

    def _matches(self, name):
        for k, sub in self._hooks.items():
            if (sub and k in name) or k == name:
                return True
        return False

    # --- перехват методов (Xposed-подобный, через Pine) ---
    def hook_method(self, method_or_constructor, xposed_hook, priority=None):
        b = _bridge()
        if b is None or method_or_constructor is None or xposed_hook is None:
            return None
        err = b.init()
        if err:
            self.log(str(err))
            return None
        try:
            method_or_constructor.setAccessible(True)
        except Exception:
            pass
        u = b.hook(method_or_constructor, _make_callback(xposed_hook, self), self._pid)
        if u is not None:
            self._unhooks.append(u)
            _count_hooks()
        return u

    def hook_all_methods(self, hook_class, method_name, xposed_hook, priority=None):
        out = []
        hook_class = _as_class(hook_class)
        if hook_class is None:
            return out
        try:
            methods = list(hook_class.getDeclaredMethods())
        except Exception:
            return out
        for m in methods:
            if m.getName() == method_name:
                u = self.hook_method(m, xposed_hook, priority)
                if u is not None:
                    out.append(u)
        return out

    def hook_all_constructors(self, hook_class, xposed_hook, priority=None):
        out = []
        hook_class = _as_class(hook_class)
        if hook_class is None:
            return out
        for c in list(hook_class.getDeclaredConstructors()):
            u = self.hook_method(c, xposed_hook, priority)
            if u is not None:
                out.append(u)
        return out

    def unhook_method(self, unhook):
        b = _bridge()
        if b is not None and unhook is not None:
            b.unhook(unhook)
        if unhook in self._unhooks:
            self._unhooks.remove(unhook)
            _count_hooks()

    def _unhook_all(self):
        b = _bridge()
        for u in self._unhooks:
            try:
                if b is not None:
                    b.unhook(u)
            except Exception:
                pass
        self._unhooks = []
        _count_hooks()

    # --- меню ---
    def add_menu_item(self, menu_item_data):
        if menu_item_data is None:
            return None
        if not menu_item_data.item_id:
            menu_item_data.item_id = "%s_%d" % (self.id, len(self._menu))
        self.remove_menu_item(menu_item_data.item_id)
        self._menu.append(menu_item_data)
        self._menu.sort(key=lambda m: -int(m.priority or 0))
        return menu_item_data.item_id

    def remove_menu_item(self, item_id):
        n = len(self._menu)
        self._menu = [m for m in self._menu if m.item_id != item_id]
        return len(self._menu) != n

    # --- настройки ---
    def get_setting(self, key, default=None):
        v = self._sg.get("st_" + str(key)) if self._sg else None
        if v is None:
            return default
        try:
            return json.loads(v)
        except Exception:
            pass
        # старый формат (строки)
        if isinstance(default, bool):
            return v == "True"
        if isinstance(default, int):
            try:
                return int(v)
            except ValueError:
                return default
        return v

    def set_setting(self, key, value, reload_settings=False):
        if self._sg:
            self._sg.set("st_" + str(key), json.dumps(value, ensure_ascii=False))

    def export_settings(self):
        out = {}
        for item in _flat_settings(self):
            key = getattr(item, "key", None)
            if key:
                out[key] = self.get_setting(key, getattr(item, "default", None))
        return out

    def import_settings(self, settings, reload_settings=True):
        for k, v in (settings or {}).items():
            self.set_setting(k, v)

    def log(self, message):
        if self._sg:
            self._sg.log(str(message))

    def _report(self, e):
        self.error_message = "".join(traceback.format_exception_only(type(e), e)).strip()[-300:]
        self.log(traceback.format_exc()[-1500:])


def _flat_settings(plugin):
    try:
        return list(plugin.create_settings() or [])
    except Exception:
        return []


# ---- реестр активных плагинов (заполняет sladkiy_host) ----
active = {}


def _count_hooks():
    own = {p._pid: len(p._unhooks) for p in active.values() if p._unhooks}
    sg_guard.hooks(sum(own.values()), own.keys())


def _sync_hooks():
    if _HOOKS is None:
        return
    spec = {}
    send = False
    for p in active.values():
        if not p.enabled:
            continue
        for k, sub in p._hooks.items():
            spec[k] = spec.get(k, False) or sub
        send = send or p._send_hook
    lines = "\n".join("%s\t%s" % (k, "1" if sub else "0") for k, sub in spec.items())
    try:
        _HOOKS.setHooks(lines, send)
    except Exception:
        pass
