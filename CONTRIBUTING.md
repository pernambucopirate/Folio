# Contributing to Folio

Thank you for wanting to help! Bug reports, ideas, translations and code are all welcome.

## Reporting bugs and ideas

Open an [issue](https://github.com/pernambucopirate/Folio/issues) and include:
- Folio version (Settings › About), Android version and device model;
- what you did, what you expected and what happened;
- screenshots if possible.

## Code

- Kotlin + Jetpack Compose (Material 3), single-activity app, no database: the library is a single JSON file
  handled by `data/Repository.kt`.
- Pure logic lives in `data/` (no Android imports) so it can be tested on the JVM.
- **Every user-visible string must go through `tr()` / `trn()`** (see below). Don't hardcode text in the UI.
- Keep `minSdk 23` working: guard newer APIs with `Build.VERSION.SDK_INT` checks.
- Build with `./gradlew assembleRelease` before opening a pull request.

Project layout:

```
app/src/main/java/io/github/pernambucopirate/folio/
├── data/      models, rules (LibraryOps), stats, achievements, plans, filters, search, JSON repository
├── i18n/      tr()/trn(), languages, LanguageStore (locale + RTL)
├── focus/     focus mode (accessibility blocker, notifications, alarms), ambient sound
├── media/     ISBN scanner, OCR, share images
├── widget/    home screen widget
├── reminder/  daily reminder
└── ui/        theme, components, screens and navigation
```

## Translations

Folio's source language is **Brazilian Portuguese**. In the code, texts look like this:

```kotlin
Text(tr("Faltam {0} hoje", Fmt.pages(left)))
Text(trn("{n} livro", "{n} livros", count))
```

Each translation is a JSON file in `app/src/main/assets/i18n/<language>.json` that maps the **Portuguese text (key)**
to the translated text (value):

```json
{
  "Faltam {0} hoje": "{0} left today",
  "{n} livro": { "one": "{n} book", "other": "{n} books" }
}
```

Rules:
- **Never change the keys**, only the values.
- Keep placeholders exactly: `{0}`, `{1}`, … are arguments and `{n}` is the number in plurals. You may reorder them.
- Plural categories follow CLDR: `one`/`other` for most languages, `one`/`few`/`many` for Russian,
  `zero`/`one`/`two`/`few`/`many`/`other` for Arabic, only `other` for Chinese.
- Date patterns such as `d 'de' MMM` are Java `DateTimeFormatter` patterns — translate them to the usual order in your language.
- Keep emojis and leading/trailing spaces.

Check your work with:

```bash
python3 scripts/i18n_check.py
```

### Adding a new language

1. Run `python3 scripts/i18n_check.py --stub xx` (where `xx` is the ISO code) and translate the generated file.
2. Add the language to `AppLanguage` in `i18n/I18n.kt` (code, native name, BCP-47 tag, RTL flag) and, if it needs
   special plural rules, to `I18n.pluralCategory`.
3. Add `app/src/main/res/values-xx/strings.xml` with the accessibility-service and widget texts.
4. Open a pull request. Thank you! 💙

## License

By contributing, you agree that your contributions are licensed under the GNU GPL v3.0.
