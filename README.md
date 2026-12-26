# Clearly

Clearly is a local finance app for Android and Linux with a shared Compose UI. It tracks loans, credit cards, and recurring expenses. The overview shows outstanding debt, the amount due this month, recorded payments, and the next due date. Open the calendar icon for the payment timeline or use the bottom navigation to browse each category.

The interface uses Brazilian Portuguese and Brazilian reais (BRL). Forms accept values such as `1.234,56` and dates such as `15/01/2027`. Existing amounts keep their stored number of centavos.

## Android build

Use JDK 17 (or newer) and Android SDK Platform 36. Open the project in Android Studio, or run the Gradle wrapper.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The app runs on Android 8.0 (API 26) or newer. By default, debug builds seed sample items and one recorded mortgage payment on first launch. A fresh release installation starts with an empty portfolio.

For real use, build a debug APK that starts empty on a fresh installation with `-PclearlyDemoData=false`:

```sh
./gradlew :app:assembleDebug -PclearlyDemoData=false
```

## Desktop

The desktop app uses the same shared Compose UI and runs on Linux with JDK 17. Start it from the project root:

```sh
./gradlew :desktop:run
```

Build a self-contained Linux distributable with:

```sh
./gradlew :desktop:createDistributable
```

The app image is written under `desktop/build/compose/binaries/main/app/Clearly/`, and the executable is:

```sh
./desktop/build/compose/binaries/main/app/Clearly/bin/Clearly
```

The packaging includes all JDK modules needed by Compose, Room, and SQLite (`includeAllModules`), so the bundled runtime does not depend on the installed JDK.

### Desktop database path

The desktop app resolves its SQLite database in this order:

1. If `CLEARLY_DB` is set to a non-empty value, the app uses exactly that SQLite file path (for example, `$HOME/.local/share/clearly/<SERIAL>/clearly.db`). `CLEARLY_DB` must be a database file path, not a directory.
2. If `CLEARLY_DB` is unset and `$HOME/.local/share/clearly` contains exactly one device folder with a `clearly.db` file, the app uses `$HOME/.local/share/clearly/<SERIAL>/clearly.db`.
3. If there is no such device folder, the app uses `$HOME/.local/share/clearly/desktop.db` with no demo data.
4. If several device folders exist, the app refuses to guess and asks you to set `CLEARLY_DB` to the desired database file.

For example, to run the desktop app against a synchronized device copy:

```sh
CLEARLY_DB="$HOME/.local/share/clearly/SERIAL/clearly.db" ./gradlew :desktop:run
```

The desktop window reads the local database without replacing it. Changes applied by `scripts/clearly_sync.py` are detected through `PRAGMA data_version` on a dedicated observer connection and reloaded in place. The storage dialog shows the active path, and the reminders dialog explains that payment notifications are available in the Android app. The theme is stored in the desktop preferences and the interface uses Brazilian Portuguese and reais.

## Optional local sync

To mirror data between Android and Linux, `scripts/clearly_sync.py` uses Python 3 and an authorized `adb` connection over USB or an already-paired WiFi connection. It does not pair devices, install apps, or log table contents. It requires the debug Android app and uses `run-as com.clearly` with `sqlite3` on the device.

Run one initial sync with `--once` before opening the Linux app, then run the loop every 30 seconds while the app is running:

```sh
python3 scripts/clearly_sync.py --serial SERIAL --once
python3 scripts/clearly_sync.py --serial SERIAL
```

`SERIAL` is the Android device serial, containing only letters and digits. Without `--once`, the script repeats every 30 seconds (or the value of `--interval`). The Linux copy is stored at `~/.local/share/clearly/<SERIAL>/clearly.db`. Before sending Linux changes to Android, the script waits for the Android app (`com.clearly`) to be closed. If both sides changed or the state is ambiguous, it stops and reports a conflict without overwriting either side. It also refuses to overwrite populated data with an empty database. Sync supports Room schema versions 3, 4, 5, and 6. It preserves official v3, v4, and v5 hashes and baselines after upgrading to v6: a v6 database without `cards.closingDay` or `cards.invoices` projects to v5 before the bank rule, a v5 database without bank values projects to v4, and a v4 database without installments projects to v3; bank values switch the hash to v5 and card closing or invoice data switches it to the full v6 hash. It does not migrate the local database automatically: if the Android and Linux schema versions differ, it stops without writing and asks you to open both updated apps. See [docs/sync.md](docs/sync.md) for discovery, validation, backups, and conflict details.

## Design

The avatar opens Appearance. System is the initial setting. The app uses Light when the device is set to light mode and Dark when the device is set to dark mode. You can also select Light, Dark, or Editorial explicitly.

| Appearance | Palette | Type |
| --- | --- | --- |
| Light | Indigo `#4F46E5`, background `#F8FAFC`, surface `#FFFFFF`, text `#0F172A`, muted text `#64748B` | Plus Jakarta Sans |
| Dark | Background `#09090B`, surface `#18181B`, loan lime `#A3E635`, card sky `#38BDF8`, recurring fuchsia `#E879F9` | Space Grotesk |
| Editorial | Cream `#F6F0E6`, forest `#1F3D2B`, mustard `#E9B949`, terracotta `#D9663D`, sage `#D9E8D2`, blush `#F3D5C8` | Fraunces headings and DM Sans body |

The display, title, body, label, and caption scales are 40/44, 20/28, 14/20, 12/16, and 11/14 sp. Layouts use a 4 dp grid with 20 dp page padding, 16 dp card padding, and 12 dp gaps. Chip and icon tiles use 12 dp corners, list cards use 16 dp, and the hero and larger cards use 24–28 dp. The card tiles use slate or a rose `#F43F5E` to orange `#FB923C` gradient. Utilization bars use green `#10B981`, amber `#F59E0B`, and red `#EF4444`. `ui/theme` contains the tokens and theme resolution. Fonts and Material Symbols Rounded ship locally with licenses in `app/src/main/assets`.

- Overview components include the summary hero, segmented tabs, loan cards, credit card tiles, recurring rows, and debt-free countdown.
- The cards screen has a swipeable wallet with Previous and Next controls. The timeline uses a week strip, category filters, and grouped timeline rows.
- The bottom navigation includes an Add action for all three item types. Each of the eleven components has light and dark Compose previews in `ui/components/Previews.kt`.

## Payments and reminders

Recording a payment stores a history entry and advances that item's due date. It does not transfer money. Amounts are stored as integer cents. Installment loans use six fields: loan name, amount received, installment amount, total installments, paid installments, and first due date. The name is required, trimmed, and limited to 80 characters. New loan and card entries require a bank name in a free-text field with suggestions immediately after the name; the detail screen lets you link or change it, and existing records remain without a bank. New cards use an optional name (generated from the bank and last four digits when left blank), a required bank, the last four digits, the total limit, and closing and due days. Card invoices keep monthly totals by due month without itemizing purchases; a purchase on the closing day (inclusive) moves to the next invoice. Paying a card settles only the first invoice, and the balance is the sum of pending invoices. No card brand or annual interest rate is shown in the card flow; for compatibility, new cards store an empty brand and zero annual interest. Existing cards, their stored values, and previously recorded payments remain compatible with legacy records. The loan detail screen includes Renomear empréstimo to change only the stored name without altering balances, payments, due dates, totals, or history; this works for current, legacy, and paid-off loans. It also includes Excluir empréstimo for current, legacy, and paid-off loans. The confirmation shows the number of linked payments and warns that deletion is irreversible for those payments and Android reminders; cancelling keeps everything unchanged, and confirming deletes only that loan and its linked payments atomically. Their outstanding balance is calculated from the unpaid installments (remaining installments × installment amount) without inferring interest, so progress is shown by installments. Loans created before this feature are preserved as legacy loans with their existing balance, payment, and payoff behavior.

Loan payments apply estimated monthly interest before reducing principal. Card payments reduce the captured statement balance. The payoff calculator assumes a fixed APR, a fixed monthly payment, and no new charges. An estimate is unavailable if the payment cannot reduce principal or the payoff exceeds 100 years.

For recurring expenses, each transaction records its own payment method: Pix, Boleto, Débito automático, or Cartão de crédito. Choosing Cartão de crédito requires selecting a card already in the portfolio, and the card is shown with the method in the payment history. Recording a recurring payment only stores the payment and advances its next due date; it does not change any loan or card balance. Payments recorded before payment methods were added remain in history without a method label.

On Android, the bell opens notification settings. WorkManager queues reminders for three days and one day before a due date; Android may defer delivery. Each item's detail screen has a reminder switch. Payment reminders are Android-only, so the desktop reminders dialog explains that they are available in the Android app. Room stores the portfolio and payments locally.

## Tests

Run the Android unit tests, desktop tests, and sync script tests:

```sh
./gradlew :app:testDebugUnitTest
./gradlew :desktop:test
python3 -B -m unittest scripts.test_clearly_sync -v
```
