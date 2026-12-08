# Weekly Cleanup History

## 2026-12-08 (run-48107514767-1) — server/actionz
- SpinsSinceLastPairedQueryTest.kt: test-grooming-gap — no higher-level anchor for null result; retain
- WheelTest.kt: verified-anchor-or-variation — only test of Wheel.spin (libraries/action); retain
- PartyContributorQueryTest.kt: deleted — test-grooming-deleted — redundant; SdkContributionTest canQueryContributorsThatAreNotPlayers covers it

## 2026-12-08 (run-48117412380-1) — server/actionz
- warning-66296f8a: skipped — PinDetails shared with client module queries; sdk-local false positive
- warning-2418ef8f: skipped — ContributionDetails used by client and sdk test-queries; false positive
- warning-5992fce3: skipped — UserDetails used by client queries; sdk-local false positive
