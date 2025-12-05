# Firebase Storage Quick Setup for Photo Uploads

## Step 1: Enable Firebase Storage
1. Go to [Firebase Console](https://console.firebase.google.com)
2. Select project: `madatabase-b45b4`
3. Click **Storage** in left menu
4. Click **Get Started**
5. Choose **Start in test mode** (for development)
6. Click **Next** → **Done**

## Step 2: Set Security Rules
1. In Storage, go to **Rules** tab
2. Replace the rules with this:

```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /profile_photos/{userId}.jpg {
      allow read: if request.auth != null;
      allow write: if request.auth != null && request.auth.uid == userId;
    }
  }
}
```

3. Click **Publish**

## Step 3: Test
1. Run your app
2. Go to Edit Profile
3. Click "Change Photo"
4. Select image and Save
5. Photo should upload successfully!

## That's it! ✅

**Note:** Make sure Firebase Storage is enabled in your project. The storage bucket should be: `madatabase-b45b4.firebasestorage.app`

