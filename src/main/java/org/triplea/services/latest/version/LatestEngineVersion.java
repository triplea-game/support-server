package org.triplea.services.latest.version;

import io.quarkus.scheduler.Scheduled;
import jakarta.annotation.Nullable;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.triplea.http.client.github.GithubClient;

/// Holds the version of the newest game release on GitHub. Polling on a schedule keeps client
/// requests from spending the GitHub API rate limit.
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

  @PostConstruct
  void init() {
    githubClient = GithubClient.build(githubApiToken.orElse(""), tripleaOrgName);
  }

  /// A failed fetch keeps the last known version.
  @Scheduled(every = "30m")
  void refresh() {
    githubClient.fetchLatestVersion(engineReleaseRepo).ifPresent(this::set);
  }

  void set(String version) {
    this.version = version;
  }

  Optional<String> get() {
    return Optional.ofNullable(version);
  }
}
