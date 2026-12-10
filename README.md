# Deleted Msg Saver

Saves WhatsApp messages from notifications so you can still read them after the sender deletes them (Android only, text only).

## Get the APK

**Option A: Android Studio**
Open this folder, wait for Gradle sync, then Build > Build APK(s). The file ends up in `app/build/outputs/apk/debug/app-debug.apk`.

**Option B: GitHub (no install needed)**
1. Create a new empty repository on github.com.
2. Upload the contents of this folder (keep the `.github` folder).
3. Open the Actions tab, pick "Build APK", then Run workflow (it also runs on every push).
4. When it finishes, open the run and download `DeletedMsgSaver-debug-apk` from Artifacts. Unzip it to get `app-debug.apk`.

## Install on the phone
Copy the APK to the phone, open it, and allow "Install unknown apps" for your file manager or browser when asked. Then open the app, grant notification access, and follow the Samsung setup steps inside it.
