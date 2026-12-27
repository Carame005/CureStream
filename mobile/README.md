# CureStream Android

Cliente Android nativo para el servidor Jellyfin de CureStream.

## Compilar

```powershell
.\gradlew.bat assembleDebug
```

El APK de depuración queda en `app/build/outputs/apk/debug/`.

La aplicación usa HTTP dentro de la LAN. El token se guarda en EncryptedSharedPreferences.
