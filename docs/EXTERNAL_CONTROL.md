# External Control

How other apps, automation tools and ADB scripts control Essentials, and how to expose a new feature to them.

User-facing setup (Tasker, MacroDroid, ADB examples) lives in the wiki: [External Control & Integrations](https://github.com/sameerasw/essentials/wiki/External-Control-and-Integrations).

For system architecture context, refer to [ARCHITECTURE.md](ARCHITECTURE.md) and [SERVICES_AND_PERMISSIONS.md](SERVICES_AND_PERMISSIONS.md).

---

## Entry points

All entry points funnel into `ExternalRouter`, which picks a handler by the first segment of the path.

```
ExternalActionReceiver ──────┐  (sender holds the EXTERNAL_CONTROL permission)
ExternalTokenActionReceiver ─┤  (sender passes the user's token)
ExternalControlProvider ─────┤  (sender holds the EXTERNAL_CONTROL permission)
                             ▼
                      ExternalRouter
                             │  path "modes/<id>" → handler "modes", remainingPath "<id>"
     ┌──────────┬────────────┼──────────────┬──────────┐
     ▼          ▼            ▼              ▼          ▼
 settings   caffeinate   location_alarm    tile      modes
```

| Entry point | Class | Authorisation |
|---|---|---|
| Permission receiver | `external.ExternalActionReceiver` | Sender holds `com.sameerasw.essentials.permission.EXTERNAL_CONTROL` (dangerous) |
| Token receiver | `external.ExternalTokenActionReceiver` | `token` extra matches `KEY_EXTERNAL_CONTROL_TOKEN`. 5 wrong tokens lock the receiver for 60 s. No token saved means every request is rejected |
| Content provider | `external.ExternalControlProvider`, authority `${applicationId}.external` | Same permission as the permission receiver |

The token is set by the user in **Settings → Permissions → External control token**. It is excluded from backups and config exports, and `settings/` refuses to read or write it.

### Broadcast extras

Both receivers require the action `com.sameerasw.essentials.action.EXTERNAL_CONTROL`. The token receiver has no intent filter, so senders must target it explicitly by component.

| Extra | Meaning |
|---|---|
| `path` | `<handler>/<remainingPath>`, e.g. `settings/island_enabled`, `modes/<mode id>` |
| `action` | `update` routes to `onUpdate` with `value`; anything else routes to `onAction` |
| `value` | New value for `update` |
| `token` | Token receiver only |

All other extras are passed to the handler untouched (e.g. `id` for `location_alarm`, `mode` for `modes`).

### Content provider

| Call | Routes to |
|---|---|
| `query(content://…external/<path>)` | `onQuery`, returns a cursor |
| `update(content://…external/<path>, values{value})` | `onUpdate`, returns 1 on success |
| `call("action", arg = <path>, extras{action, …})` | `onAction`, returns the handler's bundle |

---

## Handlers

| Path | Query | `update` value | Actions | Extras |
|---|---|---|---|---|
| `settings/<key>` | `key`, `value`, `type` | Typed by the stored value | `toggle` (Booleans only) | — |
| `caffeinate` | `active` | `true` / `false` | `toggle`, `on`/`start`, `off`/`stop` | — |
| `location_alarm` | `list` → `id`, `name`, `latitude`, `longitude`, `radius`, `isEnabled`, `isPaused`, `lastTravelled`, `isActive`, `iconResName` | — | `start`, `stop` | `id` for `start` |
| `tile/<name>` | All tile names | — | `toggle`, `trigger` | — |
| `modes/<id>` | `id`, `name`, `enabled`, `active` (all modes, or one when an id is given) | `true` / `false` | `toggle`, `on`/`activate`, `off`/`deactivate` | `mode` as an alternative to the id in the path |

### Notes per handler

- **settings**: only Booleans, numbers and the allow-listed `app_volume_levels` string are readable or writable. Tokens and other strings are blocked because they can hold credentials or action JSON. A key must already exist to be updated.
- **tile**: names are normalised from the tile service class (`FlashlightTileService` → `flashlight`). Query `tile` for the full list.
- **modes**: needs Android 15+. Disabled modes and unknown ids are ignored. Owned modes need notification policy access; modes linked to a system mode also need Shizuku. Users copy a mode's id from **Mode editor → Copy mode ID**. Actions return `value` with the resulting active state.

---

## Outbound: the External app action

`Action.ExternalApp` is the other direction: Essentials triggers another app. `CombinedActionExecutor.runExternalApp` runs it.

| Mode | Stored | At run time |
|---|---|---|
| `SHORTCUT` | `intentUri`, `label`, `packageName` | Parsed with `Intent.parseUri`, selector and URI grant flags removed, started as an activity |
| `BROADCAST` | `broadcastAction`, optional `packageName` | `sendBroadcast` with `FLAG_INCLUDE_STOPPED_PACKAGES` |

- Shortcuts are picked through `ACTION_CREATE_SHORTCUT`. Apps that only return a pin request are not supported.
- `toUri` keeps only string and primitive extras.
- `DIYShareManager.scrubExternalApp` drops shortcut targets, and broadcasts aimed at Essentials' own namespace, on both export and import. Keep it that way: the intent comes from another app and can hold personal data.

---

## Adding a handler

1. Create a class in `external/` implementing `ExternalHandler`, with a unique `path`.
2. Implement `onQuery`, `onUpdate` and `onAction`. Return `null` / `false` for anything unsupported or invalid, never throw.
3. Validate every input. Treat all extras as untrusted, and never expose credentials, tokens or raw JSON.
4. Register it in `ExternalRouter.init`.
5. Add it to the handler table above and to the wiki page.
