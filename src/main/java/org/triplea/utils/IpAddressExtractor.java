package org.triplea.utils;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.net.InetAddresses;
import io.vertx.ext.web.RoutingContext;
import java.math.BigInteger;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import lombok.experimental.UtilityClass;

@UtilityClass
public class IpAddressExtractor {

  /// Extracts the IP address of the remote address from the routing context.
  ///
  /// IPv6 addresses may be surrounded by square brackets; this method strips them.
  ///
  /// @return IP address of the remote machine making the request
  public String extractIpAddress(RoutingContext routingContext) {
    return routingContext
        .request()
        .remoteAddress()
        .host()
        .replaceAll("\\[", "")
        .replaceAll("\\]", "");
  }

  /// Extracts the address to rate limit a client by: an IPv4 address as is, an IPv6 address as its
  /// /64 network, because a single client can use any address in its /64.
  public String extractRateLimitAddress(RoutingContext routingContext) {
    return toRateLimitAddress(extractIpAddress(routingContext));
  }

  @VisibleForTesting
  static String toRateLimitAddress(String ip) {
    InetAddress address = InetAddresses.forString(ip);
    if (address instanceof Inet4Address) {
      return address.getHostAddress();
    }
    byte[] network = Arrays.copyOf(Arrays.copyOf(address.getAddress(), 8), 16);
    return InetAddresses.toAddrString(InetAddresses.fromIPv6BigInteger(new BigInteger(1, network)))
        + "/64";
  }
}
