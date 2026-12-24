package org.triplea.services.error.reporting.upload;

import lombok.Builder;
import lombok.Value;

/// Parameter object for inserting a record of an error report uploaded by a user.
@Value
@Builder
public class InsertHistoryRecordParams {
  /// The IP address of the user reporting the error, only the /64 network if IPv6.
  String ip;

  /// SystemId of the user uploading the error report.
  String systemId;

  /// The engine version of the user at the time they uploaded the error report.
  String gameVersion;

  /// The title of the error report, will be used for de-duping.
  String title;
}
