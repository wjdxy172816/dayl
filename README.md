# dayl锛堟瀬閫烡ownload锛?
Android 鏈湴涓嬭浇宸ュ叿锛屾敮鎸佷笁绫讳笅杞芥柟寮忥細

| 鑳藉姏 | 寮曟搸 | 鐘舵€?|
|---|---|---|
| 鐩撮摼 / HTTP(S) | `:engine-http` | 楠ㄦ灦宸插氨浣嶏紝M1 瀹炵幇 |
| 绉嶅瓙 / 纾佸姏 | `:engine-torrent`锛圡2锛?| 鏈紑濮?|
| 缃戦〉瑙嗛鍡呮帰 | `:engine-sniff`锛圡3锛?| 鏈紑濮?|

## 鐜瑕佹眰

- JDK 21锛堟湰鏈?`D:\jdk\jdk-21`锛?- Android SDK锛歱latform `android-37.1`銆乥uild-tools 36.0.0
- Gradle Wrapper 9.9.4锛堣嚜鍔ㄤ笅杞斤級

## 鏋勫缓

```bash
# 璋冭瘯鍖?gradlew.bat :app:assembleDebug

# 鍗曞厓娴嬭瘯
gradlew.bat :engine-api:test

# 瀹屾暣妫€鏌?gradlew.bat check
```

> Windows 涓嬪閬囧伐鍏烽摼涓嬭浇澶辫触锛屽伐绋嬪凡鍦?`gradle.properties` 鍥哄畾鏈満 JDK 璺緞
> 锛坄org.gradle.java.installations.paths`锛夛紝涓嶈鎵撳紑 auto-download銆?
## 妯″潡

```
:app            澹筹細Application銆丮ainActivity銆佽閰嶅鍣?:core           璁捐绯荤粺锛圱heme锛夈€佸悗缁斁鏁版嵁搴?瀛樺偍/缃戠粶
:engine-api     缁熶竴 DownloadEngine 鎺ュ彛銆佹ā鍨嬨€侀敊璇爜銆丩inkDetector锛堢函 JVM 鍙崟娴嬶級
:engine-http    HTTP 鍒嗙墖寮曟搸锛圡1锛?```

鍚庣画鎸夐噷绋嬬澧炲姞 `:engine-torrent`銆乣:engine-sniff`銆?
## 鍏抽敭绾﹀畾

- **鐘舵€佹満**锛歚WAITING 鈫?DOWNLOADING 鈫?VERIFYING 鈫?COMPLETED`锛屽彟鏈?`PAUSED`銆乣WAITING_NETWORK`銆乣FAILED`锛涘彧鏈夐鍩熷眰/璋冨害灞傝兘鏀圭姸鎬併€?- **閿欒鐮?*锛歚ErrorCode` 鏋氫妇锛孶I 鎸夌爜鍑烘枃妗堬紝涓嶇洿鎺ュ睍绀哄紓甯搞€?- **寮曟搸鎺ュ彛**锛氳皟搴﹀眰鍙緷璧?`DownloadEngine`锛屾柊澧炲紩鎿庝笉鏀硅皟鐢ㄦ柟銆?- **鍚堣**锛氫笉鍐呯疆璧勬簮鍏ュ彛銆佷笉鍋?DRM 缁曡繃銆佷笉鑷姩鐖彇绔欑偣锛沗full` 鑳藉姏锛圔T / 瀹屾暣鍡呮帰锛夎蛋渚ц浇鍒嗗彂銆?
## 鏋勫缓鐗堟湰

| 缁勪欢 | 鐗堟湰 |
|---|---|
| AGP | 9.5.3锛堝唴缃?Kotlin 2.2.10锛?*涓嶈**鍐嶅姞 kotlin-android 鎻掍欢锛?|
| Gradle | 9.9.4 |
| compileSdk | 37 + `compileSdkMinor` 1锛圕ompose 1.13 瑕佹眰 鈮?37.1锛?|
| targetSdk / minSdk | 36 / 26 |
| Compose BOM | 2026.12.00 |