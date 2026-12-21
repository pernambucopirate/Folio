# Privacy Policy — Folio

_Last updated: December 21, 2026_

Folio is an open-source reading tracker. It was built to respect your privacy.

## What Folio stores
- Your library, reading logs, quotes, plans, achievements and settings are stored **only on your device**,
  in the app's private storage (`folio.json` plus cover images you pick).
- Folio has **no account system, no ads, no analytics and no trackers**. The developer receives no data.

## Network access (only when you use these features)
| Feature | Sends to | What is sent |
|---|---|---|
| Online book search | Google Books API, Open Library | your search text or ISBN |
| Covers | Google Books / Open Library image servers | image requests |
| KOReader Sync (optional) | the server you configure (default `sync.koreader.rocks`) | your KOReader username, an MD5 of your password and the MD5 of the book file name |
| Kindle via SFTP (optional) | your own Kindle on the local network | SSH login you provide |
| Nextcloud backup (optional) | your own Nextcloud server | a zip with your Folio data |
| Related media links | the website you open | standard browser request |

Passwords for KOReader Sync, the Kindle and Nextcloud are stored in the app's private data so automatic
sync can work. They are included in exported/Nextcloud backups — keep those files private.

## Permissions
- **Accessibility service (strict focus):** only used during a strict focus session to know which app is in the
  foreground and cover it. It does **not** read or store any screen content.
- **Notifications, alarms, boot:** reading reminders and focus-session notifications.
- **Do Not Disturb access / Battery saver (optional):** turned on during a session and restored afterwards.
- **Internet:** only for the features listed above.
- **Camera:** not requested — ISBN scanning uses the Google Code Scanner UI and quotes OCR uses photos you take or pick.

## Google Play Services
ISBN scanning and quote OCR use Google ML Kit through Google Play Services, which run on-device. Google's own
policies apply to those components.

## Contact
Questions or concerns: open an issue at https://github.com/pernambucopirate/Folio/issues
