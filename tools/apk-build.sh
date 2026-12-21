#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

set_env() {
  local key="$1" value="$2"
  export "${key}=${value}"
  if [ -n "${GITHUB_ENV:-}" ]; then
    printf '%s=%s\n' "$key" "$value" >> "$GITHUB_ENV"
  fi
}

step_sdk() {
  local image_sdk="${ANDROID_SDK_IMAGE:-/usr/local/lib/android/sdk}"
  local sdkmanager_bin
  sdkmanager_bin="$(find "${image_sdk}/cmdline-tools" -maxdepth 3 -type f -name sdkmanager 2>/dev/null | head -n 1 || true)"
  if [ -z "$sdkmanager_bin" ]; then
    sdkmanager_bin="$(command -v sdkmanager || true)"
  fi
  if [ -z "$sdkmanager_bin" ]; then
    echo "::error::No sdkmanager on the runner"
    return 1
  fi
  set_env SDKMANAGER "$sdkmanager_bin"
  set_env ANDROID_HOME "$image_sdk"
  set_env ANDROID_SDK_ROOT "$image_sdk"
  set_env ANDROID_SDK_DIR "$image_sdk"
  echo "Using runner SDK at ${image_sdk}"
}

step_sdk_components() {
  local sdk_dir="${ANDROID_SDK_DIR:-${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}}"
  local sdkmanager_bin="${SDKMANAGER:-sdkmanager}"
  if [ -z "$sdk_dir" ]; then
    echo "::error::ANDROID_SDK_DIR is not set"
    return 1
  fi

  local -a missing=()
  [ -d "${sdk_dir}/platforms/${SDK_PLATFORM}" ] || missing+=("platforms;${SDK_PLATFORM}")
  [ -d "${sdk_dir}/build-tools/${SDK_BUILD_TOOLS}" ] || missing+=("build-tools;${SDK_BUILD_TOOLS}")
  [ -d "${sdk_dir}/platform-tools" ] || missing+=("platform-tools")
  [ -d "${sdk_dir}/cmake/${SDK_CMAKE}" ] || missing+=("cmake;${SDK_CMAKE}")

  if [ "${#missing[@]}" -eq 0 ]; then
    echo "Runner SDK already provides ${SDK_PLATFORM}, build-tools ${SDK_BUILD_TOOLS}, platform-tools and cmake ${SDK_CMAKE}."
    return 0
  fi

  echo "Installing into ${sdk_dir}: ${missing[*]}"
  yes | "$sdkmanager_bin" --sdk_root="$sdk_dir" --licenses > /dev/null 2>&1 || true
  if ! yes | "$sdkmanager_bin" --sdk_root="$sdk_dir" --install "${missing[@]}"; then
    echo "::warning::sdkmanager exited non-zero - verifying the components directly"
  fi

  local component
  for component in "platforms/${SDK_PLATFORM}" "build-tools/${SDK_BUILD_TOOLS}" "platform-tools" "cmake/${SDK_CMAKE}"; do
    if [ ! -d "${sdk_dir}/${component}" ]; then
      echo "::error::sdkmanager did not create ${sdk_dir}/${component}"
      return 1
    fi
  done
  echo "SDK ready in ${sdk_dir}"
}

step_keystore() {
  if [ -z "${RELEASE_KEYSTORE_BASE64:-}" ]; then
    echo "::warning::RELEASE_KEYSTORE_BASE64 is not set - the release APK will be debug-signed."
    return 0
  fi
  mkdir -p keystore
  echo "$RELEASE_KEYSTORE_BASE64" | base64 -d > keystore/release.jks
  echo "storeFile=keystore/release.jks" > keystore.properties
  echo "storePassword=$RELEASE_STORE_PASSWORD" >> keystore.properties
  echo "keyAlias=$RELEASE_KEY_ALIAS" >> keystore.properties
  echo "keyPassword=$RELEASE_KEY_PASSWORD" >> keystore.properties
  test -s keystore/release.jks
  test -s keystore.properties
  echo "Release keystore recreated."
}

step_build() {
  chmod +x ./gradlew
  ./gradlew assembleRelease 2>&1 | tee "${BUILD_LOG:-build.log}"
}

tg_api() {
  local out="$1"; shift
  local attempt code=0
  for attempt in 1 2 3 4 5; do
    if curl -sS --fail-with-body --http1.1 --connect-timeout 30 -o "$out" "$@"; then
      return 0
    else
      code=$?
    fi
    case "$code" in
      6|7|18|28|35|52|55|56|92) ;;
      *) return "$code" ;;
    esac
    if [ "$attempt" -lt 5 ]; then
      echo "::warning::Telegram request failed (curl exit ${code}), retrying in $((attempt * 3))s (${attempt}/4)"
      sleep $((attempt * 3))
    fi
  done
  echo "::error::Telegram request failed 5 times (curl exit ${code})"
  return "$code"
}

step_telegram() {
  if [ -z "${TELEGRAM_BOT_TOKEN:-}" ] || [ -z "${TELEGRAM_CHAT_ID:-}" ]; then
    echo "::warning::TELEGRAM_BOT_TOKEN / TELEGRAM_CHAT_ID not set - skipping notification."
    return 0
  fi

  local repo="${GITHUB_REPOSITORY:-}"
  local sha="${GITHUB_SHA:-}"
  local api="https://api.telegram.org/bot${TELEGRAM_BOT_TOKEN}"
  local commit_message apk tag archive bytes mb caption

  commit_message="$(
    git log -1 --pretty=%B 2>/dev/null \
      | tr -d '\r' \
      | awk 'NF { blank = 0; print; next } { if (!blank++) print }' \
      | sed -e '/./,$!d' \
      | head -c 400 \
      | iconv -f utf-8 -t utf-8 -c || true
  )"
  if [ -z "$commit_message" ]; then
    commit_message="${repo##*/} · ${GITHUB_REF_NAME:-}@${sha:0:7}"
  fi

  apk="$(find app/build/outputs/apk/release -maxdepth 1 -name '*.apk' 2>/dev/null | head -n 1 || true)"
  tag="r${GITHUB_RUN_NUMBER:-0}"
  if [ "${GITHUB_RUN_ATTEMPT:-1}" != "1" ]; then
    tag="${tag}-${GITHUB_RUN_ATTEMPT}"
  fi

  if [ -z "$apk" ] || [ ! -s "$apk" ]; then
    tg_api /tmp/telegram-response.json -F "chat_id=${TELEGRAM_CHAT_ID}" -F "text=${commit_message}" "$api/sendMessage"
    cat /tmp/telegram-response.json
    return 0
  fi

  archive="nt-music-${tag}.zip"
  python3 - "$archive" "$apk" <<'PY'
import sys
from zipfile import ZIP_DEFLATED, ZipFile

output, source = sys.argv[1:3]
with ZipFile(output, 'w', compression=ZIP_DEFLATED) as archive:
    archive.write(source, "nt-music-release.apk")
PY

  bytes="$(stat -c '%s' "$archive")"
  mb="$(awk -v b="$bytes" 'BEGIN { printf "%.1f", b / 1048576 }')"
  if [ "$bytes" -gt $((50 * 1024 * 1024)) ]; then
    echo "::error::${archive} is ${mb} MB (over Telegram's 50 MB upload limit)"
    return 1
  fi

  caption="$commit_message"
  if ! tg_api /tmp/telegram-response.json \
        -F "chat_id=${TELEGRAM_CHAT_ID}" \
        -F "document=@${archive};filename=${archive}" \
        -F "caption=${caption}" \
        "$api/sendDocument"; then
    echo "::error::Telegram did not accept ${archive}"
    sed "s|${TELEGRAM_BOT_TOKEN}|***|g" /tmp/telegram-response.json 2>/dev/null || true
    return 1
  fi

  if ! python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); sys.exit(0 if d.get("ok") else 1)' /tmp/telegram-response.json; then
    echo "::error::Telegram rejected the APK archive"
    sed "s|${TELEGRAM_BOT_TOKEN}|***|g" /tmp/telegram-response.json
    return 1
  fi

  echo "Sent release APK in ${archive} (${mb} MB) to Telegram."
}

step_telegram_log() {
  if [ -z "${TELEGRAM_BOT_TOKEN:-}" ] || [ -z "${TELEGRAM_CHAT_ID:-}" ]; then
    echo "::warning::TELEGRAM_BOT_TOKEN / TELEGRAM_CHAT_ID not set - skipping notification."
    return 0
  fi

  local repo="${GITHUB_REPOSITORY:-}"
  local sha="${GITHUB_SHA:-}"
  local api="https://api.telegram.org/bot${TELEGRAM_BOT_TOKEN}"
  local run_url="${GITHUB_SERVER_URL:-https://github.com}/${repo}/actions/runs/${GITHUB_RUN_ID:-}"
  local title="${repo##*/} · ${GITHUB_REF_NAME:-}@${sha:0:7}"
  local header summary caption build_log="${BUILD_LOG:-build.log}"

  header="$(printf '❌ %s\n%s' "$title" "$run_url")"

  send_text() {
    if ! tg_api /tmp/telegram-text-response.json \
          -F "chat_id=${TELEGRAM_CHAT_ID}" \
          -F "text=$1" \
          "$api/sendMessage"; then
      echo "::warning::Telegram rejected the text message"
      sed "s|${TELEGRAM_BOT_TOKEN}|***|g" /tmp/telegram-text-response.json 2>/dev/null || true
    fi
  }

  if [ ! -s "$build_log" ]; then
    send_text "$(printf '%s\n\n%s' "$header" 'The build failed before Gradle wrote its log - open the run to see which step broke.')"
    return 0
  fi

  tail -c 400000 "$build_log" > telegram-build.log

  summary="$(
    sed -e $'s/\x1b\\[[0-9;]*[A-Za-z]//g' "$build_log" \
      | grep -aE 'e: (file:|/)|error:|FAILURE:|What went wrong|Caused by:|> Task .* FAILED|Unresolved reference|Compilation error|^\* ' \
      | awk '!seen[$0]++' \
      | tail -n 25 | cut -c1-200 || true
  )"
  if [ -z "$summary" ]; then
    summary="$(tail -n 20 "$build_log")"
  fi

  caption="$(printf '%s\n\n%s' "$header" "$summary" | iconv -f utf-8 -t utf-8 -c | head -c 900)"

  if ! tg_api /tmp/telegram-log-response.json \
        -F "chat_id=${TELEGRAM_CHAT_ID}" \
        -F "document=@telegram-build.log;filename=build.log" \
        -F "caption=${caption}" \
        "$api/sendDocument"; then
    echo "::warning::Could not send the build log, falling back to a text message"
    send_text "$(printf '%s\n\n%s' "$header" 'The build failed; the log could not be uploaded.')"
  fi

  echo "Sent build log to Telegram."
}

usage() {
  cat >&2 <<'EOF'
usage: bash tools/apk-build.sh <flag> [<flag> ...]
flags: sdk, sdk-components, keystore, build, telegram, telegram-log
EOF
}

main() {
  if [ "$#" -eq 0 ]; then
    usage
    exit 2
  fi
  local arg flag
  for arg in "$@"; do
    flag="$arg"
    while [[ "$flag" == -* ]]; do flag="${flag#-}"; done
    flag="${flag//_/-}"
    case "$flag" in
      sdk) step_sdk ;;
      sdk-components) step_sdk_components ;;
      keystore) step_keystore ;;
      build) step_build ;;
      telegram) step_telegram ;;
      telegram-log) step_telegram_log ;;
      help|h) usage ;;
      *)
        echo "::error::unknown flag: ${arg}" >&2
        usage
        exit 2
        ;;
    esac
  done
}

main "$@"
