# SladkiyGram: android_utils из exteraGram.
import traceback

import sg_guard

try:
    from java import jclass, dynamic_proxy
    _J = jclass("org.telegram.messenger.SladkiyPython")
    _A = jclass("org.telegram.messenger.AndroidUtilities")
    _Runnable = jclass("java.lang.Runnable")
    _View = jclass("android.view.View")
except Exception:
    jclass = dynamic_proxy = None
    _J = _A = _Runnable = _View = None


if dynamic_proxy is not None:
    class R(dynamic_proxy(_Runnable)):
        """Runnable из Python-функции."""

        def __init__(self, fn):
            super().__init__()
            self.fn = sg_guard.bind(fn)  # SladkiyGram 12.0

        def run(self):
            try:
                self.fn()
            except Exception:
                log(traceback.format_exc())

    class OnClickListener(dynamic_proxy(_View.OnClickListener)):
        def __init__(self, fn):
            super().__init__()
            self.fn = sg_guard.bind(fn)  # SladkiyGram 12.0

        def onClick(self, view):
            try:
                self.fn(view)
            except TypeError:
                self.fn()
            except Exception:
                log(traceback.format_exc())

    class OnLongClickListener(dynamic_proxy(_View.OnLongClickListener)):
        def __init__(self, fn):
            super().__init__()
            self.fn = sg_guard.bind(fn)  # SladkiyGram 12.0

        def onLongClick(self, view):
            try:
                r = self.fn(view)
            except TypeError:
                r = self.fn()
            except Exception:
                log(traceback.format_exc())
                return False
            return bool(r) if r is not None else True
else:
    class R:
        def __init__(self, fn):
            self.fn = fn

        def run(self):
            self.fn()

    OnClickListener = OnLongClickListener = R


def run_on_ui_thread(func, delay=0):
    if _A is None:
        func()
        return
    if delay and delay > 0:
        _A.runOnUIThread(R(func), int(delay))
    else:
        _A.runOnUIThread(R(func))


def log(data):
    text = data if isinstance(data, str) else repr(data)
    if _J:
        _J.log("plugin", text)
    else:
        print(text)


def copy_to_clipboard(text):
    if _A:
        _A.addToClipboard(str(text))
        return True
    return False
