# Install on iOS and iPadOS

## Requirements and download

Metrolist requires an arm64 iPhone or iPad running iOS or iPadOS 17.0 or later. The [Xcode configuration](../../iosApp/Configuration/Config.xcconfig) sets that minimum, and the [IPA build script](../../scripts/build_ios.sh) archives for a physical device with signing disabled. The IPA is not a simulator app and cannot install by opening it in Files alone.

Get `Metrolist.ipa`, or the tester file `metrolist-ios-VERSION.ipa`, through [the project's download channels](README.md#get-the-package). Compare its [SHA-256 digest](README.md#verify-a-download) before importing it into a sideloading tool.

Choose one method:

| Method | What you need | Refresh |
| --- | --- | --- |
| AltStore Classic | Apple Account, Windows or Mac computer with AltServer, USB for initial pairing | Free signing expires after seven days; AltServer must be reachable to refresh |
| SideStore | Apple Account, computer for initial setup, device passcode, Wi-Fi and LocalDevVPN | Refresh on the device before seven days; keep Wi-Fi and LocalDevVPN connected |
| Sideloadly | Apple Account, Windows or Mac computer, USB or configured Wi-Fi pairing | Refresh from the computer before seven days |
| TrollStore | A supported device on exactly iOS or iPadOS 17.0 for this Metrolist build | No seven-day signing refresh |

Use AltStore Classic for an arbitrary IPA. AltStore PAL is a separate marketplace. See the [AltStore comparison](https://faq.altstore.io/altstore-pal-v.-altstore-classic).

## Free Apple Account limits

AltStore Classic, SideStore and Sideloadly use personal development signing. With a free Apple Account, apps expire after seven days. Refresh both Metrolist and the signing app before expiry. Background refresh can fail, so check the remaining days yourself.

Free signing normally allows three active sideloaded apps per device. AltStore or SideStore occupies one of those slots. Apple also limits registration to ten App IDs in a seven-day period. Extensions consume additional IDs. Deleting an app does not immediately free its registered ID; wait for it to expire. See [AltStore's App ID guide](https://faq.altstore.io/altstore-classic/app-ids) and [SideStore's limits](https://docs.sidestore.io/docs/faq).

A paid Apple Developer membership can allow signing for up to one year. Use the actual expiry shown by your tool, since revoked certificates can stop working sooner. See the [Sideloadly signing FAQ](https://sideloadly.io/faq.html).

## AltStore Classic

Current [AltServer](https://altstore.io/) requires Windows 10 or later, or macOS 11 or later. Use the official [Windows setup](https://faq.altstore.io/altstore-classic/how-to-install-altstore-windows) or [macOS setup](https://faq.altstore.io/altstore-classic/how-to-install-altstore-macos). On Windows, follow those instructions for Apple's direct-download iTunes and iCloud components.

1. Install and start AltServer on the computer. Connect the unlocked iPhone or iPad by USB and accept the Trust prompts on both devices.
2. Enable Wi-Fi sync in iTunes on Windows, or "Show this iPhone when on Wi-Fi" in Finder on Mac.
3. Open the AltServer tray or menu-bar icon, choose Install AltStore, select the device and sign in with your Apple Account.
4. On the device, open Settings, General, VPN & Device Management. Select your developer profile and trust it. Enable Developer Mode under Privacy & Security, then complete the restart and confirmation.
5. Open AltStore, sign in with the same account and open My Apps. Tap the plus button and select the verified Metrolist IPA from Files.
6. Keep AltServer running while installation finishes. Open Metrolist and perform the [verification steps](#verify-the-installation).

Use Refresh All in My Apps before expiry. AltServer must run on the paired computer, with the device connected by USB or reachable on the same Wi-Fi network. See [AltStore refresh behavior](https://faq.altstore.io/altstore-classic/your-altstore) and [connection troubleshooting](https://faq.altstore.io/altstore-classic/troubleshooting-guide).

## SideStore

Follow the current [SideStore prerequisites](https://docs.sidestore.io/docs/installation/prerequisites) for your computer. The guide supports macOS High Sierra or later, Windows 8 or later, current Linux distributions and supported Chromebooks, with additional architecture and driver restrictions. Metrolist still requires iOS 17 or later even though SideStore supports older devices.

1. Install LocalDevVPN on the device using the link in SideStore's prerequisites. Allow its VPN configuration. Install iloader on the computer using the same guide.
2. Connect the unlocked device by USB, accept Trust, then open iloader. Sign in with your Apple Account, select the device and choose the stable SideStore installation.
3. Trust your developer profile in Settings, General, VPN & Device Management. Enable Developer Mode under Privacy & Security and complete the restart. Newer iOS versions can also require a restart when trusting the profile.
4. Connect Wi-Fi and LocalDevVPN. Open SideStore and sign in with the account you used in iloader.
5. In My Apps, tap SideStore's remaining-days counter to complete its first refresh. Follow the [SideStore installation guide](https://docs.sidestore.io/docs/installation/install) if it asks to renew the signing certificate.
6. Save the verified Metrolist IPA in Files. In SideStore's My Apps tab, tap the plus button, select the IPA and wait for installation. Open Metrolist and verify it.

Keep Wi-Fi and LocalDevVPN connected whenever you install, update or refresh. Refresh SideStore and Metrolist before expiry. Routine refresh does not need the computer, but a reset or OS update can invalidate pairing. Recreate the pairing file through iloader if the [SideStore troubleshooting steps](https://docs.sidestore.io/docs/troubleshooting/common-issues) identify that problem. Keep pairing files private.

## Sideloadly

Download [Sideloadly](https://sideloadly.io/) for Windows or macOS. Its published minimums are Windows 7 SP1 and macOS 10.12; Windows 10 or later avoids the extra Windows 7 setup. On Windows, use the Apple iTunes and iCloud components linked by Sideloadly.

1. Connect the unlocked device by USB, accept Trust and select it in Sideloadly.
2. Drag the verified Metrolist IPA into Sideloadly. Enter your Apple Account and start installation. Complete authentication when prompted.
3. Enable automatic refresh if you want the Sideloadly daemon to renew the app. It needs the computer running and the device reachable by USB or configured Wi-Fi sync.
4. Trust the developer profile and enable Developer Mode on the device, as described in the AltStore steps above.
5. Open Metrolist and verify it. Keep the same account and bundle ID when refreshing or updating.

The [Sideloadly FAQ](https://sideloadly.io/faq.html) covers Wi-Fi pairing, refresh and installation errors.

## TrollStore

Upstream [TrollStore](https://github.com/opa334/TrollStore) supports iOS 14.0 beta 2 through 16.6.1, 16.7 RC build 20H18, and 17.0. It does not support regular 16.7.x releases or 17.0.1 and later. Metrolist requires 17.0 or later, so the compatible overlap is exactly iOS or iPadOS 17.0. Changing the IPA's minimum-version field does not add support for older iOS APIs.

1. Check the full OS version in Settings, General, About. If it is not 17.0, choose another method for this Metrolist build.
2. Follow the device-specific installation guide linked from the official TrollStore repository. Complete its persistence-helper setup. The installation method depends on the device and OS build.
3. Download and verify the Metrolist IPA. In Files, share it to TrollStore, then confirm installation.
4. Open Metrolist and verify it. TrollStore does not require an Apple Account or a weekly signing refresh.

If apps stop opening after an icon-cache rebuild, use the persistence helper to refresh their registrations, as described in the TrollStore README. An OS update can remove TrollStore compatibility. Recheck support before updating iOS.

## Signing, entitlements and extensions

The source bundle ID is `com.metrolist.MetrolistApp`. Sideloading tools may rewrite it for your account. Keep the resulting ID and signing account consistent across updates.

The [entitlements file](../../iosApp/Configuration/iosApp.entitlements) requests only `com.apple.developer.associated-domains` with `applinks:metrolist.cc`. It declares no app groups, push-notification entitlement or iCloud container. The [Xcode project](../../iosApp/iosApp.xcodeproj/project.pbxproj) defines one application target and no app-extension target. There are no Metrolist widgets or share extensions to remove to save App IDs in this build.

The [Info.plist](../../iosApp/Configuration/Info.plist) declares background audio and the `metrolist` and `metrolist-auth` URL schemes. These are app configuration entries, not app-group entitlements. You do not need to create an app group for this IPA.

If signing fails with an unsupported-entitlement or provisioning-profile error, record the exact entitlement named by the tool. The unsigned build does not provide a provisioned developer identity. A personal signing profile might not retain associated domains. If the tool strips that capability, do not assume `https://metrolist.cc` links will open the app. Do not add app groups or remove bundled frameworks to resolve a signing error. Tool-specific entitlement handling and universal-link behavior need verification on the signed device.

## Verify the installation

Open Metrolist, check its version in settings and play a song. Lock the device and confirm background audio and system playback controls. If you use an account, complete sign-in, quit and reopen the app, then confirm that the account remains available. For free signing, check the remaining days in your sideloading tool and perform a manual refresh once before relying on background refresh.

## Update and uninstall

Export a [backup](README.md#before-updating-or-uninstalling). Import the newer verified IPA through the same tool, account and bundle ID, replacing the existing app. Refreshing renews signing; it does not itself download a newer Metrolist IPA.

For AltStore, SideStore or Sideloadly installations, use iOS Remove App, then Delete App to uninstall. Stop any automatic refresh enrollment in the tool as well. Deleting the app removes its local data. For TrollStore, uninstall Metrolist from TrollStore's Apps tab, as required by its upstream instructions.

## Common problems

| Problem | What to check |
| --- | --- |
| Untrusted Developer | Trust the account used to sign in Settings, General, VPN & Device Management. Complete any restart it requests. |
| Developer Mode Required | Enable Developer Mode under Privacy & Security and confirm after restarting. |
| App expired or no longer available | Refresh or reinstall over the existing app with the same account and bundle ID. If AltStore or SideStore also expired, reinstall that tool from the computer first. Preserve Metrolist's data instead of deleting it as a first step. |
| Expired or revoked signing certificate | Sign in again with the original signing account, let the tool create or renew its certificate, then refresh the affected apps. Renewing a certificate can require refreshing other apps signed with that account. |
| Maximum active apps or App IDs reached | Check the three-app limit separately from the ten-ID weekly limit. Wait for registered IDs to expire; repeatedly retrying installation does not release them. |
| Cannot find AltServer | Start it on the paired computer and use the same Wi-Fi network, or connect by USB. Check its private-network firewall permission. |
| SideStore reports AFC, VPN or pairing errors | Check Wi-Fi and LocalDevVPN, restart them and follow the pairing-file recovery in SideStore's guide. |
| Signing identity or provisioning error | Check the signing account, certificate status, device date and time, and the entitlement named in the error. Save the tool's log before retrying. |
| TrollStore cannot install on this OS | Compare the exact version with the support list above. iOS 17.0.1 is not iOS 17.0. |

These signing problems come from the linked tool documentation. They are not confirmed defects in Metrolist. If signing succeeds but Metrolist itself fails to start, report the IPA version, OS version, device and sideloading tool through the [project issue tracker](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues).
