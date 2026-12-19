# SladkiyGram: заглушка Xposed для плагинов exteraGram. Настоящий перехват — base_plugin.hook_method (Pine).


class XC_MethodHook:
    class MethodHookParam:
        pass

    class Unhook:
        pass

    def beforeHookedMethod(self, param):
        pass

    def afterHookedMethod(self, param):
        pass


class XC_MethodReplacement(XC_MethodHook):
    DO_NOTHING = None


class XposedBridge:
    @staticmethod
    def log(text):
        import android_utils
        android_utils.log(text)

    @staticmethod
    def invokeOriginalMethod(method, this_obj, args):
        from java import jclass
        return jclass("org.telegram.messenger.SladkiyHookBridge").invokeOriginal(method, this_obj, args)


class XposedHelpers:
    @staticmethod
    def findClass(name, loader=None):
        import hook_utils
        return hook_utils.find_class(name)

    @staticmethod
    def getObjectField(obj, name):
        import hook_utils
        return hook_utils.get_private_field(obj, name)

    @staticmethod
    def setObjectField(obj, name, value):
        import hook_utils
        hook_utils.set_private_field(obj, name, value)

    getIntField = getBooleanField = getLongField = getObjectField
    setIntField = setBooleanField = setLongField = setObjectField

    @staticmethod
    def getStaticObjectField(clazz, name):
        import hook_utils
        return hook_utils.get_static_private_field(clazz, name)

    @staticmethod
    def setStaticObjectField(clazz, name, value):
        import hook_utils
        hook_utils.set_static_private_field(clazz, name, value)

    @staticmethod
    def callMethod(obj, name, *args):
        return getattr(obj, name)(*args)

    @staticmethod
    def callStaticMethod(clazz, name, *args):
        return getattr(clazz, name)(*args)
