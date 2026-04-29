# SMS Forwarder (Android)

This sample app receives incoming SMS/LMS/MMS, then forwards the message by SMS and/or email based on keyword rules.

## Features

- Receive incoming SMS/LMS (`SMS_RECEIVED`) and MMS (`WAP_PUSH_RECEIVED`)
- Forward to another phone number (`SmsManager`)
- Forward to email via direct SMTP
- Settings UI for:
  - destination phone number
  - destination email
  - SMTP host/port/username/password/STARTTLS
  - keyword list
  - match mode (`CONTAINS` / `REGEX`)
  - action menu for matched and unmatched (`SEND` / `BLOCK`)
  - enable or disable forwarding
- Delivery log screen (decision + SMS/email result)
- Shutdown alert: when device power-off broadcast is received, send GPS location by SMS
- Boot auto-start: app receives boot-completed broadcast and initializes forwarding service
- Optional boot confirmation SMS: send one SMS after boot completes
- Optional unknown-caller blocking using `CallScreeningService` (disabled by default)

## How It Works

1. `SmsReceiver` catches `SMS_RECEIVED` broadcast.
2. `MmsReceiver` catches `WAP_PUSH_RECEIVED` for MMS and reads latest MMS content.
3. Receiver starts `ForwardService` as a foreground service.
4. `ForwardService` loads saved settings.
5. Keyword rule is evaluated by mode:
  - `CONTAINS`: keyword text include check
  - `REGEX`: regex pattern check
6. Action decision is applied:
  - matched action: `SEND` or `BLOCK`
  - unmatched action: `SEND` or `BLOCK`
7. If allowed by rule, app forwards by SMS and optional SMTP email.
8. Processing result is stored to log history.

## Email Forwarding

This app supports direct SMTP.
For Gmail and many providers, use an app password instead of your main account password.

Required SMTP settings:

- SMTP Host (example: `smtp.gmail.com`)
- SMTP Port (example: `587`)
- SMTP Username
- SMTP Password / App Password
- STARTTLS on/off

## Permissions

- `RECEIVE_SMS`
- `RECEIVE_MMS`
- `RECEIVE_WAP_PUSH`
- `RECEIVE_BOOT_COMPLETED`
- `READ_SMS`
- `SEND_SMS`
- `READ_CONTACTS`
- `ACCESS_COARSE_LOCATION`
- `ACCESS_FINE_LOCATION`
- `INTERNET`
- `FOREGROUND_SERVICE`

## Important Platform/Policy Notes

- Android and Play policies around SMS permissions are strict.
- For Play Store release, verify eligibility for SMS/Call Log permissions.
- Device OEM battery optimization can affect background reliability.
- Storing SMTP credentials on device has security risk. Prefer encrypted storage for production.
- MMS body extraction behavior can vary by OEM/device and Android version.
- `ACTION_SHUTDOWN` delivery timing can vary; on some devices, location may be unavailable during shutdown.
- Boot-completed broadcast delivery can vary by OEM power settings; exclude app from aggressive battery optimization if needed.
- Unknown-caller blocking requires user to set this app as the default call screening app in system role settings.

## Build

Open this folder in Android Studio and run Gradle sync.

## Device Test Checklist

1. Install app and open settings screen.
2. Grant all requested permissions: SMS, MMS, location.
3. Enter destination phone and SMTP settings, then save.
4. Turn on forwarding and set keyword rules.
5. Send test SMS that should match rule and verify SMS/email/log.
6. Send test SMS that should be blocked and verify log decision.
7. Send long SMS (LMS) and verify type label in forwarded content.
8. Send MMS and verify forwarded content/log on target device.
9. Reboot phone and check boot log entry appears.
10. If boot confirmation option is on, verify one boot SMS arrives.
11. Trigger shutdown and verify shutdown alert SMS includes location when available.
12. In device settings, exclude app from aggressive battery optimization.
