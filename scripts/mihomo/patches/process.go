package process

import (
	"errors"
	"net/netip"

	C "github.com/metacubex/mihomo/constant"
)

var (
	ErrInvalidNetwork     = errors.New("invalid network")
	ErrPlatformNotSupport = errors.New("not support on this platform")
	ErrNotFound           = errors.New("process not found")
)

const (
	TCP = "tcp"
	UDP = "udp"
)

func FindProcessName(network string, srcIP netip.Addr, srcPort int) (uint32, string, error) {
	return findProcessName(network, srcIP, srcPort)
}

// PackageNameResolver
// never change type traits because it's used in CMFA
type PackageNameResolver func(metadata *C.Metadata) (string, error)

// DefaultPackageNameResolver
// never change type traits because it's used in CMFA
var DefaultPackageNameResolver PackageNameResolver

func FindPackageName(metadata *C.Metadata) (string, error) {
	if resolver := DefaultPackageNameResolver; resolver != nil {
		return resolver(metadata)
	}
	return "", ErrPlatformNotSupport
}

// UidResolver resolves the owning Linux UID for a connection from platform APIs (e.g. Android ConnectivityManager).
type UidResolver func(metadata *C.Metadata) (uint32, error)

// DefaultUidResolver can be registered at startup on Android to avoid SELinux-blocked netlink/procfs lookups.
var DefaultUidResolver UidResolver

func ResolveUid(metadata *C.Metadata) (uint32, error) {
	if resolver := DefaultUidResolver; resolver != nil {
		return resolver(metadata)
	}
	return 0, ErrPlatformNotSupport
}
