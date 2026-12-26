package org.triplea.http.client.github;

import com.google.gson.annotations.SerializedName;
import jakarta.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class LatestReleaseResponse {
  @SerializedName("tag_name")
  String tagName;

  List<Asset> assets;

  /// A file attached to the release.
  @Getter
  @AllArgsConstructor
  public static class Asset {
    private static final String SHA256_PREFIX = "sha256:";

    String name;
    long size;

    /// The algorithm and the hash, eg: `sha256:2be5...`. Null until the file is fully uploaded.
    @Getter(AccessLevel.NONE)
    @Nullable
    String digest;

    @SerializedName("browser_download_url")
    String downloadUrl;

    public Optional<String> getSha256() {
      return Optional.ofNullable(digest)
          .filter(d -> d.startsWith(SHA256_PREFIX))
          .map(d -> d.substring(SHA256_PREFIX.length()));
    }
  }
}
