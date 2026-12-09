# Review note: mira-test-latest

This build: provider health recording. It sits on top of the spacing sweep, the type and margin
work, the library tree removal, the single opener and the Home ownership fix.

## What changed

1. **New: `utils/ProviderHealth.kt`.** An in-memory record per provider: calls, successes, failures,
   timeouts, last error, last duration, last seen. `snapshot()` returns them worst first (timeouts
   plus failures, then slowest). `summaryLine()` renders one log line. Nothing here changes what a
   provider returns; it only counts.
2. **Home fan-out records every provider.** `HomeFragment.otherSourceSections`: each provider call is
   timed, a `Resource.Success` counts as success, a non-success counts as a failure with no error,
   an exception records the exception, and a cancellation records a timeout before it is rethrown.
   After the extras pass publishes, one line is logged: `provider health: N providers, M degraded,
   worst <name> <ms> <error>`.
3. **Search records every provider.** `SearchViewModel`: the existing per-provider window is
   unchanged; a null result records a timeout, a result records a success, a throw records the
   throwable. Search behaviour is deliberately untouched, because its timeout handling was already
   correct.

## Concurrency

- `ProviderHealth` keeps a `ConcurrentHashMap<String, Stats>` and synchronises each entry while it is
  updated, so concurrent fan-outs cannot lose a count or read a half-written snapshot.
- Recording happens where the call already runs: Home's fan-out on `Dispatchers.IO`, search's on
  `Dispatchers.IO`. No recording touches the main thread, and no new coroutine was introduced.
- The log line is written from the Home coroutine after the publish, on Main, and only formats a
  string from a snapshot; it does no IO.

## What this does not do yet

It does not surface a health list on a screen, and it does not feed the TMDB matcher's matched and
unmatched counts. Those come with the matcher work, which reads `ProviderHealth.snapshot()` rather
than inventing a second source of truth.

## Not verified

Nothing has been seen running. The log line needs a device with logcat to confirm it names the
provider that is actually slow, and the counters need a session with a dead source to confirm a
timeout is recorded once rather than once per retry.

## Carried open

The 36sp page header on a long title, the library with the legacy controls gone, a saved title
opening with no sync API, and the spacing sweep on a dense screen.
