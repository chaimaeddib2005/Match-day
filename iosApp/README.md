# iOS (Mac + Xcode required)
Xcode project files can't be hand-written reliably, so create the shell once and drop these files in:
1. Xcode > File > New > Project > iOS App. Name `iosApp`, Interface SwiftUI, save inside this `iosApp/` folder.
2. Replace the generated `iOSApp.swift`/`ContentView.swift` with the `iOSApp.swift` in this folder.
3. Target > Build Phases > "+" > New Run Script Phase, move it above "Compile Sources", script:
   `cd "$SRCROOT/.." && ./gradlew :composeApp:embedAndSignAppleFrameworkForXcode`
4. Target > Build Settings > Framework Search Paths add
   `$(SRCROOT)/../composeApp/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)`
   and set "User Script Sandboxing" to No. Run on a simulator.
Shortcut: generate a fresh project at https://kmp.jetbrains.com (tick iOS, share UI), copy ITS iosApp/ folder over this one, keep our iOSApp.swift.
With `USE_HOSTED = false`, the simulator reaches a local backend at http://localhost:8080 (the iOS default). The app uses the shared hosted backend by default.
