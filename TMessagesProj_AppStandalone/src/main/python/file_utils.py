# SladkiyGram: file_utils из exteraGram.
import os

try:
    from java import jclass
    _ctx = lambda: jclass("org.telegram.messenger.ApplicationLoader").applicationContext
except Exception:
    jclass = None
    _ctx = None


def _files():
    return str(_ctx().getFilesDir().getAbsolutePath()) if _ctx else os.getcwd()


def get_plugins_dir():
    return os.path.join(_files(), "sladkiy_plugins")


def get_cache_dir():
    return str(_ctx().getCacheDir().getAbsolutePath()) if _ctx else os.getcwd()


def get_files_dir():
    return _files()


def _public(kind):
    try:
        F = jclass("org.telegram.messenger.FileLoader")
        d = F.getDirectory(getattr(F, kind))
        if d is not None:
            return str(d.getAbsolutePath())
    except Exception:
        pass
    return get_cache_dir()


def get_images_dir():
    return _public("MEDIA_DIR_IMAGE")


def get_videos_dir():
    return _public("MEDIA_DIR_VIDEO")


def get_audios_dir():
    return _public("MEDIA_DIR_AUDIO")


def get_documents_dir():
    return _public("MEDIA_DIR_DOCUMENT")


def read_file(file_path):
    with open(file_path, encoding="utf-8") as f:
        return f.read()


def write_file(file_path, content):
    d = os.path.dirname(file_path)
    if d:
        os.makedirs(d, exist_ok=True)
    with open(file_path, "w", encoding="utf-8") as f:
        f.write(content)


def delete_file(file_path):
    try:
        os.remove(file_path)
        return True
    except Exception:
        return False


def ensure_dir_exists(dir_path):
    os.makedirs(dir_path, exist_ok=True)


def list_dir(path, recursive=False, include_files=True, include_dirs=False, extensions=None):
    out = []
    exts = tuple(e.lower() if e.startswith(".") else "." + e.lower() for e in (extensions or []))
    for root, dirs, files in os.walk(path):
        if include_dirs:
            out += [os.path.join(root, d) for d in dirs]
        if include_files:
            for f in files:
                if not exts or f.lower().endswith(exts):
                    out.append(os.path.join(root, f))
        if not recursive:
            break
    return out
