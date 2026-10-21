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

Desktop stream recovery reports to Sentry only when the current playback's bounded
retry loop is exhausted. Failed intermediate attempts remain in the playback event
log; a later successful retry or a superseding track selection does not produce a
terminal stream error. Direct HTTP failures reach recovery through the decoder's
stored stream error, preserving the HTTP status and emitting one failure per source.
