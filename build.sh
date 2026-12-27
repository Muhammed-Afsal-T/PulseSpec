#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
SDK_DIR="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="${SDK_DIR}/build-tools/35.0.0"
PLATFORM_JAR="${SDK_DIR}/platforms/android-35/android.jar"

AAPT2="${BUILD_TOOLS}/aapt2"
D8="${BUILD_TOOLS}/d8"
ZIPALIGN="${BUILD_TOOLS}/zipalign"
APKSIGNER="${BUILD_TOOLS}/apksigner"

BUILD_DIR="${PROJECT_DIR}/build"
GEN_DIR="${BUILD_DIR}/gen"
OBJ_DIR="${BUILD_DIR}/obj"
DEX_DIR="${BUILD_DIR}/dex"
RES_ZIP="${BUILD_DIR}/res.zip"
UNSIGNED_APK="${BUILD_DIR}/PulseSpec-unsigned.apk"
ALIGNED_APK="${BUILD_DIR}/PulseSpec-aligned.apk"
FINAL_APK="${BUILD_DIR}/PulseSpec.apk"
KEYSTORE="${PROJECT_DIR}/pulsespec-debug.jks"

echo "==> Cleaning build directory..."
rm -rf "${BUILD_DIR}"
mkdir -p "${GEN_DIR}" "${OBJ_DIR}" "${DEX_DIR}"

echo "==> Compiling resources with aapt2..."
"${AAPT2}" compile --dir "${PROJECT_DIR}/res" -o "${RES_ZIP}"

echo "==> Linking resources & generating R.java..."
"${AAPT2}" link \
    -I "${PLATFORM_JAR}" \
    --manifest "${PROJECT_DIR}/AndroidManifest.xml" \
    --java "${GEN_DIR}" \
    --min-sdk-version 24 \
    --target-sdk-version 35 \
    -A "${PROJECT_DIR}/assets" \
    -0 ttf \
    -o "${UNSIGNED_APK}" \
    "${RES_ZIP}"

echo "==> Compiling Java sources..."
mapfile -t JAVA_FILES < <(find "${PROJECT_DIR}/src" "${GEN_DIR}" -name '*.java' | sort)
javac \
    -encoding UTF-8 \
    -source 1.8 \
    -target 1.8 \
    -Xlint:-options \
    -bootclasspath "${PLATFORM_JAR}" \
    -d "${OBJ_DIR}" \
    "${JAVA_FILES[@]}"

echo "==> Converting class files to DEX with d8..."
mapfile -t CLASS_FILES < <(find "${OBJ_DIR}" -name '*.class' | sort)
"${D8}" \
    --release \
    --min-api 24 \
    --lib "${PLATFORM_JAR}" \
    --output "${DEX_DIR}" \
    "${CLASS_FILES[@]}"

echo "==> Adding classes.dex to APK..."
(cd "${DEX_DIR}" && zip -q -u "${UNSIGNED_APK}" classes.dex)

echo "==> Aligning APK..."
"${ZIPALIGN}" -f -p 4 "${UNSIGNED_APK}" "${ALIGNED_APK}"

if [ ! -f "${KEYSTORE}" ]; then
    echo "==> Generating local signing keystore..."
    keytool -genkeypair \
        -v \
        -keystore "${KEYSTORE}" \
        -storetype PKCS12 \
        -alias pulsespec \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -storepass pulsespec123 \
        -keypass pulsespec123 \
        -dname "CN=PulseSpec, OU=Mobile, O=PulseSpec, L=Local, S=Local, C=IN" >/dev/null 2>&1
fi

echo "==> Signing APK (v1 + v2 + v3)..."
"${APKSIGNER}" sign \
    --ks "${KEYSTORE}" \
    --ks-key-alias pulsespec \
    --ks-pass pass:pulsespec123 \
    --key-pass pass:pulsespec123 \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out "${FINAL_APK}" \
    "${ALIGNED_APK}"

echo "==> Verifying APK signature..."
"${APKSIGNER}" verify --verbose "${FINAL_APK}" | head -n 12
echo "==> Done! APK size: $(du -h "${FINAL_APK}" | cut -f1)"
echo "==> Output: ${FINAL_APK}"
