# Clearly

Clearly is a local Android app for tracking loans, credit cards, and recurring expenses. The overview shows outstanding debt, the amount due this month, recorded payments, and the next due date. Open the calendar icon for the payment timeline or use the bottom navigation to browse each category.

The interface uses Brazilian Portuguese and Brazilian reais (BRL). Forms accept values such as `1.234,56` and dates such as `15/01/2027`. Existing amounts keep their stored number of centavos.

## Run

Use JDK 17 or newer and Android SDK Platform 36. Open the project in Android Studio, or run the Gradle wrapper.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The app runs on Android 8.0 (API 26) or newer. By default, debug builds seed sample items and one recorded mortgage payment on first launch. A fresh release installation starts with an empty portfolio.

Use this command to build a debug APK that starts empty on a fresh installation.

```sh
./gradlew :app:assembleDebug -PclearlyDemoData=false
```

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

Recording a payment stores a history entry and advances that item's due date. It does not transfer money. Amounts are stored as integer cents. Loan payments apply estimated monthly interest before reducing principal. Card payments reduce the captured statement balance. The payoff calculator assumes a fixed APR, a fixed monthly payment, and no new charges. An estimate is unavailable if the payment cannot reduce principal or the payoff exceeds 100 years.

The bell opens notification settings. WorkManager queues reminders for three days and one day before a due date. Android may defer delivery. Each item's detail screen has a reminder switch. Room stores the portfolio and payments locally.
