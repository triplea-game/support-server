package org.triplea.services.error.reporting.upload;

import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.sqlobject.customizer.Bind;

/// DAO class for error reporting functionality.
@RequiredArgsConstructor
public class ErrorReportingDao {
  private final Jdbi jdbi;

  /// Records that a user is submitting an error report, unless their IP address already has
  /// `maxReportsPerDay` reports in the last day.
  ///
  /// @return ID of the new record, empty if the limit is reached.
  public Optional<Integer> insertHistoryRecord(
      InsertHistoryRecordParams insertHistoryRecordParams, int maxReportsPerDay) {
    return jdbi.inTransaction(
        handle -> {
          // Without this lock, parallel requests from one IP could all pass the count
          handle.execute(
              "select pg_advisory_xact_lock(hashtext(?))", insertHistoryRecordParams.getIp());
          if (countReportsInLastDay(handle, insertHistoryRecordParams.getIp())
              >= maxReportsPerDay) {
            return Optional.empty();
          }
          // A crash while creating the issue leaves a record without a link, which would block that
          // title and version from being reported again
          handle.execute(
              """
                  delete from error_report_history
                    where created_issue_link is null
                      and date_created < now() - interval '1 hour'
                  """);
          return handle
              .createQuery(
                  """
                      insert into error_report_history
                      (user_ip, system_id, report_title, game_version)
                      values
                      (:ip, :systemId, :title, :gameVersion)
                      returning id
                      """)
              .bind("ip", insertHistoryRecordParams.getIp())
              .bind("systemId", insertHistoryRecordParams.getSystemId())
              .bind("title", insertHistoryRecordParams.getTitle())
              .bind("gameVersion", insertHistoryRecordParams.getGameVersion())
              .mapTo(Integer.class)
              .findOne();
        });
  }

  /// Returns the number of error reports submitted from an IP address in the last day.
  public int countReportsInLastDay(String ip) {
    return jdbi.withHandle(handle -> countReportsInLastDay(handle, ip));
  }

  private static int countReportsInLastDay(Handle handle, String ip) {
    return handle
        .createQuery(
            """
                select count(*)
                  from error_report_history
                  where user_ip = :ip
                    and date_created > now() - interval '1 day'
                """)
        .bind("ip", ip)
        .mapTo(Integer.class)
        .one();
  }

  /// Stores the link to the github issue that was created for a history record.
  public void updateIssueLink(int id, String githubIssueLink) {
    jdbi.withHandle(
        handle ->
            handle
                .createUpdate(
                    """
                        update error_report_history
                          set created_issue_link = :githubIssueLink
                          where id = :id
                        """)
                .bind("githubIssueLink", githubIssueLink)
                .bind("id", id)
                .execute());
  }

  public void deleteHistoryRecord(int id) {
    jdbi.withHandle(
        handle ->
            handle
                .createUpdate("delete from error_report_history where id = :id")
                .bind("id", id)
                .execute());
  }

  /// Method to clean up old records from the error report history table. This is to avoid the table
  /// from growing very large.
  ///
  /// @param purgeSinceDate Any records older than this date will be removed.
  public void purgeOld(@Bind("purgeSinceDate") Instant purgeSinceDate) {
    jdbi.withHandle(
        handle ->
            handle
                .createUpdate(
                    "delete from error_report_history where date_created < :purgeSinceDate")
                .bind("purgeSinceDate", purgeSinceDate)
                .execute());
  }

  /// Returns the link of an already reported issue. Empty if there is none, or if its github issue
  /// is still being created.
  public Optional<String> getErrorReportLink(
      @Bind("reportTitle") String reportTitle, @Bind("gameVersion") String gameVersion) {
    return jdbi.withHandle(
        handle ->
            handle
                .createQuery(
                    """
                        select created_issue_link
                          from error_report_history
                          where report_title = :reportTitle
                            and game_version = :gameVersion
                        """)
                .bind("reportTitle", reportTitle)
                .bind("gameVersion", gameVersion)
                .mapTo(String.class)
                .findOne());
  }
}
