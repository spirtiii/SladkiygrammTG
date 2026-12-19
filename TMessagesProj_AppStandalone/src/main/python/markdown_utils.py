# SladkiyGram: markdown_utils из exteraGram — разбор Markdown в текст + сущности Telegram.
# Поддерживается: **жирный**, __курсив__, ~~зачёркнутый~~, ||спойлер||, `код`, ```lang\nблок```, [текст](ссылка),
# а также *курсив* и _курсив_.
import re
from dataclasses import dataclass
from enum import Enum
from typing import Optional

try:
    from java import jclass
except Exception:
    jclass = None

__all__ = ["parse_markdown", "TLEntityType", "RawEntity", "ParsedMessage"]


class TLEntityType(Enum):
    CODE = "code"
    PRE = "pre"
    STRIKETHROUGH = "strikethrough"
    TEXT_LINK = "text_link"
    BOLD = "bold"
    ITALIC = "italic"
    UNDERLINE = "underline"
    SPOILER = "spoiler"
    CUSTOM_EMOJI = "custom_emoji"


_TL = {
    TLEntityType.CODE: "TL_messageEntityCode",
    TLEntityType.PRE: "TL_messageEntityPre",
    TLEntityType.STRIKETHROUGH: "TL_messageEntityStrike",
    TLEntityType.TEXT_LINK: "TL_messageEntityTextUrl",
    TLEntityType.BOLD: "TL_messageEntityBold",
    TLEntityType.ITALIC: "TL_messageEntityItalic",
    TLEntityType.UNDERLINE: "TL_messageEntityUnderline",
    TLEntityType.SPOILER: "TL_messageEntitySpoiler",
    TLEntityType.CUSTOM_EMOJI: "TL_messageEntityCustomEmoji",
}


@dataclass
class RawEntity:
    type: TLEntityType
    offset: int
    length: int
    language: Optional[str] = None
    url: Optional[str] = None
    document_id: Optional[int] = None

    def to_tlrpc_object(self):
        e = jclass("org.telegram.tgnet.TLRPC$" + _TL[self.type])()
        e.offset = int(self.offset)
        e.length = int(self.length)
        if self.type == TLEntityType.PRE:
            e.language = self.language or ""
        if self.type == TLEntityType.TEXT_LINK:
            e.url = self.url or ""
        if self.type == TLEntityType.CUSTOM_EMOJI and self.document_id:
            e.document_id = int(self.document_id)
        return e


@dataclass
class ParsedMessage:
    text: str
    entities: tuple


def _u16(s):
    """Длина в UTF-16 (как считает Telegram)."""
    return len(s.encode("utf-16-le")) // 2


_TOKENS = [
    (re.compile(r"```(\w*)\n?([\s\S]*?)```"), TLEntityType.PRE),
    (re.compile(r"`([^`\n]+)`"), TLEntityType.CODE),
    (re.compile(r"\[([^\]]+)\]\(([^)\s]+)\)"), TLEntityType.TEXT_LINK),
    (re.compile(r"\*\*([\s\S]+?)\*\*"), TLEntityType.BOLD),
    (re.compile(r"__([\s\S]+?)__"), TLEntityType.ITALIC),
    (re.compile(r"~~([\s\S]+?)~~"), TLEntityType.STRIKETHROUGH),
    (re.compile(r"\|\|([\s\S]+?)\|\|"), TLEntityType.SPOILER),
    (re.compile(r"(?<![\w*])\*(?!\s)([^*\n]+?)\*(?!\w)"), TLEntityType.ITALIC),
    (re.compile(r"(?<![\w_])_(?!\s)([^_\n]+?)_(?!\w)"), TLEntityType.ITALIC),
]


def _parse(md):
    out, ents = "", []
    i = 0
    while i < len(md):
        best = None
        for rx, t in _TOKENS:
            m = rx.search(md, i)
            if m and (best is None or m.start() < best[0].start()):
                best = (m, t)
        if best is None:
            out += md[i:]
            break
        m, t = best
        out += md[i:m.start()]
        start = _u16(out)
        if t == TLEntityType.PRE:
            inner, sub = m.group(2), []
            lang = m.group(1) or ""
        elif t == TLEntityType.CODE:
            inner, sub, lang = m.group(1), [], None
        else:
            inner, sub = _parse(m.group(1))
            lang = None
        for e in sub:
            e.offset += start
        out += inner
        length = _u16(inner)
        if length > 0:
            ents.append(RawEntity(t, start, length, language=lang, url=m.group(2) if t == TLEntityType.TEXT_LINK else None))
        ents.extend(sub)
        i = m.end()
    return out, ents


def parse_markdown(markdown):
    text, ents = _parse(str(markdown))
    ents.sort(key=lambda e: (e.offset, -e.length))
    return ParsedMessage(text, tuple(ents))
