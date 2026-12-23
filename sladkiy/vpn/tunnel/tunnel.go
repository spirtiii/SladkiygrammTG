// Package tunnel — VPN SladkiyGram: два готовых движка за одним набором функций.
// Ссылки vless, vmess, trojan, ss и hysteria2 ведёт Xray, файлы WireGuard и AmneziaWG — amneziawg-go.
// Ключи сюда приходят уже разобранными (SladkiyVpnKey.java) и никуда не пишутся.
package tunnel

import (
	"context"
	"errors"
	"io"
	"net"
	"net/http"
	"os"
	"runtime/debug"
	"strconv"
	"strings"
	"sync"
	"syscall"
	"time"

	"github.com/amnezia-vpn/amneziawg-go/conn"
	"github.com/amnezia-vpn/amneziawg-go/device"
	"github.com/amnezia-vpn/amneziawg-go/tun"
	"golang.org/x/sys/unix"

	xlog "github.com/xtls/xray-core/common/log"
	xnet "github.com/xtls/xray-core/common/net"
	"github.com/xtls/xray-core/core"
	"github.com/xtls/xray-core/features/outbound"
	"github.com/xtls/xray-core/features/stats"
	"github.com/xtls/xray-core/infra/conf/serial"
	"github.com/xtls/xray-core/transport/internet"

	// только то, что нужно клиенту: серверные части, API и команды не берём
	_ "github.com/xtls/xray-core/app/dispatcher"
	_ "github.com/xtls/xray-core/app/dns"
	_ "github.com/xtls/xray-core/app/log"
	_ "github.com/xtls/xray-core/app/policy"
	_ "github.com/xtls/xray-core/app/proxyman/inbound"
	_ "github.com/xtls/xray-core/app/proxyman/outbound"
	_ "github.com/xtls/xray-core/app/router"
	_ "github.com/xtls/xray-core/app/stats"
	_ "github.com/xtls/xray-core/proxy/blackhole"
	_ "github.com/xtls/xray-core/proxy/dns"
	_ "github.com/xtls/xray-core/proxy/freedom"
	_ "github.com/xtls/xray-core/proxy/hysteria"
	_ "github.com/xtls/xray-core/proxy/shadowsocks"
	_ "github.com/xtls/xray-core/proxy/shadowsocks_2022"
	_ "github.com/xtls/xray-core/proxy/socks"
	_ "github.com/xtls/xray-core/proxy/trojan"
	_ "github.com/xtls/xray-core/proxy/tun"
	_ "github.com/xtls/xray-core/proxy/vless/outbound"
	_ "github.com/xtls/xray-core/proxy/vmess/outbound"
	_ "github.com/xtls/xray-core/transport/internet/grpc"
	_ "github.com/xtls/xray-core/transport/internet/headers/http"
	_ "github.com/xtls/xray-core/transport/internet/headers/noop"
	_ "github.com/xtls/xray-core/transport/internet/httpupgrade"
	_ "github.com/xtls/xray-core/transport/internet/hysteria"
	_ "github.com/xtls/xray-core/transport/internet/kcp"
	_ "github.com/xtls/xray-core/transport/internet/reality"
	_ "github.com/xtls/xray-core/transport/internet/splithttp"
	_ "github.com/xtls/xray-core/transport/internet/tagged/taggedimpl"
	_ "github.com/xtls/xray-core/transport/internet/tcp"
	_ "github.com/xtls/xray-core/transport/internet/tls"
	_ "github.com/xtls/xray-core/transport/internet/udp"
	_ "github.com/xtls/xray-core/transport/internet/websocket"
)

// tunFdEnv — откуда входящее «tun» Xray берёт номер открытого файла.
const tunFdEnv = "xray.tun.fd"

var (
	mu     sync.Mutex
	active engine

	protectMu sync.RWMutex
	protect   func(fd int) bool
)

type engine interface {
	traffic() (rx, tx int64)
	close()
}

func init() {
	debug.SetGCPercent(50) // отдельный процесс, лишней памяти не держим
	xlog.RegisterHandler(quiet{})
	_ = internet.RegisterDialerController(func(_, _ string, c syscall.RawConn) error {
		return c.Control(func(fd uintptr) { guard(int(fd)) })
	})
}

// quiet: в сообщениях Xray бывают адреса, поэтому их никуда не пишем.
type quiet struct{}

func (quiet) Handle(xlog.Message) {}

// SetProtect задаёт VpnService.protect: соединения самого движка идут мимо VPN, иначе он завернул бы сам себя.
func SetProtect(f func(fd int) bool) {
	protectMu.Lock()
	protect = f
	protectMu.Unlock()
}

func guard(fd int) {
	protectMu.RLock()
	f := protect
	protectMu.RUnlock()
	if f != nil {
		f(fd)
	}
}

// Start включает движок на открытом туннеле. Номер файла после вызова принадлежит движку, даже если вернулась ошибка.
func Start(fd int, config string, wireguard bool) (err error) {
	mu.Lock()
	defer mu.Unlock()
	if active != nil {
		active.close()
		active = nil
	}
	defer func() {
		if r := recover(); r != nil { // ошибка в чужом ключе не должна уронить службу
			err = errors.New("движок остановился на этом ключе")
		}
	}()
	var e engine
	if wireguard {
		e, err = startWireGuard(fd, config)
	} else {
		e, err = startXray(fd, config)
	}
	if err != nil {
		return err
	}
	active = e
	return nil
}

func Stop() {
	mu.Lock()
	defer mu.Unlock()
	if active != nil {
		active.close()
		active = nil
	}
}

// Traffic — сколько принято и отправлено с включения.
func Traffic() (rx, tx int64) {
	mu.Lock()
	defer mu.Unlock()
	if active == nil {
		return 0, 0
	}
	return active.traffic()
}

// ---------- Xray ----------

type xray struct {
	fd int
	in *core.Instance
}

// У Xray один общий указатель на список выходов, а у нас рядом живут основной движок и проверки серверов.
// Поэтому список тоже общий: ищем выход у всех, имена у них разные.
type exits struct {
	outbound.Manager
	mu  sync.RWMutex
	all map[*core.Instance]outbound.Manager
}

var live = exits{all: map[*core.Instance]outbound.Manager{}}

func (e *exits) GetHandler(tag string) outbound.Handler {
	e.mu.RLock()
	defer e.mu.RUnlock()
	for _, m := range e.all {
		if h := m.GetHandler(tag); h != nil {
			return h
		}
	}
	return nil
}

func newXray(config string) (*core.Instance, error) {
	c, err := serial.LoadJSONConfig(strings.NewReader(config))
	if err != nil {
		return nil, err
	}
	in, err := core.New(c)
	if err != nil {
		return nil, err
	}
	if m, ok := in.GetFeature(outbound.ManagerType()).(outbound.Manager); ok {
		live.mu.Lock()
		live.all[in] = m
		live.mu.Unlock()
	}
	internet.InitSystemDialer(nil, &live) // имена сервера уже заменены адресами, искать их здесь нечем и незачем
	if err = in.Start(); err != nil {
		endXray(in)
		return nil, err
	}
	return in, nil
}

func endXray(in *core.Instance) {
	live.mu.Lock()
	delete(live.all, in)
	live.mu.Unlock()
	_ = in.Close()
}

func startXray(fd int, config string) (engine, error) {
	_ = os.Setenv(tunFdEnv, strconv.Itoa(fd))
	in, err := newXray(config)
	if err != nil {
		_ = unix.Close(fd)
		return nil, err
	}
	return &xray{fd: fd, in: in}, nil
}

func (x *xray) traffic() (int64, int64) {
	m, ok := x.in.GetFeature(stats.ManagerType()).(stats.Manager)
	if !ok {
		return 0, 0
	}
	value := func(way string) int64 {
		if c := m.GetCounter("outbound>>>proxy>>>traffic>>>" + way); c != nil {
			return c.Value()
		}
		return 0
	}
	return value("downlink"), value("uplink")
}

func (x *xray) close() {
	endXray(x.in)
	_ = unix.Close(x.fd)
}

// ---------- WireGuard и AmneziaWG ----------

type wireGuard struct {
	dev *device.Device
}

func silent() *device.Logger {
	none := func(string, ...any) {}
	return &device.Logger{Verbosef: none, Errorf: none}
}

func startWireGuard(fd int, config string) (engine, error) {
	t, _, err := tun.CreateUnmonitoredTUNFromFD(fd)
	if err != nil {
		_ = unix.Close(fd)
		return nil, err
	}
	dev, err := upWireGuard(t, config)
	if err != nil {
		return nil, err
	}
	return &wireGuard{dev: dev}, nil
}

func upWireGuard(t tun.Device, config string) (*device.Device, error) {
	bind := conn.NewStdNetBind()
	dev := device.NewDevice(t, bind, silent())
	if err := dev.IpcSet(config); err != nil {
		dev.Close()
		return nil, err
	}
	if err := dev.Up(); err != nil {
		dev.Close()
		return nil, err
	}
	if s, ok := bind.(conn.PeekLookAtSocketFd); ok {
		if fd, err := s.PeekLookAtSocketFd4(); err == nil {
			guard(fd)
		}
		if fd, err := s.PeekLookAtSocketFd6(); err == nil {
			guard(fd)
		}
	}
	return dev, nil
}

func (w *wireGuard) traffic() (rx, tx int64) {
	s, err := w.dev.IpcGet()
	if err != nil {
		return 0, 0
	}
	for _, line := range strings.Split(s, "\n") {
		if v, ok := strings.CutPrefix(line, "rx_bytes="); ok {
			n, _ := strconv.ParseInt(v, 10, 64)
			rx += n
		} else if v, ok := strings.CutPrefix(line, "tx_bytes="); ok {
			n, _ := strconv.ParseInt(v, 10, 64)
			tx += n
		}
	}
	return rx, tx
}

func (w *wireGuard) close() { w.dev.Close() }

// ---------- проверка сервера без включения VPN ----------

// Probe поднимает ключ отдельно от основного движка и открывает через него страницу.
// Возвращает задержку в миллисекундах. pageIP — адрес страницы для WireGuard: в проверочном туннеле имена искать нечем.
func Probe(config string, wireguard bool, addresses, url, pageIP string, timeout time.Duration) (ms int64, err error) {
	defer func() {
		if r := recover(); r != nil {
			ms, err = 0, errors.New("движок остановился на этом ключе")
		}
	}()
	var dial func(ctx context.Context, network, addr string) (net.Conn, error)
	if wireguard {
		t, n, err := newMemoryTun(addresses, 1280)
		if err != nil {
			return 0, err
		}
		dev, err := upWireGuard(t, config)
		if err != nil {
			return 0, err
		}
		defer dev.Close()
		dial = func(ctx context.Context, _, addr string) (net.Conn, error) {
			_, port, err := net.SplitHostPort(addr)
			if err != nil {
				return nil, err
			}
			return n.dial(ctx, net.JoinHostPort(pageIP, port))
		}
	} else {
		in, err := newXray(config)
		if err != nil {
			return 0, err
		}
		defer endXray(in)
		dial = func(ctx context.Context, _, addr string) (net.Conn, error) {
			dest, err := xnet.ParseDestination("tcp:" + addr)
			if err != nil {
				return nil, err
			}
			return core.Dial(ctx, in, dest)
		}
	}
	return measure(dial, url, timeout)
}

func measure(dial func(ctx context.Context, network, addr string) (net.Conn, error), url string, timeout time.Duration) (int64, error) {
	tr := &http.Transport{DialContext: dial, DisableKeepAlives: false, TLSHandshakeTimeout: timeout}
	defer tr.CloseIdleConnections()
	client := &http.Client{Transport: tr, Timeout: timeout, CheckRedirect: func(*http.Request, []*http.Request) error {
		return http.ErrUseLastResponse
	}}
	var best int64
	for i := 0; i < 2; i++ { // второй раз по готовому соединению: это и есть задержка сервера
		start := time.Now()
		r, err := client.Get(url)
		if err != nil {
			if i > 0 {
				break
			}
			return 0, err
		}
		_, _ = io.Copy(io.Discard, io.LimitReader(r.Body, 64<<10))
		_ = r.Body.Close()
		if d := time.Since(start).Milliseconds(); best == 0 || d < best {
			best = max(d, 1)
		}
	}
	return best, nil
}
