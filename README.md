<div align="center">

<img src="docs/icon.png" alt="Folio" width="140" height="140">

# Folio

**A free, open-source reading tracker for Android: progress by percentage of pages, motivating stats, focus mode and much more.**

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![10 languages](https://img.shields.io/badge/languages-10-orange)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-support-FF5E5B?logo=ko-fi&logoColor=white)](https://ko-fi.com/pernambucopirate)

[English](README.md) · [Português (Brasil)](README.pt-BR.md)

</div>

---

Folio is a book tracker in the spirit of Skoob and Goodreads, but **private, offline-first and ad-free**.
It focuses on what keeps you reading: precise progress, streaks, goals, plans, achievements and a
focus mode that keeps your phone from stealing your reading time.

> I created this project for myself and, after using it, decided to share it with others. Thank you for using it.

## 📸 Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="200" alt="Home"><br><b>Home</b><br>Streak, daily goal and reading now</td>
    <td align="center"><img src="docs/screenshots/shelf.png" width="200" alt="Shelf"><br><b>Shelf</b><br>Covers, progress and filters</td>
    <td align="center"><img src="docs/screenshots/book-details.png" width="200" alt="Book details"><br><b>Book details</b><br>Dates, notes, quotes and related media</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/book-progress.png" width="200" alt="Progress"><br><b>Progress</b><br>Percentage, pace and reading plan</td>
    <td align="center"><img src="docs/screenshots/book-start.png" width="200" alt="Start reading"><br><b>Start</b><br>Progress from the first page</td>
    <td align="center"><img src="docs/screenshots/stats-overview.png" width="200" alt="Stats"><br><b>Stats</b><br>Pages, books, pace and streaks</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/stats-habits.png" width="200" alt="Habits"><br><b>Habits</b><br>Heatmap, best day and time of day</td>
    <td align="center"><img src="docs/screenshots/stats-genres.png" width="200" alt="Genres"><br><b>Genres</b><br>Top genres by pages</td>
    <td align="center"><img src="docs/screenshots/authors.png" width="200" alt="Authors"><br><b>Authors</b><br>Top authors, photos and records</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/achievements.png" width="200" alt="Achievements"><br><b>Achievements</b><br>89 badges and reader levels</td>
    <td align="center"><img src="docs/screenshots/achievement-popup.png" width="200" alt="Achievement unlocked"><br><b>Unlocks</b><br>A celebration when you hit a goal</td>
  </tr>
</table>

## ✨ Features

### 📚 Shelf
- Shelves: **Reading, Want to read, Read, Abandoned and Favorites**, with page totals at the top of each tab.
- Online search by title, author or ISBN (Google Books with Open Library as fallback), or **barcode scanning** of the ISBN.
- Manual entry, cover from the gallery or an automatically generated cover.
- **Multiple genres per book**, custom genres with icons; rename, merge and delete genres.
- **Advanced filters**: genre, author, century of original publication, page ranges, format, minimum rating, with review, with quotes, rereads.
- Separate **original publication year** and **edition year**.
- Ratings, favorites, notes/reviews, rereads, **"No start date"** and **"No end date"** for books read before.
- 🎲 Random pick of your next read.

### 📈 Progress by percentage of pages
- Percentage = current page ÷ total pages (shows 100% only when you finish).
- Update by **page** or by **percentage** (Kindle/e-readers) — Folio estimates the page.
- "I had already read these pages" option so old reading doesn't inflate today's stats.
- Estimated finish date, pages/day needed and remaining reading time.

### 🗓️ Reading plans
- "At least **X pages per day**" (shows the finish date) or "finish **by date Y**" (calculates the daily average and recalculates every day).
- Rest days, today's goal, ahead/behind, forecast, last 14 days and plan streak.
- "Today's plans" card on the home screen.

### 🎬 Related media
- Movies, series, anime, games, plays, podcasts and comics linked to each book, with cover/poster, creator, where to watch, link, trivia, "watched/played" and rating.

### 🔥 Stats that motivate
- Daily streak with **streak freezes**, daily page goal and yearly book challenge.
- Charts (7 days, month, year, all time), 18-week reading heatmap, habits (best day, time of day, speed).
- **Top authors** (podium with photos) and **top genres** (with icons), by number of books or pages.
- Records, rating distribution, **year in review** cards to share as an image.
- **89 achievements** (bronze → diamond) and reader levels with XP.

### 🎯 Focus mode
- **Free timer**, **light focus** (pauses and reminds you if you leave the app) and **strict focus** (blocks other apps until the time is up, via an accessibility overlay running in its own process).
- Allowed apps list, configurable emergency exit, optional screen pinning.
- Do Not Disturb in free timer / light focus; Battery Saver in strict focus (optional, needs an ADB grant).
- Ambient sounds generated by the app (rain, fireplace, brown and pink noise).

### 🔗 Integrations (all optional)
- **KOReader Sync** and **Kindle via SFTP** (reads KOReader metadata over Wi-Fi) to bring the % read on the Kindle.
- **Nextcloud backup** (WebDAV), manual or daily.
- **Goodreads / StoryGraph CSV import**, local `.json` backup/restore.
- Home screen **widget**, daily reminder, favorite **quotes with OCR** (photograph the page).

### 🌍 Made for everyone
- **10 languages**: Português (Brasil), English, Español, 中文（简体）, हिन्दी, Français, العربية, বাংলা, Русский, اردو — switch in **Settings › Language**. Full right-to-left support for Arabic and Urdu.
- **Android 6.0 (API 23) and newer**, phones, tablets, foldables and landscape (navigation rail and centered content on wide screens).
- Light/dark/system theme, Material You colors and **pure black (AMOLED)**.

## 📥 Download

Get the latest APK from the [**Releases**](https://github.com/pernambucopirate/Folio/releases) page.

> Updating from the old **Folheia** app? Folio is installed as a new app. In the old app, go to
> *Ajustes › Exportar backup*, then in Folio use *Settings › Import backup* (or restore from Nextcloud —
> old `folheia-*.zip` backups are recognized).

## 🛠️ Building

Requirements: Android Studio (Ladybug or newer) or the command line with **JDK 17**.

```bash
git clone https://github.com/pernambucopirate/Folio.git
cd Folio
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Without a `keystore.properties` file the release build is signed with the debug key (fine for personal use).
To sign with your own key, create `keystore.properties` in the project root (it's git-ignored):

```properties
storeFile=folio.jks
storePassword=********
keyAlias=folio
keyPassword=********
```

Optional — Battery Saver during strict focus needs a one-time permission granted from a computer:

```bash
adb shell pm grant io.github.pernambucopirate.folio android.permission.WRITE_SECURE_SETTINGS
```

## 🔒 Privacy

Folio has **no account, no ads, no analytics and no trackers**. Your library is stored only on your device.
Network access is used only for the features you turn on (book search, KOReader Sync, Kindle SFTP, Nextcloud).
The strict-focus accessibility service only checks which app is in the foreground during a session; it never
reads screen content. See [PRIVACY.md](PRIVACY.md).

> Note: ISBN scanning and quote OCR use Google Play Services (ML Kit). Everything else works without them.

## 🤝 Contributing & translations

Issues and pull requests are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md) — including how to fix or add a
translation (the strings live in `app/src/main/assets/i18n/*.json` and can be checked with
`python3 scripts/i18n_check.py`).

## ☕ Support

If Folio helps you read more, consider supporting its development:

- **Ko-fi:** https://ko-fi.com/pernambucopirate
- **Pix (Brazil):** `7794a7c2-b1c8-4f7a-af95-3ae05116a46c`
- ⭐ Star the [repository](https://github.com/pernambucopirate/Folio)!

## 📄 License

Folio is free software: you can redistribute it and/or modify it under the terms of the
**GNU General Public License v3.0** as published by the Free Software Foundation. See [LICENSE](LICENSE).

```
Copyright (C) 2026 pernambucopirate

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
```
