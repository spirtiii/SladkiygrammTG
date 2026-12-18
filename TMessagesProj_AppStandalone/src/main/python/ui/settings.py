# SladkiyGram: заглушки экрана настроек плагинов exteraGram (настройки пока не показываются).
class _Item:
    def __init__(self, *a, **kw):
        self.__dict__.update(kw)


class Header(_Item): pass
class Switch(_Item): pass
class Input(_Item): pass
class Selector(_Item): pass
class Divider(_Item): pass
class Text(_Item): pass
class EditText(_Item): pass
