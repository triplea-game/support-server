package org.triplea.services.latest.version;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.triplea.http.client.github.LatestReleaseResponse;
import org.triplea.http.client.github.LatestReleaseResponse.Asset;

class LatestEngineVersionTest {
  private static final Asset LINUX = asset("TripleA_1_unix.sh", "sha256:aa");
  private static final Asset WINDOWS = asset("TripleA_1_windows-64bit.exe", "sha256:bb");
  private static final Asset MAC = asset("TripleA_1_macos.dmg", "sha256:cc");

  private final LatestEngineVersion latestEngineVersion = new LatestEngineVersion();

  @Test
  void hasNoUpdateBeforeTheFirstFetch() {
    assertThat(latestEngineVersion.get()).isEmpty();
    assertThat(latestEngineVersion.getUpdateDescriptor())
        .isEqualTo("<updateDescriptor baseUrl=\"\"/>");
  }

  @Test
  void describesTheInstallerOfEachSystem() {
    latestEngineVersion.set(
        new LatestReleaseResponse(
            "2026-12.16.16048",
            List.of(asset("game-headed.zip", "sha256:dd"), MAC, LINUX, WINDOWS)));

    assertThat(latestEngineVersion.get()).contains("2026-12.16.16048");
    assertThat(latestEngineVersion.getUpdateDescriptor())
        .isEqualTo(
            """
            <updateDescriptor baseUrl="https://example.com/download/1/">\
            <entry targetMediaFileId="36" newVersion="2026-12.16.16048" \
            fileName="TripleA_1_unix.sh" fileSize="92350187" sha256Sum="aa"/>\
            <entry targetMediaFileId="87" newVersion="2026-12.16.16048" \
            fileName="TripleA_1_windows-64bit.exe" fileSize="92350187" sha256Sum="bb"/>\
            <entry targetMediaFileId="557" newVersion="2026-12.16.16048" \
            fileName="TripleA_1_macos.dmg" fileSize="92350187" sha256Sum="cc" \
            archive="true" singleBundle="true"/>\
            </updateDescriptor>""");
  }

  @Test
  void escapesValues() {
    latestEngineVersion.set(new LatestReleaseResponse("1<2 & \"3\"", List.of(LINUX, WINDOWS, MAC)));

    assertThat(latestEngineVersion.getUpdateDescriptor())
        .contains("newVersion=\"1&lt;2 &amp; &quot;3&quot;\"");
  }

  @ParameterizedTest
  @ValueSource(strings = {"_unix.sh", "_windows-64bit.exe", "_macos.dmg"})
  void keepsLastReleaseUntilEveryInstallerIsUploaded(String missing) {
    latestEngineVersion.set(new LatestReleaseResponse("old", List.of(LINUX, WINDOWS, MAC)));
    String oldDescriptor = latestEngineVersion.getUpdateDescriptor();
    List<Asset> others =
        List.of(LINUX, WINDOWS, MAC).stream().filter(a -> !a.getName().endsWith(missing)).toList();

    latestEngineVersion.set(new LatestReleaseResponse("new", others));

    assertThat(latestEngineVersion.get()).contains("old");
    assertThat(latestEngineVersion.getUpdateDescriptor()).isEqualTo(oldDescriptor);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "sha512:cc"})
  void keepsLastReleaseWhileADigestIsMissing(String digest) {
    latestEngineVersion.set(new LatestReleaseResponse("old", List.of(LINUX, WINDOWS, MAC)));

    latestEngineVersion.set(
        new LatestReleaseResponse(
            "new", List.of(LINUX, WINDOWS, asset("TripleA_1_macos.dmg", digest))));

    assertThat(latestEngineVersion.get()).contains("old");
  }

  private static Asset asset(String name, String digest) {
    return new Asset(name, 92350187, digest, "https://example.com/download/1/" + name);
  }
}
