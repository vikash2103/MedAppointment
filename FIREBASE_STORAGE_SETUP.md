# Firebase Storage Setup Guide for Profile Photo Uploads

## Problem
If you see the error message "Photo upload skipped. Saving profile without photo" when trying to upload a profile photo, you need to configure Firebase Storage.

## Step-by-Step Setup

### 1. Enable Firebase Storage
1. Go to [Firebase Console](https://console.firebase.google.com)
2. Select your project: `madatabase-b45b4`
3. In the left sidebar, click on **Storage**
4. Click **Get Started** (if you haven't enabled it yet)
5. Choose **Start in test mode** (for development) or **Start in production mode** (for production)

### 2. Configure Storage Security Rules
1. In Firebase Console, go to **Storage** → **Rules** tab
2. Replace the rules with the following to allow authenticated users to upload their own photos:

```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    // Allow users to upload their own profile photos
    match /profile_photos/{userId}.jpg {
      // Only allow authenticated users
      allow read: if request.auth != null;
      // Only allow users to upload/update their own photo
      allow write: if request.auth != null && request.auth.uid == userId;
    }
    
    // Default: deny all other access
    match /{allPaths=**} {
      allow read, write: if false;
    }
  }
}
```

3. Click **Publish** to save the rules

### 3. Verify Storage Bucket
1. In Firebase Console, go to **Project Settings** (gear icon)
2. Scroll to **Your apps** section
3. Check that **Storage bucket** is listed: `madatabase-b45b4.firebasestorage.app`
4. If it's not listed, Storage might not be enabled - go back to step 1

### 4. Test the Upload
1. Run your app
2. Go to Edit Profile
3. Click "Change Photo"
4. Select an image
5. Click "Save"
6. The photo should now upload successfully!

## Troubleshooting

### Error: "Storage permission denied"
- **Solution**: Check your Storage Rules in Firebase Console. Make sure the rules allow authenticated users to write to `profile_photos/{userId}.jpg`

### Error: "Storage bucket not found"
- **Solution**: Make sure Firebase Storage is enabled in your Firebase project

### Error: "Network error"
- **Solution**: Check your internet connection and make sure the app has INTERNET permission (already in AndroidManifest.xml)

### Photo uploads but doesn't display
- **Solution**: Check that the `photoUrl` is being saved correctly in Firestore. The URL should start with `https://firebasestorage.googleapis.com/...`

## Current Storage Path
- **Path**: `profile_photos/{userId}.jpg`
- **Example**: `profile_photos/abc123xyz.jpg`
- **Access**: Only the authenticated user can upload/update their own photo

## Notes
- Photos are stored as JPG format
- Each user can only upload one profile photo (it gets overwritten if they upload a new one)
- Photos are publicly readable but only the owner can write
- Make sure you have the `firebase-storage` dependency in your `build.gradle.kts` (already added ✅)

