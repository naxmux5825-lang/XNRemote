# Firebase Cloud Messaging status

Added Firebase config for Android package `com.xnremote.app`, Google Services Gradle
plugin, Firebase BoM and Firebase Messaging.

The messaging service accepts only data messages with
`type=reconnect_request` and a non-empty `request_id`, then displays a visible
notification opening PairingActivity. It never approves or starts a remote session.

Limitations:
- FCM token is stored locally as pending and is not sent to a server.
- Authenticated device identities, trusted-device storage, token registration,
  server-side request validation and approval UI are not implemented.
- No remote-control commands are accepted through push notifications.
- Notification permission and Android background restrictions still apply.
- FCM requires Google Play services.
- Do not add service-account credentials or private keys to the Android app.
