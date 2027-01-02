# Changelog

## [2.8.1] - January 2, 2027
- 🐛 **`[FIX]`**: 🤖 On Android, daily, weekly, monthly and yearly alarms now follow the calendar instead of repeating after a fixed duration (30 days for a month, 360 for a year), so they keep their date, and their time when clocks change. Alarms that are already scheduled keep the old behavior until the app schedules them again. Thanks to [@Claniel](https://github.com/Claniel) ([#58](https://github.com/Tweener/alarmee/pull/58)).
- 🐛 **`[FIX]`**: A monthly or yearly alarm whose `scheduledDateTime` is in the past no longer loses its day: one starting on August 31 was moved to the 30th for good. In a month without that day, it goes off on the month's last day on Android, and on the 1st of the next month on iOS, which is how iOS repeats calendar notifications.
- 🐛 **`[FIX]`**: A one-off alarm whose `scheduledDateTime` is in the past is now scheduled at the same time on the next possible day, as the log said. It was still scheduled at its original date.

## [2.8.0] - December 2, 2026
- 🚨 **`[BREAKING]`**: 🤖 On Android, `AlarmeeAndroidPlatformConfiguration` now requires `defaultNotificationChannel`, the channel pushes displayed by `alarmee-push` are posted on. Pass one of your own channels so that Alarmee no longer adds its "Default Notification Channel" to your app's notification settings, or `AlarmeeNotificationChannel.Default` to keep it exactly as before. Alarmee now creates only that channel and the ones of `notificationChannels`, which becomes optional. Devices that already have Alarmee's channel keep it. See [Migrating to 2.8.0](README.md#2-provide-the-actual-implementation-in-androidmain), with a prompt for your AI coding assistant.
- 🐛 **`[FIX]`**: 🤖 Scheduling an alarmee on `DEFAULT_NOTIFICATION_CHANNEL_ID` when that channel does not exist now explains how to create it.
- 🔄 Update KMPKit to 1.0.15.
- 🔄 Update the Firebase Android BoM to 35.2.0.
- 🔄 Update Android Gradle Plugin to 9.5.3.
- 🔄 Update Google Services plugin to 4.6.0.
- 🔄 Update Dokka to 2.3.0.
- 🔄 Update Gradle Versions plugin to 0.67.0.

## [2.7.3] - December 1, 2026
- 🔄 Update GitLive Firebase to 2.8.0.
- 📦 **`[BUILD]`**: 🍎 GitLive 2.8.0 is built against firebase-ios-sdk 12.19, which requires iOS 15. Apps using `alarmee-push` must move their own Firebase iOS SDK to 12.19.0 or later in the same change, and target iOS 15.0 or later: keeping 11.x next to GitLive 2.8.0 crashes at launch.
- 📦 **`[BUILD]`**: 🍎 `alarmee-push` now declares iOS 15.0 as its minimum deployment target (was 12.0), matching what firebase-ios-sdk 12 requires.

## [2.7.2] - October 25, 2026
- 🐛 **`[FIX]`**: 🤖 On Android, a notification body longer than one line is no longer cut off with "...". Notifications without an image now use `BigTextStyle`, so expanding them shows the whole message, for local alarms and push notifications alike. Notifications with an image keep `BigPictureStyle`, which still shows the body on a single line.
- 🐛 **`[FIX]`**: `PushNotificationService#unregister()` no longer crashes the app when Firebase refuses to delete the token (no APNs token on an iOS simulator, no network). The failure is now caught and logged.
- 🔄 Update GitLive Firebase to 2.7.0 and the Firebase Android BoM to 35.1.0. Apps still depending on Firebase `-ktx` artifacts must migrate, as they are no longer part of the BoM.
- 🔄 Update Kotlin to 2.4.21.
- 🔄 Update Compose Multiplatform to 1.12.2.
- 🔄 Update Gradle to 9.6.0.
- 🔄 Update Android Gradle Plugin to 9.4.1.
- 🔄 Update Gradle Versions plugin to 0.66.0.

## [2.7.1] - September 1, 2026
- 🐛 **`[FIX]`**: 🤖 On Android, push notifications now use the `notificationIconResId` and `notificationIconColor` set on `AlarmeeAndroidPlatformConfiguration`. `AlarmeeFirebaseMessagingService` hardcoded Alarmee's own bundled icon and a transparent tint, so a remote message ignored the app's configuration entirely - local notifications were already honouring it. The configuration is remembered on `initialize()` (by resource NAME, since ids shift between builds) so it is still available when Firebase starts the app for a message and `initialize()` has not run.
- 🛠 **`[IMPROVEMENT]`**: 🤖 Migrated the Android side of both modules to the `com.android.kotlin.multiplatform.library` plugin, replacing the `com.android.library` + `androidTarget` pair. `androidResources` is enabled explicitly on `:alarmee`, which is what keeps the bundled `ic_notification` drawable in the published artifact.
- 🐛 **`[FIX]`**: 🤖 Pinned the Firebase Android BoM (33.15.0) in `:alarmee-push`. GitLive's Android artifacts name the `com.google.firebase` SDKs with no version and carry the BoM in their runtime elements only, so the compile classpath had nothing to resolve them with.
- 🔄 Update GitLive Firebase to 2.5.0. Held there deliberately: 2.6.0 imports Firebase BoM 34, which dropped the `-ktx` artifacts and would force that migration on every consuming app. Matches the version Passage ships.
- 🔄 Update Kotlin to 2.4.10.
- 🔄 Update Compose Multiplatform to 1.12.0.
- 🔄 Update compileSdk to 37.
- 🔄 Update Google Services plugin to 4.5.0.
- 🔄 Update Maven Publish plugin to 0.37.0.
- 🔄 Update Gradle Versions plugin to 0.61.0.

## [2.7.0] - June 2, 2026
- ✨ **`[FEATURE]`**: Added cross-platform notification grouping support via a new `groupKey` field on `Alarmee` to bundle related notifications (🤖 Android notification groups via `setGroup`, 🍎 iOS notification threads via `threadIdentifier`). Wired through all Android paths (immediate, scheduled, and FCM push) and iOS. Also added an Android-only `isGroupSummary` flag on `AndroidNotificationConfiguration` to mark a notification as the group summary. (Closes [#54](https://github.com/Tweener/alarmee/issues/54))
- ✨ **`[FEATURE]`**: 🍎 On iOS, added public `PushNotificationServiceRegistry#notifyTokenUpdated()` and `notifyIncomingMessage()` methods so host apps can bridge `AppDelegate`/`MessagingDelegate` callbacks (new token & incoming message) without accessing internal classes. (PR [#53](https://github.com/Tweener/alarmee/pull/53))
- 🐛 **`[FIX]`**: 🤖 On Android, repeating alarms now respect the `useExactScheduling` flag. When enabled (and `SCHEDULE_EXACT_ALARM` is granted), repeating alarms use one-shot exact chaining via `setExactAndAllowWhileIdle()` instead of the inexact `setRepeating()`, gracefully falling back to `setAndAllowWhileIdle()` if the permission is revoked. (PR by [@BioRyajenka](https://github.com/BioRyajenka))
- 🐛 **`[FIX]`**: 🤖 On Android, anchored the exact repeating alarm chain to the original schedule grid to prevent progressive drift caused by wakeup latency and Doze throttling, with catch-up logic to skip missed slots after long Doze/device-off periods instead of firing a burst. (PR [#55](https://github.com/Tweener/alarmee/pull/55))
- 🔄 Update Kotlin to 2.3.21.
- 🔄 Update Compose Multiplatform to 1.11.0.
- 🔄 Update Gradle to 9.3.1.
- 🔄 Update Android Gradle Plugin to 9.1.1.
- 🔄 Update Coroutines to 1.11.0.
- 🔄 Update KMPKit to 1.0.14.
- 🔄 Update Android Activity to 1.13.0.
- 🔄 Update Dokka to 2.2.0.

## [2.6.0] - January 9, 2026
- ✨ **`[FEATURE]`**: Added notification action buttons support for both Android and iOS. Notifications can now display up to 3 action buttons that users can tap to trigger callbacks in your app.
- 🛠 **`[IMPROVEMENT]`**: 🤖 On Android, added support for passing custom data from Firebase Cloud Messaging messages through the notification creation process and into the launched activity via intent extras.
- 🔄 Update Kotlin to 2.3.0.
- 🔄 Update Compose Multiplatform to 1.9.3.
- 🔄 Update Gradle to 8.13.2.

## [2.5.2] - November 6, 2025
- 🛠 **`[IMPROVMENT]`**: Refactored `MobileAlarmeeService` initialization methods for better clarity. Split the initialize method into two overloads: one accepting only `platformConfiguration` and another accepting both `platformConfiguration` and `Firebase` instance, improving flexibility and code organization.

## [2.5.1] - November 5, 2025
- 🐛 **`[FIX]`**: 🍎 On iOS, fixed weekly repeating notifications to correctly convert ISO 8601 day numbers (Monday=1, Sunday=7) to NSCalendar weekday numbers (Sunday=1, Monday=2, etc.). This ensures notifications trigger on the correct day of the week regardless of device locale settings.
- 🔄 Update Kotlin to 2.2.21.
- 🔄 Update Compose Multiplatform to 1.9.2.
- 🔄 Update Material3 to 1.9.0.
- 🔄 Update Dokka to 2.1.0.
- 🔄 Update KMPKit to 1.0.13.
- 🔄 Update GitLiveApp Firebase to 2.4.0.
- 🔄 Update Google Services plugin to 4.4.4.
- 🔄 Update Dependency Versions plugin to 0.53.0.

## [2.5.0] - September 30, 2025
- ✨ **`[FEATURE]`**: Added `PushNotificationService#getInstallationId()` method to retrieve the Firebase Installation ID for the app instance on mobile targets (Android & iOS).

## [2.4.2] - September 24, 2025
- ✨ **`[FIX]`**: 🍎 On iOS, Set FirebaseMessaging pod to linkOnly in iOS config. This change ensures the pod is only linked and not embedded, which may help resolve integration or duplication issues.

## [2.4.1] - September 23, 2025
- ✨ **`[FIX]`**: 🤖 On Android, Remove exact alarm permissions from AndroidManifest. You should add the permission in your app's manifest if you really need it.

## [2.4.0] - September 22, 2025
- ✨ **`[FEATURE]`**: 🤖 On Android, added exact alarm scheduling support using `setExactAndAllowWhileIdle` with new `useExactScheduling` parameter in `AlarmeeAndroidPlatformConfiguration`. Automatically checks for `SCHEDULE_EXACT_ALARM` permission and gracefully falls back to standard scheduling when not available.
- ✨ **`[FEATURE]`**: Added `cancelAll()` method to cancel all scheduled alarms at once. 🤖 On Android, cancels all displayed notifications (AlarmManager doesn't provide API to cancel all scheduled alarms).
- 🔄 Update Kotlin to 2.2.20.
- 🔄 Update Compose Multiplatform to 1.9.0.
- 🔄 Update Gradle to 8.13.0.
- 🔄 Update GitLiveApp to 2.3.0.
- 🔄 Update Android Activity to 1.11.0.

## [2.3.2] - September 22, 2025
- 🛠 **`[IMPROVMENT]`**: Update namespace for alarmee-push module
- 🐛 **`[FIX]`**: Move Firebase messaging service to push module

## [2.3.1] - August 21, 2025
- ✨ **`[FEATURE]`**: Added push message callback support for custom payload handling on mobile targets (Android & iOS).
  - New method `PushNotificationService#onPushMessageReceived(callback)` allows registering callbacks to receive push message payloads
  - Renamed internal method from `onMessageReceived` to `handleIncomingMessage` to clarify API boundaries

## [2.3.0] - August 21, 2025
- ✨ **`[FEATURE]`**: Added Firebase token update callbacks for push notifications on mobile targets (Android & iOS).
  - New method `PushNotificationService#onNewToken(callback)` allows registering callbacks to be notified when Firebase generates a new FCM token
  - Callbacks are triggered automatically when tokens are refreshed (e.g., app reinstall, backup restore, or periodic refresh)
  - Added `PushNotificationService#forceTokenRefresh()` method for manual token refresh (useful for testing and development)

## [2.2.0] - July 22, 2025
* 🚨 **`[BREAKING]`** Local & push notifications features are now separated into two dependencies:
  * For local notifications only (all targets): use `io.github.tweener:alarmee:$alarmee_version`
  * For local & push notifications (mobile targets only): use `io.github.tweener:alarmee-push:$alarmee_version`
* 🚨 **`[BREAKING]`** [Initialization of Alarmee](https://github.com/Tweener/alarmee?tab=readme-ov-file#4-initialize-alarmeeservice) varies if using local notifications only or local & push notifications:
  * For local notifications only (all targets): use `rememberAlarmeeService(...)` (with Compose) or `createAlarmeeService()` (without Compose)
  * For local & push notifications (mobile targets only): use `rememberAlarmeeMobileService(...)` (with Compose) or `createAlarmeeMobileService()` (without Compose).
* 🛠 **`[IMPROVMENT]`**: 🍎 On iOS, if you're only using local notifications, you can skip adding Firebase as a dependency and don’t need to enable the  `Background Modes` or `Push notifications` capabilities. (Requested by [@[kalinjul](https://github.com/[kalinjul) in Issue #25)

## [2.1.4] - July 21, 2025
- 🐛 **`[FIX]`**: Use deep link URI hashCode as requestCode in PendingIntent creation (PR [#26](https://github.com/Tweener/alarmee/pull/26) by [@robholmes](https://github.com/robholmes))
- 🐛 **`[FIX]`**: Use correct Gradle distributionUrl pointing to version 8.14.3.

## [2.1.3] - July 15, 2025
- 🔄 Update KMPKit to 1.0.10, which uses latest version of `kotlinx-datetime:0.7.1`.

## [2.1.2] - July 13, 2025
- 🛠 **`[IMPROVMENT]`**: It is now possible to initialize Alarmee via Compose, on mobile targets, with an already existing Firebase instance.

## [2.1.1] - July 7, 2025
- 🐛 **`[FIX]`**: Fix Alarmee missing initialize method when a Firebase instance already exists.

## [2.1.0] - July 6, 2025
- ✨ **`[FEATURE]`**: Notifications can now display images, from both local and push sources.
- 🔄 Update Kotlin to 2.2.0.
- 🔄 Update Compose Multiplatform to 1.8.2.

## [2.0.2] - June 12, 2025
- 🛠 **`[IMPROVMENT]`**: 🤖 On Android, create a default channel notification if none was provided in the `AlarmeeAndroidPlatformConfiguration`, to make sure there is always at least one.

## [2.0.1] - June 9, 2025
- 🛠 **`[IMPROVMENT]`**: Allow Alarmee to be initialized by passing a Firebase instance, for mobile targets (Android & iOS).
- 🛠 **`[IMPROVMENT]`**: Exposes the FCM token via `PushNotificationService#getToken()`, for mobile targets (Android & iOS).

## [2.0.0] - June 9, 2025
🚀 Alarmee 2.0 is here!
- ✨ **`[FEATURE]`**: Push notifications on iOS and Android!
- 🛠 **`[IMPROVMENT]`**: The API structure has been revamped with a focus on clearer service boundaries and support for both local and push notifications.

Check out the [migration guide from version 1.x to 2.0](https://github.com/Tweener/alarmee?tab=readme-ov-file#-migration-guide-from-alarmee-1x-to-20).

## [1.6.4] - May 25, 2025
- ✨ **`[FEATURE]`**: Add `deepLinkUri` support to `Alarmee` (Requested by [@M1r7](https://github.com/M1r7) in [https://github.com/Tweener/alarmee/pull/7](https://github.com/Tweener/alarmee/issues/18))

## [1.6.3] - May 13, 2025
- 🔄 Update Kotlin to 2.1.21.
- 🔄 Update Compose Multiplatform to 1.8.0.
- 🔄 Update KMPKit to 1.0.7.

## [1.6.2] - April 15, 2025
- 🔄 Update Kotlin to 2.1.20.

## [1.6.1] - January 24, 2025
- 🔄 Update Kotlin to 2.1.0.
- 🔄 Update Compose Multiplatform to 1.7.3.
- 🔄 Update Gradle to 8.11.1.
- 🛠 **`[IMPROVMENT]`**: 🍎 On iOS, badge is now optional to avoid automatically setting it to 0 when not provided.

## [1.6.0] - January 12, 2025
- 🚨 **`[BREAKING]`**: 🤖 On Android, `AndroidNotificationConfiguration#notificationIconResId` and `AndroidNotificationConfiguration#notificationIconColor` have been renamed respectively `AndroidNotificationConfiguration#iconResId` and `AndroidNotificationConfiguration#iconColor` for naming consistency.
- ✨ **`[FEATURE]`**: Set custom notification sounds 🔈 on both Android and iOS. Details [here](https://github.com/Tweener/alarmee/blob/main/README.md#notification-sound).
- ✨ **`[FEATURE]`**: 🍎 On iOS, set the badge number on notifications. Details [here](https://github.com/Tweener/alarmee/blob/main/README.md#notification-badge).

## [1.5.0] - January 4, 2025
- ✨ **`[FEATURE]`**: Directly push Alarmees right away without scheduling by [@Zubayer204](https://github.com/Zubayer204) in https://github.com/Tweener/alarmee/pull/7
- 🛠 **`[IMPROVMENT]`**: Improves validation of an Alarmee and adjusting date in future.
- 🐛 **`[FIX]`**: 🍎 On iOS, fixes Alarmees being duplicated in some cases, by keeping only one trigger.

## [1.4.1] - December 21, 2024
- ✨ **`[FEATURE]`**: 🤖 On Android, you can now customize the notification icon color and drawable for all notifications in your app or on a per-notification basis.
- 🛠 **`[IMPROVMENT]`**: Uses KMPKit library instead of deprecated kmp-common.

## [1.4.0] - December 17, 2024
- 🚨 **`[BREAKING]`**: `RepeatInterval` is now a sealed class instead of an enum class.
- 🛠 **`[IMPROVMENT]`**: Schedule a repeating Alarmee with a specific `Duration` interval, using [RepeatInterval.Custom](https://github.com/Tweener/alarmee/blob/main/alarmee/src/commonMain/kotlin/com/tweener/alarmee/RepeatInterval.kt#L18). See [sample](https://github.com/Tweener/alarmee/blob/main/sample/composeApp/src/commonMain/kotlin/com/tweener/alarmee/sample/App.kt#L78-L95).

## [1.3.4] - December 16, 2024
- 🛠 **`[IMPROVMENT]`**: 🍎 On iOS, add granularity for seconds when scheduling a repeating Alarmee.
- 🛠 **`[IMPROVMENT]`**: Sample: Update iOS sample to show notifications when the app is in foreground (See [documentation](https://developer.apple.com/documentation/usernotifications/scheduling-a-notification-locally-from-your-app#overview)).

## [1.3.3] - November 29, 2024
- ✨ **`[FEATURE]`**: Add support for JVM, JS, and WasmJS targets.
> [!WARNING]
> Proper implementations for these targets are pending future updates. This is added so projects targeting these platforms can use Alarmee.

## [1.3.2] - November 27, 2024
- 📦 **`[BUILD]`**: Removed core library desugaring.

## [1.3.1] - November 27, 2024
- 🛠 **`[IMPROVMENT]`**: Add log when an alarm is scheduled in the past and rescheduled it to tomorrow.
- 🛠 **`[IMPROVMENT]`**:🍎 On iOS, add granularity for seconds when scheduling an Alarmee.
- 🐛 **`[FIX]`**: 🤖 On Android, ensure specified channel ID for Alarmee exists before scheduling the Alarmee to prevent lost notifications.

## [1.3.0] - November 26, 2024
- 🚨 **`[BREAKING]`**: `Alarmee#schedule(...)` and `Alarmee#cancel(...)` are not Composable functions anymore.
- 🛠 **`[IMPROVMENT]`**: 🤖 On Android, it is now possible to configure a channel's importance and a notification's priority.
- 🛠 **`[IMPROVMENT]`**: 🤖 On Android, if not using Compose Multiplatform, a `Context` must be passed to the `AlarmeeSchedulerAndroid` instance.

## [1.2.0] - November 20, 4
- 🚨 **`[BREAKING]`**: `AlarmeePlatformConfiguration.Android` and `AlarmeePlatformConfiguration.Ios` have been replaced respectively by `AlarmeeAndroidPlatformConfiguration` and `AlarmeeIosPlatformConfiguration`. Details [here](https://github.com/Tweener/alarmee?tab=readme-ov-file#platform-configurations).
- ✨ **`[FEATURE]`**: Introduced repeating alarms with intervals: hourly, daily, weekly, monthly, and yearly.
- 🛠 **`[IMPROVMENT]`**: 🤖 On Android, you can create more than one notification channel. See [AlarmeeAndroidPlatformConfiguration](https://github.com/Tweener/alarmee/blob/main/alarmee/src/androidMain/kotlin/com/tweener/alarmee/configuration/AlarmeeAndroidPlatformConfiguration.kt)

## [1.1.0] - November 14, 2024
- 🚨 **`[BREAKING]`** Creating an instance of `AlarmeeScheduler` now requires to pass a `AlarmeePlatformConfiguration` which is platform dependent. Details [here](https://github.com/Tweener/alarmee?tab=readme-ov-file#platform-configurations).
- ✨ **`[FEATURE]`**: **Alarmee is now compatible with Compose Multiplatform! 🚀** Create an instance of `AlarmeeScheduler` and remember it during recomposition. Details [here](https://github.com/Tweener/alarmee?tab=readme-ov-file#platform-configurations).
- ✨ **`[FEATURE]`**: Added one-off alarms that trigger at a specific date and time.

## [1.0.1] - November 13, 2024
- 📦 **`[BUILD]`**: Napier dependency has been removed and logs are now using println.

## [1.0.0] - November 7, 2024

### 🚀 Initial Release

The first official release of **Alarmee**.

#### Features
  - Unified API for scheduling alarms and notifications across Android and iOS.
  - Support for one-off alarms.
  - Extensible configuration for platform-specific settings.
