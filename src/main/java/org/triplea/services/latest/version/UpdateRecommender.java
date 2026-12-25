package org.triplea.services.latest.version;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/// Decides whether a game client is old enough to be told to upgrade.
///
/// Versions look like `2026-12.16.15992`: year and month, product version, build number. Every
// merge
/// to the game's main branch publishes a release, so only the product version counts; comparing
/// build numbers would prompt players almost every time they start the game.
@UtilityClass
class UpdateRecommender {
  /// One release was tagged with a dot between year and month (`2026.06.16.15630`).
  private static final Pattern VERSION = Pattern.compile("\\d{4}[-.]\\d{2}\\.(\\d{1,9})\\.\\d+");

  /// Versions up to 2.7 predate the year-month format, eg: `2.7.15622`.
  private static final Pattern LEGACY_VERSION = Pattern.compile("[12]\\.\\d.*");

  /// Any version that can't be read, eg: the `0.0+00000` of a development build, gets no
  /// recommendation.
  static boolean isUpdateRecommended(String clientVersion, String latestVersion) {
    Optional<Integer> latestProduct = productVersion(latestVersion);
    if (latestProduct.isEmpty()) {
      return false;
    }
    if (LEGACY_VERSION.matcher(clientVersion).matches()) {
      return true;
    }
    return productVersion(clientVersion).filter(p -> p < latestProduct.get()).isPresent();
  }

  private static Optional<Integer> productVersion(String version) {
    Matcher matcher = VERSION.matcher(version);
    return matcher.matches() ? Optional.of(Integer.valueOf(matcher.group(1))) : Optional.empty();
  }
}
