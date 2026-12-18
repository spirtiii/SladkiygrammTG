# SladkiyGram: всплывающие сообщения для плагинов exteraGram.
try:
    from java import jclass
    _J = jclass("org.telegram.messenger.SladkiyPython")
except Exception:
    _J = None


class BulletinHelper:
    @staticmethod
    def _t(text, *a, **kw):
        if _J:
            _J.toast(str(text))

    show_info = show_error = show_success = show_simple = show_copied_to_clipboard = _t

    @staticmethod
    def show_with_button(text, *a, **kw):
        BulletinHelper._t(text)
