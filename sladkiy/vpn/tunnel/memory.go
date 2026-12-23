package tunnel

import (
	"context"
	"errors"
	"io"
	"net"
	"net/netip"
	"os"
	"strings"
	"sync"

	"github.com/amnezia-vpn/amneziawg-go/tun"
	"gvisor.dev/gvisor/pkg/buffer"
	"gvisor.dev/gvisor/pkg/tcpip"
	"gvisor.dev/gvisor/pkg/tcpip/adapters/gonet"
	"gvisor.dev/gvisor/pkg/tcpip/header"
	"gvisor.dev/gvisor/pkg/tcpip/link/channel"
	"gvisor.dev/gvisor/pkg/tcpip/network/ipv4"
	"gvisor.dev/gvisor/pkg/tcpip/network/ipv6"
	"gvisor.dev/gvisor/pkg/tcpip/stack"
	"gvisor.dev/gvisor/pkg/tcpip/transport/tcp"
)

// memoryTun — туннель внутри программы: так сервер WireGuard проверяется, не трогая сеть телефона.
type memoryTun struct {
	ep     *channel.Endpoint
	st     *stack.Stack
	events chan tun.Event
	ctx    context.Context
	cancel context.CancelFunc
	once   sync.Once
	mtu    int
}

func newMemoryTun(addresses string, mtu int) (tun.Device, *memoryTun, error) {
	ctx, cancel := context.WithCancel(context.Background())
	t := &memoryTun{
		ep: channel.New(256, uint32(mtu), ""),
		st: stack.New(stack.Options{
			NetworkProtocols:   []stack.NetworkProtocolFactory{ipv4.NewProtocol, ipv6.NewProtocol},
			TransportProtocols: []stack.TransportProtocolFactory{tcp.NewProtocol},
		}),
		events: make(chan tun.Event, 1),
		ctx:    ctx, cancel: cancel, mtu: mtu,
	}
	if err := t.st.CreateNIC(1, t.ep); err != nil {
		return nil, nil, errors.New(err.String())
	}
	for _, a := range strings.Split(addresses, ",") {
		a, _, _ = strings.Cut(strings.TrimSpace(a), "/")
		ip, err := netip.ParseAddr(a)
		if err != nil {
			continue
		}
		p, route := ipv4.ProtocolNumber, header.IPv4EmptySubnet
		if ip.Is6() {
			p, route = ipv6.ProtocolNumber, header.IPv6EmptySubnet
		}
		if err := t.st.AddProtocolAddress(1, tcpip.ProtocolAddress{
			Protocol:          p,
			AddressWithPrefix: tcpip.AddrFromSlice(ip.AsSlice()).WithPrefix(),
		}, stack.AddressProperties{}); err != nil {
			return nil, nil, errors.New(err.String())
		}
		t.st.AddRoute(tcpip.Route{Destination: route, NIC: 1})
	}
	t.events <- tun.EventUp
	return t, t, nil
}

func (t *memoryTun) Read(bufs [][]byte, sizes []int, offset int) (int, error) {
	pkt := t.ep.ReadContext(t.ctx)
	if pkt == nil {
		return 0, os.ErrClosed
	}
	defer pkt.DecRef()
	view := pkt.ToView()
	defer view.Release()
	n, err := view.Read(bufs[0][offset:])
	if err != nil && err != io.EOF {
		return 0, err
	}
	sizes[0] = n
	return 1, nil
}

func (t *memoryTun) Write(bufs [][]byte, offset int) (int, error) {
	for _, b := range bufs {
		b = b[offset:]
		if len(b) == 0 {
			continue
		}
		p := header.IPv4ProtocolNumber
		if b[0]>>4 == 6 {
			p = header.IPv6ProtocolNumber
		}
		pkt := stack.NewPacketBuffer(stack.PacketBufferOptions{Payload: buffer.MakeWithData(b)})
		t.ep.InjectInbound(p, pkt)
		pkt.DecRef()
	}
	return len(bufs), nil
}

func (t *memoryTun) Close() error {
	t.once.Do(func() {
		t.cancel()
		t.st.RemoveNIC(1)
		t.st.Close()
		close(t.events)
	})
	return nil
}

func (t *memoryTun) File() *os.File           { return nil }
func (t *memoryTun) MTU() (int, error)        { return t.mtu, nil }
func (t *memoryTun) Name() (string, error)    { return "memory", nil }
func (t *memoryTun) Events() <-chan tun.Event { return t.events }
func (t *memoryTun) BatchSize() int           { return 1 }

// dial идёт только по адресам, не по именам.
func (t *memoryTun) dial(ctx context.Context, addr string) (net.Conn, error) {
	a, err := netip.ParseAddrPort(addr)
	if err != nil {
		return nil, err
	}
	p := ipv4.ProtocolNumber
	if a.Addr().Is6() {
		p = ipv6.ProtocolNumber
	}
	return gonet.DialContextTCP(ctx, t.st, tcpip.FullAddress{NIC: 1, Addr: tcpip.AddrFromSlice(a.Addr().AsSlice()), Port: a.Port()}, p)
}
