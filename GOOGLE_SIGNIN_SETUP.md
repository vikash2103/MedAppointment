# Google Sign-In Setup Instructions

To enable Google Sign-In in your app, follow these steps:

1. **Enable Google Sign-In in Firebase Console:**
   - Go to [Firebase Console](https://console.firebase.google.com)
   - Select your project: `madatabase-b45b4`
   - Go to **Authentication** → **Sign-in method**
   - Click on **Google** provider
   - Enable it and save

2. **Get Web Client ID:**
   - In Firebase Console, go to **Project Settings** (gear icon)
   - Scroll to **Your apps** section
   - Click on **Web app** (or create one if it doesn't exist)
   - Copy the **Web client ID** (looks like: `298565673783-xxxxxxxxxxxxx.apps.googleusercontent.com`)

3. **Add Client ID to strings.xml:**
   - Open `app/src/main/res/values/strings.xml`
   - Find: `<string name="default_web_client_id">YOUR_WEB_CLIENT_ID_HERE</string>`
   - Replace `YOUR_WEB_CLIENT_ID_HERE` with your actual Web Client ID
   - Example: `<string name="default_web_client_id">298565673783-xxxxxxxxxxxxx.apps.googleusercontent.com</string>`

4. **Add SHA-1 Fingerprint (Important!):**
   - Get your app's SHA-1 fingerprint:
     ```bash
     # On Windows (PowerShell):
     keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
     ```
   - Copy the SHA-1 value
   - In Firebase Console → **Project Settings** → **Your apps** → **Android app**
   - Add the SHA-1 fingerprint
   - Download the updated `google-services.json` and replace the existing one

5. **Rebuild the app**

After these steps, Google Sign-In should work properly!

