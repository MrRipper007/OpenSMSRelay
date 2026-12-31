# Changelog

All notable changes to Open SMS Relay are documented here.

Format follows [Keep a Changelog](https://keepachangelog.com/en/1.0.0/).
Versioning follows [Semantic Versioning](https://semver.org/).

---

## [1.1.1] - 2026-12-31

### Changed
- Updated the Gradle wrapper files to match Gradle 9.4.1. The app itself is unchanged

## [1.1.0] - 2026-12-29

### Changed
- The app ID is now `io.github.mrripper007.opensmsrelay`. Android treats this as a new app: set it up again, then uninstall the old one so that messages are not forwarded twice

### Added
- Consent screen on first launch; nothing is forwarded until it is accepted, including after an update
- Notification while forwarding is on, restored after a reboot; it must be allowed before forwarding can be turned on. It shows the active rules and last result, with buttons to view logs or turn forwarding off
- Acceptable use section in the README
- New app icon

### Fixed
- Rules now match the same phone number in local and international formats, such as `0761234567` and `+94761234567`
- The dashboard and logs now say when a message was not forwarded because no rule matched
- The SMS Forwarding switch now works; while it is off, rules no longer forward by SMS. Turn it on in SMS Forward Settings if you use SMS forwarding
- Commas can now be typed in the email and SMS settings; before, several addresses or numbers were joined into one
- The keyboard no longer pushes form titles off the screen
- The dashboard no longer briefly shows a false permission warning when it opens
- Restored validation CI for unit tests, lint, debug builds, and minified release builds
- Made automatic and manual email retries use encrypted recipient and payload snapshots
- Redacted Privacy Mode entries permanently in the logs UI and CSV exports
- Added the Room 2-to-3 migration for retry metadata
- Fixed JVM-safe email validation tests, manifest telephony declaration, and release R8 rules
- Removed the unfinished PIN-lock placeholder and generated sample code

## [1.0.0] - 2026-05-08

### Added
- Dashboard with forwarding toggle, permission status, active rule count, last SMS, and last forwarding result
- Forwarding rules with sender exact/contains/regex matching and optional body keyword filter
- Email forwarding via SMTP (SSL/TLS, STARTTLS, None) with configurable recipients
- SMS forwarding via Android SmsManager with multipart support
- Local Room database for logs with all forwarding statuses
- Log filtering: All, Matched, Ignored, Failed
- CSV log export via share sheet
- WorkManager email retry with exponential backoff
- Manual retry button for failed emails
- OTP masking: replaces 4-8 digit codes with `******` before forwarding
- Privacy Mode: hides message bodies in the logs UI
- SMTP password stored using EncryptedSharedPreferences (AES-256)
- Permission flow with rationale banners on Dashboard
- Security Settings screen with privacy warning
- Test Email and Test SMS buttons
- Clear logs with confirmation dialog
- README, PRIVACY, SECURITY, CONTRIBUTING documentation
- GitHub Actions CI: builds debug APK and runs unit tests on push/PR
- GPLv3 license

### Architecture
- Clean Architecture with MVVM
- Jetpack Compose + Material 3 UI
- Hilt dependency injection
- KSP annotation processing for Room and Hilt
- DataStore Preferences for non-sensitive settings
- Single-activity, NavGraph-based navigation
