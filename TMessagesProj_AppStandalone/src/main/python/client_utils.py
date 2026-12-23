# SladkiyGram: client_utils из exteraGram.
import threading
import traceback

import sg_guard

try:
    from java import jclass, dynamic_proxy
    _J = jclass("org.telegram.messenger.SladkiyPython")
    _U = jclass("org.telegram.messenger.Utilities")
    _UC = jclass("org.telegram.messenger.UserConfig")
    _AI = jclass("org.telegram.messenger.AccountInstance")
    _LA = jclass("org.telegram.ui.LaunchActivity")
    _SMH = jclass("org.telegram.messenger.SendMessagesHelper")
    _RequestDelegate = jclass("org.telegram.tgnet.RequestDelegate")
    _NCD = jclass("org.telegram.messenger.NotificationCenter$NotificationCenterDelegate")
except Exception:
    jclass = dynamic_proxy = None
    _J = _U = _UC = _AI = _LA = _SMH = _RequestDelegate = _NCD = None

STAGE_QUEUE = "stageQueue"
GLOBAL_QUEUE = "globalQueue"
CACHE_CLEAR_QUEUE = "cacheClearQueue"
SEARCH_QUEUE = "searchQueue"
PHONE_BOOK_QUEUE = "phoneBookQueue"
THEME_QUEUE = "themeQueue"
EXTERNAL_NETWORK_QUEUE = "externalNetworkQueue"
PLUGINS_QUEUE = "pluginsQueue"

_plugins_queue = None


def _log(text):
    if _J:
        _J.log("plugin", str(text))


def get_queue_by_name(queue_name):
    global _plugins_queue
    if _U is None:
        return None
    if queue_name == PLUGINS_QUEUE:
        if _plugins_queue is None:
            _plugins_queue = jclass("org.telegram.messenger.DispatchQueue")("pluginsQueue")
        return _plugins_queue
    return getattr(_U, queue_name, None)


def run_on_queue(fn, queue_name=PLUGINS_QUEUE, delay=0):
    q = get_queue_by_name(queue_name)
    if q is None:
        t = threading.Timer((delay or 0) / 1000.0, fn)
        t.daemon = True
        t.start()
        return
    import android_utils
    r = android_utils.R(fn)
    if delay and delay > 0:
        q.postRunnable(r, int(delay))
    else:
        q.postRunnable(r)


if dynamic_proxy is not None:
    class RequestCallback(dynamic_proxy(_RequestDelegate)):
        def __init__(self, fn):
            super().__init__()
            self.fn = sg_guard.bind(fn)  # SladkiyGram 12.0

        def run(self, response, error):
            try:
                self.fn(response, error)
            except Exception:
                _log(traceback.format_exc())

    class NotificationCenterDelegate(dynamic_proxy(_NCD)):
        def __init__(self):
            super().__init__()

        def didReceivedNotification(self, id, account, args):
            pass
else:
    class RequestCallback:
        def __init__(self, fn):
            self.fn = fn

        def run(self, response, error):
            self.fn(response, error)

    class NotificationCenterDelegate:
        def didReceivedNotification(self, id, account, args):
            pass


def _account():
    return int(_UC.selectedAccount) if _UC else 0


def get_account_instance():
    return _AI.getInstance(_account()) if _AI else None


def send_request(request, fn):
    cb = fn if isinstance(fn, RequestCallback) else RequestCallback(fn)
    return get_connections_manager().sendRequest(request, cb)


def get_last_fragment():
    return _LA.getLastFragment() if _LA else None


def get_messages_controller(): return get_account_instance().getMessagesController()
def get_contacts_controller(): return get_account_instance().getContactsController()
def get_media_data_controller(): return get_account_instance().getMediaDataController()
def get_connections_manager(): return get_account_instance().getConnectionsManager()
def get_location_controller(): return get_account_instance().getLocationController()
def get_notifications_controller(): return get_account_instance().getNotificationsController()
def get_messages_storage(): return get_account_instance().getMessagesStorage()
def get_send_messages_helper(): return get_account_instance().getSendMessagesHelper()
def get_file_loader(): return get_account_instance().getFileLoader()
def get_secret_chat_helper(): return get_account_instance().getSecretChatHelper()
def get_download_controller(): return get_account_instance().getDownloadController()
def get_notifications_settings(): return get_account_instance().getNotificationsSettings()
def get_notification_center(): return get_account_instance().getNotificationCenter()
def get_user_config(): return get_account_instance().getUserConfig()


def get_media_controller():
    return jclass("org.telegram.messenger.MediaController").getInstance() if jclass else None


def _to_java_list(items):
    lst = jclass("java.util.ArrayList")()
    for e in items or []:
        lst.add(e.to_tlrpc_object() if hasattr(e, "to_tlrpc_object") else e)
    return lst


def send_message(params, on_sent=None):
    """params — dict: peer, message, replyToMsg, replyToTopMsg, entities, notify, scheduleDate, ..."""
    if not isinstance(params, dict):
        get_send_messages_helper().sendMessage(params)
        return
    peer = int(params.get("peer") or 0)
    text = params.get("message", "") or ""
    if not peer:
        return
    p = _SMH.SendMessageParams.of(str(text), peer)
    for k, v in params.items():
        if k in ("peer", "message"):
            continue
        if k == "entities" and v is not None and not hasattr(v, "size"):
            v = _to_java_list(v)
        try:
            setattr(p, k, v)
        except Exception:
            pass
    import android_utils
    android_utils.run_on_ui_thread(lambda: get_send_messages_helper().sendMessage(p))


def send_text(peer, text, **kwargs):
    d = {"peer": peer, "message": text}
    d.update(kwargs)
    send_message(d)


def _media(peer, file_path, caption, kind, high_quality=False, **kw):
    _J.sendMedia(_account(), int(peer), str(file_path), str(caption or ""), kind, bool(high_quality),
                 kw.get("replyToMsg"), bool(kw.get("with_spoiler", False)))


def send_photo(peer, file_path, caption="", high_quality=False, **kwargs):
    _media(peer, file_path, caption, "photo", high_quality, **kwargs)


def send_document(peer, file_path, caption="", **kwargs):
    _media(peer, file_path, caption, "document", **kwargs)


def send_video(peer, file_path, caption="", **kwargs):
    _media(peer, file_path, caption, "video", **kwargs)


def send_audio(peer, file_path, caption="", **kwargs):
    _media(peer, file_path, caption, "audio", **kwargs)


def edit_message(message_obj, text=None, file_path=None, with_spoiler=False, **kwargs):
    """Изменить своё сообщение (только текст)."""
    if message_obj is None or text is None:
        return
    req = jclass("org.telegram.tgnet.TLRPC$TL_messages_editMessage")()
    req.peer = get_messages_controller().getInputPeer(message_obj.getDialogId())
    req.id = message_obj.getId()
    req.message = str(text)
    req.flags |= 2048
    ents = kwargs.get("entities")
    if ents:
        req.entities = _to_java_list(ents)
        req.flags |= 8
    send_request(req, lambda r, e: get_messages_controller().processUpdates(r, False) if r is not None else None)
