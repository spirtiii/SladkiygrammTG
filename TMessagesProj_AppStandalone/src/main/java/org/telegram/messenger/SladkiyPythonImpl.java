package org.telegram.messenger;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

import java.util.List;

/** SladkiyGram: Python-плагины через Chaquopy. */
public class SladkiyPythonImpl implements SladkiyPython.Engine {

    private PyObject host;

    private synchronized PyObject host() {
        if (host == null) {
            if (!Python.isStarted()) {
                SladkiyPluginGuard.check(); // метка прошлого запуска читается до того, как её перезапишут
                Python.start(new AndroidPlatform(ApplicationLoader.applicationContext));
            }
            host = Python.getInstance().getModule("sladkiy_host");
        }
        return host;
    }

    private static String[] toArray(PyObject r) {
        if (r == null) return new String[]{"none"};
        List<PyObject> list = r.asList();
        String[] out = new String[list.size()];
        for (int i = 0; i < out.length; i++) {
            PyObject o = list.get(i);
            out[i] = o == null ? "" : o.toString();
        }
        return out;
    }

    @Override
    public String[] load(String id, String path) {
        try {
            return toArray(host().callAttr("load", id, path));
        } catch (Throwable e) {
            return new String[]{"Python: " + e.getMessage()};
        }
    }

    @Override
    public String[] onSend(String id, String text, long chatId) {
        try {
            return toArray(host().callAttr("on_send", id, text, chatId));
        } catch (Throwable e) {
            return new String[]{"error", String.valueOf(e.getMessage())};
        }
    }

    @Override
    public String[] onCommand(String id, String cmd, String args, long chatId) {
        try {
            return toArray(host().callAttr("on_command", id, cmd, args, chatId));
        } catch (Throwable e) {
            return new String[]{"error", String.valueOf(e.getMessage())};
        }
    }

    @Override
    public String[] onMessage(String id, String text, long chatId, long senderId) {
        try {
            return toArray(host().callAttr("on_message", id, text, chatId, senderId));
        } catch (Throwable e) {
            return new String[]{"error", String.valueOf(e.getMessage())};
        }
    }

    @Override
    public String[] onMenu(String id, String item, String text, long chatId) {
        try {
            return toArray(host().callAttr("on_menu", id, item, text, chatId));
        } catch (Throwable e) {
            return new String[]{"error", String.valueOf(e.getMessage())};
        }
    }

    @Override
    public String[] inspect(String path) {
        try {
            return toArray(host().callAttr("inspect", path));
        } catch (Throwable e) {
            return new String[]{"Python: " + e.getMessage()};
        }
    }

    @Override
    public Object call(String fn, Object... args) {
        PyObject r;
        try {
            r = host().callAttr(fn, args);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
        if (r == null) return null;
        try {
            return r.toJava(Object.class);
        } catch (Throwable e) {
            return r.toString();
        }
    }

    @Override
    public void unload(String id) {
        try {
            host().callAttr("unload", id);
        } catch (Throwable ignore) {
        }
    }
}
