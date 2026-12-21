# Link shortener apps

Essentials hands a link to a shortener app and that app takes over. There is no SDK and no response: Essentials sends one intent and opens the app, the same way it opens MeDrop.

---

## Contract

| | |
|---|---|
| Action | `com.sameerasw.essentials.action.SHORTEN_LINK` |
| Target | Explicit package, so only the chosen app receives it |
| Extra | `Intent.EXTRA_TEXT`: the link, `http` or `https` |
| Flags | `FLAG_ACTIVITY_NEW_TASK` |

Declare an exported activity that handles the action:

```xml
<activity android:name=".ShortenActivity" android:exported="true">
    <intent-filter>
        <action android:name="com.sameerasw.essentials.action.SHORTEN_LINK" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
</activity>
```

Essentials detects the app with a package visibility entry and shows it in the link sheet and in settings only while it is installed.

## For the app developer

- Treat the extra as untrusted input. Any app can send this intent. Pre-fill the field with the link and let the user confirm, do not shorten silently.
- Accept only `http` and `https` and cap the length.
- Nothing is returned to Essentials. Copy or share the result from your own UI.

## Host behaviour

- Tracking parameters are stripped before sending when the user has that setting on.
- The intent is sent only after a tap by the user.
- The app is listed from the curated catalog or any installed app that declares the action. See the catalog notes in the plan for signature checks.
