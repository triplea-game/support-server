package org.triplea.services.latest.version;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.Gson;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.triplea.http.client.ServerPaths;
import org.triplea.http.client.latest.version.LatestVersionResponse;

/// Calls the endpoint the way a game client does. The scheduler is off in tests, so the latest
/// version is set by hand rather than fetched from GitHub.
@QuarkusTest
class LatestVersionControllerIntegrationTest {

  @ConfigProperty(name = "quarkus.http.test-port", defaultValue = "8081")
  int testPort;

  @Inject LatestEngineVersion latestEngineVersion;

  @BeforeEach
  void setUp() {
    latestEngineVersion.set("2026-12.16.15992");
  }

  @Test
  void recommendsUpdateToOldClient() throws Exception {
    LatestVersionResponse response = fetch("?clientVersion=2026-06.15.15600");

    assertThat(response.getRecommendedUpdateAction()).isEqualTo("UPDATE_RECOMMENDED");
    assertThat(response.getUpgradeMessageHtml()).contains("2026-12.16.15992").doesNotContain("%");
    assertThat(response.getDownloadPageUrl()).isEqualTo("https://triplea-game.org/download/");
  }

  @Test
  void recommendsNothingToCurrentClient() throws Exception {
    LatestVersionResponse response = fetch("?clientVersion=2026-12.16.15992");

    assertThat(response.getRecommendedUpdateAction()).isEqualTo("NO_UPDATE");
    assertThat(response.getUpgradeMessageHtml()).isNotNull();
    assertThat(response.getDownloadPageUrl()).isNotNull();
  }

  @Test
  void recommendsNothingWithoutClientVersion() throws Exception {
    assertThat(fetch("").getRecommendedUpdateAction()).isEqualTo("NO_UPDATE");
  }

  @Test
  void recommendsNewerBuildOnlyWhenAsked() throws Exception {
    String olderBuild = "?clientVersion=2026-12.16.15991";

    assertThat(fetch(olderBuild).getRecommendedUpdateAction()).isEqualTo("NO_UPDATE");
    assertThat(fetch(olderBuild + "&everyBuild=true").getRecommendedUpdateAction())
        .isEqualTo("UPDATE_RECOMMENDED");
  }

  private LatestVersionResponse fetch(String query) throws Exception {
    var uri =
        URI.create("http://localhost:" + testPort + "/" + ServerPaths.LATEST_VERSION_PATH + query);
    var response =
        HttpClient.newHttpClient()
            .send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString());

    assertThat(response.statusCode()).isEqualTo(200);
    return new Gson().fromJson(response.body(), LatestVersionResponse.class);
  }
}
