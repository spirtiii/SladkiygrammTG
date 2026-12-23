// libsgvpn.so: мост между SladkiyVpnCore.java и пакетом tunnel.
package main

/*
#cgo LDFLAGS: -llog
#include <stdlib.h>
#include <stdint.h>
int sg_protect(int fd);
*/
import "C"

import (
	"time"

	"sladkiy/vpn/tunnel"
)

func init() {
	tunnel.SetProtect(func(fd int) bool { return C.sg_protect(C.int(fd)) != 0 })
}

// text отдаёт строку в C; освобождает её jni.c. Пустая строка — nil.
func text(err error) *C.char {
	if err == nil {
		return nil
	}
	return C.CString(err.Error())
}

//export sgStart
func sgStart(fd C.int, config *C.char, wireguard C.int) *C.char {
	return text(tunnel.Start(int(fd), C.GoString(config), wireguard != 0))
}

//export sgStop
func sgStop() { tunnel.Stop() }

//export sgTraffic
func sgTraffic(rx, tx *C.int64_t) {
	r, t := tunnel.Traffic()
	*rx, *tx = C.int64_t(r), C.int64_t(t)
}

//export sgProbe
func sgProbe(config *C.char, wireguard C.int, addresses, url, pageIP *C.char, timeoutMs C.int, ms *C.int64_t) *C.char {
	d, err := tunnel.Probe(C.GoString(config), wireguard != 0, C.GoString(addresses), C.GoString(url), C.GoString(pageIP),
		time.Duration(timeoutMs)*time.Millisecond)
	*ms = C.int64_t(d)
	return text(err)
}

func main() {}
