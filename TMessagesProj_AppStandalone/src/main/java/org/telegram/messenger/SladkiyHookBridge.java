package org.telegram.messenger;

import java.lang.reflect.Member;

import top.canyie.pine.Pine;
import top.canyie.pine.PineConfig;
import top.canyie.pine.callback.MethodHook;

/**
 * SladkiyGram: перехват методов для плагинов exteraGram (hook_method, hook_all_methods).
 * Работает через Pine (ART-хуки, аналог Xposed). Колбэк реализуется в Python через dynamic_proxy.
 * Параметр колбэка — Pine.CallFrame: thisObject, args, method, getResult/setResult, getThrowable/setThrowable —
 * то же, что XC_MethodHook.MethodHookParam в Xposed.
 */
public class SladkiyHookBridge {

    public interface Callback {
        void before(Pine.CallFrame frame) throws Throwable;

        void after(Pine.CallFrame frame) throws Throwable;
    }

    private static boolean inited;
    private static String initError;

    public static synchronized String init() {
        if (inited) return initError;
        inited = true;
        try {
            PineConfig.debug = false;
            PineConfig.debuggable = false;
            PineConfig.disableHiddenApiPolicy = true;
            PineConfig.disableHiddenApiPolicyForPlatformDomain = true;
            Pine.ensureInitialized();
            Pine.disableJitInline();
        } catch (Throwable t) {
            initError = "Перехват методов недоступен на этом устройстве: " + t;
            FileLog.e(t);
        }
        return initError;
    }

    /** @return объект для unhook() или null, если не получилось. */
    public static MethodHook.Unhook hook(Member member, Callback cb, String plugin) {
        if (member == null || cb == null) return null;
        if (init() != null) return null;
        SladkiyPluginGuard.onHook(member.getDeclaringClass().getName() + "." + (member instanceof java.lang.reflect.Constructor ? "<init>" : member.getName()), plugin);
        try {
            return Pine.hook(member, new MethodHook() {
                @Override
                public void beforeCall(Pine.CallFrame frame) throws Throwable {
                    try {
                        cb.before(frame);
                    } catch (Throwable t) {
                        FileLog.e(t);
                    }
                }

                @Override
                public void afterCall(Pine.CallFrame frame) throws Throwable {
                    try {
                        cb.after(frame);
                    } catch (Throwable t) {
                        FileLog.e(t);
                    }
                }
            });
        } catch (Throwable t) {
            FileLog.e(t);
            return null;
        }
    }

    public static void unhook(Object unhook) {
        if (unhook instanceof MethodHook.Unhook) {
            try {
                ((MethodHook.Unhook) unhook).unhook();
            } catch (Throwable t) {
                FileLog.e(t);
            }
        }
    }

    public static Object invokeOriginal(Member member, Object thiz, Object... args) throws Throwable {
        return Pine.invokeOriginalMethod(member, thiz, args);
    }
}
