# SladkiyGram: диалоги для плагинов exteraGram (обёртка над org.telegram.ui.ActionBar.AlertDialog).
import traceback

import sg_guard

try:
    from java import jclass, dynamic_proxy, jarray
    _AD = jclass("org.telegram.ui.ActionBar.AlertDialog")
    _DI = jclass("android.content.DialogInterface")
    _J = jclass("org.telegram.messenger.SladkiyPython")
except Exception:
    jclass = dynamic_proxy = jarray = None
    _AD = _DI = _J = None


def _log():
    if _J:
        _J.log("plugin", traceback.format_exc()[-1500:])


if dynamic_proxy is not None:
    class _ButtonClickListenerProxy(dynamic_proxy(_AD.OnButtonClickListener)):
        def __init__(self, fn, builder):
            super().__init__()
            self.fn, self.b = sg_guard.bind(fn), builder

        def onClick(self, dialog, which):
            try:
                self.fn(self.b, which)
            except Exception:
                _log()

    class _ItemsClickListenerProxy(dynamic_proxy(_DI.OnClickListener)):
        def __init__(self, fn, builder):
            super().__init__()
            self.fn, self.b = sg_guard.bind(fn), builder

        def onClick(self, dialog, which):
            try:
                self.fn(self.b, which)
            except Exception:
                _log()

    class _DismissListenerProxy(dynamic_proxy(_DI.OnDismissListener)):
        def __init__(self, fn, builder):
            super().__init__()
            self.fn, self.b = sg_guard.bind(fn), builder

        def onDismiss(self, dialog):
            try:
                self.fn(self.b)
            except Exception:
                _log()

    class _CancelListenerProxy(dynamic_proxy(_DI.OnCancelListener)):
        def __init__(self, fn, builder):
            super().__init__()
            self.fn, self.b = sg_guard.bind(fn), builder

        def onCancel(self, dialog):
            try:
                self.fn(self.b)
            except Exception:
                _log()


class AlertDialogBuilder:
    ALERT_TYPE_MESSAGE = 0
    ALERT_TYPE_LOADING = 2
    ALERT_TYPE_SPINNER = 3
    BUTTON_POSITIVE = -1
    BUTTON_NEGATIVE = -2
    BUTTON_NEUTRAL = -3

    def __init__(self, context=None, progress_style=0, resources_provider=None):
        if context is None:
            import client_utils
            f = client_utils.get_last_fragment()
            context = f.getParentActivity() if f is not None else None
        self._context = context
        self._builder = _AD.Builder(context, int(progress_style), resources_provider)
        self._dialog = None

    def get_context(self):
        return self._context

    def _b(self, fn, listener):
        return fn(self, listener) if listener else None

    def set_title(self, title):
        self._builder.setTitle(str(title)); return self

    def set_message(self, message):
        self._builder.setMessage(message if not isinstance(message, str) else str(message)); return self

    def set_message_text_view_clickable(self, clickable):
        self._builder.setMessageTextViewClickable(bool(clickable)); return self

    def set_positive_button(self, text, listener=None):
        self._builder.setPositiveButton(str(text), _ButtonClickListenerProxy(listener, self) if listener else None); return self

    def set_negative_button(self, text, listener=None):
        self._builder.setNegativeButton(str(text), _ButtonClickListenerProxy(listener, self) if listener else None); return self

    def set_neutral_button(self, text, listener=None):
        self._builder.setNeutralButton(str(text), _ButtonClickListenerProxy(listener, self) if listener else None); return self

    def make_button_red(self, button_type):
        self._builder.makeRed(int(button_type)); return self

    def set_on_back_button_listener(self, listener=None):
        self._builder.setOnBackButtonListener(_ButtonClickListenerProxy(listener, self) if listener else None); return self

    def set_view(self, view, height=-2):
        self._builder.setView(view, int(height)); return self

    def set_items(self, items, listener=None, icons=None):
        arr = jarray(jclass("java.lang.CharSequence"))([str(i) for i in items])
        l = _ItemsClickListenerProxy(listener, self) if listener else None
        if icons:
            self._builder.setItems(arr, jarray("I")([int(i) for i in icons]), l)
        else:
            self._builder.setItems(arr, l)
        return self

    def set_on_dismiss_listener(self, listener=None):
        self._builder.setOnDismissListener(_DismissListenerProxy(listener, self) if listener else None); return self

    def set_on_cancel_listener(self, listener=None):
        self._builder.setOnCancelListener(_CancelListenerProxy(listener, self) if listener else None); return self

    def set_top_image(self, res_id, background_color):
        self._builder.setTopImage(int(res_id), int(background_color)); return self

    def set_top_drawable(self, drawable, background_color):
        self._builder.setTopImage(drawable, int(background_color)); return self

    def set_top_animation(self, res_id, size, auto_repeat, background_color, layer_colors=None):
        self._builder.setTopAnimation(int(res_id), int(size), bool(auto_repeat), int(background_color)); return self

    def set_top_animation_is_new(self, is_new):
        self._builder.setTopAnimationIsNew(bool(is_new)); return self

    def set_dim_enabled(self, enabled):
        self._builder.setDimEnabled(bool(enabled)); return self

    def set_dialog_button_color_key(self, theme_key):
        self._builder.setDialogButtonColorKey(int(theme_key)); return self

    def set_blurred_background(self, blur, blur_behind_if_possible=True):
        self._builder.setBlurredBackground(bool(blur)); return self

    def create(self):
        if self._dialog is None:
            self._dialog = self._builder.create()
        return self

    def show(self):
        import android_utils

        def run():
            self.create()
            try:
                import client_utils
                f = client_utils.get_last_fragment()
                if f is not None and f.getParentActivity() is not None:
                    f.showDialog(self._dialog)
                    return
            except Exception:
                pass
            self._dialog.show()
        android_utils.run_on_ui_thread(run)
        return self

    def dismiss(self):
        if self._dialog is not None:
            import android_utils
            android_utils.run_on_ui_thread(lambda: self._dialog.dismiss())

    def get_dialog(self):
        return self._dialog

    def get_button(self, button_type):
        return self._dialog.getButton(int(button_type)) if self._dialog is not None else None

    def set_progress(self, progress):
        if self._dialog is not None:
            self._dialog.setProgress(int(progress))

    def set_cancelable(self, cancelable):
        if self._dialog is not None:
            self._dialog.setCancelable(bool(cancelable))

    def set_canceled_on_touch_outside(self, cancel):
        if self._dialog is not None:
            self._dialog.setCanceledOnTouchOutside(bool(cancel))
