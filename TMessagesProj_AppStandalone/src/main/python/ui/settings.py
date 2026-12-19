# SladkiyGram: элементы экрана настроек плагинов exteraGram. Экран рисует SladkiyPluginSettingsActivity.
from dataclasses import dataclass
from typing import Any, Callable, List


@dataclass
class Switch:
    key: str
    text: str
    default: bool
    subtext: str = None
    icon: str = None
    on_change: Callable = None
    on_long_click: Callable = None
    link_alias: str = None
    type: str = "switch"


@dataclass
class Selector:
    key: str
    text: str
    default: int
    items: List[str]
    icon: str = None
    on_change: Callable = None
    on_long_click: Callable = None
    link_alias: str = None
    type: str = "selector"


@dataclass
class Input:
    key: str
    text: str
    default: str = ""
    subtext: str = None
    icon: str = None
    on_change: Callable = None
    on_long_click: Callable = None
    link_alias: str = None
    type: str = "input"


@dataclass
class Text:
    text: str
    icon: str = None
    accent: bool = False
    red: bool = False
    on_click: Callable = None
    create_sub_fragment: Callable = None
    on_long_click: Callable = None
    link_alias: str = None
    type: str = "text"


@dataclass
class Header:
    text: str
    type: str = "header"


@dataclass
class Divider:
    text: str = None
    type: str = "divider"


@dataclass
class EditText:
    key: str
    hint: str
    default: str = ""
    multiline: bool = False
    max_length: int = 0
    mask: str = None
    on_change: Callable = None
    type: str = "edit"


@dataclass
class Custom:
    view: Any = None
    type: str = "custom"
