package org.triplea.services.latest.version;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.triplea.http.client.ServerPaths;
import org.triplea.http.client.latest.version.LatestVersionResponse;
import org.triplea.http.client.latest.version.LatestVersionResponse.RecommendedAction;

/// Tells a game client whether to prompt the player to upgrade, and where to download the upgrade.
@Path(ServerPaths.LATEST_VERSION_PATH)
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class LatestVersionController {
  private static final String DOWNLOAD_PAGE_URL = "https://triplea-game.org/download/";

  @Inject LatestEngineVersion latestEngineVersion;

  /// With `everyBuild` any newer build counts as an update, not only a newer product version.
  @GET
  public LatestVersionResponse fetchLatestVersion(
      @QueryParam("clientVersion") @DefaultValue("") String clientVersion,
      @QueryParam("everyBuild") @DefaultValue("false") boolean everyBuild) {
    return latestEngineVersion
        .get()
        .filter(latest -> UpdateRecommender.isUpdateRecommended(clientVersion, latest, everyBuild))
        .map(LatestVersionController::updateRecommended)
        .orElseGet(() -> response(RecommendedAction.NO_UPDATE, ""));
  }

  /// The newest release, in the format that install4j's updater reads.
  @GET
  @Path("updates.xml")
  @Produces(MediaType.APPLICATION_XML)
  public String fetchUpdateDescriptor() {
    return latestEngineVersion.getUpdateDescriptor();
  }

  /// Clients run the message through `String.format`, so it must not contain a percent sign.
  private static LatestVersionResponse updateRecommended(String latestVersion) {
    return response(
        RecommendedAction.UPDATE_RECOMMENDED,
        String.format(
            "<html>A new version of TripleA is available: %s<br><br>"
                + "Download it from <a href=\"%s\">%s</a></html>",
            latestVersion, DOWNLOAD_PAGE_URL, DOWNLOAD_PAGE_URL));
  }

  private static LatestVersionResponse response(RecommendedAction action, String messageHtml) {
    return LatestVersionResponse.builder()
        .recommendedUpdateAction(action.name())
        .upgradeMessageHtml(messageHtml)
        .downloadPageUrl(DOWNLOAD_PAGE_URL)
        .build();
  }
}
