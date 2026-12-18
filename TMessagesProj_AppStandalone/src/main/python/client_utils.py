# SladkiyGram: упрощённый client_utils из exteraGram.
import threading

try:
    from java import jclass
    _J = jclass("org.telegram.messenger.SladkiyPython")
except Exception:
    _J = None


def send_message(params, on_sent=None):
    peer = params.get("peer") if isinstance(params, dict) else getattr(params, "peer", 0)
    text = params.get("message") if isinstance(params, dict) else getattr(params, "message", "")
    if _J and peer:
        _J.sendText(int(peer), str(text))


def send_text(peer, text):
    send_message({"peer": peer, "message": text})


def run_on_queue(fn, queue_name=None, delay=0):
    t = threading.Timer(delay / 1000.0 if delay else 0, fn)
    t.daemon = True
    t.start()


def get_last_fragment():
    return None
