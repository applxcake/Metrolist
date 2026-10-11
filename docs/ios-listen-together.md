# iOS Listen Together

Open **Listen Together** from the home appbar to create or join a room without loading a song. In **Settings → Appearance → Home actions**, choose whether Listen Together, listening history, and statistics appear in the appbar, account menu, or neither. Listen Together defaults to the appbar; history and statistics default to the account menu. These placement preferences apply to Android and iOS, not desktop.

The player and **Integrations → Listen Together** also expose room controls. Hiding a home shortcut does not leave an active room or disable playback synchronization.

## Invitation links

Invitations open the join form with the room code filled in. Set a username there if needed, then choose **Join room**; the code remains available when visiting room settings. Failed or cancelled room track resolution keeps the previously committed queue and its station metadata. Failed loads stay paused while room recovery retries, even if the host sends a play command. Host queue, position, and skip commands cannot change the retained local playback until the guest has the room track; updates to an in-flight matching room queue stay isolated from the committed local queue. Leaving unlocks local playback.

Apple website association is deferred until the actual signing application-ID prefix is known. No website association identity is supplied by this repository.

The iOS target requests `applinks:metrolist.cc` through `Configuration/iosApp.entitlements`, inherited by both Xcode build configurations. Browsing-web user activities and custom-scheme URLs are forwarded to the shared invitation parser.

Opening `https://metrolist.cc/listen?code=…` directly in the app additionally requires website and signing configuration outside this repository:

- Serve valid Apple App Site Association JSON at `https://metrolist.cc/.well-known/apple-app-site-association` (or the root endpoint), without redirects or the website's HTML fallback.
- Register the actual signed application's application identifier in the file's `applinks` details, allowing the `/listen` path. The identifier includes the signing application-ID prefix and bundle identifier, not just the bundle identifier from `Config.xcconfig`.
- Sign with a provisioning profile supporting Associated Domains and preserve the entitlement. The build script produces an unsigned IPA; arbitrary sideloading/re-signing identities are not automatically covered by the website's association.

Website association is deferred until the signed application's identifier is available. The `../metrosite` preview on branch `feat/redesign2` is hosted at `https://feat-redesign2-metrosite.metrolist.workers.dev/`; deploying there alone does not associate the `metrolist.cc` invitation domain.

After configuring these prerequisites, verify a copied invitation from another app on an iOS device, including a cold start. Swift compilation, signed entitlements, OS link delivery, and audio interruptions require macOS/Xcode and device or simulator verification; Kotlin source compilation on Linux does not verify them.
