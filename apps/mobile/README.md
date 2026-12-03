# Amma Veetu Suvai mobile apps

Android and iOS clients for the existing website, with the same orange, gold, and green design. Android uses the system WebView; iOS uses WKWebView. The Next.js server and API remain responsible for sign-in, payments, subscriptions, and orders. The website is not bundled or converted to static HTML.

The website has **not been deployed**. The Android artifact is a **debug-signed test APK**, not a production/store release. It opens a connection screen until you enter a website address. iOS source is included, but an IPA has not been built or signed on this Linux computer.

## Install the Android test APK

Use `artifacts/Amma-Veetu-Suvai-debug.apk` on Android 8.0 or newer. Transfer the APK to your phone, open it, and allow installation from the app you used to open it when Android requests it. On first launch, enter your website's HTTPS origin. Use **More → Website address** to change it later.

For local development:

1. Run the database and API using the repository's existing development setup.
2. Start the website on an available LAN port, for example:

   ```sh
   npm run dev -w @lunch/web -- --hostname 0.0.0.0 --port 3119
   ```

3. Add the exact frontend origin, for example `http://192.168.1.20:3119`, to the API's `CORS_ORIGINS` in `.env`, preserving existing entries as a comma-separated list. Restart the API. Use your computer's actual LAN address, not this example.
4. Keep your phone on the same Wi-Fi and enter that origin in the app. `localhost` on the phone refers to the phone, not your computer.
5. On an Android emulator, use `http://10.0.2.2:3119` and add that origin to `CORS_ORIGINS` too.

Debug builds allow HTTP only for a private-network origin selected by the tester. Login and ordering still need the API and database running. Foreground location sharing needs a secure HTTPS website; HTTP LAN testing cannot provide all browser geolocation features.

## Build Android

Requires Node.js, a JDK (17 or newer), Android SDK platform 34 or newer, and Android SDK Build Tools 36.0.0 or newer. Set `JAVA_HOME` and `ANDROID_HOME` to your installations. On this workstation the script can find Android Studio's JDK and the SDK under `~/Android/Sdk` automatically.

```sh
npm run mobile:test
npm run mobile:android
```

The dependency-free build script compiles resources with `aapt2`, compiles Java, produces DEX using `d8`, aligns the package, signs the debug APK, and verifies its signature. It needs no Gradle/Maven downloads. Intermediate files and the development signing key stay in ignored `.build/`; artifacts are in ignored `artifacts/`. Keep that development key if you want to install later test builds over this one.

Once the public website is deployed:

```sh
npm run mobile:configure -- https://your-real-domain.com
npm run mobile:android -- --release
```

The configure command updates Android's source configuration and iOS's bundled configuration. Release builds reject a missing, insecure, or private-network site URL. The Android release output is **unsigned**: sign it with your own protected release key using Android's `apksigner` before distribution. Debug signing keys are not release keys. This SDK-tool build emits APKs; a Play Store AAB pipeline is not included.

## Build iOS

Requires a Mac and Xcode. The deployment target is iOS 16, with iPhone and iPad supported.

1. Open `ios/AmmaVeetuSuvai.xcodeproj` in Xcode.
2. Select the **AmmaVeetuSuvai** scheme and an iPhone simulator. A Debug build has the same website-address setup screen as Android.
3. For a physical device, select your signing team in **Signing & Capabilities** and use an available bundle identifier. The current placeholder is `com.ammaveetusuvai.app`.
4. Before an archive, run `npm run mobile:configure -- https://your-real-domain.com` from the repository root. Release builds omit the address editor and debug HTTP exceptions.
5. Build **Product → Archive**, then distribute through Xcode using your Apple signing/provisioning configuration.

The project has no CocoaPods or Swift Package dependencies. An unsigned simulator check on a Mac is:

```sh
xcodebuild -project apps/mobile/ios/AmmaVeetuSuvai.xcodeproj \
  -scheme AmmaVeetuSuvai -configuration Debug \
  -sdk iphonesimulator CODE_SIGNING_ALLOWED=NO build
```

App Store submission, distribution signing, and store review are separate steps. The APK cannot run on iOS.

## Included behaviour

- Native app icon, safe-area handling, back/home/reload controls, share sheet, and print/save-PDF menu.
- Persistent first-party web sessions using the website's existing HttpOnly cookies.
- Native connection-error screen and retry; menus remain available offline.
- Exact-origin navigation inside the app; external HTTPS/maps/payment links open through the operating system.
- Android foreground location permission requested only when the trusted website asks for it. No background location service or push notifications.
- No exposed native JavaScript bridge, no ignored TLS errors, and no website credentials embedded in the app.

The online service is still required for ordering. Real payments, bank-app return flows, uploads, rider location, and authenticated order flows need on-device testing against the deployed service. Use the native **More → Print / save PDF** action for receipts.

## Platform references

- [Android WebView](https://developer.android.com/develop/ui/views/layout/webapps/webview)
- [Android APK signing and verification](https://developer.android.com/tools/apksigner)
- [Apple WKWebView](https://developer.apple.com/documentation/webkit/wkwebview)
- [Apple distribution guide](https://developer.apple.com/documentation/xcode/distributing-your-app-for-beta-testing-and-releases)

## Validation performed

The debug APK compiled, passed `apksigner verify`, installed in an Android 14 emulator, and displayed the connection screen, website home page, and registration page. Website type checks and the URL-validation tests passed. iOS property lists, scheme XML, and Android XML were checked for valid syntax. The iOS Swift project still needs compilation and device testing on a Mac. Authenticated orders, real payment handoffs, location permissions, and offline retry behaviour have not been verified on devices.

The source archive includes both native projects. After extracting it, open `ios/AmmaVeetuSuvai.xcodeproj` on a Mac. You can configure its endpoint without the rest of the repository using `node scripts/configure.mjs https://your-real-domain.com`.
