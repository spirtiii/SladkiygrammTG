# SladkiyGram 12.0: метка «сейчас работает плагин X».
# Если в этот момент упадёт нативный код или приложение зависнет, обработчик ошибок не сработает, а метка останется в файле,
# и при следующем запуске SladkiyPluginGuard узнает, кого выключить. Файл отображён в память: запись стоит пару микросекунд.
import mmap
import struct
import sys
import threading

SLOT, SLOTS = 96, 64  # как в SladkiyPluginGuard.java

_map = None
_free = []
_local = threading.local()


def open_mark(path):
    global _map
    try:
        with open(path, "w+b") as f:
            f.truncate(SLOT * (SLOTS + 1))
            _map = mmap.mmap(f.fileno(), SLOT * (SLOTS + 1))
        _free[:] = range(1, SLOTS + 1)
    except Exception:
        _map = None


def _write(slot, number, pid):
    b = str(pid or "").encode("utf-8")[:SLOT - 5]
    _map[slot * SLOT:slot * SLOT + 5 + len(b)] = struct.pack("<iB", number, len(b)) + b


def current():
    """Плагин, который выполняется в этом потоке. Нужен, чтобы подписать обработчик, созданный внутри плагина."""
    pid = getattr(_local, "pid", None)
    if pid is not None:
        return pid
    try:  # поток, который плагин запустил сам
        f = sys._getframe(1)
        while f is not None:
            pid = getattr(f.f_globals.get("sg"), "_pid", None)  # не по __name__: плагины exteraGram ставят туда своё название
            if pid is not None:
                return pid
            f = f.f_back
    except Exception:
        pass
    return None


class running:
    """with running(pid): вызов плагина."""
    __slots__ = ("pid", "past", "slot")

    def __init__(self, pid):
        self.pid = pid

    def __enter__(self):
        self.past = getattr(_local, "pid", None)
        self.slot = 0
        if self.pid is None:
            return self
        _local.pid = self.pid
        if _map is not None and self.past != self.pid:
            slot = getattr(_local, "slot", 0)
            if not slot:
                try:
                    slot = _free.pop()
                except IndexError:
                    return self
                _local.slot = self.slot = slot
            _write(slot, threading.get_native_id(), self.pid)
        return self

    def __exit__(self, *exc):
        if self.pid is None:
            return False
        _local.pid = self.past
        if _map is not None and self.past != self.pid:
            slot = getattr(_local, "slot", 0)
            if self.slot:
                _write(slot, 0, "")
                _local.slot = 0
                _free.append(slot)
            elif slot:
                _write(slot, threading.get_native_id(), self.past)
        return False


def bind(fn):
    """Обработчик (нажатие, отложенный вызов, ответ сервера) помнит, какой плагин его создал."""
    pid = current()
    if pid is None or not callable(fn):
        return fn

    def call(*args, **kwargs):
        with running(pid):
            return fn(*args, **kwargs)
    return call


def hooks(count, owners):
    """Сколько методов перехвачено и чьи это перехваты: имя пишем, только если плагин один."""
    if _map is not None:
        _write(0, count, next(iter(owners)) if len(owners) == 1 else "")
