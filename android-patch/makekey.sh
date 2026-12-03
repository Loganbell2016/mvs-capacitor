#!/bin/bash
# One time only: makes the Google Play upload key. The password comes from the KEY_PASSWORD
# secret that Logan saves in Codemagic (group "android_key"); it is never written in this repo.
set -e
mkdir -p out
if [ -z "$KEY_PASSWORD" ]; then echo "KEY_PASSWORD is not set (Codemagic env group android_key)"; exit 1; fi
keytool -genkeypair -v -keystore out/munfordville-upload.jks -storetype JKS \
  -alias upload -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$KEY_PASSWORD" -keypass "$KEY_PASSWORD" \
  -dname "CN=Munfordville Sports, O=City of Munfordville Parks and Recreation, L=Munfordville, ST=KY, C=US"
keytool -list -keystore out/munfordville-upload.jks -storepass "$KEY_PASSWORD" | grep -E "Alias|upload|SHA"
