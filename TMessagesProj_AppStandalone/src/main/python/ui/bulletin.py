# SladkiyGram: всплывающие плашки (Bulletin) для плагинов exteraGram.
try:
    from java import jclass
    _BF = jclass("org.telegram.ui.Components.BulletinFactory")
    _B = jclass("org.telegram.ui.Components.Bulletin")
    _R = jclass("org.telegram.messenger.R")
    _LA = jclass("org.telegram.ui.LaunchActivity")
    _J = jclass("org.telegram.messenger.SladkiyPython")
except Exception:
    jclass = _BF = _B = _R = _LA = _J = None


def _ui(fn):
    import android_utils
    android_utils.run_on_ui_thread(fn)


def _factory(fragment):
    f = fragment if fragment is not None else (_LA.getLastFragment() if _LA else None)
    if f is not None:
        try:
            return _BF.of(f)
        except Exception:
            pass
    return _BF.global_()


class BulletinHelper:
    DURATION_SHORT = 1500
    DURATION_LONG = 2750
    DURATION_PROLONG = 5000

    @classmethod
    def _safe(cls, fn, fallback_text):
        def run():
            try:
                fn()
            except Exception:
                if _J:
                    _J.toast(str(fallback_text))
        _ui(run)

    @classmethod
    def show_info(cls, message, fragment=None):
        cls._safe(lambda: _factory(fragment).createSimpleBulletin(_R.raw.info, str(message)).show(), message)

    @classmethod
    def show_error(cls, message, fragment=None):
        cls._safe(lambda: _factory(fragment).createErrorBulletin(str(message)).show(), message)

    @classmethod
    def show_success(cls, message, fragment=None):
        cls._safe(lambda: _factory(fragment).createSuccessBulletin(str(message)).show(), message)

    @classmethod
    def show_simple(cls, text, icon_res_id, fragment=None):
        cls._safe(lambda: _factory(fragment).createSimpleBulletin(int(icon_res_id), str(text)).show(), text)

    @classmethod
    def show_two_line(cls, title, subtitle, icon_res_id, fragment=None):
        cls._safe(lambda: _factory(fragment).createSimpleBulletin(int(icon_res_id), str(title), str(subtitle)).show(), title)

    @classmethod
    def show_with_button(cls, text, icon_res_id, button_text, on_click, fragment=None, duration=2750):
        import android_utils

        def run():
            r = android_utils.R(on_click if on_click else (lambda: None))
            _factory(fragment).createSimpleBulletin(int(icon_res_id), str(text), str(button_text), int(duration), r).show()
        cls._safe(run, text)

    @classmethod
    def show_undo(cls, text, on_undo, on_action=None, subtitle=None, fragment=None):
        cls.show_with_button(text, _R.raw.info if _R else 0, "Отменить", on_undo, fragment, cls.DURATION_PROLONG)
        if on_action:
            import client_utils
            client_utils.run_on_queue(on_action, client_utils.PLUGINS_QUEUE, cls.DURATION_PROLONG)

    @classmethod
    def show_copied_to_clipboard(cls, message=None, fragment=None):
        cls._safe(lambda: _factory(fragment).createCopyBulletin(str(message) if message else "Скопировано").show(),
                  message or "Скопировано")

    @classmethod
    def show_link_copied(cls, is_private_link_info=False, fragment=None):
        cls._safe(lambda: _factory(fragment).createCopyLinkBulletin(bool(is_private_link_info)).show(), "Ссылка скопирована")

    @classmethod
    def show_file_saved_to_gallery(cls, is_video=False, amount=1, fragment=None):
        cls.show_success("Видео сохранено в галерею" if is_video else "Сохранено в галерею", fragment)

    @classmethod
    def show_file_saved_to_downloads(cls, file_type_enum_name="UNKNOWN", amount=1, fragment=None):
        cls.show_success("Сохранено в загрузки", fragment)
