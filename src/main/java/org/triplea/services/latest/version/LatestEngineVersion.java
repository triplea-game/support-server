package org.triplea.services.latest.version;

import io.quarkus.scheduler.Scheduled;
import jakarta.annotation.Nullable;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.triplea.http.client.github.GithubClient;
import org.triplea.http.client.github.LatestReleaseResponse;

/// Holds the version and update descriptor of the newest game release on GitHub. Polling on a
/// schedule keeps client requests from spending the GitHub API rate limit.
@Slf4j
@ApplicationScoped
public class LatestEngineVersion {

  @ConfigProperty(name = "app.github-api-token")
  Optional<String> githubApiToken;

  @ConfigProperty(name = "app.triplea-org-name", defaultValue = "triplea-game")
  String tripleaOrgName;

  @ConfigProperty(name = "app.engine-release-repo", defaultValue = "triplea")
  String engineReleaseRepo;

  private GithubClient githubClient;

  /// Null until the first successful fetch.
  @Nullable private volatile String version;

  private volatile String updateDescriptor = UpdateDescriptor.NO_UPDATE;

  @PostConstruct
  void init() {
    githubClient = GithubClient.build(githubApiToken.orElse(""), tripleaOrgName);
  }

  /// A failed fetch keeps the last known release.
  @Scheduled(every = "30m")
  void refresh() {
    githubClient.fetchLatestRelease(engineReleaseRepo).ifPresent(this::set);
  }

  /// A release without all its installers keeps the last known one.
  void set(LatestReleaseResponse release) {
    UpdateDescriptor.toXml(release)
        .ifPresentOrElse(
            xml -> {
              updateDescriptor = xml;
              version = release.getTagName();
            },
            () -> log.warn("Release {} lacks installers, keep {}", release.getTagName(), version));
  }

  Optional<String> get() {
    return Optional.ofNullable(version);
  }

  String getUpdateDescriptor() {
    return updateDescriptor;
  }
}
