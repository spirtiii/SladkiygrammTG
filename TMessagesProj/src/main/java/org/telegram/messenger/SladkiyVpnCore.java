package org.telegram.messenger;

import android.net.VpnService;

/** SladkiyGram 12.0: вход в libsgvpn.so (исходники — sladkiy/vpn). Живёт только в процессе :sgvpn. */
final class SladkiyVpnCore {

    static volatile VpnService service;
    private static boolean loaded;

    static synchronized boolean load() {
        if (loaded) return true;
        try {
            System.loadLibrary("sgvpn");
            loaded = true;
        } catch (Throwable e) {
            android.util.Log.e("sgvpn", "load", e);
        }
        return loaded;
    }

    /** Зовёт движок: его собственные соединения идут мимо VPN. */
    @SuppressWarnings("unused")
    static boolean protect(int fd) {
        VpnService s = service;
        return s != null && s.protect(fd);
    }

    /** @return null, если включился, иначе что пошло не так. Номер файла дальше принадлежит движку. */
    static native String start(int fd, String config, boolean wireguard);

    static native void stop();

    /** Принято и отправлено, в байтах. */
    static native long[] traffic();

    /** Задержка сервера в миллисекундах или -1. Включённый VPN не трогает. */
    static native long probe(String config, boolean wireguard, String addresses, String url, String pageIP, int timeoutMs);
}
