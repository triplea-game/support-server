package org.triplea.services.error.reporting.upload;

import java.util.function.BiFunction;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import org.jdbi.v3.core.Jdbi;
import org.triplea.http.client.error.report.CanUploadErrorReportResponse;
import org.triplea.http.client.error.report.CanUploadRequest;

/// Answers the question if a user can upload an error report. If the given title and version
/// already exist, then a user cannot upload a (duplicate) error report. Nor can a user upload once
/// their IP address has reached the daily limit.
@AllArgsConstructor(access = AccessLevel.PROTECTED)
public class CanUploadErrorReportStrategy
    implements BiFunction<String, CanUploadRequest, CanUploadErrorReportResponse> {

  private final ErrorReportingDao errorReportingDao;

  public static CanUploadErrorReportStrategy build(final Jdbi jdbi) {
    return new CanUploadErrorReportStrategy(new ErrorReportingDao(jdbi));
  }

  @Override
  public CanUploadErrorReportResponse apply(
      final String ip, final CanUploadRequest canUploadRequest) {
    return errorReportingDao
        .getErrorReportLink(canUploadRequest.getErrorTitle(), canUploadRequest.getGameVersion())
        .map(CanUploadErrorReportStrategy::buildResponseFromExisting)
        .orElseGet(() -> buildResponseForNewReport(ip));
  }

  private CanUploadErrorReportResponse buildResponseForNewReport(final String ip) {
    return errorReportingDao.countReportsInLastDay(ip) < ErrorReportModule.MAX_REPORTS_PER_DAY
        ? CanUploadErrorReportResponse.builder().canUpload(true).build()
        : CanUploadErrorReportResponse.builder()
            .canUpload(false)
            .responseDetails(ErrorReportModule.LIMIT_REACHED_MESSAGE)
            .build();
  }

  private static CanUploadErrorReportResponse buildResponseFromExisting(
      final String existingBugLink) {
    return CanUploadErrorReportResponse.builder()
        .canUpload(false)
        .existingBugReportUrl(existingBugLink)
        .responseDetails(
            "A bug report already exists for this problem. <br><br>"
                + "Please visit the bug report URL and add any details that could help.<br><br>"
                + "We are always interested to know how a problem happened<br>"
                + "and we may have questions you might be able to help answer.<br>")
        .build();
  }
}
