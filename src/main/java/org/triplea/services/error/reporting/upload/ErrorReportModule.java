package org.triplea.services.error.reporting.upload;

import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import javax.annotation.Nonnull;
import lombok.Builder;
import org.jdbi.v3.core.Jdbi;
import org.triplea.http.client.error.report.ErrorReportRequest;
import org.triplea.http.client.error.report.ErrorReportResponse;
import org.triplea.http.client.github.CreateIssueRequest;
import org.triplea.http.client.github.GithubClient;

/// Performs the steps for uploading an error report from the point of view of the server.
@Builder
public class ErrorReportModule {
  /// The game client tells players this number, see `ErrorReportClient.MAX_REPORTS_PER_DAY` there.
  public static final int MAX_REPORTS_PER_DAY = 5;

  static final String LIMIT_REACHED_MESSAGE =
      "You have reached the limit of "
          + MAX_REPORTS_PER_DAY
          + " error reports per day. Please try again in 24 hours.";

  @Nonnull private final GithubClient githubApiClient;
  @Nonnull private final String targetRepo;
  @Nonnull private final ErrorReportingDao errorReportingDao;

  public static ErrorReportModule build(GithubClient githubApiClient, String repo, Jdbi jdbi) {
    return ErrorReportModule.builder()
        .targetRepo(repo)
        .githubApiClient(githubApiClient)
        .errorReportingDao(new ErrorReportingDao(jdbi))
        .build();
  }

  /// Records an error report in database, creates it as a github issue, and purges very old error
  /// reports from database. The record comes first so that no issue can be created uncounted.
  ///
  /// @throws ClientErrorException (429) if the IP address has reached the daily limit.
  public ErrorReportResponse createErrorReport(CreateIssueParams createIssueParams) {
    var errorReportRequest = createIssueParams.getErrorReportRequest();

    return errorReportingDao
        .getErrorReportLink(errorReportRequest.getTitle(), errorReportRequest.getGameVersion())
        .map(ErrorReportResponse::new)
        .orElseGet(() -> createNewErrorReport(createIssueParams));
  }

  private ErrorReportResponse createNewErrorReport(CreateIssueParams createIssueParams) {
    var errorReportRequest = createIssueParams.getErrorReportRequest();

    int historyId =
        errorReportingDao
            .insertHistoryRecord(
                InsertHistoryRecordParams.builder()
                    .ip(createIssueParams.getIp())
                    .systemId(createIssueParams.getSystemId())
                    .gameVersion(errorReportRequest.getGameVersion())
                    .title(errorReportRequest.getTitle())
                    .build(),
                MAX_REPORTS_PER_DAY)
            .orElseThrow(ErrorReportModule::limitReachedException);

    String issueLink;
    try {
      issueLink = createGithubIssue(errorReportRequest);
    } catch (RuntimeException e) {
      errorReportingDao.deleteHistoryRecord(historyId);
      throw e;
    }

    errorReportingDao.updateIssueLink(historyId, issueLink);
    errorReportingDao.purgeOld(Instant.now().minus(365, ChronoUnit.DAYS));

    return new ErrorReportResponse(issueLink);
  }

  private String createGithubIssue(ErrorReportRequest errorReportRequest) {
    return githubApiClient
        .newIssue(
            targetRepo,
            CreateIssueRequest.builder()
                .title(errorReportRequest.getTitle())
                .body(errorReportRequest.getBody())
                .labels(new String[] {"Error Report", errorReportRequest.getSimpleGameVersion()})
                .build())
        .getHtmlUrl();
  }

  /// The game client shows the response body in its 'Report Upload Failed' dialog.
  private static ClientErrorException limitReachedException() {
    return new ClientErrorException(
        Response.status(Response.Status.TOO_MANY_REQUESTS)
            .type(MediaType.TEXT_PLAIN)
            .entity(LIMIT_REACHED_MESSAGE)
            .build());
  }
}
