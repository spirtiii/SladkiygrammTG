# SladkiyGram: совместимость с плагинами exteraGram (.plugin).
# Поддерживается: метаданные __name__/__description__/__author__/__version__,
# хук отправки сообщений, пункты в меню сообщения, настройки через get_setting/set_setting.
# Перехват кода Telegram (hook_method, add_hook для запросов) не поддерживается — такие вызовы ничего не делают.
from enum import Enum


class HookStrategy(Enum):
    DEFAULT = 0
    CANCEL = 1
    MODIFY = 2
    MODIFY_FINAL = 3


class HookResult:
    def __init__(self, strategy=HookStrategy.DEFAULT, params=None, request=None, update=None, updates=None, response=None):
        self.strategy = strategy
        self.params = params
        self.request = request


class MenuItemType(Enum):
    MESSAGE_CONTEXT_MENU = "message"
    DRAWER_MENU = "drawer"
    CHAT_ACTION_MENU = "chat"
    PROFILE_ACTION_MENU = "profile"


class MenuItemData:
    def __init__(self, menu_type=None, text="", on_click=None, item_id=None, icon=None, subtext=None, condition=None, priority=0, **kw):
        self.menu_type = menu_type
        self.text = text
        self.on_click = on_click
        self.item_id = item_id or text
        self.icon = icon


class SendMessageParams:
    """Упрощённые params: .message — текст, .peer — id чата."""

    def __init__(self, message, peer):
        self.message = message
        self.peer = peer
        self.caption = None


class AppEvent(Enum):
    START = 0
    STOP = 1
    PAUSE = 2
    RESUME = 3


class MethodHook:
    pass


class MethodReplacement:
    pass


class BasePlugin:
    def __init__(self):
        self.id = ""
        self._send_hook = False
        self._menu = []
        self._sg = None

    # --- жизненный цикл ---
    def on_plugin_load(self):
        pass

    def on_plugin_unload(self):
        pass

    def on_app_event(self, event_type):
        pass

    def create_settings(self):
        return []

    # --- хуки ---
    def add_on_send_message_hook(self, priority=0):
        self._send_hook = True

    def remove_on_send_message_hook(self):
        self._send_hook = False

    def add_hook(self, name, match_substring=False, priority=0):
        pass  # перехват запросов к серверу не поддерживается

    def remove_hook(self, name):
        pass

    def hook_method(self, *a, **kw):
        return None  # перехват кода Telegram не поддерживается

    def hook_all_methods(self, *a, **kw):
        return []

    def unhook_method(self, *a, **kw):
        pass

    def on_send_message_hook(self, account, params):
        return HookResult()

    # --- меню ---
    def add_menu_item(self, item):
        if item is None:
            return None
        if item.menu_type in (None, MenuItemType.MESSAGE_CONTEXT_MENU):
            self._menu.append(item)
        return item.item_id

    def remove_menu_item(self, item_id):
        self._menu = [m for m in self._menu if m.item_id != item_id]

    # --- настройки ---
    def get_setting(self, key, default=None):
        v = self._sg.get("st_" + key) if self._sg else None
        if v is None:
            return default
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
            self._sg.set("st_" + key, value)

    def log(self, text):
        if self._sg:
            self._sg.log(text)
