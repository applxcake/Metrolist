# Desktop logs

Desktop builds always write sanitized WARNING and ERROR records, including fatal crashes, to
`$XDG_STATE_HOME/metrolist/logs/app.log`. Without `XDG_STATE_HOME`, the location is
`~/.local/state/metrolist/logs/app.log`, including on Windows
(`%USERPROFILE%\.local\state\metrolist\logs\app.log`).
The logging preference enables additional INFO, DEBUG and VERBOSE records.

Buffered records are flushed every five
seconds, on shutdown, and synchronously before the uncaught-exception handler
hands control to process termination. Native process termination that bypasses
Java exception handling can still lose the last buffered records.

Each file is limited to 10 MiB, with at most five rotated archives (`app.log.1`
through `app.log.5`) in addition to `app.log`. Oversized individual entries are
truncated. Signed URL parameters, authorization/cookie headers, URL credentials
and IP addresses are sanitized before writing.
