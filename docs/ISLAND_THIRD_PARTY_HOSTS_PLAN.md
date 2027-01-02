# Plan: opt-in third-party Island hosts

Status: planned, not started. Request: [issue 2284](https://github.com/sameerasw/essentials/issues/2284).

## Goal

Let an extension (provider) developer choose to trust an Island host other than Essentials and Island, without forking the SDK.

Today the SDK only serves the packages in `IslandSchema.ALLOWED_HOSTS`, so a third-party host such as Nesland is refused.

## Decisions

- Each extension developer opts in. Nothing changes for extensions that do nothing.
- Essentials and Island stay the default trusted hosts.
- No shared pairing flow or consent screen in the SDK.
- No AIDL or schema version change, and no change to the Essentials app.
- Essentials does not review, endorse or support third-party hosts.

A pairing sheet shown by the host cannot protect an extension from that host, and `onHostGrantRequested` accepts by default. The trust decision therefore belongs to the extension, and it should check the signing certificate as well as the package name.

## For the maintainer

### 1. SDK

In `island-sdk/src/main/java/com/sameerasw/island/sdk/IslandProviderService.kt`:

Add an overridable check:

```kotlin
protected open fun isHostTrusted(packageName: String, fingerprint: String): Boolean =
    packageName in IslandSchema.ALLOWED_HOSTS
```

Use it in both places that read `ALLOWED_HOSTS`:

- `callerHost()`, used by `grantHost()` and `revokeHost()`
- `authorizedHost()`, used by every other call

`fingerprint` comes from `IslandIdentity.fingerprint`: the lowercase hex SHA-256 of each signing certificate, joined with commas. A package with no readable fingerprint is not trusted.

In `authorizedHost()`, check the stored grant first, then trust. This way removing a host from an override also cuts off a host that was granted earlier.

### 2. Docs

In `docs/ISLAND_PROVIDERS.md`, under the security model:

- Update the pairing step to mention `isHostTrusted`.
- Add the example from the next section.
- Say that trusting another host gives it the extension's content and lets it trigger the extension's actions.

### 3. Check

- `./gradlew :island-sdk:assembleDebug assembleDebug testDebugUnitTest`
- With no override, Essentials and Island still pair, show content and run actions.
- With no override, another host is refused.
- With an override and the right certificate, that host pairs and works.
- With a wrong certificate, it is refused.
- After removing the override, a previously granted host is refused.
- Turning a host off still revokes it.

## For extension developers

Only if you want your extension to work with another host.

1. Update to an SDK version that has `isHostTrusted`.
2. Ask the host developer for their package name and release certificate SHA-256, and confirm them yourself.
3. Override the check:

```kotlin
override fun isHostTrusted(packageName: String, fingerprint: String): Boolean =
    super.isHostTrusted(packageName, fingerprint) ||
        (packageName == "com.example.host" && fingerprint == "<sha256 in lowercase hex, no colons>")
```

4. Release an update.

If your app lists approved hosts, check that the new one appears and can be turned off.

## For host developers

Your host will only work with extensions that choose to trust it.

- Build against the same `island-sdk` interfaces.
- Find providers through the `com.sameerasw.island.PROVIDER` service action, and declare the matching `<queries>` entry.
- Ask the user before binding a provider, and pin the provider's signing certificate.
- Call `grantHost()` once the user allows it, then `attach`. Call `revokeHost()` when the user turns it off.
- Send extension developers your package name and release certificate SHA-256. Changing your signing key breaks their trust until they update.

## Open questions

- Has the Nesland developer already implemented the host side?
- Should Overcast and AirSync trust any third-party host?
