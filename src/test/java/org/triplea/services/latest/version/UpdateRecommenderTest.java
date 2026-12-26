package org.triplea.services.latest.version;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UpdateRecommenderTest {
  private static final String LATEST = "2026-12.16.15992";

  @ParameterizedTest
  @ValueSource(strings = {"2026-06.15.15600", "2026.06.15.15630", "2026-12.9.15992"})
  void recommendsUpdateToOlderProductVersion(String clientVersion) {
    assertThat(UpdateRecommender.isUpdateRecommended(clientVersion, LATEST, false)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {"2.7.15622", "2.7+15622", "2.5.22294", "1.9.0.0"})
  void recommendsUpdateToLegacyVersion(String clientVersion) {
    assertThat(UpdateRecommender.isUpdateRecommended(clientVersion, LATEST, false)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {LATEST, "2026-06.16.15662", "2026.06.16.15630", "2027-01.17.16100"})
  void ignoresBuildAndDateWhenProductVersionIsCurrent(String clientVersion) {
    assertThat(UpdateRecommender.isUpdateRecommended(clientVersion, LATEST, false)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "0.0+00000", "garbage", "2026-12.99999999999.1", "20"})
  void recommendsNothingToUnreadableVersion(String clientVersion) {
    assertThat(UpdateRecommender.isUpdateRecommended(clientVersion, LATEST, false)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"2.7.15622", "2026-06.15.15600"})
  void recommendsNothingWhenLatestVersionIsUnreadable(String clientVersion) {
    assertThat(UpdateRecommender.isUpdateRecommended(clientVersion, "nightly", false)).isFalse();
    assertThat(UpdateRecommender.isUpdateRecommended(clientVersion, "nightly", true)).isFalse();
  }

  // Builds of 2.5 have higher numbers than today's, eg: 2.5.22294.
  @ParameterizedTest
  @ValueSource(
      strings = {
        "2026-12.16.15991",
        "2026-12.16.9999",
        "2026-06.15.15600",
        "2026.06.16.15630",
        "2.7.15622",
        "2.5.22294"
      })
  void everyBuildRecommendsUpdateToOlderBuild(String clientVersion) {
    assertThat(UpdateRecommender.isUpdateRecommended(clientVersion, LATEST, true)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        LATEST,
        "2026-12.16.15993",
        "2027-01.17.16100",
        "2026-12.16.99999999999999999999",
        "",
        "0.0+00000",
        "garbage"
      })
  void everyBuildRecommendsNothingToCurrentNewerOrUnreadableVersion(String clientVersion) {
    assertThat(UpdateRecommender.isUpdateRecommended(clientVersion, LATEST, true)).isFalse();
  }
}
