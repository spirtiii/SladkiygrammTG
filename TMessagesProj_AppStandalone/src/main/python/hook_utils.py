# SladkiyGram: hook_utils из exteraGram — поиск классов и доступ к приватным полям.
try:
    from java import jclass
except Exception:
    jclass = None


def find_class(class_name):
    """Класс по имени (как jclass). .getClass() даёт java.lang.Class для getDeclaredMethod."""
    if jclass is None:
        return None
    try:
        return jclass(class_name)
    except Exception:
        return None


def _field(clazz, name):
    c = clazz
    while c is not None:
        try:
            f = c.getDeclaredField(name)
            f.setAccessible(True)
            return f
        except Exception:
            c = c.getSuperclass()
    return None


def _class_of(clazz):
    if isinstance(clazz, str):
        clazz = find_class(clazz)
    if isinstance(clazz, type):
        return clazz.getClass()
    return clazz


def get_private_field(obj, field_name):
    try:
        f = _field(obj.getClass(), field_name)
        return f.get(obj) if f else None
    except Exception:
        return None


def set_private_field(obj, field_name, new_value):
    try:
        f = _field(obj.getClass(), field_name)
        if f is None:
            return False
        f.set(obj, new_value)
        return True
    except Exception:
        return False


def get_static_private_field(clazz, field_name):
    try:
        f = _field(_class_of(clazz), field_name)
        return f.get(None) if f else None
    except Exception:
        return None


def set_static_private_field(clazz, field_name, new_value):
    try:
        f = _field(_class_of(clazz), field_name)
        if f is None:
            return False
        f.set(None, new_value)
        return True
    except Exception:
        return False
