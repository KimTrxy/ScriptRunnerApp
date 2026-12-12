package com.example.scriptrunner

import com.topjohnwu.superuser.Shell
import java.io.File

data class BuiltinScriptItem(
    val fileName: String,
    val title: String,
    val category: String,
    val description: String,
    val content: String,
    val forceUpdateOnUpgrade: Boolean = true
)

object BuiltinScriptsRepository {
    const val WORK_DIR = "/data/adb/sapu_jagat"
    const val ENGINE_VERSION = "2.6.0"
    const val VERSION_STAMP = "$WORK_DIR/.kimtool_engine_ver"
    const val WIDGET_TARGET_CONF = "$WORK_DIR/widget_target.conf"
    const val DEFAULT_TARGET_PKG = "com.clipbonus.easyreward"

    init {
        try {
            Shell.enableVerboseLogging = false
            Shell.setDefaultBuilder(
                Shell.Builder.create()
                    .setFlags(Shell.FLAG_MOUNT_MASTER or Shell.FLAG_REDIRECT_STDERR)
                    .setTimeout(60)
            )
        } catch (_: Exception) {
        }
    }

    val defaultDevicesList = """
Xiaomi|Redmi Note 8|ginkgo|xiaomi/ginkgo/ginkgo:11/RKQ1.201004.002/V12.5.2.0.RCOMIXM:user/release-keys|RKQ1.201004.002|30|2021-10-01
Xiaomi|Redmi Note 10 Pro|sweet|Redmi/sweet_global/sweet:12/SKQ1.210908.001/V13.0.14.0.SKFMIXM:user/release-keys|SKQ1.210908.001|31|2022-09-01
Xiaomi|POCO X3 Pro|vayu|POCO/vayu_global/vayu:12/SKQ1.211006.001/V13.0.5.0.SJUMIXM:user/release-keys|SKQ1.211006.001|31|2022-08-01
Xiaomi|Redmi Note 7|lavender|xiaomi/lavender/lavender:10/QKQ1.190910.002/V12.5.1.0.QFGMIXM:user/release-keys|QKQ1.190910.002|29|2021-06-01
Samsung|SM-A528B|a52sxq|samsung/a52sxqxx/a52sxq:13/TP1A.220624.014/A528BXXS4EWH1:user/release-keys|TP1A.220624.014|33|2023-08-01
Samsung|SM-G991B|o1s|samsung/o1sxxx/o1s:13/TP1A.220624.014/G991BXXS9EWH3:user/release-keys|TP1A.220624.014|33|2023-08-01
Samsung|SM-A325F|a32|samsung/a32xx/a32:12/SP1A.210812.016/A325FXXU2BVG3:user/release-keys|SP1A.210812.016|31|2022-07-01
OPPO|CPH2219|OP4F2F|OPPO/CPH2219/OP4F2F:11/RP1A.200720.011/1638862598916:user/release-keys|RP1A.200720.011|30|2021-12-05
Vivo|V2050|PD2061F_EX|vivo/PD2061F_EX/PD2061F_EX:12/SP1A.210812.003/compiler08121632:user/release-keys|SP1A.210812.003|31|2022-08-01
Realme|RMX3085|RMX3085L1|realme/RMX3085/RMX3085L1:12/SP1A.210812.016/Q.202207261745:user/release-keys|SP1A.210812.016|31|2022-07-05
Infinix|Infinix X6815B|Infinix-X6815B|Infinix/X6815B-OP/Infinix-X6815B:12/SP1A.210812.016/220915V712:user/release-keys|SP1A.210812.016|31|2022-09-05
Asus|ASUS_I005DA|ASUS_I005_1|asus/WW_I005D/ASUS_I005_1:12/SKQ1.210821.001/31.1010.0410.132:user/release-keys|SKQ1.210821.001|31|2022-08-05
    """.trimIndent()

    val defaultTargetsList = """
# Daftar package target untuk Cleaner & SSAID Spoofer
com.clipbonus.easyreward
ovo.id
com.zhiliaoapp.musically
com.ss.android.ugc.trill
    """.trimIndent()

    val sapuShContent = """
#!/system/bin/sh
# ==========================================================
# SAPU JAGAT v8.5 - GENTI HP + IDENTITY & APP VAULT
# Fix: Global Mount Namespace + Safe BusyBox/Toybox Tar Engine
# ==========================================================
export PATH="/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:§PATH"

# Masuk ke Global Mount Namespace (PID 1) agar /data/data/<pkg> terlihat penuh
if [ "§(id -u)" = "0" ] && [ -z "§SAPU_GLOBAL_MNT" ] && command -v nsenter >/dev/null 2>&1; then
    CUR_NS=§(readlink /proc/self/ns/mnt 2>/dev/null)
    PID1_NS=§(readlink /proc/1/ns/mnt 2>/dev/null)
    if [ -n "§CUR_NS" ] && [ -n "§PID1_NS" ] && [ "§CUR_NS" != "§PID1_NS" ]; then
        export SAPU_GLOBAL_MNT=1
        exec nsenter -t 1 -m -- /system/bin/sh "§0" "§@"
    fi
fi

R='\033[0;31m'; G='\033[0;32m'; Y='\033[0;33m'
W='\033[0;37m'; C='\033[0;36m'; NC='\033[0m'

WORK_DIR="/data/adb/sapu_jagat"
DEVICES_FILE="§WORK_DIR/devices.txt"
TARGETS_FILE="§WORK_DIR/targets.txt"
VAULT_DIR="§WORK_DIR/vaults"
QUEUE_FILE="§WORK_DIR/restore_queue.conf"
MOD_DIR="/data/adb/modules/sapu_jagat_spoofer"
LOG_FILE="§WORK_DIR/genti_hp.log"

mkdir -p "§WORK_DIR" "§VAULT_DIR" "§WORK_DIR/backup"

log_ok()   { echo "[§(date '+%Y%m%d %H:%M:%S')] [OK]   §1" >> "§LOG_FILE"; }
log_fail() { echo "[§(date '+%Y%m%d %H:%M:%S')] [FAIL] §1" >> "§LOG_FILE"; }
log_info() { echo "[§(date '+%Y%m%d %H:%M:%S')] [INFO] §1" >> "§LOG_FILE"; }
log_sep()  { echo "========================================" >> "§LOG_FILE"; }

detect_rp() {
    if [ -f "/data/adb/ap/bin/resetprop" ]; then
        RP_BIN="/data/adb/ap/bin/resetprop"
    elif [ -f "/data/adb/ksu/bin/resetprop" ]; then
        RP_BIN="/data/adb/ksu/bin/resetprop"
    else
        RP_BIN="resetprop"
    fi
}

detect_tar() {
    if [ -x "/data/adb/ap/bin/busybox" ]; then
        TAR_CMD="/data/adb/ap/bin/busybox tar"
    elif [ -x "/data/adb/ksu/bin/busybox" ]; then
        TAR_CMD="/data/adb/ksu/bin/busybox tar"
    elif [ -x "/data/adb/magisk/busybox" ]; then
        TAR_CMD="/data/adb/magisk/busybox tar"
    elif command -v busybox >/dev/null 2>&1; then
        TAR_CMD="busybox tar"
    else
        TAR_CMD="/system/bin/tar"
    fi
}

resolve_internal_dir() {
    local P="§1"
    if [ -d "/data/user/0/§P" ]; then
        echo "/data/user/0/§P"
        return 0
    elif [ -d "/data/data/§P" ]; then
        echo "/data/data/§P"
        return 0
    fi
    local D_DIR=§(dumpsys package "§P" 2>/dev/null | grep -m1 "dataDir=" | sed 's/.*dataDir=//' | tr -d '\r ')
    if [ -n "§D_DIR" ] && [ -d "§D_DIR" ]; then
        echo "§D_DIR"
        return 0
    fi
    return 1
}

archive_folder_safe() {
    local SRC_PATH="§1"
    local OUT_FILE="§2"
    local EXCLUDE_LIB="§3"
    local ERR_TMP="§{OUT_FILE}.err"

    detect_tar
    rm -f "§OUT_FILE" "§ERR_TMP"
    find "§SRC_PATH" -type s -delete 2>/dev/null

    (
        cd "§SRC_PATH" || exit 1
        set --
        for entry in * .*; do
            [ "§entry" = "." ] || [ "§entry" = ".." ] && continue
            [ ! -e "§entry" ] && [ ! -L "§entry" ] && continue
            case "§entry" in
                cache|code_cache|no_backup) continue ;;
                lib) [ "§EXCLUDE_LIB" = "1" ] && continue ;;
            esac
            set -- "§@" "§entry"
        done

        if [ "§#" -eq 0 ]; then
            mkdir -p "files"
            set -- "files"
        fi

        §TAR_CMD -czf "§OUT_FILE" "§@" 2>"§ERR_TMP"
        if [ ! -s "§OUT_FILE" ]; then
            /system/bin/tar -czf "§OUT_FILE" "§@" 2>>"§ERR_TMP"
        fi
        if [ ! -s "§OUT_FILE" ] && command -v gzip >/dev/null 2>&1; then
            §TAR_CMD -cf - "§@" 2>>"§ERR_TMP" | gzip -1 > "§OUT_FILE"
        fi
        if [ ! -s "§OUT_FILE" ]; then
            §TAR_CMD -cf "§OUT_FILE" "§@" 2>>"§ERR_TMP"
        fi
    )

    if [ -s "§OUT_FILE" ]; then
        rm -f "§ERR_TMP"
        return 0
    fi
    return 1
}

extract_archive_safe() {
    local IN_FILE="§1"
    local DEST_PATH="§2"
    detect_tar
    mkdir -p "§DEST_PATH"
    if command -v gzip >/dev/null 2>&1 && gzip -t "§IN_FILE" >/dev/null 2>&1; then
        §TAR_CMD -xzf "§IN_FILE" -C "§DEST_PATH" 2>/dev/null || /system/bin/tar -xzf "§IN_FILE" -C "§DEST_PATH" 2>/dev/null
    else
        §TAR_CMD -xf "§IN_FILE" -C "§DEST_PATH" 2>/dev/null || /system/bin/tar -xf "§IN_FILE" -C "§DEST_PATH" 2>/dev/null
    fi
}

generate_mac() {
    BYTE1=§(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE2=§(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE3=§(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE4=§(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE5=§(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    BYTE6=§(dd if=/dev/urandom bs=1 count=1 2>/dev/null | od -An -tx1 | tr -d ' \n')
    DEC=§(printf '%d' "0x§{BYTE1}" 2>/dev/null || echo "2")
    DEC=§(( (DEC & 254) | 2 ))
    BYTE1=§(printf '%02x' §DEC)
    echo "§{BYTE1}:§{BYTE2}:§{BYTE3}:§{BYTE4}:§{BYTE5}:§{BYTE6}"
}

cmd_restore_apply() {
    local R_PKG="§1"
    local R_VAULT="§2"
    local SSAID_FILE="/data/system/users/0/settings_ssaid.xml"

    if [ -z "§R_PKG" ] || [ -z "§R_VAULT" ] || [ ! -f "§R_VAULT/identity.env" ]; then
        echo -e "  §{R}[-] Data vault tidak valid: §R_VAULT§{NC}"
        log_fail "Restore gagal, identity.env tidak ditemukan di §R_VAULT"
        return 1
    fi

    . "§R_VAULT/identity.env"
    log_info "Menerapkan data vault untuk §R_PKG dari §R_VAULT"

    INSTALLED_VER=§(dumpsys package "§R_PKG" 2>/dev/null | grep -m1 "versionCode=" | sed 's/.*versionCode=\([0-9]*\).*/\1/')
    if [ -z "§INSTALLED_VER" ] || [ "§INSTALLED_VER" != "§BACKUP_VER_CODE" ]; then
        if ls "§R_VAULT"/*.apk >/dev/null 2>&1; then
            echo -e "  §{W}» Memasang APK (§BACKUP_VER_CODE)...§{NC}"
            pm install-multiple -r -g "§R_VAULT"/*.apk >/dev/null 2>&1 || pm install -r -g "§R_VAULT/base.apk" >/dev/null 2>&1
            sleep 2
        fi
    fi

    am force-stop "§R_PKG" 2>/dev/null
    killall "§R_PKG" 2>/dev/null

    if [ -f "§SSAID_FILE" ]; then
        if [ -n "§BACKUP_APP_SSAID" ]; then
            if ! grep -q "package=\"§R_PKG\"" "§SSAID_FILE"; then
                monkey -p "§R_PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
                sleep 3
                am force-stop "§R_PKG" 2>/dev/null
            fi
            if grep -q "package=\"§R_PKG\"" "§SSAID_FILE"; then
                sed -i "s|value=\"[^\"]*\" package=\"§R_PKG\" defaultValue=\"[^\"]*\"|value=\"§BACKUP_APP_SSAID\" package=\"§R_PKG\" defaultValue=\"§BACKUP_APP_SSAID\"|g" "§SSAID_FILE"
            fi
        fi
        [ -n "§BACKUP_GMS_SSAID" ] && sed -i "s|value=\"[^\"]*\" package=\"com.google.android.gms\" defaultValue=\"[^\"]*\"|value=\"§BACKUP_GMS_SSAID\" package=\"com.google.android.gms\" defaultValue=\"§BACKUP_GMS_SSAID\"|g" "§SSAID_FILE"
        [ -n "§BACKUP_VENDING_SSAID" ] && sed -i "s|value=\"[^\"]*\" package=\"com.android.vending\" defaultValue=\"[^\"]*\"|value=\"§BACKUP_VENDING_SSAID\" package=\"com.android.vending\" defaultValue=\"§BACKUP_VENDING_SSAID\"|g" "§SSAID_FILE"
        [ -n "§BACKUP_GSF_SSAID" ] && sed -i "s|value=\"[^\"]*\" package=\"com.google.android.gsf\" defaultValue=\"[^\"]*\"|value=\"§BACKUP_GSF_SSAID\" package=\"com.google.android.gsf\" defaultValue=\"§BACKUP_GSF_SSAID\"|g" "§SSAID_FILE"
    fi

    ADID_PREF="/data/data/com.google.android.gms/shared_prefs/adid_settings.xml"
    if [ -f "§R_VAULT/adid_settings.xml" ] && [ -d "/data/data/com.google.android.gms/shared_prefs" ]; then
        GMS_UID=§(grep "^com.google.android.gms " /data/system/packages.list 2>/dev/null | awk '{print §2}')
        cp "§R_VAULT/adid_settings.xml" "§ADID_PREF"
        chmod 0660 "§ADID_PREF"
        [ -n "§GMS_UID" ] && chown "§GMS_UID:§GMS_UID" "§ADID_PREF"
        restorecon -F "§ADID_PREF" 2>/dev/null || restorecon "§ADID_PREF" 2>/dev/null
    fi

    APP_UID=§(grep "^§R_PKG " /data/system/packages.list 2>/dev/null | awk '{print §2}')
    [ -z "§APP_UID" ] && APP_UID=§(dumpsys package "§R_PKG" 2>/dev/null | grep -m1 "userId=" | sed 's/.*userId=\([0-9]*\).*/\1/')

    TARGET_DATA_DIR=§(resolve_internal_dir "§R_PKG")
    if [ -s "§R_VAULT/internal.tar.gz" ] && [ -n "§TARGET_DATA_DIR" ] && [ -d "§TARGET_DATA_DIR" ]; then
        echo -e "  §{W}» Mengekstrak internal.tar.gz ke §TARGET_DATA_DIR...§{NC}"
        find "§TARGET_DATA_DIR" -mindepth 1 -maxdepth 1 ! -name "lib" -exec rm -rf {} + 2>/dev/null
        extract_archive_safe "§R_VAULT/internal.tar.gz" "§TARGET_DATA_DIR"
        mkdir -p "§TARGET_DATA_DIR/cache" "§TARGET_DATA_DIR/code_cache" "§TARGET_DATA_DIR/no_backup"
        if [ -n "§APP_UID" ]; then
            find "§TARGET_DATA_DIR" -mindepth 1 ! -name "lib" -exec chown "§APP_UID:§APP_UID" {} + 2>/dev/null
        fi
        chmod 0771 "§TARGET_DATA_DIR" "§TARGET_DATA_DIR/cache" "§TARGET_DATA_DIR/code_cache" "§TARGET_DATA_DIR/no_backup" 2>/dev/null
        restorecon -R -F "§TARGET_DATA_DIR" 2>/dev/null || restorecon -R "§TARGET_DATA_DIR" 2>/dev/null
        log_ok "internal.tar.gz dipulihkan ke §TARGET_DATA_DIR (UID: §APP_UID)"
        echo -e "  §{G}[+] Internal data berhasil dipulihkan!§{NC}"
    else
        echo -e "  §{Y}[!] internal.tar.gz tidak ditemukan atau kosong di §R_VAULT§{NC}"
    fi

    if [ -s "§R_VAULT/user_de.tar.gz" ] && [ -d "/data/user_de/0/§R_PKG" ]; then
        find "/data/user_de/0/§R_PKG" -mindepth 1 -maxdepth 1 -exec rm -rf {} + 2>/dev/null
        extract_archive_safe "§R_VAULT/user_de.tar.gz" "/data/user_de/0/§R_PKG"
        mkdir -p "/data/user_de/0/§R_PKG/cache" "/data/user_de/0/§R_PKG/code_cache"
        [ -n "§APP_UID" ] && chown -R "§APP_UID:§APP_UID" "/data/user_de/0/§R_PKG" 2>/dev/null
        restorecon -R -F "/data/user_de/0/§R_PKG" 2>/dev/null || restorecon -R "/data/user_de/0/§R_PKG" 2>/dev/null
    fi

    if [ -s "§R_VAULT/external.tar.gz" ]; then
        EXT_TARGET="/data/media/0/Android/data/§R_PKG"
        [ ! -d "/data/media/0/Android/data" ] && EXT_TARGET="/sdcard/Android/data/§R_PKG"
        mkdir -p "§EXT_TARGET"
        rm -rf "§EXT_TARGET"/* 2>/dev/null
        extract_archive_safe "§R_VAULT/external.tar.gz" "§EXT_TARGET"
        [ -n "§APP_UID" ] && chown -R "§APP_UID:ext_data_rw" "§EXT_TARGET" 2>/dev/null
        restorecon -R "§EXT_TARGET" 2>/dev/null
        echo -e "  §{G}[+] External data berhasil dipulihkan!§{NC}"
    fi

    am force-stop "§R_PKG" 2>/dev/null
    log_ok "RESTORE APPLY SELESAI: §R_PKG"
    return 0
}

build_spoofer_module() {
    local MODE_LABEL="§1"
    detect_rp

    [ -z "§NEW_BOARD" ] && NEW_BOARD="§NEW_DEV"
    BRAND_LOWER=§(echo "§NEW_BRD" | tr 'A-Z' 'a-z')

    rm -rf "§MOD_DIR"
    mkdir -p "§MOD_DIR"

    cat > "§MOD_DIR/module.prop" << EOF
id=sapu_jagat_spoofer
name=Sapu Jagat Spoofer
version=v8.5
versionCode=85
author=achaa_ohmygod
description=[§MODE_LABEL] §NEW_MOD (§NEW_BRD) | SDK §NEW_SDK | SPL §NEW_SPL
EOF

    SYS_PROP="§MOD_DIR/system.prop"
    {
        echo "# === Injeksi Identitas (§MODE_LABEL) ==="
        for P in "" "system." "vendor." "product." "odm." "system_ext." "vendor_dlkm."; do
            echo "ro.product.§{P}model=§NEW_MOD"
            echo "ro.product.§{P}brand=§NEW_BRD"
            echo "ro.product.§{P}manufacturer=§NEW_BRD"
            echo "ro.product.§{P}name=§NEW_DEV"
            echo "ro.product.§{P}device=§NEW_DEV"
            echo "ro.§{P}product.model=§NEW_MOD"
            echo "ro.§{P}product.brand=§NEW_BRD"
            echo "ro.§{P}product.manufacturer=§NEW_BRD"
            echo "ro.§{P}product.name=§NEW_DEV"
            echo "ro.§{P}product.device=§NEW_DEV"
            echo "ro.§{P}build.fingerprint=§NEW_FGR"
        done

        echo "ro.system.product.model=§NEW_MOD"
        echo "ro.system.product.brand=§NEW_BRD"
        echo "ro.system_ext.product.model=§NEW_MOD"
        echo "ro.system_ext.product.brand=§NEW_BRD"
        echo "ro.build.id=§NEW_BID"
        echo "ro.build.display.id=§NEW_BID"
        echo "ro.build.fingerprint=§NEW_FGR"
        echo "ro.bootimage.build.fingerprint=§NEW_FGR"
        echo "ro.odm.build.fingerprint=§NEW_FGR"
        echo "ro.system.build.fingerprint=§NEW_FGR"
        echo "ro.vendor.build.fingerprint=§NEW_FGR"
        echo "ro.product.build.fingerprint=§NEW_FGR"
        echo "ro.build.version.security_patch=§NEW_SPL"
        echo "ro.vendor.build.security_patch=§NEW_SPL"
        echo "ro.odm.build.security_patch=§NEW_SPL"
        echo "ro.system.build.security_patch=§NEW_SPL"
        echo "ro.build.version.release=§NEW_ANDROID_REL"
        echo "ro.build.version.incremental=§NEW_BID"
        echo "ro.build.version.real_security_patch=§NEW_SPL"
        echo "ro.build.datetime=§NEW_UTC"
        echo "ro.build.flavor=§NEW_DEV-user"
        echo "ro.build.description=§NEW_DEV-user §NEW_ANDROID_REL §NEW_BID §NEW_BID release-keys"
        echo "ro.build.product=§NEW_DEV"
        echo "ro.bootimage.build.date.utc=§NEW_UTC"
        echo "ro.product.board=§NEW_BOARD"
        echo "ro.runtime.firstboot=§NEW_UTC"
        echo "net.bt.name=§NEW_MOD"
        echo "vendor.boot.vbmeta.device_state=locked"
        echo "ro.serialno=§NEW_SERIAL"
        echo "ro.boot.serialno=§NEW_SERIAL"
        echo "ro.com.google.clientidbase=android-§BRAND_LOWER"
        echo "persist.vendor.camera.exif.model=§NEW_MOD"
        echo "persist.vendor.camera.exif.make=§NEW_BRD"
        echo "persist.vendor.camera.sensor.deviceName=s5khm2_ofilm_i"
    } > "§SYS_PROP"
    chmod 0644 "§SYS_PROP"
    log_ok "system.prop ditulis (§MODE_LABEL)"

    for part in system vendor product odm system_ext; do
        if [ -f "/§part/build.prop" ]; then
            mkdir -p "§MOD_DIR/§part"
            cp "/§part/build.prop" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.product.model=.*|ro.product.model=§NEW_MOD|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.product.brand=.*|ro.product.brand=§NEW_BRD|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.product.manufacturer=.*|ro.product.manufacturer=§NEW_BRD|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.product.name=.*|ro.product.name=§NEW_DEV|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.product.device=.*|ro.product.device=§NEW_DEV|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.build.fingerprint=.*|ro.build.fingerprint=§NEW_FGR|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.build.id=.*|ro.build.id=§NEW_BID|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.build.version.security_patch=.*|ro.build.version.security_patch=§NEW_SPL|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.build.version.release=.*|ro.build.version.release=§NEW_ANDROID_REL|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.build.tags=.*|ro.build.tags=release-keys|g" "§MOD_DIR/§part/build.prop"
            sed -i "s|^ro.build.type=.*|ro.build.type=user|g" "§MOD_DIR/§part/build.prop"
            chmod 0644 "§MOD_DIR/§part/build.prop"
            log_ok "bind mount build.prop: /§part"
        fi
    done

    for xml in /system/product/etc/sysconfig/*pixel*.xml \
               /system/product/etc/sysconfig/*nexus*.xml \
               /product/etc/sysconfig/*pixel*.xml \
               /product/etc/sysconfig/*nexus*.xml; do
        if [ -f "§xml" ]; then
            TARGET_XML="§MOD_DIR§xml"
            case "§xml" in
                /product/*|/system_ext/*|/vendor/*)
                    TARGET_XML="§MOD_DIR/system§xml"
                    ;;
            esac
            mkdir -p "§(dirname "§TARGET_XML")"
            cat > "§TARGET_XML" << 'XMLEOF'
<?xml version="1.0" encoding="utf-8"?>
<config>
</config>
XMLEOF
            chmod 0644 "§TARGET_XML"
            log_ok "whiteout xml: §xml"
        fi
    done

    BOOT_SCRIPT="§MOD_DIR/post-fs-data.sh"
    {
        echo "#!/system/bin/sh"
        echo "RP=\"§RP_BIN\""
        echo "\§RP -n ro.build.date.utc \"§NEW_UTC\""
        echo "\§RP -n ro.build.host \"android-build\""
        echo "\§RP -n ro.build.user \"android-build\""
        echo "\§RP -n ro.build.type \"user\""
        echo "\§RP -n ro.build.tags \"release-keys\""
        echo "\§RP -n ro.build.id \"§NEW_BID\""
        echo "\§RP -n ro.build.display.id \"§NEW_BID\""
        echo "\§RP -n ro.build.fingerprint \"§NEW_FGR\""
        echo "\§RP -n ro.build.version.security_patch \"§NEW_SPL\""
        echo "\§RP -n ro.build.version.release \"§NEW_ANDROID_REL\""
        echo "\§RP -n ro.build.version.incremental \"§NEW_BID\""
        echo "\§RP -n ro.build.flavor \"§NEW_DEV-user\""
        echo "\§RP -n ro.build.product \"§NEW_DEV\""
        for PROP in ro.product.model ro.product.odm.model ro.product.product.model ro.product.system.model ro.product.system_ext.model ro.product.vendor.model ro.system.product.model ro.system_ext.product.model ro.odm.product.model ro.vendor.product.model; do
            echo "\§RP -n §PROP \"§NEW_MOD\""
        done
        for PROP in ro.product.brand ro.product.system.brand ro.product.vendor.brand ro.product.odm.brand ro.product.manufacturer ro.product.system.manufacturer ro.product.vendor.manufacturer; do
            echo "\§RP -n §PROP \"§NEW_BRD\""
        done
        for PROP in ro.product.device ro.product.system.device ro.product.vendor.device ro.product.name ro.product.system.name ro.product.vendor.name; do
            echo "\§RP -n §PROP \"§NEW_DEV\""
        done
        for PROP in ro.build.fingerprint ro.system.build.fingerprint ro.vendor.build.fingerprint ro.product.build.fingerprint ro.odm.build.fingerprint ro.system_ext.build.fingerprint ro.bootimage.build.fingerprint; do
            echo "\§RP -n §PROP \"§NEW_FGR\""
        done
        echo "\§RP -n ro.serialno \"§NEW_SERIAL\""
        echo "\§RP -n ro.boot.serialno \"§NEW_SERIAL\""
        echo "\§RP -n ro.product.board \"§NEW_BOARD\""
        echo "\§RP -n net.hostname \"§NEW_MOD\""
        echo "\§RP -n net.bt.name \"§NEW_MOD\""
        echo "\§RP -n ro.com.google.clientidbase \"android-§BRAND_LOWER\""
        echo "\§RP -n ro.boot.verifiedbootstate \"green\""
        echo "\§RP -n ro.boot.flash.locked \"1\""
        echo "\§RP -n ro.boot.vbmeta.device_state \"locked\""
        echo "\§RP -n ro.secure \"1\""
        echo "\§RP -n ro.debuggable \"0\""
        echo "\§RP --delete setupwizard.feature.show_pixel_tos 2>/dev/null"
        echo "for R_PROP in \§(getprop | grep -iE \"pixelexperience|lineage|crdroid|evolution|derpfest|havoc|corvus|nusantara|arrow|ancient|syberia|superior|cherish\" | cut -d'[' -f2 | cut -d']' -f1); do"
        echo "    \§RP --delete \"\§R_PROP\" 2>/dev/null"
        echo "done"
        echo "SSAID_FILE=\"/data/system/users/0/settings_ssaid.xml\""
        echo "if [ -f \"\§SSAID_FILE\" ]; then"
        echo "    cp \"\§SSAID_FILE\" \"/data/adb/sapu_jagat/backup/ssaid_\§(date +%Y%m%d_%H%M%S).xml\""
        if [ -n "§FIXED_USERKEY" ]; then
            echo "    TARGET_USERKEY=\"§FIXED_USERKEY\""
        else
            echo "    TARGET_USERKEY=\§(cat /proc/sys/kernel/random/uuid | tr -d '-' | tr 'a-f' 'A-F' | cut -c1-64)"
        fi
        echo "    sed -i \"s|name=\\\"userkey\\\" value=\\\"[^\\\"]*\\\" package=\\\"android\\\" defaultValue=\\\"[^\\\"]*\\\"|name=\\\"userkey\\\" value=\\\"\§TARGET_USERKEY\\\" package=\\\"android\\\" defaultValue=\\\"\§TARGET_USERKEY\\\"|g\" \"\§SSAID_FILE\""
        echo "fi"
    } > "§BOOT_SCRIPT"
    chmod 755 "§BOOT_SCRIPT"
    log_ok "post-fs-data.sh ditulis"

    cat > "§MOD_DIR/service.sh" << SERVICEEOF
#!/system/bin/sh
export PATH="/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:\§PATH"
RP="§RP_BIN"
LOG="/data/adb/sapu_jagat/genti_hp.log"
QUEUE_FILE="/data/adb/sapu_jagat/restore_queue.conf"

log_svc() { echo "[\§(date '+%Y%m%d %H:%M:%S')] [SVC]  \§1" >> "\§LOG"; }

until [ "\§(getprop sys.boot_completed)" = "1" ]; do sleep 1; done
until cmd package list packages >/dev/null 2>&1; do sleep 1; done
sleep 2

settings put global device_name "§NEW_MOD"
settings put secure bluetooth_name "§NEW_MOD"
settings put system bluetooth_name "§NEW_MOD"
settings put global development_settings_enabled 0
settings put global captive_portal_mode 0
settings put global private_dns_mode off

\§RP -n persist.vendor.camera.exif.model "§NEW_MOD"
\§RP -n persist.vendor.camera.exif.make "§NEW_BRD"
\§RP -n persist.vendor.camera.sensor.deviceName "s5khm2_ofilm_i"
\§RP -n persist.sys.device_name "§NEW_MOD"
\§RP -n persist.sys.timezone "Asia/Jakarta"

GSF_DB="/data/data/com.google.android.gsf/databases/gservices.db"
if [ -f "\§GSF_DB" ]; then
    cp "\§GSF_DB" "/data/adb/sapu_jagat/backup/gservices_\§(date +%Y%m%d_%H%M%S).db"
    sqlite3 "\§GSF_DB" "UPDATE main SET value='§NEW_GSF_DEC' WHERE name='android_id';" 2>/dev/null
    log_svc "GSF ID -> §NEW_GSF_DEC"
fi

SSAID_FILE="/data/system/users/0/settings_ssaid.xml"
TARGETS_FILE="/data/adb/sapu_jagat/targets.txt"

if [ -f "\§QUEUE_FILE" ]; then
    . "\§QUEUE_FILE"
    log_svc "Memulai Restore Queue untuk: \§RESTORE_PKG (\§RESTORE_VAULT)"
    /system/bin/sh /data/adb/sapu_jagat/sapu.sh restore_apply "\§RESTORE_PKG" "\§RESTORE_VAULT" >> "\§LOG" 2>&1
    rm -f "\§QUEUE_FILE"
    log_svc "Restore Queue selesai"
else
    if [ -f "\§TARGETS_FILE" ] && [ -f "\§SSAID_FILE" ]; then
        while IFS= read -r PKG || [ -n "\§PKG" ]; do
            [ -z "\§PKG" ] && continue
            echo "\§PKG" | grep -q '^#' && continue
            if grep -q "package=\"\§PKG\"" "\§SSAID_FILE"; then
                NEW_APP_AID=\§(cat /proc/sys/kernel/random/uuid | tr -d '-' | cut -c1-16)
                sed -i "s|value=\"[^\"]*\" package=\"\§PKG\" defaultValue=\"[^\"]*\"|value=\"\§NEW_APP_AID\" package=\"\§PKG\" defaultValue=\"\§NEW_APP_AID\"|g" "\§SSAID_FILE"
                am force-stop "\§PKG" 2>/dev/null
            fi
        done < "\§TARGETS_FILE"
    fi
fi

ip link set wlan0 down 2>/dev/null
sleep 1
ip link set wlan0 address "§NEW_MAC" 2>/dev/null
sleep 1
ip link set wlan0 up 2>/dev/null
log_svc "service.sh selesai"
SERVICEEOF
    chmod 755 "§MOD_DIR/service.sh"
    log_ok "service.sh ditulis (§MODE_LABEL)"
}

cmd_ganti() {
    echo -e "\n  §{Y}[*] MEMULAI: PERAKITAN IDENTITAS SILUMAN§{NC}"
    log_sep
    log_info "SAPU JAGAT v8.5 - MODE GANTI"

    if [ ! -f "§DEVICES_FILE" ]; then
        echo -e "  §{R}[-] Database §DEVICES_FILE tidak ditemukan!§{NC}"
        exit 1
    fi

    sed -i '/^§/d' "§DEVICES_FILE"
    sed -i 's/\r§//' "§DEVICES_FILE"

    TOTAL_LINES=§(wc -l < "§DEVICES_FILE")
    RANDOM_LINE=§(( (RANDOM % TOTAL_LINES) + 1 ))
    SELECTED_PROFILE=§(sed -n "§{RANDOM_LINE}p" "§DEVICES_FILE")

    IFS='|' read -r NEW_BRD NEW_MOD NEW_DEV NEW_FGR NEW_BID NEW_SDK NEW_SPL <<< "§SELECTED_PROFILE"

    if [ -z "§NEW_MOD" ] || [ -z "§NEW_SPL" ]; then
        echo -e "  §{R}[-] Gagal ekstrak profil! Pastikan 7 kolom§{NC}"
        exit 1
    fi

    NEW_BOARD="§NEW_DEV"
    NEW_SERIAL=§(head -c 50 /dev/urandom | tr -dc 'A-Z0-9' | head -c 10)
    RAND_ADD=§(( (RANDOM % 365) * 86400 ))
    NEW_UTC=§(( 1613769455 + RAND_ADD ))
    NEW_ANDROID_REL=§(echo "§NEW_FGR" | sed 's|.*:\([0-9][^/]*\)/.*|\1|')
    [ -z "§NEW_ANDROID_REL" ] && NEW_ANDROID_REL="10"
    NEW_MAC=§(generate_mac)
    NEW_GSF_ID=§(cat /proc/sys/kernel/random/uuid | tr -d '-' | cut -c1-16)
    NEW_GSF_DEC=§(printf '%d' "0x§{NEW_GSF_ID}" 2>/dev/null || echo "6246136340753801526")
    FIXED_USERKEY=""

    rm -f "§QUEUE_FILE"
    build_spoofer_module "RANDOM"

    detect_rp
    BRAND_LOWER=§(echo "§NEW_BRD" | tr 'A-Z' 'a-z')
    echo -e "\n  §{Y}[*] Menerapkan prop secara LIVE...§{NC}"
    §RP_BIN -n ro.product.model "§NEW_MOD"
    §RP_BIN -n ro.product.brand "§NEW_BRD"
    §RP_BIN -n ro.product.manufacturer "§NEW_BRD"
    §RP_BIN -n ro.product.device "§NEW_DEV"
    §RP_BIN -n ro.product.name "§NEW_DEV"
    §RP_BIN -n ro.build.fingerprint "§NEW_FGR"
    §RP_BIN -n ro.build.id "§NEW_BID"
    §RP_BIN -n ro.build.display.id "§NEW_BID"
    §RP_BIN -n ro.build.version.security_patch "§NEW_SPL"
    §RP_BIN -n ro.build.version.release "§NEW_ANDROID_REL"
    §RP_BIN -n ro.serialno "§NEW_SERIAL"
    §RP_BIN -n ro.boot.serialno "§NEW_SERIAL"
    §RP_BIN -n net.hostname "§NEW_MOD"
    §RP_BIN -n net.bt.name "§NEW_MOD"
    §RP_BIN -n ro.com.google.clientidbase "android-§BRAND_LOWER"

    settings put global device_name "§NEW_MOD"
    settings put global private_dns_mode off

    echo -e "\n  §{G}[+] Identitas : §{W}§NEW_MOD (§NEW_BRD)§{NC}"
    echo -e "  §{G}[+] Serial     : §{W}§NEW_SERIAL§{NC}"
    echo -e "  §{G}[+] GSF ID     : §{W}§NEW_GSF_DEC§{NC}"
    echo -e "  §{G}[+] MAC WiFi   : §{W}§NEW_MAC§{NC}"
    echo -e "\n  §{Y}[!] HP akan reboot otomatis dalam 3 detik...§{NC}"
    sleep 3
    reboot
}

cmd_backup() {
    local PKG=§(echo "§1" | tr -d '[:space:]')
    local PROFILE_NAME=§(echo "§2" | tr ' ' '_' | tr -cd 'A-Za-z0-9_.-')

    if [ -z "§PKG" ] || [ -z "§PROFILE_NAME" ]; then
        echo -e "§{R}Penggunaan: sh §0 backup <package_name> <nama_profil>§{NC}"
        exit 1
    fi

    local DATA_DIR=§(resolve_internal_dir "§PKG")
    if [ -z "§DATA_DIR" ] || [ ! -d "§DATA_DIR" ]; then
        echo -e "§{R}[-] Package §PKG tidak ditemukan di /data/user/0 maupun /data/data!§{NC}"
        exit 1
    fi

    local DEST="§VAULT_DIR/§PKG/§PROFILE_NAME"
    mkdir -p "§DEST"

    echo -e "\n  §{C}[*] MEMULAI BACKUP SNAPSHOT: §PKG -> [§PROFILE_NAME]§{NC}"
    echo -e "  §{W}» Direktori Internal : §DATA_DIR§{NC}"
    am force-stop "§PKG" 2>/dev/null
    killall "§PKG" 2>/dev/null
    sync
    sleep 1

    CUR_BRD=§(getprop ro.product.brand)
    CUR_MOD=§(getprop ro.product.model)
    CUR_DEV=§(getprop ro.product.device)
    CUR_BOARD=§(getprop ro.product.board)
    CUR_FGR=§(getprop ro.build.fingerprint)
    CUR_BID=§(getprop ro.build.id)
    CUR_SDK=§(getprop ro.build.version.sdk)
    CUR_SPL=§(getprop ro.build.version.security_patch)
    CUR_REL=§(getprop ro.build.version.release)
    CUR_SERIAL=§(getprop ro.serialno)
    CUR_UTC=§(getprop ro.build.date.utc)
    CUR_MAC=§(cat /sys/class/net/wlan0/address 2>/dev/null)
    [ -z "§CUR_MAC" ] && CUR_MAC=§(generate_mac)

    GSF_DB="/data/data/com.google.android.gsf/databases/gservices.db"
    CUR_GSF=§(sqlite3 "§GSF_DB" "SELECT value FROM main WHERE name='android_id';" 2>/dev/null)

    SSAID_FILE="/data/system/users/0/settings_ssaid.xml"
    CUR_USERKEY=§(grep 'package="android"' "§SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)
    CUR_APP_SSAID=§(grep "package=\"§PKG\"" "§SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)
    CUR_GMS_SSAID=§(grep 'package="com.google.android.gms"' "§SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)
    CUR_VENDING_SSAID=§(grep 'package="com.android.vending"' "§SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)
    CUR_GSF_SSAID=§(grep 'package="com.google.android.gsf"' "§SSAID_FILE" 2>/dev/null | grep -o 'value="[^"]*"' | cut -d'"' -f2)

    VER_CODE=§(dumpsys package "§PKG" 2>/dev/null | grep -m1 "versionCode=" | sed 's/.*versionCode=\([0-9]*\).*/\1/')

    cat > "§DEST/identity.env" << EOF
# Snapshot Identitas dibuat pada §(date '+%Y-%m-%d %H:%M:%S')
NEW_BRD="§CUR_BRD"
NEW_MOD="§CUR_MOD"
NEW_DEV="§CUR_DEV"
NEW_BOARD="§CUR_BOARD"
NEW_FGR="§CUR_FGR"
NEW_BID="§CUR_BID"
NEW_SDK="§CUR_SDK"
NEW_SPL="§CUR_SPL"
NEW_ANDROID_REL="§CUR_REL"
NEW_SERIAL="§CUR_SERIAL"
NEW_UTC="§CUR_UTC"
NEW_MAC="§CUR_MAC"
NEW_GSF_DEC="§CUR_GSF"
FIXED_USERKEY="§CUR_USERKEY"
BACKUP_APP_SSAID="§CUR_APP_SSAID"
BACKUP_GMS_SSAID="§CUR_GMS_SSAID"
BACKUP_VENDING_SSAID="§CUR_VENDING_SSAID"
BACKUP_GSF_SSAID="§CUR_GSF_SSAID"
BACKUP_VER_CODE="§VER_CODE"
EOF
    echo -e "  §{G}[+] Identitas & 3 SSAID Google tersimpan (Model: §CUR_MOD)§{NC}"

    ADID_PREF="/data/data/com.google.android.gms/shared_prefs/adid_settings.xml"
    if [ -f "§ADID_PREF" ]; then
        cp "§ADID_PREF" "§DEST/adid_settings.xml"
        echo -e "  §{G}[+] Advertising ID GMS tersimpan§{NC}"
    fi

    rm -f "§DEST"/*.apk
    for apk_path in §(pm path "§PKG" 2>/dev/null | cut -d':' -f2 | tr -d '\r'); do
        [ -f "§apk_path" ] && cp "§apk_path" "§DEST/"
    done
    echo -e "  §{G}[+] File APK tersimpan (versionCode: §VER_CODE)§{NC}"

    echo -e "  §{W}» Mengarsipkan internal data (internal.tar.gz)...§{NC}"
    if archive_folder_safe "§DATA_DIR" "§DEST/internal.tar.gz" "1"; then
        INT_SIZE=§(du -h "§DEST/internal.tar.gz" 2>/dev/null | cut -f1)
        echo -e "  §{G}[+] Internal data tersimpan: internal.tar.gz (§INT_SIZE)§{NC}"
        log_ok "internal.tar.gz berhasil dibuat (§INT_SIZE) untuk §PKG"
    else
        echo -e "  §{R}[-] GAGAL membuat internal.tar.gz! Detail error:§{NC}"
        [ -f "§DEST/internal.tar.gz.err" ] && cat "§DEST/internal.tar.gz.err"
        log_fail "Gagal membuat internal.tar.gz untuk §PKG"
        exit 1
    fi

    if [ -d "/data/user_de/0/§PKG" ]; then
        if archive_folder_safe "/data/user_de/0/§PKG" "§DEST/user_de.tar.gz" "1"; then
            DE_SIZE=§(du -h "§DEST/user_de.tar.gz" 2>/dev/null | cut -f1)
            echo -e "  §{G}[+] Device-Encrypted data tersimpan: user_de.tar.gz (§DE_SIZE)§{NC}"
        fi
    fi

    EXT_SRC=""
    if [ -d "/data/media/0/Android/data/§PKG" ]; then
        EXT_SRC="/data/media/0/Android/data/§PKG"
    elif [ -d "/sdcard/Android/data/§PKG" ]; then
        EXT_SRC="/sdcard/Android/data/§PKG"
    fi
    if [ -n "§EXT_SRC" ]; then
        echo -e "  §{W}» Mengarsipkan external data (external.tar.gz)...§{NC}"
        if archive_folder_safe "§EXT_SRC" "§DEST/external.tar.gz" "0"; then
            EXT_SIZE=§(du -h "§DEST/external.tar.gz" 2>/dev/null | cut -f1)
            echo -e "  §{G}[+] External data tersimpan: external.tar.gz (§EXT_SIZE)§{NC}"
        fi
    fi

    sync
    log_ok "BACKUP SELESAI: §PKG [§PROFILE_NAME]"
    echo -e "\n  §{G}[✓] Backup Snapshot tuntas di: §DEST§{NC}"
}

cmd_restore() {
    local PKG=§(echo "§1" | tr -d '[:space:]')
    local PROFILE_NAME=§(echo "§2" | tr -d '\r\n')
    local MODE_OPT="§3"

    if [ -z "§PKG" ] || [ -z "§PROFILE_NAME" ]; then
        echo -e "§{R}Penggunaan: sh §0 restore <package_name> <nama_profil> [noreboot]§{NC}"
        exit 1
    fi

    local SRC="§VAULT_DIR/§PKG/§PROFILE_NAME"
    if [ ! -f "§SRC/identity.env" ]; then
        echo -e "§{R}[-] Profil backup tidak ditemukan di: §SRC§{NC}"
        exit 1
    fi

    if [ "§MODE_OPT" = "noreboot" ]; then
        echo -e "\n  §{C}[*] MEMULAI FAST RESTORE DATA (TANPA REBOOT): §PKG <- [§PROFILE_NAME]§{NC}"
        . "§SRC/identity.env"
        detect_rp
        §RP_BIN -n ro.product.model "§NEW_MOD" 2>/dev/null
        §RP_BIN -n ro.product.brand "§NEW_BRD" 2>/dev/null
        §RP_BIN -n ro.product.manufacturer "§NEW_BRD" 2>/dev/null
        §RP_BIN -n ro.product.device "§NEW_DEV" 2>/dev/null
        §RP_BIN -n ro.build.fingerprint "§NEW_FGR" 2>/dev/null
        cmd_restore_apply "§PKG" "§SRC"
        echo -e "\n  §{G}[✓] Fast Restore Data & Live Prop selesai tanpa reboot!§{NC}"
        return 0
    fi

    echo -e "\n  §{C}[*] MEMULAI FULL RESTORE IDENTITAS + DATA: §PKG <- [§PROFILE_NAME]§{NC}"
    log_sep
    log_info "RESTORE PREPARE: §PKG [§PROFILE_NAME]"

    . "§SRC/identity.env"
    cat > "§QUEUE_FILE" << EOF
RESTORE_PKG="§PKG"
RESTORE_VAULT="§SRC"
EOF
    build_spoofer_module "RESTORE:§PROFILE_NAME"
    cmd_restore_apply "§PKG" "§SRC"

    echo -e "  §{G}[+] Modul spoofer dikunci ke profil: §NEW_MOD (§NEW_BRD)§{NC}"
    echo -e "  §{G}[+] Target SSAID  : §BACKUP_APP_SSAID§{NC}"
    echo -e "  §{G}[+] Internal Data & Antrean Boot siap!§{NC}"
    echo -e "\n  §{Y}[!] HP akan reboot otomatis dalam 3 detik...§{NC}"
    sync
    sleep 3
    reboot
}

cmd_list() {
    echo -e "\n  §{C}=== DAFTAR BACKUP DI VAULT ===§{NC}"
    for pkg_dir in "§VAULT_DIR"/*; do
        [ -d "§pkg_dir" ] || continue
        echo -e "  §{Y}Package: §(basename "§pkg_dir")§{NC}"
        for prof_dir in "§pkg_dir"/*; do
            [ -d "§prof_dir" ] || continue
            P_NAME=§(basename "§prof_dir")
            if [ -f "§prof_dir/identity.env" ]; then
                MOD_INFO=§(grep '^NEW_MOD=' "§prof_dir/identity.env" | cut -d'"' -f2)
                if [ -s "§prof_dir/internal.tar.gz" ]; then
                    TAR_SZ=§(du -h "§prof_dir/internal.tar.gz" 2>/dev/null | cut -f1)
                    echo -e "    §{G}• §P_NAME§{NC} (§{W}§MOD_INFO§{NC}) [internal.tar.gz: §{G}§TAR_SZ§{NC}]"
                else
                    echo -e "    §{G}• §P_NAME§{NC} (§{W}§MOD_INFO§{NC}) [§{R}TANPA INTERNAL TAR§{NC}]"
                fi
            fi
        done
    done
}

case "§1" in
    ganti)
        cmd_ganti
        ;;
    backup)
        cmd_backup "§2" "§3"
        ;;
    restore)
        cmd_restore "§2" "§3" "§4"
        ;;
    restore_data)
        cmd_restore "§2" "§3" "noreboot"
        ;;
    restore_apply)
        cmd_restore_apply "§2" "§3"
        ;;
    list)
        cmd_list
        ;;
    *)
        echo -e "\n§{C}SAPU JAGAT v8.5 - Identity & App Vault§{NC}"
        echo -e "Penggunaan:"
        echo -e "  §{G}sh §0 ganti§{NC}                             -> Generate identitas HP acak baru & reboot"
        echo -e "  §{G}sh §0 backup <pkg> <nama_akun>§{NC}          -> Backup identitas aktif + APK + internal.tar.gz"
        echo -e "  §{G}sh §0 restore <pkg> <nama_akun>§{NC}         -> Full Restore identitas + data & reboot"
        echo -e "  §{G}sh §0 restore_data <pkg> <nama_akun>§{NC}    -> Fast Restore data + live prop tanpa reboot"
        echo -e "  §{G}sh §0 list§{NC}                              -> Lihat daftar akun & ukuran internal.tar.gz\n"
        ;;
esac
    """.trimIndent().replace("§", "$")

    val cleanerShContent = """
#!/system/bin/sh
# ============================================================
# ANDROID CLEANER - MODULAR v2.3 (FINAL)
# ============================================================
export PATH="/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:§PATH"

G='\033[1;32m'
R='\033[1;31m'
Y='\033[1;33m'
C='\033[1;36m'
N='\033[0m'

log()  { echo -e "§{C}[INFO]§{N} §1"; }
ok()   { echo -e "§{G}[OK]§{N}   §1"; }
warn() { echo -e "§{Y}[WARN]§{N} §1"; }
fail() { echo -e "§{R}[FAIL]§{N} §1"; }

safe_rm() {
    case "§1" in
        ""|"/"|"/data"|"/system"|"/vendor"|"/storage"|"/storage/emulated"|"/storage/emulated/0"|"/data/media"|"/data/media/0")
            fail "Diblokir (path vital): §1"
            return 1
            ;;
    esac
    if [ -e "§1" ] || [ -L "§1" ] || [ -d "§1" ]; then
        rm -rf "§1" && ok "Dihapus: §1" || fail "Gagal hapus: §1"
    fi
}

require_root() {
    if [ "§(id -u)" != "0" ]; then
        fail "Script ini memerlukan akses root."
        exit 1
    fi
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
    for pkg in §APPS; do
        am force-stop "§pkg" >/dev/null 2>&1
        pm clear "§pkg" >/dev/null 2>&1 && ok "Cleared: §pkg"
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
        safe_rm "§dir"
    done
}

clear_targets() {
    TARGET_FILE="/data/adb/sapu_jagat/targets.txt"
    if [ ! -f "§TARGET_FILE" ]; then
        warn "targets.txt tidak ditemukan, skip."
        return
    fi
    log "Membaca target dari: §TARGET_FILE"
    sed -i '/^§/d' "§TARGET_FILE"
    sed -i 's/\r§//' "§TARGET_FILE"
    while read -r RAW_APP || [ -n "§RAW_APP" ]; do
        [ -z "§RAW_APP" ] && continue
        echo "§RAW_APP" | grep -q "^#" && continue
        TARGET_APP=§(echo "§RAW_APP" | tr -d '[:space:]')
        log "Membedah target: §TARGET_APP"
        am force-stop "§TARGET_APP" >/dev/null 2>&1
        pm clear "§TARGET_APP" </dev/null >/dev/null 2>&1
        safe_rm "/data/data/§TARGET_APP/files"
        safe_rm "/data/data/§TARGET_APP/databases"
        safe_rm "/data/data/§TARGET_APP/shared_prefs"
        safe_rm "/data/data/§TARGET_APP/cache"
        safe_rm "/data/data/§TARGET_APP/code_cache"
        safe_rm "/data/data/§TARGET_APP/app_webview"
        safe_rm "/data/user_de/0/§TARGET_APP"
        safe_rm "/data/media/0/Android/data/§TARGET_APP"
        safe_rm "/data/media/0/Android/media/§TARGET_APP"
        safe_rm "/data/misc/profiles/cur/0/§TARGET_APP"
        safe_rm "/data/misc/profiles/ref/§TARGET_APP"
        APP_BASE_DIR=§(find /data/app/ -maxdepth 2 -name "§{TARGET_APP}-*" -type d 2>/dev/null)
        if [ -n "§APP_BASE_DIR" ] && [ -d "§APP_BASE_DIR" ]; then
            safe_rm "§APP_BASE_DIR/oat"
        fi
        ok "Selesai target: §TARGET_APP"
    done < "§TARGET_FILE"
}

wipe_identity_and_gaid() {
    log "Menghancurkan identitas perangkat (GAID, SSAID, MediaDrm, Accounts)..."
    am force-stop com.google.android.gms >/dev/null 2>&1
    am force-stop com.google.android.gsf >/dev/null 2>&1
    safe_rm "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml"
    safe_rm "/data/user_de/0/com.google.android.gms/shared_prefs/adid_settings.xml"
    for adid_db in /data/data/com.google.android.gms/databases/adid*; do
        safe_rm "§adid_db"
    done
    safe_rm "/data/system/users/0/settings_ssaid.xml"
    safe_rm "/data/system/users/0/registered_services"
    for drm_item in /data/mediadrm/*; do
        safe_rm "§drm_item"
    done
    safe_rm "/data/misc/keystore/user_0"
    for acc_db in /data/system_ce/0/accounts_ce.db* /data/system_de/0/accounts_de.db* /data/system/users/0/accounts.db*; do
        safe_rm "§acc_db"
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
    for path in /data/cache /data/dalvik-cache /data/clipboard /data/log /data/mlog /data/anr /data/tombstones /data/dontpanic /data/kernelpanics /data/last_alog /data/last_kmsg /data/local/tmp /data/system/dropbox /data/system/usagestats /data/system/graphicsstats /data/system/package_cache /data/system/recent_tasks /data/system/job /data/system/sync; do
        safe_rm "§path"
    done
    for wpath in /cache/*.apk /cache/*.tmp /data/backup/pending/*.tmp /data/*.log; do
        safe_rm "§wpath"
    done
    mount -o ro,remount / 2>/dev/null
    ok "Cache sistem & tracker selesai dibersihkan."
}

clear_storage_junk() {
    log "Membersihkan storage & file tersembunyi..."
    for path in /storage/emulated/0/cache /storage/emulated/0/LOST.DIR /storage/emulated/0/.UTSystemConfig /storage/emulated/0/.Uc2UTSystemConfig /storage/emulated/0/.Uc2DataStorage /storage/emulated/0/.gs_fs0 /storage/emulated/0/.gs_file /storage/emulated/0/.face /storage/emulated/0/.DataStorage /storage/emulated/0/.config /storage/emulated/0/.com.taobao.dp /storage/emulated/0/.cri /storage/emulated/0/.mixplorer /storage/emulated/0/Tencent /storage/emulated/0/NikGapps /storage/emulated/0/fufufush /storage/emulated/0/MT2 /data/media/0/Tencent /data/media/0/backups /data/media/0/SystemVolumeInformation; do
        safe_rm "§path"
    done
    for HIDDEN_PATH in /data/media/0/.*; do
        HIDDEN_NAME=§(basename "§HIDDEN_PATH")
        [ "§HIDDEN_NAME" = "." ] || [ "§HIDDEN_NAME" = ".." ] && continue
        safe_rm "§HIDDEN_PATH"
    done
    for SUB_HIDDEN in /data/media/0/Download/.* /data/media/0/Documents/.* /data/media/0/Android/data/.*; do
        SUB_NAME=§(basename "§SUB_HIDDEN")
        [ "§SUB_NAME" = "." ] || [ "§SUB_NAME" = ".." ] && continue
        safe_rm "§SUB_HIDDEN"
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
    WLAN_IFACE=§(ls /sys/class/net | grep -E "^wlan[0-9]" | head -n 1)
    if [ -n "§WLAN_IFACE" ]; then
        ok "Flush DNS WiFi: §WLAN_IFACE"
        ndc resolver flushif "§WLAN_IFACE" 2>/dev/null
    fi
    CELL_IFACE=§(ls /sys/class/net | grep -E "rmnet_data[0-9]|rmnet[0-9]|ccmni[0-9]|pdp[0-9]" | head -n 1)
    if [ -n "§CELL_IFACE" ]; then
        ok "Flush DNS Seluler: §CELL_IFACE"
        ndc resolver flushif "§CELL_IFACE" 2>/dev/null
    fi
    start statsd 2>/dev/null
    ok "Network wipe, DHCP & DNS flush selesai."
}

main() {
    require_root
    echo ""
    echo "  ANDROID CLEANER - MODULAR v2.3"
    echo "  Waktu: §(date)"
    echo ""
    network_isolate_on
    wipe_core_apps
    clear_targets
    wipe_identity_and_gaid
    clear_location_and_bloatware
    clear_system_cache
    clear_storage_junk
    clear_network
    network_isolate_off
    echo ""
    echo "[✓] PEMBERSIHAN SELESAI - TERMINAL STERIL"
}

case "§1" in
    net_on) network_isolate_on ;;
    net_off) network_isolate_off ;;
    core) wipe_core_apps ;;
    targets) clear_targets ;;
    gaid) wipe_identity_and_gaid ;;
    analytics) clear_location_and_bloatware ;;
    cache) clear_system_cache ;;
    storage) clear_storage_junk ;;
    network) clear_network ;;
    *) main ;;
esac
    """.trimIndent().replace("§", "$")

    val repairShContent = """
#!/system/bin/sh
G='\033[1;32m'
C='\033[1;36m'
N='\033[0m'

log() { echo -e "§{C}[INFO]§{N} §1"; }
ok()  { echo -e "§{G}[OK]§{N}   §1"; }

repair() {
    log "Menghentikan & membersihkan aplikasi inti, browser, dan WebView..."
    APPS="
        com.android.webview
        com.google.android.webview
        com.android.chrome
        com.evo.browser
        com.android.location.fused
    "
    for pkg in §APPS; do
        am force-stop "§pkg" >/dev/null 2>&1
        pm clear "§pkg" >/dev/null 2>&1 && ok "Cleared: §pkg"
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
}

repair
cache
echo "[!] Reboot dalam 4 detik..."
sleep 4
reboot
    """.trimIndent().replace("§", "$")

    val gantiDeviceShContent = """
#!/system/bin/sh
# Script Pemanggil: Generate Identitas Baru
sh /data/adb/sapu_jagat/sapu.sh ganti
    """.trimIndent()

    val backupShContent = """
#!/system/bin/sh
CONF_FILE="/data/adb/sapu_jagat/widget_target.conf"
if [ -n "§1" ]; then
    PKG="§1"
elif [ -f "§CONF_FILE" ]; then
    PKG=§(head -n 1 "§CONF_FILE" | tr -d '\r\n ')
fi
[ -z "§PKG" ] && PKG="com.clipbonus.easyreward"

VAULT_PKG="/data/adb/sapu_jagat/vaults/§PKG"
COUNT=§(ls -1 "§VAULT_PKG" 2>/dev/null | wc -l)
NEXT_NUM=§(printf "%02d" §((COUNT + 1)))
AUTO_NAME="akun_§{NEXT_NUM}_§(date '+%Y%m%d_%H%M')"

echo "[*] Target Package : §PKG"
echo "[*] Nama Otomatis  : §AUTO_NAME"

sh /data/adb/sapu_jagat/sapu.sh backup "§PKG" "§AUTO_NAME"
    """.trimIndent().replace("§", "$")

    val restoreShContent = """
#!/system/bin/sh
CONF_FILE="/data/adb/sapu_jagat/widget_target.conf"
if [ -n "§1" ]; then
    PKG="§1"
elif [ -f "§CONF_FILE" ]; then
    PKG=§(head -n 1 "§CONF_FILE" | tr -d '\r\n ')
fi
[ -z "§PKG" ] && PKG="com.clipbonus.easyreward"

VAULT_PKG="/data/adb/sapu_jagat/vaults/§PKG"
PROFILES=§(ls -1 "§VAULT_PKG" 2>/dev/null)

if [ -z "§PROFILES" ]; then
    echo "[-] Belum ada backup tersimpan untuk: §PKG"
    exit 1
fi

echo "=========================================="
echo " PILIH PROFIL RESTORE: §PKG"
echo "=========================================="

i=1
for prof in §PROFILES; do
    MOD=§(grep '^NEW_MOD=' "§VAULT_PKG/§prof/identity.env" 2>/dev/null | cut -d'"' -f2)
    TAR_INFO="NO-TAR"
    if [ -s "§VAULT_PKG/§prof/internal.tar.gz" ]; then
        TAR_INFO=§(du -h "§VAULT_PKG/§prof/internal.tar.gz" 2>/dev/null | cut -f1)
    fi
    echo "  [§i] §prof  (§MOD | Data: §TAR_INFO)"
    eval "PROF_§i=\"§prof\""
    i=§((i + 1))
done

echo "------------------------------------------"
printf "Masukkan nomor pilihan [1-§((i - 1))]: "
read -r PILIHAN

eval "SELECTED_PROF=\§PROF_§PILIHAN"

if [ -z "§SELECTED_PROF" ]; then
    echo "[-] Pilihan tidak valid!"
    exit 1
fi

echo "[*] Memproses restore untuk: §SELECTED_PROF..."
sh /data/adb/sapu_jagat/sapu.sh restore "§PKG" "§SELECTED_PROF"
    """.trimIndent().replace("§", "$")

    val listBackupShContent = """
#!/system/bin/sh
# Script Pemanggil: Lihat Semua Daftar Backup & Ukuran internal.tar.gz
sh /data/adb/sapu_jagat/sapu.sh list
    """.trimIndent()

    val allBuiltinScripts = listOf(
        BuiltinScriptItem("sapu.sh", "Sapu Jagat v8.5 (Core)", "Sapu Jagat", "Engine utama Ganti HP, Spoofer, Fixed internal.tar.gz Backup & Restore", sapuShContent, true),
        BuiltinScriptItem("ganti_device.sh", "Ganti Device (Acak)", "Sapu Jagat", "Generate identitas HP acak baru & auto-reboot 3 detik", gantiDeviceShContent, true),
        BuiltinScriptItem("backup.sh", "Backup Snapshot Auto", "Sapu Jagat", "Backup otomatis identitas + APK + internal.tar.gz", backupShContent, true),
        BuiltinScriptItem("restore.sh", "Restore Interaktif", "Sapu Jagat", "Pilih nomor profil dari vault secara interaktif & restore", restoreShContent, true),
        BuiltinScriptItem("list_backup.sh", "List Vault Backup", "Sapu Jagat", "Menampilkan semua profil akun & ukuran internal.tar.gz di Vault", listBackupShContent, true),
        BuiltinScriptItem("crottt_v3_noreboot.sh", "Android Cleaner v2.3", "Cleaner", "Deep wipe WebView, GAID, SSAID, MediaDrm, Cache & DNS flush", cleanerShContent, true),
        BuiltinScriptItem("repair.sh", "Quick Repair & Reboot", "Cleaner", "Reset WebView, Chrome, Location & Dalvik Cache lalu reboot", repairShContent, true)
    )

    fun syncToWorkDir() {
        Shell.cmd("mkdir -p \"$WORK_DIR\" \"$WORK_DIR/vaults\" \"$WORK_DIR/backup\"").exec()
        val currentVer = Shell.cmd("cat \"$VERSION_STAMP\" 2>/dev/null").exec().out.firstOrNull()?.trim() ?: ""
        val needEngineUpgrade = currentVer != ENGINE_VERSION

        for (item in allBuiltinScripts) {
            val targetPath = "$WORK_DIR/${item.fileName}"
            val exists = Shell.cmd("[ -f \"$targetPath\" ] && echo YES || echo NO").exec().out.firstOrNull() == "YES"
            if (!exists || (needEngineUpgrade && item.forceUpdateOnUpgrade)) {
                writeRootFile(targetPath, item.content)
            }
        }

        val devExists = Shell.cmd("[ -f \"$WORK_DIR/devices.txt\" ] && echo YES || echo NO").exec().out.firstOrNull() == "YES"
        if (!devExists) {
            writeRootFile("$WORK_DIR/devices.txt", defaultDevicesList)
        }

        val tgtExists = Shell.cmd("[ -f \"$WORK_DIR/targets.txt\" ] && echo YES || echo NO").exec().out.firstOrNull() == "YES"
        if (!tgtExists) {
            writeRootFile("$WORK_DIR/targets.txt", defaultTargetsList)
        }

        val wTargetExists = Shell.cmd("[ -f \"$WIDGET_TARGET_CONF\" ] && echo YES || echo NO").exec().out.firstOrNull() == "YES"
        if (!wTargetExists) {
            writeRootFile(WIDGET_TARGET_CONF, DEFAULT_TARGET_PKG)
        }

        if (needEngineUpgrade) {
            writeRootFile(VERSION_STAMP, ENGINE_VERSION)
        }
    }

    fun getActiveWidgetTarget(): String {
        val pkg = Shell.cmd("head -n 1 \"$WIDGET_TARGET_CONF\" 2>/dev/null").exec().out.firstOrNull()?.trim()
        return if (!pkg.isNullOrBlank()) pkg else DEFAULT_TARGET_PKG
    }

    fun setActiveWidgetTarget(pkg: String) {
        val clean = pkg.trim()
        if (clean.isNotBlank()) {
            writeRootFile(WIDGET_TARGET_CONF, clean)
        }
    }

    fun countVaultProfilesForPkg(pkg: String): Int {
        val out = Shell.cmd("ls -1 \"$WORK_DIR/vaults/$pkg\" 2>/dev/null").exec().out
        return out.count { it.isNotBlank() }
    }

    fun writeRootFile(path: String, content: String) {
        val clean = content.replace("\r\n", "\n")
        val parentDir = path.substringBeforeLast('/', WORK_DIR)
        val tmp = File.createTempFile("kt_script_", ".tmp")
        try {
            tmp.writeText(clean, Charsets.UTF_8)
            Shell.cmd(
                "mkdir -p \"$parentDir\"",
                "cp \"${tmp.absolutePath}\" \"$path\"",
                "chmod 755 \"$path\""
            ).exec()
        } finally {
            tmp.delete()
        }
    }

    fun readRootFile(path: String): String {
        val res = Shell.cmd("cat \"$path\" 2>/dev/null").exec()
        return res.out.joinToString("\n")
    }
}