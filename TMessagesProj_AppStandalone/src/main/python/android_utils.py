# SladkiyGram: упрощённый android_utils из exteraGram.
try:
    from java import jclass
    _J = jclass("org.telegram.messenger.SladkiyPython")
    _A = jclass("org.telegram.messenger.AndroidUtilities")
except Exception:
    _J = _A = None


def log(text):
    if _J:
        _J.log("plugin", str(text))


def run_on_ui_thread(fn, delay=0):
    fn()


def copy_to_clipboard(text):
    if _A:
        _A.addToClipboard(str(text))
        return True
    return False


class OnClickListener:
    def __init__(self, fn):
        self.fn = fn


class R:
    pass
