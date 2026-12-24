-- A report is now recorded before its GitHub issue is created; the link is null until then.
alter table error_report_history
    alter column created_issue_link drop not null;
-- The game client does not cap titles at 125 characters. 256 is GitHub's own limit.
alter table error_report_history
    alter column report_title type varchar(256);
comment on column error_report_history.user_ip is
    'IP address of a user that has submitted an error report, only the /64 network if IPv6';
