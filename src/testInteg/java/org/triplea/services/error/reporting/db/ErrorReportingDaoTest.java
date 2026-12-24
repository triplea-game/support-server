package org.triplea.services.error.reporting.db;

import static com.github.npathai.hamcrestopt.OptionalMatchers.isPresent;
import static com.github.npathai.hamcrestopt.OptionalMatchers.isPresentAndIs;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.core.Is.is;

import com.github.database.rider.core.api.dataset.DataSet;
import com.github.database.rider.core.api.dataset.ExpectedDataSet;
import com.github.database.rider.junit5.DBUnitExtension;
import com.github.npathai.hamcrestopt.OptionalMatchers;
import io.quarkus.test.junit.QuarkusTest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.triplea.DbOnlyExtension;
import org.triplea.services.error.reporting.upload.ErrorReportingDao;
import org.triplea.services.error.reporting.upload.InsertHistoryRecordParams;

@QuarkusTest
@ExtendWith(DbOnlyExtension.class)
@ExtendWith(DBUnitExtension.class)
final class ErrorReportingDaoTest {
  private final Jdbi jdbi;
  private final ErrorReportingDao errorReportingDao;

  ErrorReportingDaoTest(Jdbi jdbi) {
    this.jdbi = jdbi;
    errorReportingDao = new ErrorReportingDao(jdbi);
  }

  /// Simple check that if we insert a record we'll get a new record in the expected dataset.
  @DataSet(value = "error_reporting/empty_error_report_history.yml", useSequenceFiltering = false)
  @ExpectedDataSet(value = "error_reporting/error_report_history_post_insert.yml")
  @Test
  void insertRow() {
    final int id = insert("the_userIp", "the_reportTitle", 1).orElseThrow();

    errorReportingDao.updateIssueLink(id, "the_createdIssueLink");
  }

  private Optional<Integer> insert(String ip, String title, int maxReportsPerDay) {
    return errorReportingDao.insertHistoryRecord(
        InsertHistoryRecordParams.builder()
            .ip(ip)
            .systemId("the_systemId")
            .title(title)
            .gameVersion("the_gameVersion")
            .build(),
        maxReportsPerDay);
  }

  @DataSet(value = "error_reporting/empty_error_report_history.yml", useSequenceFiltering = false)
  @Test
  void insertIsRefusedOnceIpReachesLimit() {
    assertThat(insert("ip", "title1", 2), isPresent());
    assertThat(insert("ip", "title2", 2), isPresent());

    assertThat(insert("ip", "title3", 2), OptionalMatchers.isEmpty());
    assertThat(errorReportingDao.countReportsInLastDay("ip"), is(2));
    assertThat(insert("other-ip", "title3", 2), isPresent());
  }

  /// All rows in the dataset are years old.
  @DataSet(value = "error_reporting/error_report_history.yml", useSequenceFiltering = false)
  @Test
  void reportsOlderThanOneDayAreNotCounted() {
    assertThat(errorReportingDao.countReportsInLastDay("first"), is(0));
    assertThat(insert("first", "title", 1), isPresent());
  }

  @DataSet(value = "error_reporting/empty_error_report_history.yml", useSequenceFiltering = false)
  @Test
  void parallelInsertsDoNotExceedLimit() {
    final long inserted =
        IntStream.range(0, 20)
            .mapToObj(i -> CompletableFuture.supplyAsync(() -> insert("ip", "title" + i, 5)))
            .toList()
            .stream()
            .map(CompletableFuture::join)
            .filter(Optional::isPresent)
            .count();

    assertThat(inserted, is(5L));
  }

  @DataSet(value = "error_reporting/empty_error_report_history.yml", useSequenceFiltering = false)
  @Test
  void deletedRecordIsNotCounted() {
    errorReportingDao.deleteHistoryRecord(insert("ip", "title", 1).orElseThrow());

    assertThat(errorReportingDao.countReportsInLastDay("ip"), is(0));
  }

  @DataSet(value = "error_reporting/empty_error_report_history.yml", useSequenceFiltering = false)
  @Test
  void getErrorReportLinkIsEmptyWhileIssueIsBeingCreated() {
    insert("ip", "title", 1);

    assertThat(
        errorReportingDao.getErrorReportLink("title", "the_gameVersion"),
        OptionalMatchers.isEmpty());
  }

  /// A server crash while the issue is being created leaves such a record behind.
  @DataSet(value = "error_reporting/empty_error_report_history.yml", useSequenceFiltering = false)
  @Test
  void titleCanBeReportedAgainAfterAnAbandonedUpload() {
    insert("ip", "title", 5);
    jdbi.useHandle(
        handle ->
            handle.execute(
                "update error_report_history set date_created = now() - interval '2 hours'"));

    assertThat(insert("ip", "title", 5), isPresent());
  }

  @DataSet(value = "error_reporting/empty_error_report_history.yml", useSequenceFiltering = false)
  @Test
  void longestTitleThatGithubAcceptsIsStored() {
    assertThat(insert("ip", "x".repeat(256), 1), isPresent());
  }

  @DataSet(value = "error_reporting/error_report_history.yml", useSequenceFiltering = false)
  @ExpectedDataSet(value = "error_reporting/error_report_history_post_purge.yml")
  @Test
  void purgeOld() {
    errorReportingDao.purgeOld(LocalDateTime.of(2016, 1, 3, 23, 0, 0).toInstant(ZoneOffset.UTC));
  }

  @DataSet(
      value = "error_reporting/error_report_history_post_purge.yml",
      useSequenceFiltering = false)
  @Test
  void getErrorReportLinkFoundCase() {
    assertThat(
        errorReportingDao.getErrorReportLink("the_reportTitle2", "the_gameVersion2"),
        isPresentAndIs("the_createdIssueLink2"));
  }

  @DataSet(
      value = "error_reporting/error_report_history_post_purge.yml",
      useSequenceFiltering = false)
  @ParameterizedTest
  @MethodSource
  void getErrorReportLinkNotFoundCases(final String title, final String version) {
    assertThat(
        errorReportingDao.getErrorReportLink(title, version), //
        OptionalMatchers.isEmpty());
  }

  @SuppressWarnings("unused")
  private static List<Arguments> getErrorReportLinkNotFoundCases() {
    return List.of(
        Arguments.of("title-not-found", "version-not-found"),
        Arguments.of("title-not-found", "the_gameVersion2"),
        Arguments.of("the_reportTitle2", "version-not-found"));
  }
}
