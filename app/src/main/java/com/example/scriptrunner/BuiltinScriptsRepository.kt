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

data class DevicePreset(
    val brand: String,
    val model: String,
    val device: String,
    val fingerprint: String,
    val buildId: String,
    val sdk: String,
    val spl: String
)

object BuiltinScriptsRepository {
    const val WORK_DIR = "/data/adb/sapu_jagat"
    const val ONLINE_TXT_DIR = "$WORK_DIR/online_txt"
    const val ENGINE_VERSION = "2.7.0-r2"
    const val VERSION_STAMP = "$WORK_DIR/.kimtool_engine_ver"
    const val WIDGET_TARGET_CONF = "$WORK_DIR/widget_target.conf"
    const val DEFAULT_TARGET_PKG = "ovo.id"

    val spooferPresets = listOf(
        DevicePreset("Samsung", "SM-S928B (Galaxy S24 Ultra)", "e3q", "samsung/e3qxxx/e3q:14/UP1A.231005.007/S928BXXS3AXGF:user/release-keys", "UP1A.231005.007", "34", "2024-08-01"),
        DevicePreset("Samsung", "SM-S918B (Galaxy S23 Ultra)", "dm3q", "samsung/dm3qxxx/dm3q:13/TP1A.220624.014/S918BXXS3AWGJ:user/release-keys", "TP1A.220624.014", "33", "2023-08-01"),
        DevicePreset("Samsung", "SM-A546E (Galaxy A54 5G)", "a54x", "samsung/a54xxx/a54x:13/TP1A.220624.014/A546EXXU2AWC6:user/release-keys", "TP1A.220624.014", "33", "2023-04-01"),
        DevicePreset("Samsung", "SM-A528B (Galaxy A52s 5G)", "a52sxq", "samsung/a52sxqxx/a52sxq:13/TP1A.220624.014/A528BXXS4EWH1:user/release-keys", "TP1A.220624.014", "33", "2023-08-01"),
        DevicePreset("Samsung", "SM-G991B (Galaxy S21 5G)", "o1s", "samsung/o1sxxx/o1s:13/TP1A.220624.014/G991BXXS9EWH3:user/release-keys", "TP1A.220624.014", "33", "2023-08-01"),
        DevicePreset("Samsung", "SM-A346E (Galaxy A34 5G)", "a34x", "samsung/a34xxx/a34x:13/TP1A.220624.014/A346EXXU4AWG6:user/release-keys", "TP1A.220624.014", "33", "2023-07-01"),
        DevicePreset("Xiaomi", "Xiaomi 14 Pro", "shennong", "Xiaomi/shennong_global/shennong:14/UKQ1.230804.001/V816.0.9.0.UNBMIXM:user/release-keys", "UKQ1.230804.001", "34", "2024-06-01"),
        DevicePreset("Xiaomi", "Xiaomi 13 Pro", "nuwa", "Xiaomi/nuwa_global/nuwa:13/TKQ1.220905.001/V14.0.9.0.TMBMIXM:user/release-keys", "TKQ1.220905.001", "33", "2023-08-01"),
        DevicePreset("Xiaomi", "Xiaomi 12T Pro", "diting", "Xiaomi/diting_global/diting:13/TKQ1.220829.002/V14.0.5.0.TLFMIXM:user/release-keys", "TKQ1.220829.002", "33", "2023-07-01"),
        DevicePreset("Xiaomi", "Redmi Note 13 Pro", "garnet", "Redmi/garnet_global/garnet:13/TKQ1.221114.001/V14.0.6.0.TNRMIXM:user/release-keys", "TKQ1.221114.001", "33", "2024-01-01"),
        DevicePreset("Xiaomi", "Redmi Note 12", "topaz", "Redmi/topaz_global/topaz:13/TKQ1.221114.001/V14.0.4.0.TMGMIXM:user/release-keys", "TKQ1.221114.001", "33", "2023-07-01"),
        DevicePreset("Xiaomi", "Redmi Note 10 Pro", "sweet", "Redmi/sweet_global/sweet:12/SKQ1.210908.001/V13.0.14.0.SKFMIXM:user/release-keys", "SKQ1.210908.001", "31", "2022-09-01"),
        DevicePreset("POCO", "POCO F5", "marble", "POCO/marble_global/marble:13/TKQ1.221114.001/V14.0.7.0.TMRMIXM:user/release-keys", "TKQ1.221114.001", "33", "2023-09-01"),
        DevicePreset("POCO", "POCO X6 Pro 5G", "duchamp", "POCO/duchamp_global/duchamp:14/UP1A.230905.011/V816.0.8.0.UNLMIXM:user/release-keys", "UP1A.230905.011", "34", "2024-05-01"),
        DevicePreset("POCO", "POCO X5 Pro 5G", "redwood", "POCO/redwood_global/redwood:13/TKQ1.221114.001/V14.0.3.0.TMSMIXM:user/release-keys", "TKQ1.221114.001", "33", "2023-08-01"),
        DevicePreset("POCO", "POCO X3 Pro", "vayu", "POCO/vayu_global/vayu:12/SKQ1.211006.001/V13.0.5.0.SJUMIXM:user/release-keys", "SKQ1.211006.001", "31", "2022-08-01"),
        DevicePreset("OPPO", "CPH2525 (Reno10 5G)", "OP573DL1", "OPPO/CPH2525/OP573DL1:13/TP1A.220905.001/1689151230:user/release-keys", "TP1A.220905.001", "33", "2023-07-05"),
        DevicePreset("OPPO", "CPH2451 (Reno8 T 5G)", "OP5685L1", "OPPO/CPH2451/OP5685L1:13/TP1A.220905.001/1678274410:user/release-keys", "TP1A.220905.001", "33", "2023-03-05"),
        DevicePreset("OPPO", "CPH2219 (OPPO A74)", "OP4F2F", "OPPO/CPH2219/OP4F2F:11/RP1A.200720.011/1638862598916:user/release-keys", "RP1A.200720.011", "30", "2021-12-05"),
        DevicePreset("Vivo", "V2250 (Vivo V27 5G)", "PD2269F_EX", "vivo/PD2269F_EX/PD2269F_EX:13/TP1A.220624.014/compiler06181210:user/release-keys", "TP1A.220624.014", "33", "2023-06-01"),
        DevicePreset("Vivo", "V2310 (Vivo V29 5G)", "PD2309F_EX", "vivo/PD2309F_EX/PD2309F_EX:13/TP1A.220624.014/compiler09141812:user/release-keys", "TP1A.220624.014", "33", "2023-09-01"),
        DevicePreset("Vivo", "V2227A (Vivo Y35)", "PD2227F_EX", "vivo/PD2227F_EX/PD2227F_EX:13/TP1A.220624.014/compiler02141920:user/release-keys", "TP1A.220624.014", "33", "2023-02-01"),
        DevicePreset("Realme", "RMX3771 (Realme 11 Pro)", "RE58C2L1", "realme/RMX3771/RE58C2L1:13/TP1A.220905.001/R.1198712_21:user/release-keys", "TP1A.220905.001", "33", "2023-08-05"),
        DevicePreset("Realme", "RMX3630 (Realme 10)", "RE58B9L1", "realme/RMX3630/RE58B9L1:13/TP1A.220905.001/R.1172427_3669:user/release-keys", "TP1A.220905.001", "33", "2023-05-05"),
        DevicePreset("Realme", "RMX3085 (Realme 8)", "RMX3085L1", "realme/RMX3085/RMX3085L1:12/SP1A.210812.016/Q.202207261745:user/release-keys", "SP1A.210812.016", "31", "2022-07-05"),
        DevicePreset("Infinix", "Infinix X6739 (GT 10 Pro)", "Infinix-X6739", "Infinix/X6739-GL/Infinix-X6739:13/TP1A.220624.014/230810V920:user/release-keys", "TP1A.220624.014", "33", "2023-08-05"),
        DevicePreset("Infinix", "Infinix X678B (Note 30)", "Infinix-X678B", "Infinix/X678B-OP/Infinix-X678B:13/TP1A.220624.014/230512V540:user/release-keys", "TP1A.220624.014", "33", "2023-05-05"),
        DevicePreset("Tecno", "TECNO-LH8n (Pova 5 Pro)", "TECNO-LH8n", "TECNO/LH8n-GL/TECNO-LH8n:13/TP1A.220624.014/230816V612:user/release-keys", "TP1A.220624.014", "33", "2023-08-05"),
        DevicePreset("Tecno", "TECNO-CK7n (Camon 20 Pro)", "TECNO-CK7n", "TECNO/CK7n-GL/TECNO-CK7n:13/TP1A.220624.014/230619V420:user/release-keys", "TP1A.220624.014", "33", "2023-06-05"),
        DevicePreset("Asus", "ASUS_AI2202 (Zenfone 9)", "ASUS_AI2202", "asus/WW_AI2202/ASUS_AI2202:13/TKQ1.220807.001/33.0804.2060.142:user/release-keys", "TKQ1.220807.001", "33", "2023-07-05"),
        DevicePreset("Asus", "ASUS_I005DA (ROG Phone 5)", "ASUS_I005_1", "asus/WW_I005D/ASUS_I005_1:12/SKQ1.210821.001/31.1010.0410.132:user/release-keys", "SKQ1.210821.001", "31", "2022-08-05"),
        DevicePreset("Google", "Pixel 8 Pro", "husky", "google/husky/husky:14/AP2A.240805.005/12025142:user/release-keys", "AP2A.240805.005", "34", "2024-08-05"),
        DevicePreset("Google", "Pixel 7 Pro", "cheetah", "google/cheetah/cheetah:13/TQ3A.230805.001/10316531:user/release-keys", "TQ3A.230805.001", "33", "2023-08-05"),
        DevicePreset("OnePlus", "CPH2449 (OnePlus 11 5G)", "OP5913L1", "OnePlus/CPH2449/OP5913L1:13/RKQ1.211119.001/R.1128412:user/release-keys", "RKQ1.211119.001", "33", "2023-06-05"),
        DevicePreset("Motorola", "XT2301-4 (Edge 40 Pro)", "rtwo", "motorola/rtwo_g/rtwo:13/T1TR33.43-20-28/2871e:user/release-keys", "T1TR33.43-20-28", "33", "2023-07-01"),
        DevicePreset("Nothing", "A063 (Nothing Phone 1)", "Spacewar", "Nothing/Spacewar/Spacewar:13/TKQ1.221013.001/2307192056:user/release-keys", "TKQ1.221013.001", "33", "2023-07-05")
    )

    val defaultDevicesList = spooferPresets.joinToString("\n") {
        "${it.brand}|${it.model}|${it.device}|${it.fingerprint}|${it.buildId}|${it.sdk}|${it.spl}"
    }

    val defaultTargetsList = """
# Daftar package target untuk Cleaner & Widget Switcher
ovo.id
com.clipbonus.easyreward
com.zhiliaoapp.musically
com.ss.android.ugc.trill
    """.trimIndent()

    val sapuShContent = """
#!/system/bin/sh
export PATH="/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:§PATH"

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

mkdir -p "§WORK_DIR" "§VAULT_DIR" "§WORK_DIR/backup" "§WORK_DIR/online_txt"

log_ok()   { echo "[§(date '+%Y%m%d %H:%M:%S')] [OK]   §1" >> "§LOG_FILE"; }
log_fail() { echo "[§(date '+%Y%m%d %H:%M:%S')] [FAIL] §1" >> "§LOG_FILE"; }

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

load_device_vars_by_line() {
    local LINE_REQ="§1"
    [ ! -f "§DEVICES_FILE" ] && return 1
    sed -i '/^§/d' "§DEVICES_FILE"
    sed -i 's/\r§//' "§DEVICES_FILE"
    TOTAL_LINES=§(wc -l < "§DEVICES_FILE")
    [ -z "§TOTAL_LINES" ] || [ "§TOTAL_LINES" -le 0 ] && return 1

    if [ -z "§LINE_REQ" ] || [ "§LINE_REQ" = "0" ] || [ "§LINE_REQ" = "random" ]; then
        TARGET_LINE=§(( (RANDOM % TOTAL_LINES) + 1 ))
    else
        TARGET_LINE="§LINE_REQ"
    fi

    SELECTED_PROFILE=§(sed -n "§{TARGET_LINE}p" "§DEVICES_FILE")
    IFS='|' read -r NEW_BRD NEW_MOD NEW_DEV NEW_FGR NEW_BID NEW_SDK NEW_SPL <<< "§SELECTED_PROFILE"
    [ -z "§NEW_MOD" ] || [ -z "§NEW_SPL" ] && return 1

    NEW_BOARD="§NEW_DEV"
    NEW_SERIAL=§(head -c 50 /dev/urandom | tr -dc 'A-Z0-9' | head -c 10)
    NEW_ANDROID_REL=§(echo "§NEW_FGR" | sed 's|.*:\([0-9][^/]*\)/.*|\1|')
    [ -z "§NEW_ANDROID_REL" ] && NEW_ANDROID_REL="13"
    NEW_MAC=§(generate_mac)
    return 0
}

apply_live_identity_props() {
    detect_rp
    [ -z "§NEW_BOARD" ] && NEW_BOARD="§NEW_DEV"
    BRAND_LOWER=§(echo "§NEW_BRD" | tr 'A-Z' 'a-z')

    §RP_BIN -n ro.product.model "§NEW_MOD" 2>/dev/null
    §RP_BIN -n ro.product.brand "§NEW_BRD" 2>/dev/null
    §RP_BIN -n ro.product.manufacturer "§NEW_BRD" 2>/dev/null
    §RP_BIN -n ro.product.device "§NEW_DEV" 2>/dev/null
    §RP_BIN -n ro.product.name "§NEW_DEV" 2>/dev/null
    §RP_BIN -n ro.build.fingerprint "§NEW_FGR" 2>/dev/null
    §RP_BIN -n ro.build.id "§NEW_BID" 2>/dev/null
    §RP_BIN -n ro.build.display.id "§NEW_BID" 2>/dev/null
    §RP_BIN -n ro.build.version.security_patch "§NEW_SPL" 2>/dev/null
    [ -n "§NEW_ANDROID_REL" ] && §RP_BIN -n ro.build.version.release "§NEW_ANDROID_REL" 2>/dev/null
    [ -n "§NEW_SERIAL" ] && §RP_BIN -n ro.serialno "§NEW_SERIAL" 2>/dev/null && §RP_BIN -n ro.boot.serialno "§NEW_SERIAL" 2>/dev/null
    §RP_BIN -n net.hostname "§NEW_MOD" 2>/dev/null
    §RP_BIN -n net.bt.name "§NEW_MOD" 2>/dev/null
    §RP_BIN -n ro.com.google.clientidbase "android-§BRAND_LOWER" 2>/dev/null

    settings put global device_name "§NEW_MOD" 2>/dev/null
    settings put global private_dns_mode off 2>/dev/null

    if [ -n "§NEW_MAC" ]; then
        ip link set wlan0 down 2>/dev/null
        ip link set wlan0 address "§NEW_MAC" 2>/dev/null
        ip link set wlan0 up 2>/dev/null
    fi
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
name=KimTool Spoofer
version=v2.7.0
versionCode=270
author=KimTool
description=[§MODE_LABEL] §NEW_MOD (§NEW_BRD) | SDK §NEW_SDK | SPL §NEW_SPL
EOF

    SYS_PROP="§MOD_DIR/system.prop"
    {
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
        echo "ro.build.id=§NEW_BID"
        echo "ro.build.display.id=§NEW_BID"
        echo "ro.build.fingerprint=§NEW_FGR"
        echo "ro.build.version.security_patch=§NEW_SPL"
        echo "ro.build.version.release=§NEW_ANDROID_REL"
        echo "ro.serialno=§NEW_SERIAL"
        echo "ro.boot.serialno=§NEW_SERIAL"
        echo "ro.com.google.clientidbase=android-§BRAND_LOWER"
    } > "§SYS_PROP"
    chmod 0644 "§SYS_PROP"

    BOOT_SCRIPT="§MOD_DIR/post-fs-data.sh"
    {
        echo "#!/system/bin/sh"
        echo "RP=\"§RP_BIN\""
        echo "\§RP -n ro.build.id \"§NEW_BID\""
        echo "\§RP -n ro.build.display.id \"§NEW_BID\""
        echo "\§RP -n ro.build.fingerprint \"§NEW_FGR\""
        echo "\§RP -n ro.build.version.security_patch \"§NEW_SPL\""
        echo "\§RP -n ro.build.version.release \"§NEW_ANDROID_REL\""
        echo "\§RP -n ro.product.model \"§NEW_MOD\""
        echo "\§RP -n ro.product.brand \"§NEW_BRD\""
        echo "\§RP -n ro.product.manufacturer \"§NEW_BRD\""
        echo "\§RP -n ro.product.device \"§NEW_DEV\""
        echo "\§RP -n ro.product.name \"§NEW_DEV\""
        echo "\§RP -n ro.serialno \"§NEW_SERIAL\""
        echo "\§RP -n ro.boot.serialno \"§NEW_SERIAL\""
        echo "\§RP -n net.hostname \"§NEW_MOD\""
        echo "\§RP -n net.bt.name \"§NEW_MOD\""
        echo "\§RP -n ro.com.google.clientidbase \"android-§BRAND_LOWER\""
    } > "§BOOT_SCRIPT"
    chmod 755 "§BOOT_SCRIPT"

    cat > "§MOD_DIR/service.sh" << SERVICEEOF
#!/system/bin/sh
export PATH="/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:\§PATH"
LOG="/data/adb/sapu_jagat/genti_hp.log"
QUEUE_FILE="/data/adb/sapu_jagat/restore_queue.conf"

until [ "\§(getprop sys.boot_completed)" = "1" ]; do sleep 1; done
until cmd package list packages >/dev/null 2>&1; do sleep 1; done
sleep 2

settings put global device_name "§NEW_MOD"

if [ -f "\§QUEUE_FILE" ]; then
    . "\§QUEUE_FILE"
    /system/bin/sh /data/adb/sapu_jagat/sapu.sh restore_apply "\§RESTORE_PKG" "\§RESTORE_VAULT" >> "\§LOG" 2>&1
    rm -f "\§QUEUE_FILE"
fi

ip link set wlan0 down 2>/dev/null
sleep 1
ip link set wlan0 address "§NEW_MAC" 2>/dev/null
sleep 1
ip link set wlan0 up 2>/dev/null
SERVICEEOF
    chmod 755 "§MOD_DIR/service.sh"
}

cmd_spoof() {
    local LINE_ARG="§1"
    local MODE_ARG="§2"
    if ! load_device_vars_by_line "§LINE_ARG"; then
        echo -e "  §{R}[-] Gagal memuat profil HP dari §DEVICES_FILE§{NC}"
        exit 1
    fi
    rm -f "§QUEUE_FILE"
    echo -e "\n  §{C}=== DEVICE SPOOFER (§MODE_ARG) ===§{NC}"
    echo -e "  §{Y}Target Brand : §NEW_BRD§{NC}"
    echo -e "  §{Y}Target Model : §NEW_MOD [§NEW_DEV]§{NC}"
    if [ "§MODE_ARG" = "live" ]; then
        apply_live_identity_props
        echo -e "  §{G}[+] resetprop Brand, Model, Android §NEW_ANDROID_REL & Fingerprint selesai§{NC}"
        echo -e "  §{G}[+] Serial -> §NEW_SERIAL | WiFi MAC -> §NEW_MAC§{NC}"
        echo -e "  §{C}[OK] Live Spoof aktif sekarang tanpa reboot!§{NC}"
    else
        build_spoofer_module "SPOOFER"
        apply_live_identity_props
        echo -e "  §{G}[+] Modul Spoofer dipasang | Serial -> §NEW_SERIAL | MAC -> §NEW_MAC§{NC}"
        echo -e "  §{Y}[!] Reboot otomatis dalam 3 detik...§{NC}"
        sleep 3
        reboot
    fi
}

cmd_restore_apply() {
    local R_PKG="§1"
    local R_VAULT="§2"
    local SSAID_FILE="/data/system/users/0/settings_ssaid.xml"

    if [ -z "§R_PKG" ] || [ -z "§R_VAULT" ] || [ ! -f "§R_VAULT/identity.env" ]; then
        echo -e "  §{R}[-] Data vault tidak valid: §R_VAULT§{NC}"
        return 1
    fi

    . "§R_VAULT/identity.env"

    INSTALLED_VER=§(dumpsys package "§R_PKG" 2>/dev/null | grep -m1 "versionCode=" | sed 's/.*versionCode=\([0-9]*\).*/\1/')
    if [ -z "§INSTALLED_VER" ] || [ "§INSTALLED_VER" != "§BACKUP_VER_CODE" ]; then
        if ls "§R_VAULT"/*.apk >/dev/null 2>&1; then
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
        find "§TARGET_DATA_DIR" -mindepth 1 -maxdepth 1 ! -name "lib" -exec rm -rf {} + 2>/dev/null
        extract_archive_safe "§R_VAULT/internal.tar.gz" "§TARGET_DATA_DIR"
        mkdir -p "§TARGET_DATA_DIR/cache" "§TARGET_DATA_DIR/code_cache" "§TARGET_DATA_DIR/no_backup"
        if [ -n "§APP_UID" ]; then
            find "§TARGET_DATA_DIR" -mindepth 1 ! -name "lib" -exec chown "§APP_UID:§APP_UID" {} + 2>/dev/null
        fi
        chmod 0771 "§TARGET_DATA_DIR" "§TARGET_DATA_DIR/cache" "§TARGET_DATA_DIR/code_cache" "§TARGET_DATA_DIR/no_backup" 2>/dev/null
        restorecon -R -F "§TARGET_DATA_DIR" 2>/dev/null || restorecon -R "§TARGET_DATA_DIR" 2>/dev/null
        echo -e "  §{G}[+] internal.tar.gz dipulihkan ke §TARGET_DATA_DIR§{NC}"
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
    fi

    am force-stop "§R_PKG" 2>/dev/null
    return 0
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
        echo -e "§{R}[-] Package §PKG tidak ditemukan!§{NC}"
        exit 1
    fi

    local DEST="§VAULT_DIR/§PKG/§PROFILE_NAME"
    mkdir -p "§DEST"

    echo -e "\n  §{C}=== MEMULAI BACKUP SNAPSHOT ===§{NC}"
    echo -e "  §{Y}Target Widget : §PKG§{NC}"
    echo -e "  §{Y}Nama Backup   : §PROFILE_NAME§{NC}"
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

    ADID_PREF="/data/data/com.google.android.gms/shared_prefs/adid_settings.xml"
    [ -f "§ADID_PREF" ] && cp "§ADID_PREF" "§DEST/adid_settings.xml"

    rm -f "§DEST"/*.apk
    for apk_path in §(pm path "§PKG" 2>/dev/null | cut -d':' -f2 | tr -d '\r'); do
        [ -f "§apk_path" ] && cp "§apk_path" "§DEST/"
    done

    if archive_folder_safe "§DATA_DIR" "§DEST/internal.tar.gz" "1"; then
        INT_SIZE=§(du -h "§DEST/internal.tar.gz" 2>/dev/null | cut -f1)
        echo -e "  §{G}[+] internal.tar.gz tersimpan (§INT_SIZE)§{NC}"
    else
        echo -e "  §{R}[-] Gagal membuat internal.tar.gz!§{NC}"
        exit 1
    fi

    [ -d "/data/user_de/0/§PKG" ] && archive_folder_safe "/data/user_de/0/§PKG" "§DEST/user_de.tar.gz" "1" >/dev/null 2>&1

    EXT_SRC=""
    [ -d "/data/media/0/Android/data/§PKG" ] && EXT_SRC="/data/media/0/Android/data/§PKG"
    [ -z "§EXT_SRC" ] && [ -d "/sdcard/Android/data/§PKG" ] && EXT_SRC="/sdcard/Android/data/§PKG"
    [ -n "§EXT_SRC" ] && archive_folder_safe "§EXT_SRC" "§DEST/external.tar.gz" "0" >/dev/null 2>&1

    sync
    log_ok "BACKUP SELESAI: §PKG [§PROFILE_NAME]"
    echo -e "  §{G}[OK] Backup selesai di: §DEST§{NC}"
}

cmd_restore() {
    local PKG=§(echo "§1" | tr -d '[:space:]')
    local PROFILE_NAME=§(echo "§2" | tr -d '\r\n')
    local MODE_OPT="§3"

    [ -z "§PKG" ] || [ -z "§PROFILE_NAME" ] && exit 1
    local SRC="§VAULT_DIR/§PKG/§PROFILE_NAME"
    [ ! -f "§SRC/identity.env" ] && exit 1

    . "§SRC/identity.env"

    if [ "§MODE_OPT" = "noreboot" ]; then
        apply_live_identity_props
        cmd_restore_apply "§PKG" "§SRC"
        echo -e "  §{G}[OK] Fast Restore selesai tanpa reboot!§{NC}"
        return 0
    fi

    cat > "§QUEUE_FILE" << EOF
RESTORE_PKG="§PKG"
RESTORE_VAULT="§SRC"
EOF
    build_spoofer_module "RESTORE:§PROFILE_NAME"
    apply_live_identity_props
    cmd_restore_apply "§PKG" "§SRC"
    echo -e "  §{Y}[!] Reboot dalam 3 detik...§{NC}"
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
                DEV_TGT=§(grep '^NEW_MOD=' "§prof_dir/identity.env" 2>/dev/null | cut -d'"' -f2)
                TAR_SZ="NO-TAR"
                [ -s "§prof_dir/internal.tar.gz" ] && TAR_SZ=§(du -h "§prof_dir/internal.tar.gz" 2>/dev/null | cut -f1)
                echo -e "    §{G}• §P_NAME§{NC} (§DEV_TGT) [internal.tar.gz: §TAR_SZ]"
            fi
        done
    done
}

case "§1" in
    ganti) cmd_spoof "0" "reboot" ;;
    spoof_live) cmd_spoof "§2" "live" ;;
    spoof_full) cmd_spoof "§2" "reboot" ;;
    backup) cmd_backup "§2" "§3" ;;
    restore) cmd_restore "§2" "§3" "reboot" ;;
    restore_data) cmd_restore "§2" "§3" "noreboot" ;;
    restore_apply) cmd_restore_apply "§2" "§3" ;;
    list) cmd_list ;;
    *) cmd_list ;;
esac
    """.trimIndent().replace("§", "$")

    val spooferMenuShContent = """
#!/system/bin/sh
export PATH="/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:§PATH"
C='\033[0;36m'; G='\033[0;32m'; Y='\033[0;33m'; R='\033[0;31m'; W='\033[0;37m'; NC='\033[0m'
DEVICES_FILE="/data/adb/sapu_jagat/devices.txt"

while true; do
    CUR_MOD=§(getprop ro.product.model)
    CUR_BRD=§(getprop ro.product.brand)
    echo -e "\n§{C}╔════════════════════════════════════════════╗§{NC}"
    echo -e "§{C}║   KIMTOOL DEVICE SPOOFER • 36 PRESET HP    ║§{NC}"
    echo -e "§{C}╚════════════════════════════════════════════╝§{NC}"
    echo -e "  Device Aktif : §{G}§CUR_MOD (§CUR_BRD)§{NC}"
    echo -e "  --------------------------------------------"
    echo -e "  §{Y}[00]§{NC} ACAK OTOMATIS (Random dari 36 Tipe HP)"

    i=1
    while IFS='|' read -r BRD MOD DEV FGR BID SDK SPL || [ -n "§BRD" ]; do
        [ -z "§BRD" ] && continue
        NUM_PAD=§(printf "%02d" "§i")
        REL=§(echo "§FGR" | sed 's|.*:\([0-9][^/]*\)/.*|\1|')
        echo -e "  §{C}[§NUM_PAD]§{NC} §BRD - §MOD (§DEV • A§REL)"
        i=§((i + 1))
    done < "§DEVICES_FILE"

    MAX_IDX=§((i - 1))
    echo -e "  --------------------------------------------"
    printf "Pilih nomor HP [0-§MAX_IDX, q=Batal]: "
    read -r PILIH

    case "§PILIH" in
        q|Q|exit|batal) echo "Dibatalkan."; exit 0 ;;
    esac

    CLEAN_NUM=§(echo "§PILIH" | sed 's/^0*//')
    [ "§PILIH" = "0" ] || [ "§PILIH" = "00" ] && CLEAN_NUM="0"

    if ! echo "§CLEAN_NUM" | grep -Eq '^[0-9]+§' || [ "§CLEAN_NUM" -lt 0 ] || [ "§CLEAN_NUM" -gt "§MAX_IDX" ]; then
        echo -e "§{R}[-] Pilihan tidak valid! Masukkan angka 0 sampai §MAX_IDX.§{NC}"
        continue
    fi

    if [ "§CLEAN_NUM" = "0" ]; then
        SEL_LINE=§(( (RANDOM % MAX_IDX) + 1 ))
        PICK_LABEL="(Acak Otomatis)"
    else
        SEL_LINE="§CLEAN_NUM"
        PICK_LABEL=""
    fi

    LINE_DATA=§(sed -n "§{SEL_LINE}p" "§DEVICES_FILE")
    IFS='|' read -r S_BRD S_MOD S_DEV S_FGR S_BID S_SDK S_SPL <<< "§LINE_DATA"

    echo -e "\n  §{G}[✓] Terpilih §PICK_LABEL: §S_BRD §S_MOD (§S_DEV)§{NC}"
    echo -e "  --------------------------------------------"
    echo -e "  §{G}[1 / Enter]§{NC} Live Spoof Tanpa Reboot (resetprop instan)"
    echo -e "  §{C}[2]§{NC}         Full Spoof + Auto Reboot (Modul + GSF + MAC)"
    echo -e "  §{Y}[0]§{NC}         Kembali ke daftar 36 HP"
    echo -e "  --------------------------------------------"
    printf "Pilih mode eksekusi [1/2]: "
    read -r MODE_PILIH

    case "§MODE_PILIH" in
        0) continue ;;
        2)
            sh /data/adb/sapu_jagat/sapu.sh spoof_full "§SEL_LINE"
            exit 0
            ;;
        ""|1)
            sh /data/adb/sapu_jagat/sapu.sh spoof_live "§SEL_LINE"
            exit 0
            ;;
        *)
            echo -e "§{R}[-] Masukkan 1, 2, atau 0.§{NC}"
            ;;
    esac
done
    """.trimIndent().replace("§", "$")

    val cleanerShContent = """
#!/system/bin/sh
export PATH="/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:§PATH"
G='\033[1;32m'; C='\033[1;36m'; Y='\033[1;33m'; N='\033[0m'

safe_rm() {
    case "§1" in
        ""|"/"|"/data"|"/system"|"/vendor"|"/storage"|"/storage/emulated"|"/storage/emulated/0"|"/data/media"|"/data/media/0") return 1 ;;
    esac
    [ -e "§1" ] || [ -L "§1" ] || [ -d "§1" ] && rm -rf "§1" 2>/dev/null
}

wipe_core_apps() {
    for pkg in com.google.android.gms com.google.android.gsf com.android.vending com.android.webview com.google.android.webview com.android.chrome com.evo.browser; do
        am force-stop "§pkg" >/dev/null 2>&1
        pm clear "§pkg" >/dev/null 2>&1
    done
    safe_rm "/data/data/com.android.webview"
    safe_rm "/data/data/com.google.android.webview"
    safe_rm "/data/data/com.android.chrome"
    echo -e "§{G}[OK]§{N} Core Google, Browser & WebView dibersihkan."
}

clear_targets() {
    TARGET_FILE="/data/adb/sapu_jagat/targets.txt"
    [ ! -f "§TARGET_FILE" ] && return
    while read -r RAW_APP || [ -n "§RAW_APP" ]; do
        [ -z "§RAW_APP" ] && continue
        echo "§RAW_APP" | grep -q "^#" && continue
        APP=§(echo "§RAW_APP" | tr -d '[:space:]')
        am force-stop "§APP" >/dev/null 2>&1
        pm clear "§APP" </dev/null >/dev/null 2>&1
        safe_rm "/data/media/0/Android/data/§APP"
        echo -e "§{G}[OK]§{N} Data aplikasi target dibersihkan: §APP"
    done < "§TARGET_FILE"
}

wipe_identity_and_gaid() {
    safe_rm "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml"
    safe_rm "/data/system/users/0/settings_ssaid.xml"
    for drm_item in /data/mediadrm/*; do safe_rm "§drm_item"; done
    echo -e "§{G}[OK]§{N} Advertising ID (GAID), SSAID & MediaDrm direset."
}

clear_analytics() {
    safe_rm "/data/user_de/0/com.android.location.fused"
    safe_rm "/data/data/com.android.location.fused"
    safe_rm "/data/data/com.miui.analytics/databases"
    safe_rm "/data/data/com.transsion.analytics/databases"
    safe_rm "/data/data/com.coloros.logkit/databases"
    echo -e "§{G}[OK]§{N} Riwayat lokasi fused & telemetry analytics dibersihkan."
}

clear_system_cache() {
    for path in /data/cache /data/dalvik-cache /data/log /data/anr /data/tombstones /data/local/tmp; do
        safe_rm "§path"
    done
    echo -e "§{G}[OK]§{N} Cache sistem, log crash & file sementara dibersihkan."
}

clear_storage_junk() {
    for path in /storage/emulated/0/cache /storage/emulated/0/LOST.DIR /storage/emulated/0/.UTSystemConfig /storage/emulated/0/.DataStorage /storage/emulated/0/Tencent; do
        safe_rm "§path"
    done
    find /storage/emulated/0/ -type d -empty -delete 2>/dev/null
    echo -e "§{G}[OK]§{N} Sampah penyimpanan internal & folder kosong dibersihkan."
}

clear_network() {
    safe_rm "/data/misc/dhcp"
    ndc resolver flushdefaultif 2>/dev/null
    echo -e "§{G}[OK]§{N} Cache DHCP jaringan & DNS resolver di-flush."
}

run_full_clean() {
    wipe_core_apps
    clear_targets
    wipe_identity_and_gaid
    clear_analytics
    clear_system_cache
    clear_storage_junk
    clear_network
    echo -e "§{C}[DONE]§{N} Seluruh modul Cleaner selesai dijalankan."
}

if [ -z "§1" ]; then
    run_full_clean
    exit 0
fi

TOKENS=§(echo "§*" | tr ',' ' ')
for T in §TOKENS; do
    case "§T" in
        1|all|full) run_full_clean ;;
        2|core) wipe_core_apps ;;
        3|targets) clear_targets ;;
        4|gaid) wipe_identity_and_gaid ;;
        5|analytics) clear_analytics ;;
        6|cache) clear_system_cache ;;
        7|storage) clear_storage_junk ;;
        8|network) clear_network ;;
        9|repair) sh /data/adb/sapu_jagat/repair.sh ;;
    esac
done
    """.trimIndent().replace("§", "$")

    val cleanerMenuShContent = """
#!/system/bin/sh
export PATH="/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:§PATH"
C='\033[0;36m'; G='\033[0;32m'; Y='\033[0;33m'; R='\033[0;31m'; W='\033[0;37m'; NC='\033[0m'

echo -e "\n§{Y}╔════════════════════════════════════════════╗§{NC}"
echo -e "§{Y}║   KIMTOOL MODULAR CLEANER • PILIH OPSI     ║§{NC}"
echo -e "§{Y}╚════════════════════════════════════════════╝§{NC}"
echo -e "  §{G}[1]§{NC} FULL DEEP CLEAN (Semua Opsi 2-8 Tanpa Reboot)"
echo -e "      └─ Bersihkan total jejak Google, target, ID iklan, cache & DNS"
echo -e "  §{Y}[2]§{NC} Core Google, Browser & WebView"
echo -e "      └─ Hapus cookie/sesi WebView, Chrome, Play Store & GMS/GSF"
echo -e "  §{Y}[3]§{NC} Aplikasi Target (targets.txt)"
echo -e "      └─ Hapus data login, cache & Android/data khusus targets.txt"
echo -e "  §{Y}[4]§{NC} Reset GAID, SSAID & MediaDrm"
echo -e "      └─ Acak ulang ID Iklan Google, Android ID & ID MediaDrm"
echo -e "  §{Y}[5]§{NC} Lokasi & Telemetry Analytics"
echo -e "      └─ Hapus cache lokasi Fused & pelacak analitik bawaan ROM"
echo -e "  §{Y}[6]§{NC} Cache Sistem & Log Crash"
echo -e "      └─ Hapus dalvik-cache, /data/cache, ANR & tombstones"
echo -e "  §{Y}[7]§{NC} Sampah Memori Internal (Hidden Junk)"
echo -e "      └─ Hapus LOST.DIR, .UTSystemConfig, .DataStorage & folder kosong"
echo -e "  §{Y}[8]§{NC} Reset Jaringan & Flush DNS"
echo -e "      └─ Hapus riwayat IP DHCP & segarkan cache DNS WiFi/Seluler"
echo -e "  §{R}[9]§{NC} Quick Repair & Auto Reboot"
echo -e "      └─ Bersihkan WebView + cache aplikasi & Dalvik lalu Reboot HP"
echo -e "  §{R}[0]§{NC} Batal / Keluar"
echo -e "  --------------------------------------------"
echo -e "  §{C}Tips: Pilih 1 nomor (misal: 2) atau gabungan (misal: 2,4,8)§{NC}"
printf "Pilih opsi Cleaner [1-9]: "
read -r PILIH

case "§PILIH" in
    0|q|Q|batal) echo "Dibatalkan."; exit 0 ;;
    "") echo "Tidak ada opsi dipilih."; exit 0 ;;
esac

sh /data/adb/sapu_jagat/crottt_v3_noreboot.sh "§PILIH"
    """.trimIndent().replace("§", "$")

    val repairShContent = """
#!/system/bin/sh
for pkg in com.android.webview com.google.android.webview com.android.chrome com.evo.browser; do
    am force-stop "§pkg" >/dev/null 2>&1
    pm clear "§pkg" >/dev/null 2>&1
done
rm -rf /data/data/*/cache/* /data/data/*/code_cache/* /data/dalvik-cache/*
echo "[!] Repair selesai, reboot dalam 3 detik..."
sleep 3
reboot
    """.trimIndent().replace("§", "$")

    val gantiDeviceShContent = """
#!/system/bin/sh
sh /data/adb/sapu_jagat/spoofer_menu.sh
    """.trimIndent()

    val backupShContent = """
#!/system/bin/sh
export PATH="/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:§PATH"
C='\033[0;36m'; G='\033[0;32m'; Y='\033[0;33m'; R='\033[0;31m'; NC='\033[0m'

CONF_FILE="/data/adb/sapu_jagat/widget_target.conf"
PKG="§1"
[ -z "§PKG" ] && [ -f "§CONF_FILE" ] && PKG=§(head -n 1 "§CONF_FILE" | tr -d '\r\n ')
[ -z "§PKG" ] && PKG="ovo.id"

VAULT_PKG="/data/adb/sapu_jagat/vaults/§PKG"
COUNT=§(ls -1 "§VAULT_PKG" 2>/dev/null | wc -l)
NEXT_NUM=§(printf "%02d" §((COUNT + 1)))
AUTO_NAME="akun_§{NEXT_NUM}_§(date '+%Y%m%d_%H%M')"

if [ -n "§2" ]; then
    sh /data/adb/sapu_jagat/sapu.sh backup "§PKG" "§2"
    sh /data/adb/sapu_jagat/sapu.sh list
    exit 0
fi

CUR_MOD=§(getprop ro.product.model)
CUR_BRD=§(getprop ro.product.brand)

echo -e "\n§{G}╔════════════════════════════════════════════╗§{NC}"
echo -e "§{G}║   KIMTOOL SNAPSHOT BACKUP • NAMA PROFIL    ║§{NC}"
echo -e "§{G}╚════════════════════════════════════════════╝§{NC}"
echo -e "  Target Widget : §{C}§PKG§{NC} (§COUNT akun tersimpan)"
echo -e "  Device Aktif  : §{G}§CUR_MOD (§CUR_BRD)§{NC}"
echo -e "  --------------------------------------------"
echo -e "  §{G}[1 / Enter]§{NC} Pakai Nama Default Otomatis:"
echo -e "              └─ §{G}§AUTO_NAME§{NC}"
echo -e "  §{C}[2 / Ketik]§{NC} Kasih Nama Sendiri (Custom):"
echo -e "              └─ Ketik langsung nama bebas (misal: akun_utama)"
echo -e "  §{R}[0]§{NC}         Batal / Keluar"
echo -e "  --------------------------------------------"
printf "Nama Backup [Enter = Default]: "
read -r INPUT_NAMA

case "§INPUT_NAMA" in
    0|q|Q|batal)
        echo "Backup dibatalkan."
        exit 0
        ;;
    2)
        printf "Ketik nama backup custom: "
        read -r CUSTOM_NAMA
        FINAL_NAME=§(echo "§CUSTOM_NAMA" | tr ' ' '_' | tr -cd 'A-Za-z0-9_.-')
        [ -z "§FINAL_NAME" ] && FINAL_NAME="§AUTO_NAME"
        ;;
    ""|1)
        FINAL_NAME="§AUTO_NAME"
        ;;
    *)
        FINAL_NAME=§(echo "§INPUT_NAMA" | tr ' ' '_' | tr -cd 'A-Za-z0-9_.-')
        [ -z "§FINAL_NAME" ] && FINAL_NAME="§AUTO_NAME"
        ;;
esac

sh /data/adb/sapu_jagat/sapu.sh backup "§PKG" "§FINAL_NAME"
sh /data/adb/sapu_jagat/sapu.sh list
    """.trimIndent().replace("§", "$")

    val restoreShContent = """
#!/system/bin/sh
CONF_FILE="/data/adb/sapu_jagat/widget_target.conf"
PKG="§1"
[ -z "§PKG" ] && [ -f "§CONF_FILE" ] && PKG=§(head -n 1 "§CONF_FILE" | tr -d '\r\n ')
[ -z "§PKG" ] && PKG="ovo.id"
VAULT_PKG="/data/adb/sapu_jagat/vaults/§PKG"
PROFILES=§(ls -1 "§VAULT_PKG" 2>/dev/null)
[ -z "§PROFILES" ] && echo "Belum ada profil backup untuk §PKG." && exit 1
i=1
for prof in §PROFILES; do
    echo "  [§i] §prof"
    eval "PROF_§i=\"§prof\""
    i=§((i + 1))
done
printf "Pilih nomor [1-§((i - 1))]: "
read -r PILIHAN
eval "SELECTED_PROF=\§PROF_§PILIHAN"
[ -n "§SELECTED_PROF" ] && sh /data/adb/sapu_jagat/sapu.sh restore "§PKG" "§SELECTED_PROF"
    """.trimIndent().replace("§", "$")

    val listBackupShContent = """
#!/system/bin/sh
sh /data/adb/sapu_jagat/sapu.sh list
    """.trimIndent()

    val allBuiltinScripts = listOf(
        BuiltinScriptItem("sapu.sh", "Core Backup & Spoofer", "Backup", "Engine utama Backup internal.tar.gz, Restore & Spoofer", sapuShContent, true),
        BuiltinScriptItem("backup.sh", "Backup Interaktif", "Backup", "Pilih Nama Default (Enter) atau Nama Sendiri di Terminal", backupShContent, true),
        BuiltinScriptItem("spoofer_menu.sh", "Spoofer 36 HP", "Spoofer", "Tampilkan daftar 36 tipe HP lalu pilih mode Live / Reboot", spooferMenuShContent, true),
        BuiltinScriptItem("ganti_device.sh", "Menu Spoofer HP", "Spoofer", "Peluncur menu 36 device spoofer", gantiDeviceShContent, true),
        BuiltinScriptItem("cleaner_menu.sh", "Cleaner Modular (1-9)", "Cleaner", "Tampilkan 9 opsi pembersihan + penjelasan & pilihan kombinasi", cleanerMenuShContent, true),
        BuiltinScriptItem("crottt_v3_noreboot.sh", "Engine Cleaner", "Cleaner", "Engine pembersihan WebView, GAID, SSAID, cache & DNS", cleanerShContent, true),
        BuiltinScriptItem("restore.sh", "Restore Interaktif", "Restore", "Pilih nomor profil dari terminal & jalankan restore", restoreShContent, true),
        BuiltinScriptItem("list_backup.sh", "List Vault", "Restore", "Tampilkan daftar semua profil backup & ukuran internal.tar.gz", listBackupShContent, true),
        BuiltinScriptItem("repair.sh", "Repair & Reboot", "Cleaner", "Reset WebView, cache aplikasi & dalvik-cache lalu reboot", repairShContent, true)
    )

    fun syncToWorkDir() {
        Shell.cmd("mkdir -p \"$WORK_DIR\" \"$WORK_DIR/vaults\" \"$WORK_DIR/backup\" \"$ONLINE_TXT_DIR\"").exec()
        val currentVer = Shell.cmd("cat \"$VERSION_STAMP\" 2>/dev/null").exec().out.firstOrNull()?.trim() ?: ""
        val needUpgrade = currentVer != ENGINE_VERSION
        for (item in allBuiltinScripts) {
            val path = "$WORK_DIR/${item.fileName}"
            val exists = Shell.cmd("[ -f \"$path\" ] && echo YES || echo NO").exec().out.firstOrNull() == "YES"
            if (!exists || (needUpgrade && item.forceUpdateOnUpgrade)) {
                writeRootFile(path, item.content)
            }
        }
        if (Shell.cmd("[ -f \"$WORK_DIR/devices.txt\" ] && echo YES || echo NO").exec().out.firstOrNull() != "YES" || needUpgrade) {
            writeRootFile("$WORK_DIR/devices.txt", defaultDevicesList)
        }
        if (Shell.cmd("[ -f \"$WORK_DIR/targets.txt\" ] && echo YES || echo NO").exec().out.firstOrNull() != "YES") {
            writeRootFile("$WORK_DIR/targets.txt", defaultTargetsList)
        }
        if (Shell.cmd("[ -f \"$WIDGET_TARGET_CONF\" ] && echo YES || echo NO").exec().out.firstOrNull() != "YES") {
            writeRootFile(WIDGET_TARGET_CONF, DEFAULT_TARGET_PKG)
        }
        if (needUpgrade) writeRootFile(VERSION_STAMP, ENGINE_VERSION)
    }

    fun getTargetCandidates(installedUserPkgs: List<String> = emptyList()): List<String> {
        val fromTargets = readRootFile("$WORK_DIR/targets.txt")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
        val fromVault = Shell.cmd("ls -1 \"$WORK_DIR/vaults\" 2>/dev/null").exec().out
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return (listOf(DEFAULT_TARGET_PKG) + fromTargets + fromVault + installedUserPkgs.take(30))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    fun getActiveWidgetTarget(): String {
        val pkg = Shell.cmd("head -n 1 \"$WIDGET_TARGET_CONF\" 2>/dev/null").exec().out.firstOrNull()?.trim()
        return if (!pkg.isNullOrBlank()) pkg else DEFAULT_TARGET_PKG
    }

    fun setActiveWidgetTarget(pkg: String) {
        val clean = pkg.trim()
        if (clean.isNotBlank()) writeRootFile(WIDGET_TARGET_CONF, clean)
    }

    fun countVaultProfilesForPkg(pkg: String): Int {
        return Shell.cmd("ls -1 \"$WORK_DIR/vaults/$pkg\" 2>/dev/null").exec().out.count { it.isNotBlank() }
    }

    fun listOnlineTxtFiles(): List<String> {
        return Shell.cmd("ls -1 \"$ONLINE_TXT_DIR\"/*.txt 2>/dev/null").exec().out
            .map { it.trim() }
            .filter { it.endsWith(".txt") }
    }

    fun writeRootFile(path: String, content: String) {
        val clean = content.replace("\r\n", "\n")
        val parentDir = path.substringBeforeLast('/', WORK_DIR)
        val tmp = File.createTempFile("kt_script_", ".tmp")
        try {
            tmp.writeText(clean, Charsets.UTF_8)
            Shell.cmd("mkdir -p \"$parentDir\"", "cp \"${tmp.absolutePath}\" \"$path\"", "chmod 755 \"$path\"").exec()
        } finally {
            tmp.delete()
        }
    }

    fun readRootFile(path: String): String {
        return Shell.cmd("cat \"$path\" 2>/dev/null").exec().out.joinToString("\n")
    }
}