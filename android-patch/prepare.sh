#!/bin/bash
# Builds the Android project for Munfordville Sports (used by the Android workflows in codemagic.yaml).
set -e
npm install
npm install @capacitor/android@^8.6.2
npx cap add android
npx cap sync android

# Our own web-view screen instead of Capacitor's bridge (its scripts freeze the Wix page).
cp android-patch/MainActivity.java android/app/src/main/java/com/munfordvillesports/app/MainActivity.java

# Icons and splash: logo on white.
python3 -c "import PIL" 2>/dev/null || python3 -m pip install --quiet pillow 2>/dev/null || python3 -m pip install --quiet --user pillow 2>/dev/null || python3 -m pip install --quiet --break-system-packages pillow
python3 android-patch/icons.py

# Version number goes up with every Codemagic build (Google Play needs a higher number each upload).
G=android/app/build.gradle
sed -i.bak -E "s/versionCode [0-9]+/versionCode ${BUILD_NUMBER:-1}/" $G
cat >> $G << 'GRADLE'

dependencies {
    implementation "androidx.webkit:webkit:1.12.1"
}

android {
    signingConfigs {
        release {
            if (System.getenv("CM_KEYSTORE_PATH")) {
                storeFile file(System.getenv("CM_KEYSTORE_PATH"))
                storePassword System.getenv("CM_KEYSTORE_PASSWORD")
                keyAlias System.getenv("CM_KEY_ALIAS")
                keyPassword System.getenv("CM_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            if (System.getenv("CM_KEYSTORE_PATH")) {
                signingConfig signingConfigs.release
            }
        }
    }
}
GRADLE
grep -E "versionCode|versionName|applicationId" $G
