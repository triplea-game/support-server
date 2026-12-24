package org.triplea.services.error.reporting;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.core.Is.is;
import static org.hamcrest.core.IsNull.notNullValue;

import com.github.database.rider.core.api.dataset.DataSet;
import com.google.gson.Gson;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.triplea.IntegTestExtension;
import org.triplea.http.client.HttpHeaders;
import org.triplea.http.client.ServerPaths;
import org.triplea.http.client.error.report.CanUploadErrorReportResponse;
import org.triplea.http.client.error.report.CanUploadRequest;
import org.triplea.http.client.error.report.ErrorReportRequest;
import org.triplea.http.client.error.report.ErrorReportResponse;
import org.triplea.services.error.reporting.upload.ErrorReportModule;
import org.triplea.services.error.reporting.upload.ErrorReportingDao;
import org.triplea.services.error.reporting.upload.InsertHistoryRecordParams;

@QuarkusTest
@ExtendWith(IntegTestExtension.class)
class ErrorReportControllerIntegrationTest {
  private static final Gson GSON = new Gson();

  @Inject Jdbi jdbi;

  private HttpClient httpClient;
  private String baseUrl;

  @ConfigProperty(name = "quarkus.http.test-port", defaultValue = "8081")
  int testPort;

  @BeforeEach
  void setUp() {
    httpClient = HttpClient.newHttpClient();
    baseUrl = "http://localhost:" + testPort;
  }

  @Disabled
  @Test
  void uploadErrorReport() throws IOException, InterruptedException {
    var requestBody =
        ErrorReportRequest.builder()
            .body("body")
            .title("error-report-title-" + String.valueOf(Math.random()).substring(0, 10))
            .gameVersion("version")
            .build();

    var httpRequest =
        HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/" + ServerPaths.ERROR_REPORT_PATH))
            .header("Content-Type", "application/json")
            .header(HttpHeaders.SYSTEM_ID_HEADER, "test-system-id")
            .header(HttpHeaders.VERSION_HEADER, "test")
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(requestBody)))
            .build();

    var response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
    var errorReportResponse = GSON.fromJson(response.body(), ErrorReportResponse.class);

    assertThat(errorReportResponse.getGithubIssueLink(), is(notNullValue()));
  }

  @Test
  void canUploadErrorReport() throws IOException, InterruptedException {
    var requestBody = CanUploadRequest.builder().gameVersion("2.0").errorTitle("title").build();

    var httpRequest =
        HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/" + ServerPaths.CAN_UPLOAD_ERROR_REPORT_PATH))
            .header("Content-Type", "application/json")
            .header(HttpHeaders.SYSTEM_ID_HEADER, "test-system-id")
            .header(HttpHeaders.VERSION_HEADER, "test")
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(requestBody)))
            .build();

    httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
  }

  @DataSet(value = "error_reporting/empty_error_report_history.yml", useSequenceFiltering = false)
  @Test
  void clientAtDailyLimitIsRefusedByUploadAndPreCheck() throws IOException, InterruptedException {
    final var errorReportingDao = new ErrorReportingDao(jdbi);
    for (int i = 0; i < ErrorReportModule.MAX_REPORTS_PER_DAY; i++) {
      errorReportingDao.insertHistoryRecord(
          InsertHistoryRecordParams.builder()
              .ip("2001:db8:1:2::/64")
              .systemId("system-id")
              .title("title" + i)
              .gameVersion("2.7")
              .build(),
          ErrorReportModule.MAX_REPORTS_PER_DAY);
    }

    var uploadResponse =
        postFromIp(
            "2001:db8:1:2:aaaa:bbbb:cccc:dddd",
            ServerPaths.ERROR_REPORT_PATH,
            ErrorReportRequest.builder().title("new").body("body").gameVersion("2.7").build());
    assertThat(uploadResponse.statusCode(), is(429));
    assertThat(uploadResponse.body(), containsString("limit of 5 error reports per day"));

    var preCheckResponse =
        postFromIp(
            "2001:db8:1:2:1111:2222:3333:4444",
            ServerPaths.CAN_UPLOAD_ERROR_REPORT_PATH,
            CanUploadRequest.builder().errorTitle("new").gameVersion("2.7").build());
    assertThat(preCheckResponse.statusCode(), is(200));
    assertThat(
        GSON.fromJson(preCheckResponse.body(), CanUploadErrorReportResponse.class).getCanUpload(),
        is(false));
  }

  private HttpResponse<String> postFromIp(String ip, String path, Object body)
      throws IOException, InterruptedException {
    return httpClient.send(
        HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/" + path))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("X-Forwarded-For", ip)
            .header(HttpHeaders.VERSION_HEADER, "test")
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body)))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }
}
