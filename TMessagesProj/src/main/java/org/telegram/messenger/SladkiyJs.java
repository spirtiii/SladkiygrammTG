package org.telegram.messenger;

import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;

/**
 * SladkiyGram: движок плагинов на JavaScript (Rhino, без доступа к Java).
 *
 * Плагин — обычный .js файл:
 *   var meta = { name: "...", description: "...", author: "...", version: "1.0" };
 *   function onSend(text, chatId) { return text; }   // изменить, null — без изменений, false — не отправлять
 *   function onCommand(cmd, args, chatId) { return "ответ"; } // для сообщений вида ".cmd аргументы"
 * Доступно: SG.toast(text), SG.log(text), SG.get(key), SG.set(key, value), SG.version, SG.author
 */
public class SladkiyJs {

    public interface Host {
        void toast(String text);
        void log(String pluginId, String text);
        String get(String pluginId, String key);
        void set(String pluginId, String key, String value);
    }

    public static class Plugin {
        public String id;
        public String name;
        public String description = "";
        public String author = "";
        public String version = "";
        public String error;
        public boolean py, pySend, pyCommand, pyMessage;
        /** Плагин exteraGram (.plugin): включается через on_plugin_load, может иметь экран настроек. */
        public boolean extera, hasSettings;
        /** Безопасный режим: известно только название, сам файл не запускался. */
        public boolean asleep;
        /** Пункты меню сообщения: [id, название] */
        public final java.util.ArrayList<String[]> menu = new java.util.ArrayList<>();
        Scriptable scope;

        public boolean hasOnSend() {
            if (py) return pySend && error == null;
            return scope != null && scope.get("onSend", scope) instanceof Function;
        }

        public boolean hasOnCommand() {
            if (py) return pyCommand && error == null;
            return scope != null && scope.get("onCommand", scope) instanceof Function;
        }

        public boolean hasOnMessage() {
            if (py) return pyMessage && error == null;
            return scope != null && scope.get("onMessage", scope) instanceof Function;
        }
    }

    public static final String VERSION = "13.0.1";
    public static final String AUTHOR = "tapokCLD";
    private static final long TIME_LIMIT_MS = 500;

    private static class Limited extends ContextFactory {
        @Override
        protected Context makeContext() {
            Context cx = super.makeContext();
            cx.setOptimizationLevel(-1);
            cx.setInstructionObserverThreshold(5000);
            cx.setLanguageVersion(Context.VERSION_ES6);
            return cx;
        }

        @Override
        protected void observeInstructionCount(Context cx, int count) {
            Object start = cx.getThreadLocal("start");
            if (start instanceof Long && System.currentTimeMillis() - (Long) start > TIME_LIMIT_MS) {
                throw new Error("Плагин работает слишком долго");
            }
        }
    }

    private static final Limited FACTORY = new Limited();

    private static Context enter() {
        Context cx = FACTORY.enterContext();
        cx.putThreadLocal("start", System.currentTimeMillis());
        return cx;
    }

    static String checkSyntax(String code) {
        Context cx = enter();
        try {
            cx.compileString(code, "plugin.js", 1, null);
            return "";
        } catch (Throwable e) {
            return shortError(e);
        } finally {
            Context.exit();
        }
    }

    public static Plugin load(String id, String code, Host host) {
        Plugin p = new Plugin();
        p.id = id;
        p.name = id;
        Context cx = enter();
        try {
            ScriptableObject scope = cx.initSafeStandardObjects();
            ScriptableObject.putProperty(scope, "SG", makeApi(cx, scope, id, host));
            cx.evaluateString(scope, code, id, 1, null);
            p.scope = scope;
            Object menu = scope.get("menu", scope);
            if (menu instanceof org.mozilla.javascript.NativeArray) {
                for (Object o : (org.mozilla.javascript.NativeArray) menu) {
                    if (o instanceof NativeObject) {
                        p.menu.add(new String[]{str(((NativeObject) o).get("id"), ""), str(((NativeObject) o).get("title"), "")});
                    }
                }
            }
            Object meta = scope.get("meta", scope);
            if (meta instanceof NativeObject) {
                NativeObject m = (NativeObject) meta;
                p.name = str(m.get("name"), id);
                p.description = str(m.get("description"), "");
                p.author = str(m.get("author"), "");
                p.version = str(m.get("version"), "");
            }
        } catch (Throwable e) {
            p.error = shortError(e);
        } finally {
            Context.exit();
        }
        return p;
    }

    /** @return новая строка; null — без изменений; Boolean.FALSE — не отправлять */
    public static Object onSend(Plugin p, String text, long chatId) {
        return call(p, "onSend", text, (double) chatId);
    }

    /** @return текст ответа или null, если плагин не знает команду */
    public static Object onCommand(Plugin p, String cmd, String args, long chatId) {
        return call(p, "onCommand", cmd, args, (double) chatId);
    }

    /** Входящее сообщение. @return текст ответа или null */
    public static Object onMessage(Plugin p, String text, long chatId, long senderId) {
        return call(p, "onMessage", text, (double) chatId, (double) senderId);
    }

    public static Object onMenu(Plugin p, String item, String text, long chatId) {
        return call(p, "onMenu", item, text, (double) chatId);
    }

    private static Object call(Plugin p, String fn, Object... args) {
        if (p == null || p.scope == null) return null;
        Object f = p.scope.get(fn, p.scope);
        if (!(f instanceof Function)) return null;
        Context cx = enter();
        try {
            Object r = ((Function) f).call(cx, p.scope, p.scope, args);
            if (r == null || r instanceof Undefined) return null;
            if (r instanceof Boolean) return ((Boolean) r) ? null : Boolean.FALSE;
            return Context.toString(r);
        } catch (Throwable e) {
            p.error = shortError(e);
            return null;
        } finally {
            Context.exit();
        }
    }

    private static Scriptable makeApi(Context cx, Scriptable scope, String id, Host host) {
        Scriptable sg = cx.newObject(scope);
        ScriptableObject.putProperty(sg, "version", VERSION);
        ScriptableObject.putProperty(sg, "author", AUTHOR);
        ScriptableObject.putProperty(sg, "toast", new Fn(a -> { host.toast(arg(a, 0)); return Undefined.instance; }));
        ScriptableObject.putProperty(sg, "log", new Fn(a -> { host.log(id, arg(a, 0)); return Undefined.instance; }));
        ScriptableObject.putProperty(sg, "get", new Fn(a -> {
            String v = host.get(id, arg(a, 0));
            return v == null ? Undefined.instance : v;
        }));
        ScriptableObject.putProperty(sg, "set", new Fn(a -> { host.set(id, arg(a, 0), arg(a, 1)); return Undefined.instance; }));
        return sg;
    }

    private interface Body {
        Object run(Object[] args);
    }

    private static class Fn extends BaseFunction {
        private final Body body;

        Fn(Body body) {
            this.body = body;
        }

        @Override
        public Object call(Context cx, Scriptable scope, Scriptable thisObj, Object[] args) {
            return body.run(args);
        }
    }

    private static String arg(Object[] a, int i) {
        if (a == null || a.length <= i || a[i] == null || a[i] instanceof Undefined) return "";
        return Context.toString(a[i]);
    }

    private static String str(Object o, String def) {
        if (o == null || o instanceof Undefined || o == Scriptable.NOT_FOUND) return def;
        return Context.toString(o);
    }

    private static String shortError(Throwable e) {
        String m = e.getMessage();
        if (m == null) m = e.getClass().getSimpleName();
        return m.length() > 200 ? m.substring(0, 200) : m;
    }
}
