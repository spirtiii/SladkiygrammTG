# SladkiyGram: plugin_settings из exteraGram (хранилище настроек плагинов).
import json

try:
    from java import jclass
    _J = jclass("org.telegram.messenger.SladkiyPython")
except Exception:
    _J = None


def _pid(plugin_id):
    import base_plugin as bp
    for pid, p in bp.active.items():
        if p.id == plugin_id or pid == plugin_id:
            return pid
    return plugin_id


def init(plugins_dir_path, all_shared_prefs):
    pass


def get_setting(plugin_id, key, default=None):
    v = _J.get(_pid(plugin_id), "st_" + str(key)) if _J else None
    if v is None:
        return default
    try:
        return json.loads(v)
    except Exception:
        return v


def set_setting(plugin_id, key, value):
    if _J:
        _J.set(_pid(plugin_id), "st_" + str(key), json.dumps(value, ensure_ascii=False))


def clear_settings(plugin_id):
    pass


def get_all_settings(plugin_id):
    return {}


def set_all_settings(plugin_id, settings):
    for k, v in (settings or {}).items():
        set_setting(plugin_id, k, v)
