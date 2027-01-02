#!/usr/bin/env bash
# APK'nın izinleri yalnız bu listeden olabilir (K100). Girdi: "aapt2 dump permissions" çıktısı.
set -euo pipefail
IZINLI='android\.permission\.(INTERNET|ACCESS_NETWORK_STATE|POST_NOTIFICATIONS|FOREGROUND_SERVICE|FOREGROUND_SERVICE_SPECIAL_USE|WAKE_LOCK|RECEIVE_BOOT_COMPLETED)|tr\.mehaz\.app\.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
grep -q "name='android.permission.INTERNET'" "$1"
FAZLA=$(sed -n "s/^uses-permission[^:]*: name='\([^']*\)'.*/\1/p" "$1" | grep -vxE "$IZINLI" || true)
if [ -n "$FAZLA" ]; then echo "::error::Beklenmeyen izin: $FAZLA"; exit 1; fi
echo "İzinler listede."
