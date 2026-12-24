package org.triplea.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IpAddressExtractorTest {

  @ParameterizedTest
  @CsvSource({
    "203.0.113.7, 203.0.113.7",
    "::ffff:203.0.113.7, 203.0.113.7",
    "2001:db8:1:2:3:4:5:6, 2001:db8:1:2::/64",
    "2001:0db8:0001:0002:ffff:ffff:ffff:ffff, 2001:db8:1:2::/64",
    "2001:db8:1:3:3:4:5:6, 2001:db8:1:3::/64",
    "::1, ::/64",
  })
  void rateLimitAddressIsTheIpv4AddressOrTheIpv6Network(String ip, String expected) {
    assertThat(IpAddressExtractor.toRateLimitAddress(ip)).isEqualTo(expected);
  }

  @Test
  void rateLimitAddressRejectsHostNames() {
    assertThatThrownBy(() -> IpAddressExtractor.toRateLimitAddress("localhost"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
