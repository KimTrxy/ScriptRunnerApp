package com.example.scriptrunner

import android.content.Context
import java.io.File

object BuiltinScriptsRepository {

    const val SAPU_JAGAT_SH = """#!/system/bin/sh
# ==========================================================
# SAPU JAGAT v8.2 - GENTI HP + IDENTITY & APP VAULT
# ==========================================================

R='\033[0;31m'; G='\033[0;32m'; Y='\033[0;33m'
W='\033[0;37m'; C='\033[0;36m'; NC='\033[0m'

WORK_DIR="/data/adb/sapu_jagat"
DEVICES_FILE="${'$'}WORK_DIR/devices.txt"
TARGETS_FILE="${'$'}WORK_DIR/targets.txt"
VAULT_DIR="${'$'}WORK_DIR/vaults"
QUEUE_FILE="${'$'}WORK_DIR/restore_queue.conf"
MOD_DIR="/data/adb/modules/sapu_jagat_spoofer"
LOG_FILE="${'$'}WORK_DIR/genti_hp.log"

mkdir -p "${'$'}WORK_DIR" "${'$'}VAULT_DIR" "${'$'}WORK_DIR/backup"

log_ok()   { echo "[${'$'}(date '+%Y%m%d %H:%M:%S')] [OK]   ${'$'}1" >> "${'$'}LOG_FILE"; }
log_fail() { echo "[${'$'}(date '+%Y%m%d %H:%M:%S')] [FAIL] ${'$'}1" >> "${'$'}LOG_FILE"; }
log_info() { echo "[${'$'}(date '+%Y%m%d %H:%M:%S')] [INFO] ${'$'}1" >> "${'$'}LOG_FILE"; }
log_sep()  { echo "========================================" >> "${'$'}LOG_FILE"; }

detect_rp() {
    if [ -f "/data/adb/ap/bin/resetprop" ]; then
        RP_BIN="/data/adb/ap/bin/resetprop"
    elif [ -f "/data/adb/ksu/bin/resetprop" ]; then
        RP_BIN="/data/adb/ksu/bin/resetprop"
    else
        RP_BIN="resetprop"
    fi
}

generate_mac() {
    BYTE1=${'$'}(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE2=${'$'}(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE3=${'$'}(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE4=${'$'}(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE5=${'$'}(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE6=${'$'}(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    DEC=${'$'}(printf '%d' "0x${'$'}{BYTE1}" 2>/dev/null || echo "2")
    DEC=${'$'}(( (DEC & 254) | 2 ))
    BYTE1=${'$'}(printf '%02x' ${'$'}DEC)
    echo "${'$'}{BYTE1}:${'$'}{BYTE2}:${'$'}{BYTE3}:${'$'}{BYTE4}:${'$'}{BYTE5}:${'$'}{BYTE6}"
}

build_spoofer_module() {
    local MODE_LABEL="${'$'}1"
    detect_rp

    [ -z "${'$'}NEW_BOARD" ] && NEW_BOARD="${'$'}NEW_DEV"
    BRAND_LOWER=${'$'}(echo "${'$'}NEW_BRD" | tr 'A-Z' 'a-z')

    rm -rf "${'$'}MOD_DIR"
    mkdir -p "${'$'}MOD_DIR"

    cat > "${'$'}MOD_DIR/module.prop" << EOF
id=sapu_jagat_spoofer
name=Sapu Jagat Spoofer
version=v8.2
versionCode=82
author=achaa_ohmygod
description=[${'$'}MODE_LABEL] ${'$'}NEW_MOD (${'$'}NEW_BRD) | SDK ${'$'}NEW_SDK | SPL ${'$'}NEW_SPL
EOF

    SYS_PROP="${'$'}MOD_DIR/system.prop"
    {
        echo "# === Injeksi Identitas (${'$'}MODE_LABEL) ==="

        for P in "" "system." "vendor." "product." "odm." "system_ext." "vendor_dlkm."; do
            echo "ro.product.${'$'}{P}model=${'$'}NEW_MOD"
            echo "ro.product.${'$'}{P}brand=${'$'}NEW_BRD"
            echo "ro.product.${'$'}{P}manufacturer=${'$'}NEW_BRD"
            echo "ro.product.${'$'}{P}name=${'$'}NEW_DEV"
            echo "ro.product.${'$'}{P}device=${'$'}NEW_DEV"
            echo "ro.${'$'}{P}product.model=${'$'}NEW_MOD"
            echo "ro.${'$'}{P}product.brand=${'$'}NEW_BRD"
            echo "ro.${'$'}{P}product.manufacturer=${'$'}NEW_BRD"
            echo "ro.${'$'}{P}product.name=${'$'}NEW_DEV"
            echo "ro.${'$'}{P}product.device=${'$'}NEW_DEV"
            echo "ro.${'$'}{P}build.fingerprint=${'$'}NEW_FGR"
        done

        echo "ro.system.product.model=${'$'}NEW_MOD"
        echo "ro.system.product.brand=${'$'}NEW_BRD"
        echo "ro.system_ext.product.model=${'$'}NEW_MOD"
        echo "ro.system_ext.product.brand=${'$'}NEW_BRD"

        echo "ro.build.id=${'$'}NEW_BID"
        echo "ro.build.display.id=${'$'}NEW_BID"
        echo "ro.build.fingerprint=${'$'}NEW_FGR"
        echo "ro.bootimage.build.fingerprint=${'$'}NEW_FGR"
        echo "ro.odm.build.fingerprint=${'$'}NEW_FGR"
        echo "ro.system.build.fingerprint=${'$'}NEW_FGR"
        echo "ro.vendor.build.fingerprint=${'$'}NEW_FGR"
        echo "ro.product.build.fingerprint=${'$'}NEW_FGR"

        echo "ro.build.version.security_patch=${'$'}NEW_SPL"
        echo "ro.vendor.build.security_patch=${'$'}NEW_SPL"
        echo "ro.odm.build.security_patch=${'$'}NEW_SPL"
        echo "ro.system.build.security_patch=${'$'}NEW_SPL"

        echo "ro.build.version.release=${'$'}NEW_ANDROID_REL"
        echo "ro.build.version.incremental=${'$'}NEW_BID"
        echo "ro.build.version.real_security_patch=${'$'}NEW_SPL"
        echo "ro.build.datetime=${'$'}NEW_UTC"
        echo "ro.build.flavor=${'$'}NEW_DEV-user"
        echo "ro.build.description=${'$'}NEW_DEV-user ${'$'}NEW_ANDROID_REL ${'$'}NEW_BID ${'$'}NEW_BID release-keys"
        echo "ro.build.product=${'$'}NEW_DEV"
        echo "ro.bootimage.build.date.utc=${'$'}NEW_UTC"
        echo "ro.product.board=${'$'}NEW_BOARD"
        for PART in product vendor system system_ext odm; do
            echo "ro.${'$'}{PART}.build.id=${'$'}NEW_BID"
            echo "ro.${'$'}{PART}.build.type=user"
            echo "ro.${'$'}{PART}.build.tags=release-keys"
            echo "ro.${'$'}{PART}.build.date.utc=${'$'}NEW_UTC"
            echo "ro.${'$'}{PART}.build.version.incremental=${'$'}NEW_BID"
            echo "ro.${'$'}{PART}.build.version.release=${'$'}NEW_ANDROID_REL"
            echo "ro.${'$'}{PART}.build.version.release_or_codename=${'$'}NEW_ANDROID_REL"
        done
        echo "ro.runtime.firstboot=${'$'}NEW_UTC"
        echo "net.bt.name=${'$'}NEW_MOD"
        echo "vendor.boot.vbmeta.device_state=locked"
        echo "ro.serialno=${'$'}NEW_SERIAL"
        echo "ro.boot.serialno=${'$'}NEW_SERIAL"
        echo "ro.com.google.clientidbase=android-${'$'}BRAND_LOWER"
        echo "persist.vendor.camera.exif.model=${'$'}NEW_MOD"
        echo "persist.vendor.camera.exif.make=${'$'}NEW_BRD"
        echo "persist.vendor.camera.sensor.deviceName=s5khm2_ofilm_i"
    } > "${'$'}SYS_PROP"
    chmod 0644 "${'$'}SYS_PROP"
    log_ok "system.prop ditulis (${'$'}MODE_LABEL)"

    for part in system vendor product odm system_ext; do
        if [ -f "/${'$'}part/build.prop" ]; then
            mkdir -p "${'$'}MOD_DIR/${'$'}part"
            cp "/${'$'}part/build.prop" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.product.model=.*|ro.product.model=${'$'}NEW_MOD|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.product.brand=.*|ro.product.brand=${'$'}NEW_BRD|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.product.manufacturer=.*|ro.product.manufacturer=${'$'}NEW_BRD|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.product.name=.*|ro.product.name=${'$'}NEW_DEV|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.product.device=.*|ro.product.device=${'$'}NEW_DEV|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.build.fingerprint=.*|ro.build.fingerprint=${'$'}NEW_FGR|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.build.id=.*|ro.build.id=${'$'}NEW_BID|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.build.version.security_patch=.*|ro.build.version.security_patch=${'$'}NEW_SPL|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.build.version.release=.*|ro.build.version.release=${'$'}NEW_ANDROID_REL|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.build.tags=.*|ro.build.tags=release-keys|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            sed -i "s|^ro.build.type=.*|ro.build.type=user|g" "${'$'}MOD_DIR/${'$'}part/build.prop"
            chmod 0644 "${'$'}MOD_DIR/${'$'}part/build.prop"
            log_ok "bind mount build.prop: /${'$'}part"
        fi
    done

    for xml in /system/product/etc/sysconfig/*pixel*.xml \
               /system/product/etc/sysconfig/*nexus*.xml \
               /product/etc/sysconfig/*pixel*.xml \
               /product/etc/sysconfig/*nexus*.xml; do
        if [ -f "${'$'}xml" ]; then
            TARGET_XML="${'$'}MOD_DIR${'$'}xml"
            case "${'$'}xml" in
                /product/*|/system_ext/*|/vendor/*)
                    TARGET_XML="${'$'}MOD_DIR/system${'$'}xml"
                    ;;
            esac
            mkdir -p "${'$'}(dirname "${'$'}TARGET_XML")"
            cat > "${'$'}TARGET_XML" << 'XMLEOF'
<?xml version="1.0" encoding="utf-8"?>
<config>
</config>
XMLEOF
            chmod 0644 "${'$'}TARGET_XML"
            log_ok "whiteout xml: ${'$'}xml"
        fi
    done

    BOOT_SCRIPT="${'$'}MOD_DIR/post-fs-data.sh"
    {
        echo "#!/system/bin/sh"
        echo "RP=\"${'$'}RP_BIN\""
        echo ""
        echo "\${'$'}RP -n ro.build.date.utc \"${'$'}NEW_UTC\""
        echo "\${'$'}RP -n ro.build.host \"android-build\""
        echo "\${'$'}RP -n ro.build.user \"android-build\""
        echo "\${'$'}RP -n ro.build.type \"user\""
        echo "\${'$'}RP -n ro.build.tags \"release-keys\""
        echo "\${'$'}RP -n ro.build.id \"${'$'}NEW_BID\""
        echo "\${'$'}RP -n ro.build.display.id \"${'$'}NEW_BID\""
        echo "\${'$'}RP -n ro.build.fingerprint \"${'$'}NEW_FGR\""
        echo "\${'$'}RP -n ro.build.version.security_patch \"${'$'}NEW_SPL\""
        echo "\${'$'}RP -n ro.build.version.release \"${'$'}NEW_ANDROID_REL\""
        echo "\${'$'}RP -n ro.build.version.incremental \"${'$'}NEW_BID\""
        echo "\${'$'}RP -n ro.build.version.real_security_patch \"${'$'}NEW_SPL\""
        echo "\${'$'}RP -n ro.build.datetime \"${'$'}NEW_UTC\""
        echo "\${'$'}RP -n ro.build.flavor \"${'$'}NEW_DEV-user\""
        echo "\${'$'}RP -n ro.build.product \"${'$'}NEW_DEV\""
        echo "\${'$'}RP -n ro.build.description \"${'$'}NEW_DEV-user ${'$'}NEW_ANDROID_REL ${'$'}NEW_BID ${'$'}NEW_BID release-keys\""

        for PROP in \
            "ro.product.model" "ro.product.odm.model" "ro.product.product.model" \
            "ro.product.system.model" "ro.product.system_ext.model" \
            "ro.product.vendor.model" "ro.system.product.model" "ro.system_ext.product.model" \
            "ro.odm.product.model" "ro.vendor.product.model"; do
            echo "\${'$'}RP -n ${'$'}PROP \"${'$'}NEW_MOD\""
        done

        for PROP in \
            "ro.product.brand" "ro.product.system.brand" "ro.product.vendor.brand" \
            "ro.product.odm.brand" "ro.product.manufacturer" "ro.product.system.manufacturer" \
            "ro.product.vendor.manufacturer"; do
            echo "\${'$'}RP -n ${'$'}PROP \"${'$'}NEW_BRD\""
        done

        for PROP in \
            "ro.product.device" "ro.product.system.device" "ro.product.vendor.device" \
            "ro.product.name" "ro.product.system.name" "ro.product.vendor.name"; do
            echo "\${'$'}RP -n ${'$'}PROP \"${'$'}NEW_DEV\""
        done

        for PROP in \
            "ro.build.fingerprint" "ro.system.build.fingerprint" "ro.vendor.build.fingerprint" \
            "ro.product.build.fingerprint" "ro.odm.build.fingerprint" \
            "ro.system_ext.build.fingerprint" "ro.bootimage.build.fingerprint"; do
            echo "\${'$'}RP -n ${'$'}PROP \"${'$'}NEW_FGR\""
        done

        for PROP in \
            "ro.vendor.build.security_patch" "ro.odm.build.security_patch" \
            "ro.system.build.security_patch" "ro.product.build.security_patch"; do
            echo "\${'$'}RP -n ${'$'}PROP \"${'$'}NEW_SPL\""
        done

        echo "\${'$'}RP -n ro.serialno \"${'$'}NEW_SERIAL\""
        echo "\${'$'}RP -n ro.boot.serialno \"${'$'}NEW_SERIAL\""
        echo "\${'$'}RP -n ro.product.board \"${'$'}NEW_BOARD\""
        echo "\${'$'}RP -n ro.bootimage.build.date.utc \"${'$'}NEW_UTC\""
        echo "\${'$'}RP -n ro.runtime.firstboot \"${'$'}NEW_UTC\""
        echo "\${'$'}RP -n net.hostname \"${'$'}NEW_MOD\""
        echo "\${'$'}RP -n net.bt.name \"${'$'}NEW_MOD\""
        echo "\${'$'}RP -n ro.com.google.clientidbase \"android-${'$'}BRAND_LOWER\""
        echo "\${'$'}RP -n persist.vendor.camera.sensor.deviceName \"s5khm2_ofilm_i\""

        echo ""
        echo "i=0"
        echo "while [ \${'$'}i -lt 10 ]; do"
        echo "    \${'$'}RP -n ro.product.vendor_dlkm.model \"${'$'}NEW_MOD\""
        echo "    \${'$'}RP -n ro.product.vendor_dlkm.brand \"${'$'}NEW_BRD\""
        echo "    \${'$'}RP -n ro.product.vendor_dlkm.device \"${'$'}NEW_DEV\""
        echo "    sleep 1"
        echo "    i=\${'$'}((i+1))"
        echo "done"
        echo ""

        echo "\${'$'}RP -n ro.boot.verifiedbootstate \"green\""
        echo "\${'$'}RP -n ro.boot.flash.locked \"1\""
        echo "\${'$'}RP -n ro.boot.vbmeta.device_state \"locked\""
        echo "\${'$'}RP -n ro.secure \"1\""
        echo "\${'$'}RP -n ro.debuggable \"0\""
        echo "\${'$'}RP -n ro.kernel.qemu \"0\""
        echo "\${'$'}RP -n ro.boot.qemu \"0\""

        echo ""
        echo "\${'$'}RP --delete setupwizard.feature.show_pixel_tos 2>/dev/null"
        echo "for R_PROP in \${'$'}(getprop | grep -iE \"pixelexperience|lineage|crdroid|evolution|derpfest|havoc|corvus|nusantara|arrow|ancient|syberia|superior|cherish\" | cut -d'[' -f2 | cut -d']' -f1); do"
        echo "    \${'$'}RP --delete \"\${'$'}R_PROP\" 2>/dev/null"
        echo "done"

        echo ""
        echo "SSAID_FILE=\"/data/system/users/0/settings_ssaid.xml\""
        echo "if [ -f \"\${'$'}SSAID_FILE\" ]; then"
        echo "    cp \"\${'$'}SSAID_FILE\" \"/data/adb/sapu_jagat/backup/ssaid_\${'$'}(date +%Y%m%d_%H%M%S).xml\""
        if [ -n "${'$'}FIXED_USERKEY" ]; then
            echo "    TARGET_USERKEY=\"${'$'}FIXED_USERKEY\""
        else
            echo "    TARGET_USERKEY=\${'$'}(cat /proc/sys/kernel/random/uuid | tr -d '-' | tr 'a-f' 'A-F')\${'$'}(cat /proc/sys/kernel/random/uuid | tr -d '-' | tr 'a-f' 'A-F')"
            echo "    TARGET_USERKEY=\${'$'}(echo \"\${'$'}TARGET_USERKEY\" | cut -c1-64)"
        fi
        echo "    sed -i \"s|name=\\\"userkey\\\" value=\\\"[^\\\"]*\\\" package=\\\"android\\\" defaultValue=\\\"[^\\\"]*\\\"|name=\\\"userkey\\\" value=\\\"\${'$'}TARGET_USERKEY\\\" package=\\\"android\\\" defaultValue=\\\"\${'$'}TARGET_USERKEY\\\"|g\" \"\${'$'}SSAID_FILE\""
        echo "fi"
    } > "${'$'}BOOT_SCRIPT"
    chmod 755 "${'$'}BOOT_SCRIPT"
    log_ok "post-fs-data.sh ditulis"

    cat > "${'$'}MOD_DIR/service.sh" << SERVICEEOF
#!/system/bin/sh
RP="${'$'}RP_BIN"
LOG="/data/adb/sapu_jagat/genti_hp.log"
QUEUE_FILE="/data/adb/sapu_jagat/restore_queue.conf"

log_svc() { echo "[\${'$'}(date '+%Y%m%d %H:%M:%S')] [SVC]  \${'$'}1" >> "\${'$'}LOG"; }

until [ "\${'$'}(getprop sys.boot_completed)" -eq 1 ]; do sleep 1; done
until cmd package list packages >/dev/null 2>&1; do sleep 1; done
sleep 2

settings put global device_name "${'$'}NEW_MOD"
settings put secure bluetooth_name "${'$'}NEW_MOD"
settings put system bluetooth_name "${'$'}NEW_MOD"
settings put global development_settings_enabled 0
settings put global captive_portal_mode 0
settings put global private_dns_mode off
settings put global captive_portal_server "connectivitycheck.gstatic.com"
settings put global captive_portal_https_url "https://connectivitycheck.gstatic.com/generate_204"
log_svc "Settings identitas selesai"

\${'$'}RP -n persist.vendor.camera.exif.model "${'$'}NEW_MOD"
\${'$'}RP -n persist.vendor.camera.exif.make "${'$'}NEW_BRD"
\${'$'}RP -n persist.vendor.camera.sensor.deviceName "s5khm2_ofilm_i"
\${'$'}RP -n persist.sys.device_name "${'$'}NEW_MOD"
\${'$'}RP -n persist.sys.timezone "Asia/Jakarta"
log_svc "Persist props selesai"

GSF_DB="/data/data/com.google.android.gsf/databases/gservices.db"
if [ -f "\${'$'}GSF_DB" ]; then
    cp "\${'$'}GSF_DB" "/data/adb/sapu_jagat/backup/gservices_\${'$'}(date +%Y%m%d_%H%M%S).db"
    sqlite3 "\${'$'}GSF_DB" "UPDATE main SET value='${'$'}NEW_GSF_DEC' WHERE name='android_id';" 2>/dev/null
    log_svc "GSF ID -> ${'$'}NEW_GSF_DEC"
fi

SSAID_FILE="/data/system/users/0/settings_ssaid.xml"
TARGETS_FILE="/data/adb/sapu_jagat/targets.txt"

if [ -f "\${'$'}QUEUE_FILE" ]; then
    . "\${'$'}QUEUE_FILE"
    log_svc "Memulai Restore Queue untuk: \${'$'}RESTORE_PKG (\${'$'}RESTORE_VAULT)"

    if [ -f "\${'$'}RESTORE_VAULT/identity.env" ]; then
        . "\${'$'}RESTORE_VAULT/identity.env"

        INSTALLED_VER=\${'$'}(dumpsys package "\${'$'}RESTORE_PKG" 2>/dev/null | grep -m1 "versionCode=" | sed 's/.*versionCode=\([0-9]*\).*/\1/')
        if [ -z "\${'$'}INSTALLED_VER" ] || [ "\${'$'}INSTALLED_VER" != "\${'$'}BACKUP_VER_CODE" ]; then
            if ls "\${'$'}RESTORE_VAULT"/*.apk >/dev/null 2>&1; then
                log_svc "Menginstall APK dari backup (versi: \${'$'}BACKUP_VER_CODE)..."
                pm install-multiple -r -g "\${'$'}RESTORE_VAULT"/*.apk >/dev/null 2>&1 || pm install -r -g "\${'$'}RESTORE_VAULT/base.apk" >/dev/null 2>&1
                sleep 2
            fi
        else
            log_svc "APK \${'$'}RESTORE_PKG sudah terinstall dengan versi cocok (\${'$'}INSTALLED_VER), skip install."
        fi

        am force-stop "\${'$'}RESTORE_PKG" 2>/dev/null

        if [ -f "\${'$'}SSAID_FILE" ]; then
            if [ -n "\${'$'}BACKUP_APP_SSAID" ]; then
                if ! grep -q "package=\"\${'$'}RESTORE_PKG\"" "\${'$'}SSAID_FILE"; then
                    log_svc "Memancing entri SSAID untuk \${'$'}RESTORE_PKG..."
                    monkey -p "\${'$'}RESTORE_PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
                    sleep 3
                    am force-stop "\${'$'}RESTORE_PKG" 2>/dev/null
                fi

                if grep -q "package=\"\${'$'}RESTORE_PKG\"" "\${'$'}SSAID_FILE"; then
                    sed -i "s|value=\"[^\"]*\" package=\"\${'$'}RESTORE_PKG\" defaultValue=\"[^\"]*\"|value=\"\${'$'}BACKUP_APP_SSAID\" package=\"\${'$'}RESTORE_PKG\" defaultValue=\"\${'$'}BACKUP_APP_SSAID\"|g" "\${'$'}SSAID_FILE"
                    log_svc "SSAID \${'$'}RESTORE_PKG dikembalikan -> \${'$'}BACKUP_APP_SSAID"
                fi
            fi

            if [ -n "\${'$'}BACKUP_GMS_SSAID" ] && grep -q 'package="com.google.android.gms"' "\${'$'}SSAID_FILE"; then
                sed -i "s|value=\"[^\"]*\" package=\"com.google.android.gms\" defaultValue=\"[^\"]*\"|value=\"\${'$'}BACKUP_GMS_SSAID\" package=\"com.google.android.gms\" defaultValue=\"\${'$'}BACKUP_GMS_SSAID\"|g" "\${'$'}SSAID_FILE"
            fi

            if [ -n "\${'$'}BACKUP_VENDING_SSAID" ] && grep -q 'package="com.android.vending"' "\${'$'}SSAID_FILE"; then
                sed -i "s|value=\"[^\"]*\" package=\"com.android.vending\" defaultValue=\"[^\"]*\"|value=\"\${'$'}BACKUP_VENDING_SSAID\" package=\"com.android.vending\" defaultValue=\"\${'$'}BACKUP_VENDING_SSAID\"|g" "\${'$'}SSAID_FILE"
            fi

            if [ -n "\${'$'}BACKUP_GSF_SSAID" ] && grep -q 'package="com.google.android.gsf"' "\${'$'}SSAID_FILE"; then
                sed -i "s|value=\"[^\"]*\" package=\"com.google.android.gsf\" defaultValue=\"[^\"]*\"|value=\"\${'$'}BACKUP_GSF_SSAID\" package=\"com.google.android.gsf\" defaultValue=\"\${'$'}BACKUP_GSF_SSAID\"|g" "\${'$'}SSAID_FILE"
            fi
        fi

        ADID_PREF="/data/data/com.google.android.gms/shared_prefs/adid_settings.xml"
        if [ -f "\${'$'}RESTORE_VAULT/adid_settings.xml" ] && [ -d "/data/data/com.google.android.gms/shared_prefs" ]; then
            GMS_UID=\${'$'}(grep "^com.google.android.gms " /data/system/packages.list 2>/dev/null | awk '{print \${'$'}2}')
            cp "\${'$'}RESTORE_VAULT/adid_settings.xml" "\${'$'}ADID_PREF"
            chmod 0660 "\${'$'}ADID_PREF"
            if [ -n "\${'$'}GMS_UID" ]; then
                chown "\${'$'}GMS_UID:\${'$'}GMS_UID" "\${'$'}ADID_PREF"
            fi
            restorecon "\${'$'}ADID_PREF" 2>/dev/null
        fi

        APP_UID=\${'$'}(grep "^\${'$'}RESTORE_PKG " /data/system/packages.list 2>/dev/null | awk '{print \${'$'}2}')
        if [ -f "\${'$'}RESTORE_VAULT/internal.tar.gz" ] && [ -d "/data/data/\${'$'}RESTORE_PKG" ]; then
            rm -rf "/data/data/\${'$'}RESTORE_PKG"/*
            tar -xzf "\${'$'}RESTORE_VAULT/internal.tar.gz" -C "/data/data/\${'$'}RESTORE_PKG"
            if [ -n "\${'$'}APP_UID" ]; then
                chown -R "\${'$'}APP_UID:\${'$'}APP_UID" "/data/data/\${'$'}RESTORE_PKG"
            fi
            restorecon -R "/data/data/\${'$'}RESTORE_PKG" 2>/dev/null
        fi

        if [ -f "\${'$'}RESTORE_VAULT/external.tar.gz" ]; then
            mkdir -p "/sdcard/Android/data/\${'$'}RESTORE_PKG"
            rm -rf "/sdcard/Android/data/\${'$'}RESTORE_PKG"/*
            tar -xzf "\${'$'}RESTORE_VAULT/external.tar.gz" -C "/sdcard/Android/data/\${'$'}RESTORE_PKG"
        fi
    fi

    rm -f "\${'$'}QUEUE_FILE"
    log_svc "Restore Queue selesai & dibersihkan"
else
    if [ -f "\${'$'}TARGETS_FILE" ] && [ -f "\${'$'}SSAID_FILE" ]; then
        cp "\${'$'}SSAID_FILE" "/data/adb/sapu_jagat/backup/ssaid_svc_\${'$'}(date +%Y%m%d_%H%M%S).xml"
        while IFS= read -r PKG || [ -n "\${'$'}PKG" ]; do
            [ -z "\${'$'}PKG" ] && continue
            echo "\${'$'}PKG" | grep -q '^#' && continue
            if grep -q "package=\"\${'$'}PKG\"" "\${'$'}SSAID_FILE"; then
                NEW_APP_AID=\${'$'}(cat /proc/sys/kernel/random/uuid | tr -d '-' | cut -c1-16)
                sed -i "s|value=\"[^\"]*\" package=\"\${'$'}PKG\" defaultValue=\"[^\"]*\"|value=\"\${'$'}NEW_APP_AID\" package=\"\${'$'}PKG\" defaultValue=\"\${'$'}NEW_APP_AID\"|g" "\${'$'}SSAID_FILE"
                am force-stop "\${'$'}PKG" 2>/dev/null
                log_svc "SSAID \${'$'}PKG -> \${'$'}NEW_APP_AID"
            fi
        done < "\${'$'}TARGETS_FILE"
    fi
fi

BT_CONF="/data/misc/bluedroid/bt_config.conf"
BT_XML="/data/system/users/0/settings_secure.xml"
BT_OLD="\${'$'}(grep -i 'bluetooth_name' "\${'$'}BT_XML" 2>/dev/null | grep -o 'value="[^"]*"' | head -1 | cut -d'"' -f2)"
if [ -f "\${'$'}BT_CONF" ]; then
    cp "\${'$'}BT_CONF" "/data/adb/sapu_jagat/backup/bt_config_\${'$'}(date +%Y%m%d_%H%M%S).conf"
    sed -i '/^Name =/d' "\${'$'}BT_CONF"
    sed -i '/^\[Local\]/a Name = '"${'$'}NEW_MOD" "\${'$'}BT_CONF"
fi
if [ -n "\${'$'}BT_OLD" ] && [ -f "\${'$'}BT_XML" ]; then
    sed -i "s|name=\"bluetooth_name\" value=\"[^\"]*\"|name=\"bluetooth_name\" value=\"${'$'}NEW_MOD\"|g" "\${'$'}BT_XML"
    sed -i "s|defaultValue=\"\${'$'}BT_OLD\"|defaultValue=\"${'$'}NEW_MOD\"|g" "\${'$'}BT_XML"
fi
svc bluetooth disable
sleep 2
svc bluetooth enable

ip link set wlan0 down 2>/dev/null
sleep 1
ip link set wlan0 address "${'$'}NEW_MAC" 2>/dev/null
sleep 1
ip link set wlan0 up 2>/dev/null
log_svc "service.sh selesai"
SERVICEEOF
    chmod 755 "${'$'}MOD_DIR/service.sh"
    log_ok "service.sh ditulis (${'$'}MODE_LABEL)"
}

cmd_ganti() {
    echo -e "\n  ${'$'}Y[*] MEMULAI: PERAKITAN IDENTITAS SILUMAN${'$'}NC"
    log_sep
    log_info "SAPU JAGAT v8.2 - MODE GANTI"

    if [ ! -f "${'$'}DEVICES_FILE" ]; then
        echo -e "  ${'$'}R[-] Database ${'$'}DEVICES_FILE tidak ditemukan!${'$'}NC"
        exit 1
    fi

    sed -i '/^$/d' "${'$'}DEVICES_FILE"
    sed -i 's/\r$//' "${'$'}DEVICES_FILE"

    TOTAL_LINES=${'$'}(wc -l < "${'$'}DEVICES_FILE")
    RANDOM_LINE=${'$'}(( (RANDOM % TOTAL_LINES) + 1 ))
    SELECTED_PROFILE=${'$'}(sed -n "${'$'}{RANDOM_LINE}p" "${'$'}DEVICES_FILE")

    IFS='|' read -r NEW_BRD NEW_MOD NEW_DEV NEW_FGR NEW_BID NEW_SDK NEW_SPL <<< "${'$'}SELECTED_PROFILE"

    if [ -z "${'$'}NEW_MOD" ] || [ -z "${'$'}NEW_SPL" ]; then
        echo -e "  ${'$'}R[-] Gagal ekstrak profil! Pastikan 7 kolom${'$'}NC"
        exit 1
    fi

    NEW_BOARD="${'$'}NEW_DEV"
    NEW_SERIAL=${'$'}(head -c 50 /dev/urandom | tr -dc 'A-Z0-9' | head -c 10)
    NEW_AID=${'$'}(head -c 50 /dev/urandom | tr -dc 'a-f0-9' | head -c 16)
    RAND_ADD=${'$'}(( (RANDOM % 365) * 86400 ))
    NEW_UTC=${'$'}(( 1613769455 + RAND_ADD ))
    NEW_ANDROID_REL=${'$'}(echo "${'$'}NEW_FGR" | sed 's|.*:\([0-9][^/]*\)/.*|\1|')
    [ -z "${'$'}NEW_ANDROID_REL" ] && NEW_ANDROID_REL="10"
    NEW_MAC=${'$'}(generate_mac)
    NEW_GSF_ID=${'$'}(cat /proc/sys/kernel/random/uuid | tr -d '-' | cut -c1-16)
    NEW_GSF_DEC=${'$'}(printf '%d' "0x${'$'}{NEW_GSF_ID}" 2>/dev/null || echo "6246136340753801526")
    FIXED_USERKEY=""

    rm -f "${'$'}QUEUE_FILE"
    build_spoofer_module "RANDOM"

    detect_rp
    BRAND_LOWER=${'$'}(echo "${'$'}NEW_BRD" | tr 'A-Z' 'a-z')
    echo -e "\n  ${'$'}Y[*] Menerapkan prop secara LIVE...${'$'}NC"
    ${'$'}RP_BIN -n ro.product.model "${'$'}NEW_MOD"
    ${'$'}RP_BIN -n ro.product.brand "${'$'}NEW_BRD"
    ${'$'}RP_BIN -n ro.product.manufacturer "${'$'}NEW_BRD"
    ${'$'}RP_BIN -n ro.product.device "${'$'}NEW_DEV"
    ${'$'}RP_BIN -n ro.product.name "${'$'}NEW_DEV"
    ${'$'}RP_BIN -n ro.build.fingerprint "${'$'}NEW_FGR"
    ${'$'}RP_BIN -n ro.build.id "${'$'}NEW_BID"
    ${'$'}RP_BIN -n ro.build.display.id "${'$'}NEW_BID"
    ${'$'}RP_BIN -n ro.build.version.security_patch "${'$'}NEW_SPL"
    ${'$'}RP_BIN -n ro.build.version.release "${'$'}NEW_ANDROID_REL"
    ${'$'}RP_BIN -n ro.build.product "${'$'}NEW_DEV"
    ${'$'}RP_BIN -n ro.build.flavor "${'$'}NEW_DEV-user"
    ${'$'}RP_BIN -n ro.serialno "${'$'}NEW_SERIAL"
    ${'$'}RP_BIN -n ro.boot.serialno "${'$'}NEW_SERIAL"
    ${'$'}RP_BIN -n ro.product.board "${'$'}NEW_BOARD"
    ${'$'}RP_BIN -n net.hostname "${'$'}NEW_MOD"
    ${'$'}RP_BIN -n net.bt.name "${'$'}NEW_MOD"
    ${'$'}RP_BIN -n ro.com.google.clientidbase "android-${'$'}BRAND_LOWER"
    ${'$'}RP_BIN -n persist.vendor.camera.exif.model "${'$'}NEW_MOD"
    ${'$'}RP_BIN -n persist.vendor.camera.exif.make "${'$'}NEW_BRD"
    ${'$'}RP_BIN -n persist.vendor.camera.sensor.deviceName "s5khm2_ofilm_i"

    for part in system product odm system_ext; do
        ${'$'}RP_BIN -n "ro.product.${'$'}{part}.model" "${'$'}NEW_MOD" 2>/dev/null
        ${'$'}RP_BIN -n "ro.${'$'}{part}.product.model" "${'$'}NEW_MOD" 2>/dev/null
    done

    ${'$'}RP_BIN --delete setupwizard.feature.show_pixel_tos 2>/dev/null
    for R_PROP in ${'$'}(getprop | grep -iE "pixelexperience|lineage|crdroid|evolution|derpfest|havoc|corvus|nusantara|arrow|ancient|syberia|superior|cherish" | cut -d'[' -f2 | cut -d']' -f1); do
        ${'$'}RP_BIN --delete "${'$'}R_PROP" 2>/dev/null
    done

    settings put global device_name "${'$'}NEW_MOD"
    settings put global private_dns_mode off

    echo -e "\n  ${'$'}G[+] Identitas : ${'$'}W${'$'}NEW_MOD (${'$'}NEW_BRD)${'$'}NC"
    echo -e "  ${'$'}G[+] Serial     : ${'$'}W${'$'}NEW_SERIAL${'$'}NC"
    echo -e "  ${'$'}G[+] GSF ID     : ${'$'}W${'$'}NEW_GSF_DEC${'$'}NC"
    echo -e "  ${'$'}G[+] MAC WiFi   : ${'$'}W${'$'}NEW_MAC${'$'}NC"
    echo -e "\n  ${'$'}Y[!] HP akan reboot otomatis dalam 3 detik...${'$'}NC"
    sleep 3
    reboot
}

cmd_backup() {
    local PKG="${'$'}1"
    local PROFILE_NAME="${'$'}2"

    if [ -z "${'$'}PKG" ] || [ -z "${'$'}PROFILE_NAME" ]; then
        echo -e "${'$'}RPenggunaan: sh ${'$'}0 backup <package_name> <nama_profil>${'$'}NC"
        exit 1
    fi

    if [ ! -d "/data/data/${'$'}PKG" ]; then
        echo -e "${'$'}R[-] Package ${'$'}PKG tidak ditemukan di /data/data/!${'$'}NC"
        exit 1
    fi

    local DEST="${'$'}VAULT_DIR/${'$'}PKG/${'$'}PROFILE_NAME"
    mkdir -p "${'$'}DEST"

    echo -e "\n  ${'$'}C[*] MEMULAI BACKUP SNAPSHOT: ${'$'}PKG -> [${'$'}PROFILE_NAME]${'$'}NC"
    am force-stop "${'$'}PKG" 2>/dev/null

    CUR_BRD=${'$'}(getprop ro.product.brand)
    CUR_MOD=${'$'}(getprop ro.product.model)
    CUR_DEV=${'$'}(getprop ro.product.device)
    CUR_BOARD=${'$'}(getprop ro.product.board)
    CUR_FGR=${'$'}(getprop ro.build.fingerprint)
    CUR_BID=${'$'}(getprop ro.build.id)
    CUR_SDK=${'$'}(getprop ro.build.version.sdk)
    CUR_SPL=${'$'}(getprop ro.build.version.security_patch)
    CUR_REL=${'$'}(getprop ro.build.version.release)
    CUR_SERIAL=${'$'}(getprop ro.serialno)
    CUR_UTC=${'$'}(getprop ro.build.date.utc)
    CUR_MAC=${'$'}(cat /sys/class/net/wlan0/address 2>/dev/null)
    [ -z "${'$'}CUR_MAC" ] && CUR_MAC=${'$'}(generate_mac)

    GSF_DB="/data/data/com.google.android.gsf/databases/gservices.db"
    CUR_GSF=${'$'}(sqlite3 "${'$'}GSF_DB" "SELECT value FROM main WHERE name='android_id';" 2>/dev/null)

    SSAID_FILE="/data/system/users/0/settings_ssaid.xml"
    CUR_USERKEY=${'$'}(grep 'package="android"' "${'$'}SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)
    CUR_APP_SSAID=${'$'}(grep "package=\"${'$'}PKG\"" "${'$'}SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)
    CUR_GMS_SSAID=${'$'}(grep 'package="com.google.android.gms"' "${'$'}SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)
    CUR_VENDING_SSAID=${'$'}(grep 'package="com.android.vending"' "${'$'}SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)
    CUR_GSF_SSAID=${'$'}(grep 'package="com.google.android.gsf"' "${'$'}SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)

    VER_CODE=${'$'}(dumpsys package "${'$'}PKG" 2>/dev/null | grep -m1 "versionCode=" | sed 's/.*versionCode=\([0-9]*\).*/\1/')

    cat > "${'$'}DEST/identity.env" << EOF
# Snapshot Identitas dibuat pada ${'$'}(date '+%Y-%m-%d %H:%M:%S')
NEW_BRD="${'$'}CUR_BRD"
NEW_MOD="${'$'}CUR_MOD"
NEW_DEV="${'$'}CUR_DEV"
NEW_BOARD="${'$'}CUR_BOARD"
NEW_FGR="${'$'}CUR_FGR"
NEW_BID="${'$'}CUR_BID"
NEW_SDK="${'$'}CUR_SDK"
NEW_SPL="${'$'}CUR_SPL"
NEW_ANDROID_REL="${'$'}CUR_REL"
NEW_SERIAL="${'$'}CUR_SERIAL"
NEW_UTC="${'$'}CUR_UTC"
NEW_MAC="${'$'}CUR_MAC"
NEW_GSF_DEC="${'$'}CUR_GSF"
FIXED_USERKEY="${'$'}CUR_USERKEY"
BACKUP_APP_SSAID="${'$'}CUR_APP_SSAID"
BACKUP_GMS_SSAID="${'$'}CUR_GMS_SSAID"
BACKUP_VENDING_SSAID="${'$'}CUR_VENDING_SSAID"
BACKUP_GSF_SSAID="${'$'}CUR_GSF_SSAID"
BACKUP_VER_CODE="${'$'}VER_CODE"
EOF
    echo -e "  ${'$'}G[+] Identitas & 3 SSAID Google tersimpan (Model: ${'$'}CUR_MOD)${'$'}NC"

    ADID_PREF="/data/data/com.google.android.gms/shared_prefs/adid_settings.xml"
    if [ -f "${'$'}ADID_PREF" ]; then
        cp "${'$'}ADID_PREF" "${'$'}DEST/adid_settings.xml"
        echo -e "  ${'$'}G[+] Advertising ID GMS tersimpan${'$'}NC"
    fi

    rm -f "${'$'}DEST"/*.apk
    for apk_path in ${'$'}(pm path "${'$'}PKG" | cut -d':' -f2); do
        cp "${'$'}apk_path" "${'$'}DEST/"
    done
    echo -e "  ${'$'}G[+] File APK tersimpan (versionCode: ${'$'}VER_CODE)${'$'}NC"

    echo -e "  ${'$'}W» Mengarsipkan internal data...${'$'}NC"
    tar -czf "${'$'}DEST/internal.tar.gz" \
        --exclude="./cache" \
        --exclude="./code_cache" \
        --exclude="./no_backup" \
        -C "/data/data/${'$'}PKG" . 2>/dev/null
    echo -e "  ${'$'}G[+] Internal data tersimpan (${'$'}(du -h "${'$'}DEST/internal.tar.gz" | cut -f1))${'$'}NC"

    if [ -d "/sdcard/Android/data/${'$'}PKG" ]; then
        echo -e "  ${'$'}W» Mengarsipkan external data...${'$'}NC"
        tar -czf "${'$'}DEST/external.tar.gz" \
            --exclude="./cache" \
            -C "/sdcard/Android/data/${'$'}PKG" . 2>/dev/null
        echo -e "  ${'$'}G[+] External data tersimpan (${'$'}(du -h "${'$'}DEST/external.tar.gz" | cut -f1))${'$'}NC"
    fi

    log_ok "BACKUP SELESAI: ${'$'}PKG [${'$'}PROFILE_NAME]"
    echo -e "\n  ${'$'}G[✓] Backup selesai di: ${'$'}DEST${'$'}NC"
}

cmd_restore() {
    local PKG="${'$'}1"
    local PROFILE_NAME="${'$'}2"

    if [ -z "${'$'}PKG" ] || [ -z "${'$'}PROFILE_NAME" ]; then
        echo -e "${'$'}RPenggunaan: sh ${'$'}0 restore <package_name> <nama_profil>${'$'}NC"
        exit 1
    fi

    local SRC="${'$'}VAULT_DIR/${'$'}PKG/${'$'}PROFILE_NAME"
    if [ ! -f "${'$'}SRC/identity.env" ]; then
        echo -e "${'$'}R[-] Profil backup tidak ditemukan di: ${'$'}SRC${'$'}NC"
        exit 1
    fi

    echo -e "\n  ${'$'}C[*] MEMULAI RESTORE IDENTITAS: ${'$'}PKG <- [${'$'}PROFILE_NAME]${'$'}NC"
    log_sep
    log_info "RESTORE PREPARE: ${'$'}PKG [${'$'}PROFILE_NAME]"

    . "${'$'}SRC/identity.env"
    build_spoofer_module "RESTORE:${'$'}PROFILE_NAME"

    cat > "${'$'}QUEUE_FILE" << EOF
RESTORE_PKG="${'$'}PKG"
RESTORE_VAULT="${'$'}SRC"
EOF

    echo -e "  ${'$'}G[+] Modul spoofer dikunci ke profil: ${'$'}NEW_MOD (${'$'}NEW_BRD)${'$'}NC"
    echo -e "  ${'$'}G[+] Target SSAID  : ${'$'}BACKUP_APP_SSAID${'$'}NC"
    echo -e "  ${'$'}G[+] Antrean data & Google ID siap dieksekusi saat booting.${'$'}NC"
    echo -e "\n  ${'$'}Y[!] HP akan reboot otomatis dalam 3 detik...${'$'}NC"
    sleep 3
    reboot
}

cmd_list() {
    echo -e "\n  ${'$'}C=== DAFTAR BACKUP DI VAULT ===${'$'}NC"
    for pkg_dir in "${'$'}VAULT_DIR"/*; do
        [ -d "${'$'}pkg_dir" ] || continue
        echo -e "  ${'$'}YPackage: ${'$'}(basename "${'$'}pkg_dir")${'$'}NC"
        for prof_dir in "${'$'}pkg_dir"/*; do
            [ -d "${'$'}prof_dir" ] || continue
            P_NAME=${'$'}(basename "${'$'}prof_dir")
            if [ -f "${'$'}prof_dir/identity.env" ]; then
                MOD_INFO=${'$'}(grep '^NEW_MOD=' "${'$'}prof_dir/identity.env" | cut -d'"' -f2)
                echo -e "    ${'$'}G• ${'$'}P_NAME${'$'}NC (${'$'}W${'$'}MOD_INFO${'$'}NC)"
            fi
        done
    done
}

case "${'$'}1" in
    ganti)
        cmd_ganti
        ;;
    backup)
        cmd_backup "${'$'}2" "${'$'}3"
        ;;
    restore)
        cmd_restore "${'$'}2" "${'$'}3"
        ;;
    list)
        cmd_list
        ;;
    *)
        echo -e "\n${'$'}CSAPU JAGAT v8.2 - Identity & App Vault${'$'}NC"
        echo -e "Penggunaan:"
        echo -e "  ${'$'}Gsh ${'$'}0 ganti${'$'}NC                        -> Generate identitas HP acak baru & reboot"
        echo -e "  ${'$'}Gsh ${'$'}0 backup <pkg> <nama_akun>${'$'}NC     -> Backup identitas aktif + APK + data"
        echo -e "  ${'$'}Gsh ${'$'}0 restore <pkg> <nama_akun>${'$'}NC    -> Restore identitas + data & reboot"
        echo -e "  ${'$'}Gsh ${'$'}0 list${'$'}NC                         -> Lihat daftar akun tersimpan\n"
        ;;
esac
"""

    const val CROTTT_V3_SH = """#!/system/bin/sh
# ============================================================
#  ANDROID CLEANER - MODULAR v2.2 (FINAL - NO REBOOT)
# ============================================================

G='\033[1;32m'
R='\033[1;31m'
Y='\033[1;33m'
C='\033[1;36m'
W='\033[1;37m'
M='\033[0;35m'
N='\033[0m'

log()    { echo -e "${'$'}{C}[INFO]${'$'}{N} ${'$'}1"; }
ok()     { echo -e "${'$'}{G}[OK]${'$'}{N}   ${'$'}1"; }
warn()   { echo -e "${'$'}{Y}[WARN]${'$'}{N} ${'$'}1"; }
fail()   { echo -e "${'$'}{R}[FAIL]${'$'}{N} ${'$'}1"; }

safe_rm() {
    case "${'$'}1" in
        ""|"/"|"/data"|"/system"|"/vendor"|"/storage"|"/storage/emulated"|"/storage/emulated/0"|"/data/media"|"/data/media/0")
            fail "Diblokir (path vital): ${'$'}1"
            return 1
            ;;
    esac

    if [ -e "${'$'}1" ] || [ -L "${'$'}1" ] || [ -d "${'$'}1" ]; then
        rm -rf "${'$'}1" && ok "Dihapus: ${'$'}1" || fail "Gagal hapus: ${'$'}1"
    fi
}

require_root() {
    if [ "${'$'}(id -u)" != "0" ]; then
        fail "Script ini memerlukan akses root."
        exit 1
    fi
}

banner() {
    echo -e "${'$'}{G}"
    echo "  ╔══════════════════════════════════════╗"
    echo "  ║     ANDROID CLEANER - MODULAR v2.2   ║"
    echo "  ║  Deep Wipe + GAID + WebView + DRM    ║"
    echo "  ╚══════════════════════════════════════╝"
    echo -e "${'$'}{N}"
    echo -e "  Waktu: ${'$'}(date)"
    echo ""
}

network_isolate_on() {
    log "Mengisolasi jaringan (Airplane Mode + WiFi/Data OFF)..."
    settings put global airplane_mode_on 1
    am broadcast -a android.intent.action.AIRPLANE_MODE >/dev/null 2>&1
    svc wifi disable 2>/dev/null
    svc data disable 2>/dev/null
    sleep 2
    ok "Perangkat dalam mode offline total."
}

network_isolate_off() {
    log "Memulihkan koneksi jaringan..."
    settings put global airplane_mode_on 0
    am broadcast -a android.intent.action.AIRPLANE_MODE >/dev/null 2>&1
    svc wifi enable 2>/dev/null
    svc data enable 2>/dev/null
    ok "Koneksi jaringan diaktifkan kembali."
}

wipe_core_apps() {
    log "Menghentikan & membersihkan aplikasi inti, browser, dan WebView..."
    APPS="
        com.google.android.gms
        com.google.android.gsf
        com.android.vending
        com.android.webview
        com.google.android.webview
        com.android.chrome
        com.evo.browser
        com.android.location.fused
        com.zhiliaoapp.musically
        com.ss.android.ugc.trill
        jp.naver.line.android
        com.microsoft.office.outlook
        com.google.android.carriersetup
        com.google.android.configupdater
        com.google.android.ext.services
        com.google.android.syncadapters.calendar
        com.google.android.syncadapters.contacts
        com.google.android.apps.wellbeing
        com.google.android.soundpicker
    "
    for pkg in ${'$'}APPS; do
        am force-stop "${'$'}pkg" >/dev/null 2>&1
        pm clear "${'$'}pkg" >/dev/null 2>&1 && ok "Cleared: ${'$'}pkg"
    done

    for dir in \
        "/data/data/com.android.webview" \
        "/data/data/com.google.android.webview" \
        "/data/user_de/0/com.android.webview" \
        "/data/user_de/0/com.google.android.webview" \
        "/data/data/com.android.chrome" \
        "/data/user_de/0/com.android.vending" \
        "/data/data/com.zhiliaoapp.musically" \
        "/data/data/com.ss.android.ugc.trill"; do
        safe_rm "${'$'}dir"
    done
}

clear_targets() {
    TARGET_FILE="/data/adb/sapu_jagat/targets.txt"
    if [ ! -f "${'$'}TARGET_FILE" ]; then
        warn "targets.txt tidak ditemukan, skip."
        return
    fi

    log "Membaca target dari: ${'$'}TARGET_FILE"
    sed -i '/^$/d' "${'$'}TARGET_FILE"
    sed -i 's/\r$//' "${'$'}TARGET_FILE"

    while read -r RAW_APP || [ -n "${'$'}RAW_APP" ]; do
        [ -z "${'$'}RAW_APP" ] && continue
        echo "${'$'}RAW_APP" | grep -q "^#" && continue

        TARGET_APP=${'$'}(echo "${'$'}RAW_APP" | tr -d '[:space:]')
        log "Membedah target: ${'$'}TARGET_APP"

        am force-stop "${'$'}TARGET_APP" >/dev/null 2>&1
        pm clear "${'$'}TARGET_APP" </dev/null >/dev/null 2>&1

        safe_rm "/data/data/${'$'}TARGET_APP/files"
        safe_rm "/data/data/${'$'}TARGET_APP/databases"
        safe_rm "/data/data/${'$'}TARGET_APP/shared_prefs"
        safe_rm "/data/data/${'$'}TARGET_APP/cache"
        safe_rm "/data/data/${'$'}TARGET_APP/code_cache"
        safe_rm "/data/data/${'$'}TARGET_APP/app_webview"
        safe_rm "/data/user_de/0/${'$'}TARGET_APP"
        safe_rm "/data/media/0/Android/data/${'$'}TARGET_APP"
        safe_rm "/data/media/0/Android/media/${'$'}TARGET_APP"
        safe_rm "/data/misc/profiles/cur/0/${'$'}TARGET_APP"
        safe_rm "/data/misc/profiles/ref/${'$'}TARGET_APP"

        APP_BASE_DIR=${'$'}(find /data/app/ -maxdepth 2 -name "${'$'}{TARGET_APP}-*" -type d 2>/dev/null)
        if [ -n "${'$'}APP_BASE_DIR" ] && [ -d "${'$'}APP_BASE_DIR" ]; then
            safe_rm "${'$'}APP_BASE_DIR/oat"
        fi
        ok "Selesai target: ${'$'}TARGET_APP"
    done < "${'$'}TARGET_FILE"
}

wipe_identity_and_gaid() {
    log "Menghancurkan identitas perangkat (GAID, GMS/GSF, SSAID, MediaDrm, Accounts)..."
    am force-stop com.google.android.gms >/dev/null 2>&1
    am force-stop com.google.android.gsf >/dev/null 2>&1

    safe_rm "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml"
    safe_rm "/data/user_de/0/com.google.android.gms/shared_prefs/adid_settings.xml"
    for adid_db in /data/data/com.google.android.gms/databases/adid*; do
        safe_rm "${'$'}adid_db"
    done

    safe_rm "/data/system/users/0/settings_ssaid.xml"
    safe_rm "/data/system/users/0/registered_services"

    for drm_item in /data/mediadrm/*; do
        safe_rm "${'$'}drm_item"
    done
    safe_rm "/data/misc/keystore/user_0"

    for acc_db in \
        /data/system_ce/0/accounts_ce.db* \
        /data/system_de/0/accounts_de.db* \
        /data/system/users/0/accounts.db*; do
        safe_rm "${'$'}acc_db"
    done
    ok "Identitas perangkat, GAID & DRM ID berhasil direset total."
}

clear_location_and_bloatware() {
    log "Membersihkan data lokasi & bloatware analytics..."
    safe_rm "/data/user_de/0/com.android.location.fused"
    safe_rm "/data/data/com.android.location.fused"
    safe_rm "/data/data/com.miui.analytics/databases"
    safe_rm "/data/data/com.miui.analytics/cache"
    safe_rm "/data/data/com.miui.analytics/shared_prefs"
    safe_rm "/data/data/com.transsion.analytics/databases"
    safe_rm "/data/data/com.transsion.analytics/cache"
    safe_rm "/data/data/com.android.providers.media/databases"
    safe_rm "/data/data/com.samsung.android.sm.policy/databases"
    safe_rm "/data/data/com.samsung.android.sm/databases"
    safe_rm "/data/data/com.vivo.daemonService/databases"
    safe_rm "/data/data/com.coloros.logkit/databases"
    ok "Lokasi & bloatware analytics selesai dibersihkan."
}

clear_system_cache() {
    log "Membersihkan cache sistem & log tracker..."
    mount -o rw,remount / 2>/dev/null
    mount /data >/dev/null 2>&1
    mount -o rw /data >/dev/null 2>&1

    PATHS="
        /data/cache
        /data/dalvik-cache
        /data/clipboard
        /data/log
        /data/mlog
        /data/anr
        /data/tombstones
        /data/dontpanic
        /data/kernelpanics
        /data/last_alog
        /data/last_kmsg
        /data/local/tmp
        /data/system/dropbox
        /data/system/usagestats
        /data/system/graphicsstats
        /data/system/package_cache
        /data/system/recent_tasks
        /data/system/job
        /data/system/sync
    "
    for path in ${'$'}PATHS; do
        safe_rm "${'$'}path"
    done

    for wpath in /cache/*.apk /cache/*.tmp /data/backup/pending/*.tmp /data/*.log; do
        safe_rm "${'$'}wpath"
    done
    mount -o ro,remount / 2>/dev/null
    ok "Cache sistem & tracker selesai dibersihkan."
}

clear_storage_junk() {
    log "Membersihkan storage & file tersembunyi..."
    PATHS="
        /storage/emulated/0/cache
        /storage/emulated/0/LOST.DIR
        /storage/emulated/0/.UTSystemConfig
        /storage/emulated/0/.Uc2UTSystemConfig
        /storage/emulated/0/.Uc2DataStorage
        /storage/emulated/0/.gs_fs0
        /storage/emulated/0/.gs_file
        /storage/emulated/0/.face
        /storage/emulated/0/.DataStorage
        /storage/emulated/0/.config
        /storage/emulated/0/.com.taobao.dp
        /storage/emulated/0/.cri
        /storage/emulated/0/.mixplorer
        /storage/emulated/0/Tencent
        /storage/emulated/0/NikGapps
        /storage/emulated/0/fufufush
        /storage/emulated/0/MT2
        /data/media/0/Tencent
        /data/media/0/backups
        /data/media/0/SystemVolumeInformation
    "
    for path in ${'$'}PATHS; do
        safe_rm "${'$'}path"
    done

    for HIDDEN_PATH in /data/media/0/.*; do
        HIDDEN_NAME=${'$'}(basename "${'$'}HIDDEN_PATH")
        [ "${'$'}HIDDEN_NAME" = "." ] || [ "${'$'}HIDDEN_NAME" = ".." ] && continue
        safe_rm "${'$'}HIDDEN_PATH"
    done

    for SUB_HIDDEN in \
        /data/media/0/Download/.* \
        /data/media/0/Documents/.* \
        /data/media/0/Android/data/.*; do
        SUB_NAME=${'$'}(basename "${'$'}SUB_HIDDEN")
        [ "${'$'}SUB_NAME" = "." ] || [ "${'$'}SUB_NAME" = ".." ] && continue
        safe_rm "${'$'}SUB_HIDDEN"
    done

    find /storage/emulated/0/ -type d -empty -delete 2>/dev/null
    ok "Storage & hidden trackers selesai dibersihkan."
}

clear_network() {
    log "Membersihkan riwayat jaringan, DHCP cache & flush DNS..."
    stop statsd 2>/dev/null

    safe_rm "/data/system/netstats"
    safe_rm "/data/system/procstats"
    safe_rm "/data/system/usagestats"
    safe_rm "/data/misc/dhcp"
    safe_rm "/data/misc/net"

    pm clear com.android.providers.telephony >/dev/null 2>&1
    pm clear com.android.settings >/dev/null 2>&1
    pm clear com.android.phone >/dev/null 2>&1

    ndc resolver flushdefaultif 2>/dev/null

    WLAN_IFACE=${'$'}(ls /sys/class/net | grep -E "^wlan[0-9]" | head -n 1)
    if [ -n "${'$'}WLAN_IFACE" ]; then
        ok "Flush DNS WiFi: ${'$'}WLAN_IFACE"
        ndc resolver flushif "${'$'}WLAN_IFACE" 2>/dev/null
    fi

    CELL_IFACE=${'$'}(ls /sys/class/net | grep -E "rmnet_data[0-9]|rmnet[0-9]|ccmni[0-9]|pdp[0-9]" | head -n 1)
    if [ -n "${'$'}CELL_IFACE" ]; then
        ok "Flush DNS Seluler: ${'$'}CELL_IFACE"
        ndc resolver flushif "${'$'}CELL_IFACE" 2>/dev/null
    else
        CELL_IFACE=${'$'}(ip route | grep -v "wlan" | grep "dev" | \
            awk '{for(i=1;i<=NF;i++) if(${'$'}i=="dev") print ${'$'}(i+1)}' | head -n 1)
        if [ -n "${'$'}CELL_IFACE" ] && [ "${'$'}CELL_IFACE" != "lo" ]; then
            ok "Flush DNS Seluler (fallback): ${'$'}CELL_IFACE"
            ndc resolver flushif "${'$'}CELL_IFACE" 2>/dev/null
        fi
    fi

    start statsd 2>/dev/null
    ok "Network wipe, DHCP & DNS flush selesai."
}

main() {
    require_root
    banner

    log "=== FASE 1: ISOLASI JARINGAN ==="
    network_isolate_on

    log "=== FASE 2: WIPE APPS INTI, BROWSER & WEBVIEW ==="
    wipe_core_apps

    log "=== FASE 3: WIPE TARGET DINAMIS ==="
    clear_targets

    log "=== FASE 4: RESET GAID, GMS/GSF, SSAID, DRM & ACCOUNTS ==="
    wipe_identity_and_gaid

    log "=== FASE 5: WIPE LOKASI & BLOATWARE ANALYTICS ==="
    clear_location_and_bloatware

    log "=== FASE 6: WIPE CACHE SISTEM & TRACKER ==="
    clear_system_cache

    log "=== FASE 7: WIPE STORAGE & HIDDEN FILES ==="
    clear_storage_junk

    log "=== FASE 8: NETWORK WIPE, DHCP & DNS FLUSH ==="
    clear_network

    echo ""
    echo -e "${'$'}{G}╔══════════════════════════════════════╗${'$'}{N}"
    echo -e "${'$'}{G}║      PEMBERSIHAN SELESAI ✓            ║${'$'}{N}"
    echo -e "${'$'}{G}║      TERMINAL STERIL                  ║${'$'}{N}"
    echo -e "${'$'}{G}╚══════════════════════════════════════╝${'$'}{N}"
    echo ""
}

main
"""

    const val REPAIR_SH = """#!/system/bin/sh
G='\033[1;32m'
C='\033[1;36m'
N='\033[0m'

log() { echo -e "${'$'}{C}[INFO]${'$'}{N} ${'$'}1"; }
ok()  { echo -e "${'$'}{G}[OK]${'$'}{N}   ${'$'}1"; }

repair() {
    log "Menghentikan & membersihkan aplikasi inti, browser, dan WebView..."
    APPS="
        com.android.webview
        com.google.android.webview
        com.android.chrome
        com.evo.browser
        com.android.location.fused
    "
    for pkg in ${'$'}APPS; do
        am force-stop "${'$'}pkg" >/dev/null 2>&1
        pm clear "${'$'}pkg" >/dev/null 2>&1 && ok "Cleared: ${'$'}pkg"
    done
}

cache() {
    echo "[*] Membersihkan cache aplikasi..."
    rm -rf /data/data/*/cache/*
    rm -rf /data/data/*/code_cache/*
    rm -rf /sdcard/Android/data/*/cache/*
    if [ -d "/cache" ]; then
        find /cache -mindepth 1 -maxdepth 1 ! -name "recovery" -exec rm -rf {} +
    fi
    echo "[*] Membersihkan Dalvik / ART Cache..."
    rm -rf /data/dalvik-cache/*
    ok "Cache dibersihkan."
}

repair
cache
echo "[!] Rebooting dalam 4 detik..."
sleep 4
reboot
"""

    const val GANTI_DEVICE_SH = """#!/system/bin/sh
# Script Pemanggil: Generate Identitas Baru
sh /data/adb/sapu_jagat/sapu.sh ganti
"""

    const val BACKUP_2_SH = """#!/system/bin/sh
# ==========================================================
# EDIT PACKAGE TARGET DI SINI:
PKG="com.clipbonus.easyreward"
# ==========================================================

VAULT_PKG="/data/adb/sapu_jagat/vaults/${'$'}PKG"

COUNT=${'$'}(ls -1 "${'$'}VAULT_PKG" 2>/dev/null | wc -l)
NEXT_NUM=${'$'}(printf "%02d" ${'$'}((COUNT + 1)))
AUTO_NAME="akun_${'$'}{NEXT_NUM}_${'$'}(date '+%Y%m%d_%H%M')"

echo "[*] Target Package : ${'$'}PKG"
echo "[*] Nama Otomatis  : ${'$'}AUTO_NAME"

sh /data/adb/sapu_jagat/sapu.sh backup "${'$'}PKG" "${'$'}AUTO_NAME"
"""

    const val RESTORE_SH = """#!/system/bin/sh
# ==========================================================
# EDIT PACKAGE TARGET DI SINI:
PKG="ovo.id"
# ==========================================================

VAULT_PKG="/data/adb/sapu_jagat/vaults/${'$'}PKG"
PROFILES=${'$'}(ls -1 "${'$'}VAULT_PKG" 2>/dev/null)

if [ -z "${'$'}PROFILES" ]; then
    echo "[-] Belum ada backup tersimpan untuk: ${'$'}PKG"
    exit 1
fi

LATEST_PROF=${'$'}(ls -1 "${'$'}VAULT_PKG" 2>/dev/null | tail -n 1)
echo "[*] Target Package : ${'$'}PKG"
echo "[*] Profil Terbaru : ${'$'}LATEST_PROF"
sh /data/adb/sapu_jagat/sapu.sh restore "${'$'}PKG" "${'$'}LATEST_PROF"
"""

    const val LIST_BACKUP_SH = """#!/system/bin/sh
# Script Pemanggil: Lihat Semua Daftar Backup
sh /data/adb/sapu_jagat/sapu.sh list
"""

    const val DEFAULT_DEVICES_TXT = """samsung|SM-S928B|e3q|samsung/e3qxxx/e3q:14/UP1A.231005.007/S928BXXU2AXE4:user/release-keys|UP1A.231005.007|34|2024-06-01
samsung|SM-A556E|a55x|samsung/a55xnsxx/a55x:14/UP1A.231005.007/A556EXXU3AXF2:user/release-keys|UP1A.231005.007|34|2024-06-01
Xiaomi|23116PN5BC|shennong|Xiaomi/shennong/shennong:14/UKQ1.230804.001/V816.0.36.0.UNBCNXM:user/release-keys|UKQ1.230804.001|34|2024-05-01
POCO|23113RKC6G|vermeer|POCO/vermeer_global/vermeer:14/UKQ1.230804.001/V816.0.4.0.UNKMIXM:user/release-keys|UKQ1.230804.001|34|2024-05-01
OPPO|PHY110|OP5929L1|OPPO/PHY110/OP5929L1:14/UKQ1.230924.001/U.16a218d-1-2:user/release-keys|UKQ1.230924.001|34|2024-05-05
vivo|V2309|PD2309|vivo/PD2309/PD2309:14/UP1A.231005.007/compiler05171832:user/release-keys|UP1A.231005.007|34|2024-05-01
OnePlus|CPH2581|OP594DL1|OnePlus/CPH2581/OP594DL1:14/UKQ1.230924.001/T.17e3191-1:user/release-keys|UKQ1.230924.001|34|2024-06-05
realme|RMX3888|RE5C4FL1|realme/RMX3888/RE5C4FL1:14/UKQ1.230924.001/U.R4T2.181e42c:user/release-keys|UKQ1.230924.001|34|2024-05-05
"""

    fun ensureDefaultModulesSeeded(context: Context): List<SavedScriptItem> {
        val prefs = context.getSharedPreferences("kimtool_builtin_seed", Context.MODE_PRIVATE)
        val currentList = ScriptRepository.loadScripts(context).toMutableList()
        val managedDir = ScriptRepository.getManagedScriptsDir(context)

        val definitions = listOf(
            Triple("builtin_sapu_jagat", "sapu.sh (Core v8.2)", SAPU_JAGAT_SH),
            Triple("builtin_crottt_v3", "crottt_v3_noreboot.sh", CROTTT_V3_SH),
            Triple("builtin_repair", "repair.sh (Cache+Reboot)", REPAIR_SH),
            Triple("builtin_ganti_device", "ganti_device.sh", GANTI_DEVICE_SH),
            Triple("builtin_backup_2", "backup_2.sh", BACKUP_2_SH),
            Triple("builtin_restore", "restore.sh", RESTORE_SH),
            Triple("builtin_list_backup", "list_backup.sh", LIST_BACKUP_SH)
        )

        var changed = false
        for ((id, name, content) in definitions) {
            val fileName = "${id}.sh"
            val targetFile = File(managedDir, fileName)
            if (!targetFile.exists()) {
                targetFile.writeText(content.replace("\r\n", "\n"), Charsets.UTF_8)
                targetFile.setExecutable(true)
            }
            if (currentList.none { it.id == id }) {
                currentList.add(
                    SavedScriptItem(
                        id = id,
                        name = name,
                        path = targetFile.absolutePath,
                        isManaged = true
                    )
                )
                changed = true
            }
        }

        if (!prefs.getBoolean("seeded_v24", false) || changed) {
            ScriptRepository.saveScripts(context, currentList)
            prefs.edit().putBoolean("seeded_v24", true).apply()
        }
        return currentList
    }
}