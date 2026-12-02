package io.github.hoadev69.aulaandroid.ui.i18n

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import io.github.hoadev69.aulaandroid.protocol.LiveApplyStatus
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val selectorLabel: String
) {
    VI("vi", "\uD83C\uDDFB\uD83C\uDDF3 Tiếng Việt"),
    EN("en", "\uD83C\uDDFA\uD83C\uDDF8 English");

    companion object {
        fun fromCode(code: String?): AppLanguage? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

/**
 * Application-level language preference storage (SharedPreferences).
 * Completely isolated from device profiles and hardware snapshots.
 */
object AppLanguageStore {
    private const val PREFS_NAME = "aula_studio_app_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun load(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_LANGUAGE, null)
        AppLanguage.fromCode(saved)?.let { return it }
        return if (Locale.getDefault().language.equals("vi", ignoreCase = true)) {
            AppLanguage.VI
        } else {
            AppLanguage.EN
        }
    }

    fun save(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language.code)
            .apply()
    }
}

/**
 * Strongly-typed centralized UI translation dictionary.
 * Compiler guarantees 100% key parity between English (EnStrings) and Vietnamese (ViStrings),
 * and prevents raw translation keys from ever leaking onto the UI.
 */
class AppStrings {
    lateinit var lang: AppLanguage

    // App Header & Common Actions
    lateinit var appTitle: String
    lateinit var headerWorking: String
    lateinit var headerRescan: String
    lateinit var headerLogs: String
    lateinit var headerLogsCount: (Int) -> String
    lateinit var headerSettingsTooltip: String
    lateinit var commonCancel: String
    lateinit var commonClose: String
    lateinit var commonCopy: String
    lateinit var commonClear: String
    lateinit var commonRetry: String
    lateinit var commonSelected: String
    lateinit var commonLoading: String
    lateinit var commonUnintegratedBadge: String
    lateinit var commonUiShellShort: String

    // Connection & Status Badges
    lateinit var statusUsbWired: String
    lateinit var statusWireless24G: String
    lateinit var statusAwaitingPermission: String
    lateinit var statusDisconnected: String
    lateinit var statusOffline: String
    lateinit var statusTapToClaim: String
    lateinit var statusChargingFmt: (Int) -> String
    lateinit var statusClaimed: String
    lateinit var statusClickToConnect: String
    lateinit var statusVerified: String
    lateinit var statusStubFoundation: String
    lateinit var statusReadOnlyStub: String

    // Sidebar
    lateinit var navHome: String
    lateinit var navDevicesSection: String
    lateinit var sidebarRescanTooltip: String
    lateinit var sidebarNoUsbOtg: String
    lateinit var sidebarUsbOtgCount: (Int) -> String
    lateinit var sidebarToggleTooltip: String

    // Home Screen
    lateinit var homeSuiteSubtitle: String
    lateinit var greetNight: String
    lateinit var greetMorning: String
    lateinit var greetAfternoon: String
    lateinit var greetEvening: String
    lateinit var homeUsbDetectedHint: (Int) -> String
    lateinit var homeNoDeviceHint: String
    lateinit var homeConnectedLabel: String
    lateinit var homeDevicesTitle: String
    lateinit var homeDevicesSubtitle: String
    lateinit var homeDisconnect: String
    lateinit var homeRescanUsb: String
    lateinit var homeConfigure: String
    lateinit var homeProtocolBadge: (String) -> String
    lateinit var homeStubBadge: (String) -> String
    lateinit var homeOtgBusTitle: (Int) -> String
    lateinit var homeOtgBusSubtitle: String
    lateinit var homeOtgEmptyHint: String
    lateinit var homeOtgInterfacesFmt: (String, String, Int) -> String
    lateinit var deviceKindKeyboard: String
    lateinit var deviceKindMouse: String

    // Profile Toolbar
    lateinit var profileLabel: String
    lateinit var profileNameFmt: (Int) -> String
    lateinit var profileRenameTooltip: String
    lateinit var profileCreateTooltip: String
    lateinit var profileDuplicateTooltip: String
    lateinit var profileDeleteTooltip: String
    lateinit var profileRenameNotice: String
    lateinit var profileCreateNotice: String
    lateinit var profileDuplicateNotice: String
    lateinit var profileDeleteNotice: String
    lateinit var profileImport: String
    lateinit var profileExport: String
    lateinit var profileBackupOnboard: String
    lateinit var profileApplyToDevice: String

    // Navigation Tabs (Mouse 6 Tabs & Keyboard 7 Tabs)
    lateinit var tabOverview: String
    lateinit var tabDpi: String
    lateinit var tabButtons: String
    lateinit var tabPerformance: String
    lateinit var tabLighting: String
    lateinit var tabKeys: String
    lateinit var tabMacros: String
    lateinit var tabScreen: String
    lateinit var tabConfiguration: String
    lateinit var tabDevice: String

    // Paint Tools
    lateinit var toolSelect: String
    lateinit var toolBrush: String
    lateinit var toolFillAll: String
    lateinit var toolEraser: String

    // Keyboard Visual Diagram (KeyboardView)
    lateinit var kbLayoutTitle: String
    lateinit var kbLayerBadge: (String) -> String
    lateinit var kbSelectedCount: (Int) -> String
    lateinit var kbHoverFmt: (String, Int) -> String
    lateinit var kbCtxPaintCurrent: (Int, Int, Int) -> String
    lateinit var kbCtxAssignKey: (String) -> String
    lateinit var kbCtxClearKey: String
    lateinit var kbToolbarLabel: String
    lateinit var kbDexHint: String

    // Mouse UI Shell
    lateinit var mouseStubBadge: String
    lateinit var mouseProbeReport: String
    lateinit var mouseMetricDpiLabel: String
    lateinit var mouseMetricStageSub: (Int, Int) -> String
    lateinit var mouseMetricPollingLabel: String
    lateinit var mouseMotionSyncOn: String
    lateinit var mouseMotionSyncOff: String
    lateinit var mouseMetricProtocolLabel: String
    lateinit var specsTitle: String
    lateinit var mouseLastProbeTitle: String

    // Mouse DPI Tab
    lateinit var dpiStagesTitle: String
    lateinit var dpiStagesSubtitle: String
    lateinit var dpiUnintegratedBadge: String
    lateinit var dpiCyclesTitle: String
    lateinit var dpiActiveStagesLabel: String
    lateinit var dpiCurrentStageFmt: (Int, Int) -> String
    lateinit var dpiLedTitle: String
    lateinit var dpiLedOff: String
    lateinit var dpiLedSteady: String
    lateinit var dpiLedBreathing: String
    lateinit var dpiSensorArchTitle: String
    lateinit var dpiSensorArchName: String
    lateinit var dpiSensorArchNote: String

    // Mouse Buttons Tab
    lateinit var btnSlotLeft: String
    lateinit var btnSlotRight: String
    lateinit var btnSlotMiddle: String
    lateinit var btnSlotForward: String
    lateinit var btnSlotBack: String
    lateinit var btnSlotDpi: String
    lateinit var btnLayoutTitle: String
    lateinit var btnLayoutSubtitle: String
    lateinit var btnResetDefaults: String
    lateinit var btnAssignSelectedTitle: (String) -> String
    lateinit var btnAssignTitle: String
    lateinit var btnAssignSubtitle: String
    lateinit var btnSelectHotspotHint: String
    lateinit var btnLeftClickLockedBadge: String
    lateinit var btnLeftClickLockedHint: String
    lateinit var btnActDefault: String
    lateinit var btnActLeft: String
    lateinit var btnActRight: String
    lateinit var btnActMiddle: String
    lateinit var btnActForward: String
    lateinit var btnActBack: String
    lateinit var btnActDpiCycle: String
    lateinit var btnActMediaPlay: String
    lateinit var btnActMediaVolUp: String
    lateinit var btnActMediaVolDown: String
    lateinit var btnActMacroFmt: (String) -> String
    lateinit var btnActDisable: String

    // Mouse Performance Tab
    lateinit var perfPollingCardTitle: String
    lateinit var perfReportRateLabel: String
    lateinit var perfWiredNote: String
    lateinit var perfSensorModeLabel: String
    lateinit var perfSensorModeDesc: String
    lateinit var perfModeLp: String
    lateinit var perfModeHp: String
    lateinit var perfModeCorded: String
    lateinit var perfDebouncePowerTitle: String
    lateinit var perfClickDebounceLabel: String
    lateinit var perfSleepTimeoutLabel: String
    lateinit var perfSleep30s: String
    lateinit var perfSleep1m: String
    lateinit var perfSleep5m: String
    lateinit var perfSleep10m: String
    lateinit var perfSleep30m: String
    lateinit var perfReceiverLedLabel: String
    lateinit var perfRecConnBattery: String
    lateinit var perfRecPollingColor: String
    lateinit var perfRecBatteryWarn: String
    lateinit var perfRecLedOff: String
    lateinit var perfCalibrationTitle: String
    lateinit var perfLodLabel: String
    lateinit var perfLodDesc: String
    lateinit var perfMotionSyncLabel: String
    lateinit var perfMotionSyncDesc: String
    lateinit var perfAngleSnapLabel: String
    lateinit var perfAngleSnapDesc: String
    lateinit var perfRippleLabel: String
    lateinit var perfRippleDesc: String
    lateinit var perfRapidFireTitle: String
    lateinit var perfFireCountLabel: String
    lateinit var perfFireCountDesc: String
    lateinit var perfFireHold: String
    lateinit var perfFireIntervalLabel: String

    // Keyboard Overview & Lighting Tab
    lateinit var kbRefreshStatus: String
    lateinit var kbPerKeyBufferLabel: String
    lateinit var kbCustomLedsSub: String
    lateinit var kbRemappingsLabel: String
    lateinit var kbBaseFnSub: String
    lateinit var kbTelemetryTitle: String
    lateinit var lightPerKeyTitle: String
    lateinit var lightPerKeySubtitle: (Int) -> String
    lateinit var lightClearAll: String
    lateinit var lightClearSelected: String
    lateinit var lightSelectAll: String
    lateinit var lightFillAll: String
    lateinit var lightApplyPerKey: String
    lateinit var lightPaintToolLabel: String
    lateinit var lightPaintToolDesc: String
    lateinit var lightEffectsTitle: String
    lateinit var lightEffectsSubtitle: String
    lateinit var lightEffectModeLabel: String
    lateinit var lightBrightnessLabel: String
    lateinit var lightSpeedLabel: String
    lateinit var lightDirectionLabel: String
    lateinit var lightDirectionDesc: String
    lateinit var lightDirLeftToRight: String
    lateinit var lightDirRightToLeft: String
    lateinit var lightDirUp: String
    lateinit var lightDirDown: String
    lateinit var lightRainbowLabel: String
    lateinit var lightRainbowDesc: String
    lateinit var lightActiveSwatchLabel: String
    lateinit var lightCustomRgbLabel: String
    lateinit var lightPerKeyActiveNotice: String
    lateinit var lightApplyEffectBtn: String
    lateinit var lightSideBarTitle: String
    lateinit var lightSideBarSubtitle: String
    lateinit var lightSideBarEffectLabel: String
    lateinit var lightApplySideBarBtn: String

    // Keyboard Keys & Shared Macros Tab
    lateinit var keysBaseLayerTitle: String
    lateinit var keysFnLayerTitle: String
    lateinit var keysLayerSubtitle: (Int, String) -> String
    lateinit var keysBaseLayerBtn: String
    lateinit var keysFnLayerBtn: String
    lateinit var keysResetLayer: String
    lateinit var keysReadFromDevice: (String) -> String
    lateinit var keysApplyKeymap: (String) -> String
    lateinit var keysAssignSelectedTitle: (String) -> String
    lateinit var keysAssignTitle: String
    lateinit var keysHidCurrentFmt: (Int, String) -> String
    lateinit var keysClickToAssignHint: String
    lateinit var keysNoKeySelectedBody: String
    lateinit var keysCatStandard: String
    lateinit var keysCatMedia: String
    lateinit var keysCatMouse: String
    lateinit var keysOptDefault: String
    lateinit var keysOptDisable: String
    lateinit var keysOptVolUp: String
    lateinit var keysOptVolDown: String
    lateinit var keysOptMute: String
    lateinit var keysOptPlayPause: String
    lateinit var keysOptNextTrack: String
    lateinit var keysOptPrevTrack: String
    lateinit var keysOptMouseLeft: String
    lateinit var keysOptMouseRight: String
    lateinit var keysOptMouseMiddle: String
    lateinit var keysActionDefaultShort: String
    lateinit var keysActionDisabledShort: String
    lateinit var keysActionMediaShort: (Int) -> String
    lateinit var keysActionMouseShort: (Int) -> String
    lateinit var keysActionMacroShort: (Int) -> String
    lateinit var keysActionKeyShort: (Int) -> String

    lateinit var macrosListTitle: (Int) -> String
    lateinit var macrosNewBtn: String
    lateinit var macrosDefaultNameFmt: (Int) -> String
    lateinit var macrosEmptyHint: String
    lateinit var macrosStepsCount: (Int) -> String
    lateinit var macrosEditorTitle: String
    lateinit var macrosUnintegratedBadge: String
    lateinit var macrosSelectHint: String
    lateinit var macrosPlayOnce: String
    lateinit var macrosRepeatHeld: String
    lateinit var macrosToggleLoop: String
    lateinit var macrosRecordBtn: String
    lateinit var macrosRecordNotice: String
    lateinit var macrosAddDelayBtn: String
    lateinit var macrosClearStepsBtn: String
    lateinit var macrosDeleteBtn: String
    lateinit var macrosTimelineHeader: (Int) -> String
    lateinit var macrosTimelineEmpty: String
    lateinit var macrosRemoveStepTooltip: String

    // Keyboard Screen (TFT) Tab
    lateinit var screenPreviewTitle: String
    lateinit var screenPreviewSubtitle: String
    lateinit var screenSlotFmt: (Int) -> String
    lateinit var screenScaleCover: String
    lateinit var screenScaleContain: String
    lateinit var screenTargetSlotLabel: String
    lateinit var screenSlot1: String
    lateinit var screenSlot2: String
    lateinit var screenAspectLabel: String
    lateinit var screenCover: String
    lateinit var screenFit: String
    lateinit var screenBrightnessLabel: String
    lateinit var screenApplyBrightnessBtn: String
    lateinit var screenSyncClockBtn: String
    lateinit var screenUploadCardTitle: String
    lateinit var screenUploadCardSubtitle: String
    lateinit var screenUploadTestBtn: String
    lateinit var screenUploadSelectedBtn: String
    lateinit var screenRechooseMediaBtn: String
    lateinit var screenSourceSizeFmt: (Int, Int) -> String
    lateinit var screenDecodingMedia: String
    lateinit var screenCancelUploadBtn: String
    lateinit var screenPreviewDraftBadge: String
    lateinit var screenPreviewUploadedBadge: (Int) -> String
    lateinit var screenFramesInfoFmt: (Int) -> String
    lateinit var screenBrightnessUnsupported: String
    lateinit var screenInvalidImageErr: String
    lateinit var screenPreparingFrame: String
    lateinit var screenStageAcquiring: String
    lateinit var screenStageWaitingAck: String
    lateinit var screenStageFinalizing: String
    lateinit var screenUploadingProgressFmt: (Int, Int, Int) -> String
    lateinit var screenChooseMediaBtn: String
    lateinit var screenChooseMediaNotice: String
    lateinit var screenUsbRequiredNote: String
    lateinit var screenLibraryTitle: String
    lateinit var screenLibrarySubtitle: String
    lateinit var screenLibraryUnintegrated: String
    lateinit var screenLibSlot1: String
    lateinit var screenLibSlot2: String
    lateinit var screenLibEmpty: String

    // Keyboard Configuration & Snapshots Tab
    lateinit var cfgBehaviorTitle: String
    lateinit var cfgBehaviorSubtitle: String
    lateinit var cfgWinLockLabel: String
    lateinit var cfgWinLockDesc: String
    lateinit var cfgAltF4Label: String
    lateinit var cfgAltF4Desc: String
    lateinit var cfgAltTabLabel: String
    lateinit var cfgAltTabDesc: String
    lateinit var cfgFnModeLabel: String
    lateinit var cfgFnModeDesc: String
    lateinit var cfgFnMomentary: String
    lateinit var cfgFnToggle: String
    lateinit var cfgSleepLabel: String
    lateinit var cfgSleepNever: String
    lateinit var cfgSleep1m: String
    lateinit var cfgSleep5m: String
    lateinit var cfgSleep30m: String
    lateinit var cfgDebounceLabel: String
    lateinit var cfgResp1: String
    lateinit var cfgResp2: String
    lateinit var cfgResp3: String
    lateinit var cfgResp4: String
    lateinit var cfgResp5: String
    lateinit var cfgApplyBtn: String
    lateinit var cfgHostIntegrationTitle: String
    lateinit var cfgHostUnintegratedBadge: String
    lateinit var cfgBlackoutLabel: String
    lateinit var cfgBlackoutDesc: String
    lateinit var cfgSnapshotsTitle: String
    lateinit var cfgSnapshotsSubtitle: (Int) -> String
    lateinit var cfgDumpSaveBtn: String
    lateinit var cfgSnapshotsEmpty: String
    lateinit var cfgSelectedBackupLabel: String
    lateinit var cfgImportFileBtn: String
    lateinit var cfgExportSelectedBtn: String
    lateinit var cfgFlashSelectedBtn: String
    lateinit var cfgFactoryResetBtn: String
    lateinit var cfgClockSyncTitle: String
    lateinit var cfgClockSyncSubtitle: String
    lateinit var cfgSyncNowBtn: String

    // Device Hardware Section (Mouse Tab 6 & Keyboard Tab 7)
    lateinit var devHwInfoTitle: String
    lateinit var devHwProtocolFmt: (String, String, String) -> String
    lateinit var devModelIdLabel: String
    lateinit var devModelIdDesc: String
    lateinit var devConnStateLabel: String
    lateinit var devFirmwareLabel: String
    lateinit var devClickRefresh: String
    lateinit var devBatteryLabel: String
    lateinit var devBatteryWired: String
    lateinit var devUsbRulesLabel: String
    lateinit var devReadInfoBtn: String
    lateinit var devDumpBackupBtn: String
    lateinit var devResetCardTitle: String
    lateinit var devResetCardSubtitle: String
    lateinit var devResetCardBody: (String) -> String
    lateinit var devRestoreDefaultsBtn: String
    lateinit var devUsbInterfacesTitle: String
    lateinit var devUsbInterfacesHint: String
    lateinit var devNoActiveUsb: String
    lateinit var devControlEpOnly: String
    lateinit var devDiagnosticsTitle: String
    lateinit var devDiagnosticsSubtitle: String
    lateinit var devOpenHexConsoleBtn: String

    // Application Settings Page (Language Selector lives here!)
    lateinit var settingsCategory: String
    lateinit var settingsPageTitle: String
    lateinit var settingsPageSubtitle: String
    lateinit var settingsLanguageCardTitle: String
    lateinit var settingsLanguageLabel: String
    lateinit var settingsLanguageDesc: String
    lateinit var settingsInterfaceTitle: String
    lateinit var settingsThemeLabel: String
    lateinit var settingsThemeDesc: String
    lateinit var settingsThemeValue: String
    lateinit var settingsAccentLabel: String
    lateinit var settingsAccentDesc: String
    lateinit var settingsAccentValue: String
    lateinit var settingsWindowModeLabel: String
    lateinit var settingsWindowModeDesc: String
    lateinit var settingsWindowModeValue: String
    lateinit var settingsDriversTitle: (Int) -> String
    lateinit var settingsDriverDescFmt: (String, String) -> String
    lateinit var settingsDiagnosticsTitle: (Int) -> String
    lateinit var settingsClearLogsBtn: String

    // Dialogs & Notifications (MainActivity)
    lateinit var toastNoSavedBackup: String
    lateinit var toastConnectUsbFirst: String
    lateinit var toastConnectKeyboardFirst: String
    lateinit var toastAppliedKeyboard: String
    lateinit var toastSavedFileFmt: (String) -> String
    lateinit var toastExportedFileFmt: (String) -> String
    lateinit var toastLoadErrorFmt: (String) -> String
    lateinit var toastErrorFmt: (String) -> String
    lateinit var toastCopiedLogsFmt: (Int) -> String
    lateinit var dlgFlashTitle: String
    lateinit var dlgFlashBodyFmt: (String, String, String, String) -> String
    lateinit var dlgFlashConfirm: String
    lateinit var dlgRestoreTitle: String
    lateinit var dlgRestoreBodyFmt: (String) -> String
    lateinit var dlgFullFactoryCheck: String
    lateinit var dlgRestoreConfirm: String
    lateinit var hexModalTitle: String
    lateinit var hexModalSubtitleFmt: (String, String, String) -> String
    lateinit var hexReportIdLabel: String
    lateinit var hexPayloadLabel: String
    lateinit var hexSendTxBtn: String
    lateinit var hexLiveStreamHeader: (Int) -> String
    lateinit var hexEmptyLogs: String

    // Live Apply Sync Statuses
    lateinit var liveStatusSelected: String
    lateinit var liveStatusPending: String
    lateinit var liveStatusApplying: String
    lateinit var liveStatusApplied: String
    lateinit var liveStatusSentUnconfirmed: String
    lateinit var liveStatusReadback: String
    lateinit var liveStatusFailed: String
    lateinit var liveStatusUnsupported: String
    lateinit var liveStatusUnknown: String
    // JVM allows max 255 constructor args; AppStrings has ~390 fields, so they are lateinit properties.
    fun liveStatusLabel(status: LiveApplyStatus): String = when (status) {
        LiveApplyStatus.SELECTED -> liveStatusSelected
        LiveApplyStatus.PENDING -> liveStatusPending
        LiveApplyStatus.APPLYING -> liveStatusApplying
        LiveApplyStatus.APPLIED -> liveStatusApplied
        LiveApplyStatus.SENT_UNCONFIRMED -> liveStatusSentUnconfirmed
        LiveApplyStatus.READBACK -> liveStatusReadback
        LiveApplyStatus.FAILED -> liveStatusFailed
        LiveApplyStatus.UNSUPPORTED -> liveStatusUnsupported
        LiveApplyStatus.UNKNOWN -> liveStatusUnknown
    }
    /**
     * Translates dynamic hardware/profile strings (lighting effect names, spec labels, taglines)
     * in the UI layer without modifying untouchable driver/profile classes.
     */
    fun trDynamic(raw: String): String {
        if (lang == AppLanguage.EN) {
            return EN_DYNAMIC_MAP[raw] ?: raw
        }
        return VI_DYNAMIC_MAP[raw] ?: raw
    }
}

private val VI_DYNAMIC_MAP = mapOf(
    // Lighting & Side Bar modes
    "Static" to "Tĩnh (Static)",
    "Single On" to "Sáng khi nhấn",
    "Single Off" to "Tắt khi nhấn",
    "Glittering" to "Lấp lánh",
    "Fluttering" to "Chấp chới",
    "Colourful" to "Đa sắc",
    "Breath" to "Nhịp thở",
    "Spectrum" to "Quang phổ",
    "Outward" to "Lan tỏa",
    "Scrolling" to "Cuộn sóng",
    "Rolling" to "Chuyển dải (Rolling)",
    "Rotating" to "Xoay vòng",
    "Explode" to "Bùng nổ",
    "Launch" to "Phóng tia",
    "Ripples" to "Gợn sóng",
    "Flowing" to "Dòng chảy",
    "Pulsating" to "Nhịp đập",
    "Tilt" to "Nghiêng chéo",
    "Shuttle" to "Con thoi",
    "Off" to "Tắt",
    "Red" to "Đỏ",
    "Blue" to "Xanh dương",
    "Neon" to "Neon",
    // Specs & Taglines
    "Layout" to "Bố cục",
    "Connectivity" to "Kết nối",
    "Screen" to "Màn hình",
    "Battery" to "Pin",
    "Lighting" to "Đèn RGB",
    "Protocol" to "Giao thức",
    "75% · 80 keys" to "75% · 80 phím",
    "Per-key RGB · 19 effects + Off + Side Bar" to "RGB từng phím · 19 hiệu ứng + Tắt + Viền LED",
    "75% gasket-mount keyboard with 1.14\" TFT screen and multifunction knob" to
        "Bàn phím cơ gasket 75% trang bị màn hình TFT 1.14\" và núm xoay đa năng",
    "Base" to "Lớp chuẩn",
    "Overview" to "Tổng quan",
    "Profile 1" to "Hồ sơ 1",
    "Profile 2" to "Hồ sơ 2",
    "Profile 3" to "Hồ sơ 3"
)

private val EN_DYNAMIC_MAP = mapOf(
    // Translate Vietnamese strings inside V9ProPlusStubDriver & S75ProDriver presets when English is active
    "Loại" to "Category",
    "Gaming Mouse (Stub)" to "Gaming Mouse (Stub)",
    "Trạng thái" to "Status",
    "Chưa xác thực VID/PID & opcode" to "Awaiting VID/PID & opcode verification",
    "Tham chiếu mẫu" to "Reference Model",
    "Xem SC900 / SC390 trong ref-aulatoolkit" to "See SC900 / SC390 in AULA Toolkit",
    "Placeholder driver cho chuột AULA V9 Pro Plus — sẵn sàng nạp VID/PID & packet" to
        "Stub driver foundation for AULA V9 Pro Plus gaming mouse — ready for VID/PID & HID opcodes",
    "Bàn phím" to "Keyboard",
    "Chuột" to "Mouse",
    "Đọc LED Per-Key (04 F5, count=9)" to "Read Per-Key LED (04 F5, count=9)",
    "Lệnh BEGIN (04 18)" to "BEGIN Command (04 18)",
    "Payload LED Static Cyan (AA 55)" to "Static Cyan LED Payload (AA 55)",
    "Payload LED Rolling Rainbow (AA 55)" to "Rolling Rainbow LED Payload (AA 55)",
    "Payload Đồng bộ đồng hồ TFT (AA 55)" to "TFT Clock Sync Payload (AA 55)",
    "Đọc Pin 2.4G Dongle (32B cmd 0x20)" to "Read 2.4G Dongle Battery (32B cmd 0x20)",
    "Thăm dò gói 64B rỗng (Stub)" to "Probe Empty 64B Packet (Stub)",
    "Mẫu 9B giống SC900/Incott (rId 0x09)" to "9B SC900/Incott-like Frame (rId 0x09)"
)

val EnStrings = AppStrings().apply {
    lang = AppLanguage.EN
    appTitle = "Device Studio"
    headerWorking = "Working…"
    headerRescan = "Rescan"
    headerLogs = "Logs"
    headerLogsCount = { n -> "Logs ($n)" }
    headerSettingsTooltip = "Settings"
    commonCancel = "Cancel"
    commonClose = "Close"
    commonCopy = "Copy"
    commonClear = "Clear"
    commonRetry = "Retry"
    commonSelected = "Selected"
    commonLoading = "Loading device data…"
    commonUnintegratedBadge = "UI Shell · Driver Pending"
    commonUiShellShort = "UI Shell"

    statusUsbWired = "USB Wired"
    statusWireless24G = "2.4G Wireless"
    statusAwaitingPermission = "Awaiting USB Permission"
    statusDisconnected = "Disconnected"
    statusOffline = "Offline"
    statusTapToClaim = "Click to claim"
    statusChargingFmt = { pct -> "$pct% · Charging" }
    statusClaimed = "Claimed"
    statusClickToConnect = "Click to Connect"
    statusVerified = "Verified"
    statusStubFoundation = "Stub Foundation"
    statusReadOnlyStub = "Read-only Stub"

    navHome = "Home"
    navDevicesSection = "DEVICES"
    sidebarRescanTooltip = "Rescan devices"
    sidebarNoUsbOtg = "No USB OTG detected"
    sidebarUsbOtgCount = { n -> "$n USB OTG attached" }
    sidebarToggleTooltip = "Toggle Sidebar"

    homeSuiteSubtitle = "AULA PERIPHERAL SUITE · SAMSUNG DEX"
    greetNight = "Good night"
    greetMorning = "Good morning"
    greetAfternoon = "Good afternoon"
    greetEvening = "Good evening"
    homeUsbDetectedHint = { n -> "$n USB OTG device(s) detected — select below to claim interface" }
    homeNoDeviceHint = "No supported AULA device is currently connected. Connect a supported keyboard or mouse via USB-C or 2.4G OTG to begin."
    homeConnectedLabel = "CONNECTED"
    homeDevicesTitle = "Devices"
    homeDevicesSubtitle = "Select a connected device or open a peripheral workspace"
    homeDisconnect = "Disconnect"
    homeRescanUsb = "Rescan USB"
    homeConfigure = "Configure"
    homeProtocolBadge = { proto -> "Protocol: $proto" }
    homeStubBadge = { proto -> "Stub · $proto" }
    homeOtgBusTitle = { n -> "USB OTG Host Bus ($n)" }
    homeOtgBusSubtitle = "Physical USB devices detected by Android UsbManager"
    homeOtgEmptyHint = "No USB OTG peripheral detected yet. Plug in your AULA cable or 2.4 GHz receiver and click Rescan USB."
    homeOtgInterfacesFmt = { vid, pid, count -> "VID $vid · PID $pid · $count HID interface(s)" }
    deviceKindKeyboard = "KEYBOARD"
    deviceKindMouse = "MOUSE"

    profileLabel = "PROFILE"
    profileNameFmt = { idx -> "Profile $idx" }
    profileRenameTooltip = "Rename (UI Shell · Pending Profile Engine)"
    profileCreateTooltip = "New Profile (UI Shell · Pending Profile Engine)"
    profileDuplicateTooltip = "Duplicate (UI Shell · Pending Profile Engine)"
    profileDeleteTooltip = "Delete (UI Shell · Pending Profile Engine)"
    profileRenameNotice = "Profile rename will be connected in the Profile Engine phase."
    profileCreateNotice = "Profile creation will be connected in the Profile Engine phase."
    profileDuplicateNotice = "Profile duplication will be connected in the Profile Engine phase."
    profileDeleteNotice = "Profile deletion will be connected in the Profile Engine phase."
    profileImport = "Import"
    profileExport = "Export"
    profileBackupOnboard = "Backup Onboard"
    profileApplyToDevice = "Apply to Device"

    tabOverview = "Overview"
    tabDpi = "DPI"
    tabButtons = "Buttons"
    tabPerformance = "Performance"
    tabLighting = "Lighting"
    tabKeys = "Keys"
    tabMacros = "Macros"
    tabScreen = "Screen"
    tabConfiguration = "Configuration"
    tabDevice = "Device"

    toolSelect = "Select"
    toolBrush = "Brush"
    toolFillAll = "Fill All"
    toolEraser = "Eraser"

    kbLayoutTitle = "AULA S75 Pro Layout (80 Keys)"
    kbLayerBadge = { layer -> "Layer: $layer" }
    kbSelectedCount = { n -> "Selected: $n" }
    kbHoverFmt = { name, code -> "Hover: %s [0x%02X]".format(name, code) }
    kbCtxPaintCurrent = { r, g, b -> "Paint current color (#%02X%02X%02X)".format(r, g, b) }
    kbCtxAssignKey = { name -> "Select key: $name" }
    kbCtxClearKey = "Clear key color"
    kbToolbarLabel = "Key Tools:"
    kbDexHint = "DeX Tip: Hover to inspect • Right-click for context menu • Hold Ctrl/Shift to multi-select"

    mouseStubBadge = "Stub Driver · Awaiting VID/PID"
    mouseProbeReport = "Probe GET_REPORT"
    mouseMetricDpiLabel = "DPI STAGE (PREVIEW)"
    mouseMetricStageSub = { active, total -> "Stage $active / $total" }
    mouseMetricPollingLabel = "POLLING RATE (PREVIEW)"
    mouseMotionSyncOn = "Motion Sync ON"
    mouseMotionSyncOff = "Motion Sync OFF"
    mouseMetricProtocolLabel = "DRIVER PROTOCOL"
    specsTitle = "Specifications"
    mouseLastProbeTitle = "Last Probe Report"

    dpiStagesTitle = "DPI Stages"
    dpiStagesSubtitle = "50 – 26,000 DPI · 50 DPI step"
    dpiUnintegratedBadge = "UI Shell · DPI Driver Pending"
    dpiCyclesTitle = "Stages in Cycle"
    dpiActiveStagesLabel = "Active stages"
    dpiCurrentStageFmt = { stage, dpi -> "Active stage: Stage $stage ($dpi DPI)" }
    dpiLedTitle = "DPI Indicator LED"
    dpiLedOff = "Off"
    dpiLedSteady = "Steady"
    dpiLedBreathing = "Breathing"
    dpiSensorArchTitle = "Sensor Architecture"
    dpiSensorArchName = "PixArt PAW3395 / PAW3950 Class (Reference)"
    dpiSensorArchNote = "Values above are local UI preview state only. Hardware write activates once V9 Pro Plus opcodes are integrated."

    btnSlotLeft = "Left Click"
    btnSlotRight = "Right Click"
    btnSlotMiddle = "Middle Click (Wheel)"
    btnSlotForward = "Forward (Button 5)"
    btnSlotBack = "Back (Button 4)"
    btnSlotDpi = "DPI Cycle Button"
    btnLayoutTitle = "Button Mapping Layout"
    btnLayoutSubtitle = "Click a hotspot on the mouse diagram to inspect or assign"
    btnResetDefaults = "Reset to Defaults"
    btnAssignSelectedTitle = { name -> "Assign: $name" }
    btnAssignTitle = "Button Assignment"
    btnAssignSubtitle = "UI preview state — hardware button write not yet integrated"
    btnSelectHotspotHint = "Select a button hotspot on the mouse diagram."
    btnLeftClickLockedBadge = "Primary Left Click Locked"
    btnLeftClickLockedHint = "Left Click is locked for safety unless another button is assigned as Primary Click first."
    btnActDefault = "Default Mouse Function"
    btnActLeft = "Mouse · Left Click"
    btnActRight = "Mouse · Right Click"
    btnActMiddle = "Mouse · Middle Click"
    btnActForward = "Mouse · Browser Forward"
    btnActBack = "Mouse · Browser Back"
    btnActDpiCycle = "DPI · Next Stage"
    btnActMediaPlay = "Media · Play / Pause"
    btnActMediaVolUp = "Media · Volume Up"
    btnActMediaVolDown = "Media · Volume Down"
    btnActMacroFmt = { name -> "Macro · $name" }
    btnActDisable = "Disable Button"

    perfPollingCardTitle = "Polling Rate & Sensor Mode"
    perfReportRateLabel = "Polling Rate (Hz)"
    perfWiredNote = "2000 Hz and above require a 2.4 GHz 4K/8K high-speed wireless receiver."
    perfSensorModeLabel = "Sensor Mode"
    perfSensorModeDesc = "Balance between battery efficiency and tracking speed"
    perfModeLp = "LP (Eco)"
    perfModeHp = "HP (Gaming)"
    perfModeCorded = "Corded"
    perfDebouncePowerTitle = "Debounce, Sleep & Receiver"
    perfClickDebounceLabel = "Debounce Time"
    perfSleepTimeoutLabel = "Sleep Timeout"
    perfSleep30s = "30 sec"
    perfSleep1m = "1 min"
    perfSleep5m = "5 min"
    perfSleep10m = "10 min"
    perfSleep30m = "30 min"
    perfReceiverLedLabel = "Receiver LED Mode"
    perfRecConnBattery = "Connection + Battery"
    perfRecPollingColor = "Polling Rate Color"
    perfRecBatteryWarn = "Battery Warning Only"
    perfRecLedOff = "LED Off"
    perfCalibrationTitle = "Sensor Calibration"
    perfLodLabel = "Lift-off Distance (LOD)"
    perfLodDesc = "Sensor tracking cutoff height"
    perfMotionSyncLabel = "Motion Sync"
    perfMotionSyncDesc = "Synchronize sensor SPI reads with USB polling intervals"
    perfAngleSnapLabel = "Angle Snapping"
    perfAngleSnapDesc = "Smooth minor diagonal drift into straight horizontal/vertical lines"
    perfRippleLabel = "Ripple Control"
    perfRippleDesc = "Reduce high-DPI jitter above 3200 DPI"
    perfRapidFireTitle = "Rapid Fire"
    perfFireCountLabel = "Rapid Fire Clicks"
    perfFireCountDesc = "Clicks triggered per press"
    perfFireHold = "While Held"
    perfFireIntervalLabel = "Fire Interval"

    kbRefreshStatus = "Refresh Status"
    kbPerKeyBufferLabel = "PER-KEY BUFFER"
    kbCustomLedsSub = "Custom LEDs"
    kbRemappingsLabel = "KEY REMAPPINGS"
    kbBaseFnSub = "Base + Fn"
    kbTelemetryTitle = "Device Telemetry"
    lightPerKeyTitle = "Per-Key RGB Lighting"
    lightPerKeySubtitle = { n -> "$n / 80 keys painted in custom buffer" }
    lightClearAll = "Clear All"
    lightClearSelected = "Clear Selected"
    lightSelectAll = "Select All"
    lightFillAll = "Fill All"
    lightApplyPerKey = "Apply Per-Key RGB"
    lightPaintToolLabel = "Canvas Paint Tool"
    lightPaintToolDesc = "Use Brush or Fill All to paint keys directly on the keyboard preview above"
    lightEffectsTitle = "Lighting Effect & Parameters"
    lightEffectsSubtitle = "19 built-in hardware effects + Off"
    lightEffectModeLabel = "Effect Mode"
    lightBrightnessLabel = "Brightness"
    lightSpeedLabel = "Animation Speed"
    lightDirectionLabel = "Direction"
    lightDirectionDesc = "Wave / sweep travel direction"
    lightDirLeftToRight = "Left → Right"
    lightDirRightToLeft = "Right → Left"
    lightDirUp = "Up"
    lightDirDown = "Down"
    lightRainbowLabel = "Rainbow Multicolor"
    lightRainbowDesc = "Override static RGB color with spectrum cycling"
    lightActiveSwatchLabel = "Active Color Swatch"
    lightCustomRgbLabel = "Custom RGB"
    lightPerKeyActiveNotice = "Per-Key RGB (0x80) active on device — changing an effect switches back"
    lightApplyEffectBtn = "Apply Effect to Keyboard"
    lightSideBarTitle = "Side Light Bar"
    lightSideBarSubtitle = "Independent chassis accent bar mode"
    lightSideBarEffectLabel = "Side Bar Effect"
    lightApplySideBarBtn = "Apply Side Bar Mode"

    keysBaseLayerTitle = "Base Layer Key Mapping"
    keysFnLayerTitle = "Fn Layer Key Mapping"
    keysLayerSubtitle = { n, layer -> "$n custom binding(s) in $layer layer" }
    keysBaseLayerBtn = "Base Layer"
    keysFnLayerBtn = "Fn Layer"
    keysResetLayer = "Reset Layer"
    keysReadFromDevice = { layer -> "Read $layer from Device" }
    keysApplyKeymap = { layer -> "Apply $layer Keymap" }
    keysAssignSelectedTitle = { name -> "Assign Key: $name" }
    keysAssignTitle = "Key Mapping"
    keysHidCurrentFmt = { code, act -> "HID 0x%02X · Current: %s".format(code, act) }
    keysClickToAssignHint = "Click any key on the keyboard layout to assign an action"
    keysNoKeySelectedBody = "No key selected. Left-click a keycap on the 80-key layout to inspect and remap its Base or Fn binding."
    keysCatStandard = "Standard"
    keysCatMedia = "Media"
    keysCatMouse = "Mouse"
    keysOptDefault = "Default Key Function"
    keysOptDisable = "Disable Key"
    keysOptVolUp = "Volume Up"
    keysOptVolDown = "Volume Down"
    keysOptMute = "Mute Audio"
    keysOptPlayPause = "Play / Pause"
    keysOptNextTrack = "Next Track"
    keysOptPrevTrack = "Previous Track"
    keysOptMouseLeft = "Mouse Left Click"
    keysOptMouseRight = "Mouse Right Click"
    keysOptMouseMiddle = "Mouse Middle Click"
    keysActionDefaultShort = "Default"
    keysActionDisabledShort = "Disabled"
    keysActionMediaShort = { u -> "Media (0x%04X)".format(u) }
    keysActionMouseShort = { id -> "Mouse (#$id)" }
    keysActionMacroShort = { idx -> "Macro M$idx" }
    keysActionKeyShort = { c -> "Key (0x%02X)".format(c) }

    macrosListTitle = { n -> "Macros ($n)" }
    macrosNewBtn = "New Macro"
    macrosDefaultNameFmt = { idx -> "Macro $idx" }
    macrosEmptyHint = "No macros created yet. Click New Macro to build a sequence."
    macrosStepsCount = { n -> "$n steps" }
    macrosEditorTitle = "Macro Editor"
    macrosUnintegratedBadge = "UI Shell · Macro Driver Pending"
    macrosSelectHint = "Select or create a macro from the left panel."
    macrosPlayOnce = "Play Once"
    macrosRepeatHeld = "Repeat While Held"
    macrosToggleLoop = "Toggle Loop"
    macrosRecordBtn = "Record Keys (Pending)"
    macrosRecordNotice = "Live keystroke recording will be connected in the Macro Engine phase."
    macrosAddDelayBtn = "+ 50ms Delay"
    macrosClearStepsBtn = "Clear Steps"
    macrosDeleteBtn = "Delete Macro"
    macrosTimelineHeader = { n -> "EVENT TIMELINE ($n EVENTS)" }
    macrosTimelineEmpty = "0 events in sequence. Add steps or delays above."
    macrosRemoveStepTooltip = "Remove step"

    screenPreviewTitle = "TFT Display Preview"
    screenPreviewSubtitle = "1.14\" IPS · 135 × 240 px · RGB565"
    screenSlotFmt = { slot -> "SLOT $slot · 135×240" }
    screenScaleCover = "Scale: Cover"
    screenScaleContain = "Scale: Fit"
    screenTargetSlotLabel = "Preview Target Slot"
    screenSlot1 = "Slot 1"
    screenSlot2 = "Slot 2"
    screenAspectLabel = "Aspect Scaling"
    screenCover = "Cover"
    screenFit = "Fit"
    screenBrightnessLabel = "Screen Brightness"
    screenApplyBrightnessBtn = "Apply Brightness"
    screenSyncClockBtn = "Sync Clock"
    screenUploadCardTitle = "Frame & Animation Upload"
    screenUploadCardSubtitle = "Max 141 frames · 4096-byte USB Interrupt chunks · Min 30ms frame delay"
    screenUploadTestBtn = "Upload RGB565 Test Frame"
    screenUploadSelectedBtn = "Upload to TFT Screen"
    screenRechooseMediaBtn = "Choose Another"
    screenSourceSizeFmt = { w, h -> "Source: $w × $h → Target: 135 × 240" }
    screenDecodingMedia = "Decoding image / GIF…"
    screenCancelUploadBtn = "Cancel Upload"
    screenPreviewDraftBadge = "Local Preview (Not Uploaded)"
    screenPreviewUploadedBadge = { slot -> "Sent to Slot $slot (Unconfirmed)" }
    screenFramesInfoFmt = { n -> "135 × 240 · $n frame(s)" }
    screenBrightnessUnsupported = "TFT brightness control is not exposed by the S75 Pro aula04 protocol"
    screenInvalidImageErr = "Unable to decode selected image or GIF"
    screenPreparingFrame = "Preparing 135×240 RGB565 frame…"
    screenStageAcquiring = "Acquiring dedicated screen USB interface…"
    screenStageWaitingAck = "Waiting for keyboard chunk ACK…"
    screenStageFinalizing = "Finalizing TFT transfer (END 0x02)…"
    screenUploadingProgressFmt = { done, total, pct -> "Uploading: %d / %d chunks (%d%%)".format(done, total, pct) }
    screenChooseMediaBtn = "Choose Image / GIF"
    screenChooseMediaNotice = "Image/GIF media decoder will be connected in the Screen Media phase."
    screenUsbRequiredNote = "Bulk TFT frame upload requires USB Wired mode (aula04 4KB chunks)."
    screenLibraryTitle = "Image / GIF Library & Media Slots"
    screenLibrarySubtitle = "Local media management workspace"
    screenLibraryUnintegrated = "UI Shell · Library Pending"
    screenLibSlot1 = "Slot 1 · System Status"
    screenLibSlot2 = "Slot 2 · Custom Art"
    screenLibEmpty = "Library · Empty"

    cfgBehaviorTitle = "Keyboard Behavior & Lock Functions"
    cfgBehaviorSubtitle = "Onboard gaming locks, Fn behavior, sleep & debounce"
    cfgWinLockLabel = "Disable Windows Key"
    cfgWinLockDesc = "Prevent accidental Start/Meta triggers during fullscreen games"
    cfgAltF4Label = "Disable Alt + F4"
    cfgAltF4Desc = "Block accidental window close shortcut"
    cfgAltTabLabel = "Disable Alt + Tab"
    cfgAltTabDesc = "Block accidental task switching"
    cfgFnModeLabel = "Fn Layer Switch Mode"
    cfgFnModeDesc = "Hold vs toggle latch behavior for Fn key"
    cfgFnMomentary = "Momentary"
    cfgFnToggle = "Toggle"
    cfgSleepLabel = "Wireless Sleep Timeout"
    cfgSleepNever = "Never Sleep"
    cfgSleep1m = "1 Minute"
    cfgSleep5m = "5 Minutes"
    cfgSleep30m = "30 Minutes"
    cfgDebounceLabel = "Key Debounce / Response"
    cfgResp1 = "Level 1 (Fastest)"
    cfgResp2 = "Level 2"
    cfgResp3 = "Level 3 (Balanced)"
    cfgResp4 = "Level 4"
    cfgResp5 = "Level 5 (Conservative)"
    cfgApplyBtn = "Apply Configuration"
    cfgHostIntegrationTitle = "Host & Display Integration"
    cfgHostUnintegratedBadge = "UI Shell · ScreenState Pending"
    cfgBlackoutLabel = "Turn Off Lighting When Monitor Sleeps"
    cfgBlackoutDesc = "Turn off RGB & TFT automatically when external DeX display powers down"
    cfgSnapshotsTitle = "Onboard Configuration Snapshots"
    cfgSnapshotsSubtitle = { n -> "$n saved backup file(s) in app storage" }
    cfgDumpSaveBtn = "Dump & Save Onboard Snapshot"
    cfgSnapshotsEmpty = "No snapshots saved yet. Create an onboard backup before flashing custom changes."
    cfgSelectedBackupLabel = "Selected Snapshot"
    cfgImportFileBtn = "Import File…"
    cfgExportSelectedBtn = "Export Selected…"
    cfgFlashSelectedBtn = "Flash Selected Snapshot"
    cfgFactoryResetBtn = "Factory Reset…"
    cfgClockSyncTitle = "System Clock Sync"
    cfgClockSyncSubtitle = "Synchronize onboard keyboard clock with Android / DeX system time"
    cfgSyncNowBtn = "Sync System Time Now"

    devHwInfoTitle = "Hardware & Connection Information"
    devHwProtocolFmt = { brand, name, proto -> "$brand $name · Protocol $proto" }
    devModelIdLabel = "Model ID"
    devModelIdDesc = "Internal registry identifier"
    devConnStateLabel = "Connection State"
    devFirmwareLabel = "Firmware"
    devClickRefresh = "Click Read Info"
    devBatteryLabel = "Battery Level"
    devBatteryWired = "Not reported / Wired"
    devUsbRulesLabel = "Registered USB Rules"
    devReadInfoBtn = "Read Device Info"
    devDumpBackupBtn = "Dump Onboard Backup"
    devResetCardTitle = "Device Reset & Recovery"
    devResetCardSubtitle = "Restore onboard keymap, lighting, settings or full factory memory"
    devResetCardBody = { name -> "Resets onboard configuration of $name. Create an Onboard Backup before performing a factory reset." }
    devRestoreDefaultsBtn = "Restore Defaults / Factory Reset…"
    devUsbInterfacesTitle = "USB HID Interfaces"
    devUsbInterfacesHint = "Connect via USB OTG to inspect claimed HID interfaces & endpoints"
    devNoActiveUsb = "No active USB connection."
    devControlEpOnly = "Control EP0 only"
    devDiagnosticsTitle = "Advanced Protocol Diagnostics"
    devDiagnosticsSubtitle = "Inspect TX/RX HID reports or send raw Feature/Interrupt frames"
    devOpenHexConsoleBtn = "Open Raw Hex & Packet Console"

    settingsCategory = "Preferences"
    settingsPageTitle = "Settings"
    settingsPageSubtitle = "Application language, desktop interface & registered protocol modules"
    settingsLanguageCardTitle = "Language"
    settingsLanguageLabel = "Application Language"
    settingsLanguageDesc = "Switch display language instantly without restarting"
    settingsInterfaceTitle = "Interface & Display"
    settingsThemeLabel = "Theme"
    settingsThemeDesc = "Dark desktop peripheral interface"
    settingsThemeValue = "Dark (#0B0D12)"
    settingsAccentLabel = "Brand Accent"
    settingsAccentDesc = "Active navigation, focus & primary actions"
    settingsAccentValue = "AULA Ember (#FF5A1F)"
    settingsWindowModeLabel = "Window Mode"
    settingsWindowModeDesc = "Optimized for Samsung DeX & external monitors"
    settingsWindowModeValue = "Desktop Multi-Pane"
    settingsDriversTitle = { n -> "Registered Protocol Drivers ($n)" }
    settingsDriverDescFmt = { kind, proto -> "$kind · Protocol $proto" }
    settingsDiagnosticsTitle = { n -> "Diagnostics & Packet Logs ($n entries)" }
    settingsClearLogsBtn = "Clear Logs"

    toastNoSavedBackup = "No saved onboard backup yet — create a backup first."
    toastConnectUsbFirst = "Connect USB OTG device first."
    toastConnectKeyboardFirst = "Connect keyboard via USB OTG first."
    toastAppliedKeyboard = "Applied changes to keyboard."
    toastSavedFileFmt = { name -> "Saved $name" }
    toastExportedFileFmt = { name -> "Exported $name" }
    toastLoadErrorFmt = { err -> "Load error: $err" }
    toastErrorFmt = { err -> "Error: $err" }
    toastCopiedLogsFmt = { n -> "Copied $n log lines" }
    dlgFlashTitle = "Confirm Onboard Snapshot Flash"
    dlgFlashBodyFmt = { modelId, blocks, devName, role ->
        "Write configuration snapshot '$modelId' ($blocks) to $devName ($role)?"
    }
    dlgFlashConfirm = "Flash Now"
    dlgRestoreTitle = "Restore Device Defaults"
    dlgRestoreBodyFmt = { devName -> "Reset onboard keymap, lighting effects, and device settings on $devName?" }
    dlgFullFactoryCheck = "Full Factory Reset (also erase Per-Key RGB & Side Bar)"
    dlgRestoreConfirm = "Restore"
    hexModalTitle = "Raw Hex Debugger & Packet Console"
    hexModalSubtitleFmt = { brand, name, proto -> "Active Decoder: $brand $name ($proto)" }
    hexReportIdLabel = "rId (hex)"
    hexPayloadLabel = "Raw Hex Payload"
    hexSendTxBtn = "Send TX"
    hexLiveStreamHeader = { n -> "LIVE PACKET STREAM ($n)" }
    hexEmptyLogs = "No TX/RX packets recorded yet."
    liveStatusSelected = "Draft (Offline)"
    liveStatusPending = "Pending…"
    liveStatusApplying = "Applying…"
    liveStatusApplied = "Applied"
    liveStatusSentUnconfirmed = "Sent (Unconfirmed)"
    liveStatusReadback = "Synced from Device"
    liveStatusFailed = "Apply Failed"
    liveStatusUnsupported = "Unsupported by Driver"
    liveStatusUnknown = "Capability Unknown"
}

val ViStrings = AppStrings().apply {
    lang = AppLanguage.VI
    appTitle = "Device Studio"
    headerWorking = "Đang xử lý…"
    headerRescan = "Quét lại"
    headerLogs = "Nhật ký"
    headerLogsCount = { n -> "Nhật ký ($n)" }
    headerSettingsTooltip = "Cài đặt"
    commonCancel = "Hủy"
    commonClose = "Đóng"
    commonCopy = "Sao chép"
    commonClear = "Xóa"
    commonRetry = "Thử lại"
    commonSelected = "Đang chọn"
    commonLoading = "Đang tải dữ liệu thiết bị…"
    commonUnintegratedBadge = "Khung UI · Chờ nối Driver"
    commonUiShellShort = "Khung UI"

    statusUsbWired = "Cáp USB"
    statusWireless24G = "Không dây 2.4G"
    statusAwaitingPermission = "Chờ cấp quyền USB"
    statusDisconnected = "Chưa kết nối"
    statusOffline = "Ngoại tuyến"
    statusTapToClaim = "Nhấn để kết nối"
    statusChargingFmt = { pct -> "$pct% · Đang sạc" }
    statusClaimed = "Đã chiếm quyền"
    statusClickToConnect = "Nhấn để kết nối"
    statusVerified = "Đã kiểm chứng"
    statusStubFoundation = "Khung Stub"
    statusReadOnlyStub = "Stub chỉ đọc"

    navHome = "Trang chủ"
    navDevicesSection = "THIẾT BỊ"
    sidebarRescanTooltip = "Quét lại thiết bị"
    sidebarNoUsbOtg = "Chưa phát hiện USB OTG"
    sidebarUsbOtgCount = { n -> "$n thiết bị USB OTG đang cắm" }
    sidebarToggleTooltip = "Thu gọn / Mở rộng thanh bên"

    homeSuiteSubtitle = "BỘ ĐIỀU KHIỂN THIẾT BỊ AULA · SAMSUNG DEX"
    greetNight = "Chúc ngủ ngon"
    greetMorning = "Chào buổi sáng"
    greetAfternoon = "Chào buổi chiều"
    greetEvening = "Chào buổi tối"
    homeUsbDetectedHint = { n -> "Phát hiện $n thiết bị USB OTG — chọn bên dưới để kết nối" }
    homeNoDeviceHint = "Hiện chưa có thiết bị AULA được hỗ trợ nào đang kết nối. Hãy cắm bàn phím hoặc chuột được hỗ trợ qua USB-C hoặc đầu thu 2.4G OTG để bắt đầu."
    homeConnectedLabel = "ĐÃ KẾT NỐI"
    homeDevicesTitle = "Thiết bị"
    homeDevicesSubtitle = "Chọn thiết bị đang kết nối hoặc mở không gian cấu hình thiết bị"
    homeDisconnect = "Ngắt kết nối"
    homeRescanUsb = "Quét lại USB"
    homeConfigure = "Cấu hình"
    homeProtocolBadge = { proto -> "Giao thức: $proto" }
    homeStubBadge = { proto -> "Stub · $proto" }
    homeOtgBusTitle = { n -> "Cổng USB OTG Host ($n)" }
    homeOtgBusSubtitle = "Danh sách thiết bị USB vật lý được Android UsbManager nhận diện"
    homeOtgEmptyHint = "Chưa phát hiện thiết bị USB OTG nào. Hãy cắm cáp AULA hoặc đầu thu 2.4 GHz rồi nhấn Quét lại USB."
    homeOtgInterfacesFmt = { vid, pid, count -> "VID $vid · PID $pid · $count giao diện HID" }
    deviceKindKeyboard = "BÀN PHÍM"
    deviceKindMouse = "CHUỘT"

    profileLabel = "HỒ SƠ"
    profileNameFmt = { idx -> "Hồ sơ $idx" }
    profileRenameTooltip = "Đổi tên (Khung UI · Chờ nối Profile Engine)"
    profileCreateTooltip = "Tạo hồ sơ (Khung UI · Chờ nối Profile Engine)"
    profileDuplicateTooltip = "Nhân bản (Khung UI · Chờ nối Profile Engine)"
    profileDeleteTooltip = "Xóa hồ sơ (Khung UI · Chờ nối Profile Engine)"
    profileRenameNotice = "Chức năng đổi tên hồ sơ sẽ được tích hợp ở giai đoạn Profile Engine."
    profileCreateNotice = "Chức năng tạo hồ sơ mới sẽ được tích hợp ở giai đoạn Profile Engine."
    profileDuplicateNotice = "Chức năng nhân bản hồ sơ sẽ được tích hợp ở giai đoạn Profile Engine."
    profileDeleteNotice = "Chức năng xóa hồ sơ sẽ được tích hợp ở giai đoạn Profile Engine."
    profileImport = "Nhập"
    profileExport = "Xuất"
    profileBackupOnboard = "Sao lưu Onboard"
    profileApplyToDevice = "Áp dụng xuống thiết bị"

    tabOverview = "Tổng quan"
    tabDpi = "DPI"
    tabButtons = "Gán nút"
    tabPerformance = "Hiệu năng"
    tabLighting = "Đèn"
    tabKeys = "Gán phím"
    tabMacros = "Macro"
    tabScreen = "Màn hình"
    tabConfiguration = "Cấu hình"
    tabDevice = "Thiết bị"

    toolSelect = "Chọn phím"
    toolBrush = "Cọ tô"
    toolFillAll = "Tô tất cả"
    toolEraser = "Tẩy màu"

    kbLayoutTitle = "Sơ đồ AULA S75 Pro (80 phím)"
    kbLayerBadge = { layer -> "Lớp: $layer" }
    kbSelectedCount = { n -> "Đã chọn: $n" }
    kbHoverFmt = { name, code -> "Trỏ: %s [0x%02X]".format(name, code) }
    kbCtxPaintCurrent = { r, g, b -> "Tô màu đang chọn (#%02X%02X%02X)".format(r, g, b) }
    kbCtxAssignKey = { name -> "Chọn phím: $name" }
    kbCtxClearKey = "Xóa màu phím này"
    kbToolbarLabel = "Công cụ:"
    kbDexHint = "Mẹo DeX: Rê chuột xem mã phím • Chuột phải mở menu nhanh • Giữ Ctrl/Shift chọn nhiều phím"

    mouseStubBadge = "Driver Stub · Chờ xác thực VID/PID"
    mouseProbeReport = "Thăm dò GET_REPORT"
    mouseMetricDpiLabel = "MỨC DPI (XEM TRƯỚC)"
    mouseMetricStageSub = { active, total -> "Mức $active / $total" }
    mouseMetricPollingLabel = "TẦN SỐ POLLING (XEM TRƯỚC)"
    mouseMotionSyncOn = "Motion Sync BẬT"
    mouseMotionSyncOff = "Motion Sync TẮT"
    mouseMetricProtocolLabel = "GIAO THỨC DRIVER"
    specsTitle = "Thông số kỹ thuật"
    mouseLastProbeTitle = "Kết quả thăm dò gần nhất"

    dpiStagesTitle = "Các mức DPI"
    dpiStagesSubtitle = "50 – 26.000 DPI · Bước nhảy 50 DPI"
    dpiUnintegratedBadge = "Khung UI · Chờ nối DPI Driver"
    dpiCyclesTitle = "Số mức trong vòng chuyển"
    dpiActiveStagesLabel = "Số mức kích hoạt"
    dpiCurrentStageFmt = { stage, dpi -> "Mức đang chọn: Mức $stage ($dpi DPI)" }
    dpiLedTitle = "Đèn LED báo mức DPI"
    dpiLedOff = "Tắt"
    dpiLedSteady = "Sáng tĩnh"
    dpiLedBreathing = "Nhịp thở"
    dpiSensorArchTitle = "Kiến trúc cảm biến"
    dpiSensorArchName = "Dòng PixArt PAW3395 / PAW3950 (Tham chiếu)"
    dpiSensorArchNote = "Các thông số trên đang lưu ở trạng thái xem trước giao diện. Ghi phần cứng sẽ mở khi hoàn tất giải mã V9 Pro Plus."

    btnSlotLeft = "Chuột trái"
    btnSlotRight = "Chuột phải"
    btnSlotMiddle = "Chuột giữa (Con lăn)"
    btnSlotForward = "Tiến trang (Nút 5)"
    btnSlotBack = "Lùi trang (Nút 4)"
    btnSlotDpi = "Nút chuyển DPI"
    btnLayoutTitle = "Sơ đồ gán nút chuột"
    btnLayoutSubtitle = "Nhấp vào điểm đánh dấu trên hình chuột để xem hoặc gán chức năng"
    btnResetDefaults = "Khôi phục mặc định"
    btnAssignSelectedTitle = { name -> "Gán nút: $name" }
    btnAssignTitle = "Gán chức năng nút"
    btnAssignSubtitle = "Trạng thái xem trước UI — chưa tích hợp lệnh ghi nút xuống chuột"
    btnSelectHotspotHint = "Hãy chọn một điểm nút trên sơ đồ chuột bên trái."
    btnLeftClickLockedBadge = "Đã khóa an toàn Chuột trái"
    btnLeftClickLockedHint = "Nút Chuột trái được khóa bảo vệ trừ khi bạn gán chức năng Nhấp chính sang một nút khác trước."
    btnActDefault = "Chức năng chuột mặc định"
    btnActLeft = "Chuột · Nhấp trái"
    btnActRight = "Chuột · Nhấp phải"
    btnActMiddle = "Chuột · Nhấp giữa"
    btnActForward = "Chuột · Tiến trang"
    btnActBack = "Chuột · Lùi trang"
    btnActDpiCycle = "DPI · Chuyển mức kế tiếp"
    btnActMediaPlay = "Media · Phát / Tạm dừng"
    btnActMediaVolUp = "Media · Tăng âm lượng"
    btnActMediaVolDown = "Media · Giảm âm lượng"
    btnActMacroFmt = { name -> "Macro · $name" }
    btnActDisable = "Vô hiệu hóa nút"

    perfPollingCardTitle = "Tần số Polling & Chế độ cảm biến"
    perfReportRateLabel = "Tần số Polling (Hz)"
    perfWiredNote = "Từ 2000 Hz trở lên cần sử dụng đầu thu không dây tốc độ cao 2.4G 4K/8K."
    perfSensorModeLabel = "Chế độ cảm biến"
    perfSensorModeDesc = "Cân bằng giữa tiết kiệm pin và tốc độ phản hồi"
    perfModeLp = "LP (Tiết kiệm)"
    perfModeHp = "HP (Hiệu năng)"
    perfModeCorded = "Có dây"
    perfDebouncePowerTitle = "Debounce, Chế độ ngủ & Đầu thu"
    perfClickDebounceLabel = "Thời gian Debounce"
    perfSleepTimeoutLabel = "Tự động ngủ sau"
    perfSleep30s = "30 giây"
    perfSleep1m = "1 phút"
    perfSleep5m = "5 phút"
    perfSleep10m = "10 phút"
    perfSleep30m = "30 phút"
    perfReceiverLedLabel = "Chế độ LED đầu thu"
    perfRecConnBattery = "Kết nối + Mức pin"
    perfRecPollingColor = "Màu theo tần số Polling"
    perfRecBatteryWarn = "Chỉ cảnh báo pin yếu"
    perfRecLedOff = "Tắt đèn LED"
    perfCalibrationTitle = "Hiệu chỉnh cảm biến"
    perfLodLabel = "Khoảng cách nhấc chuột (LOD)"
    perfLodDesc = "Độ cao ngắt theo dõi bề mặt của mắt đọc"
    perfMotionSyncLabel = "Motion Sync"
    perfMotionSyncDesc = "Đồng bộ xung đọc cảm biến với chu kỳ gửi gói tin USB"
    perfAngleSnapLabel = "Angle Snapping"
    perfAngleSnapDesc = "Làm thẳng các đường di chuột ngang/dọc nhỏ"
    perfRippleLabel = "Ripple Control"
    perfRippleDesc = "Giảm rung nhiễu đường trỏ ở mức trên 3200 DPI"
    perfRapidFireTitle = "Bắn nhanh (Rapid Fire)"
    perfFireCountLabel = "Số lần nhấp mỗi nhịp"
    perfFireCountDesc = "Số cú click gửi đi trong một lần nhấn"
    perfFireHold = "Khi giữ nút"
    perfFireIntervalLabel = "Chu kỳ lặp"

    kbRefreshStatus = "Làm mới trạng thái"
    kbPerKeyBufferLabel = "BỘ ĐỆM LED PHÍM"
    kbCustomLedsSub = "Phím đã tô màu"
    kbRemappingsLabel = "PHÍM ĐÃ GÁN LẠI"
    kbBaseFnSub = "Lớp chuẩn + Fn"
    kbTelemetryTitle = "Thông tin phản hồi thiết bị"
    lightPerKeyTitle = "Đèn RGB từng phím"
    lightPerKeySubtitle = { n -> "Đã tô màu $n / 80 phím trong bộ đệm tùy chỉnh" }
    lightClearAll = "Xóa tất cả"
    lightClearSelected = "Xóa phím chọn"
    lightSelectAll = "Chọn tất cả"
    lightFillAll = "Tô tất cả"
    lightApplyPerKey = "Ghi RGB từng phím"
    lightPaintToolLabel = "Công cụ tô phím"
    lightPaintToolDesc = "Chọn Cọ tô hoặc Tô tất cả rồi nhấp/kéo trực tiếp trên sơ đồ bàn phím phía trên"
    lightEffectsTitle = "Hiệu ứng đèn & Thông số"
    lightEffectsSubtitle = "19 hiệu ứng phần cứng tích hợp + Tắt"
    lightEffectModeLabel = "Chế độ hiệu ứng"
    lightBrightnessLabel = "Độ sáng"
    lightSpeedLabel = "Tốc độ hiệu ứng"
    lightDirectionLabel = "Hướng chuyển động"
    lightDirectionDesc = "Chiều quét sóng ánh sáng"
    lightDirLeftToRight = "Trái → Phải"
    lightDirRightToLeft = "Phải → Trái"
    lightDirUp = "Lên trên"
    lightDirDown = "Xuống dưới"
    lightRainbowLabel = "Dải màu cầu vồng"
    lightRainbowDesc = "Chuyển đổi quang phổ đa sắc thay cho màu đơn tĩnh"
    lightActiveSwatchLabel = "Màu đang chọn"
    lightCustomRgbLabel = "Tùy chỉnh RGB"
    lightPerKeyActiveNotice = "Đang chạy RGB từng phím (0x80) — chỉnh hiệu ứng sẽ chuyển lại chế độ hiệu ứng"
    lightApplyEffectBtn = "Áp dụng hiệu ứng xuống bàn phím"
    lightSideBarTitle = "Thanh LED viền cạnh"
    lightSideBarSubtitle = "Chế độ đèn trang trí hai bên khung phím"
    lightSideBarEffectLabel = "Hiệu ứng viền LED"
    lightApplySideBarBtn = "Áp dụng đèn viền cạnh"

    keysBaseLayerTitle = "Gán phím Lớp cơ bản (Base)"
    keysFnLayerTitle = "Gán phím Lớp tổ hợp (Fn)"
    keysLayerSubtitle = { n, layer -> "$n phím tùy chỉnh trên lớp $layer" }
    keysBaseLayerBtn = "Lớp chuẩn"
    keysFnLayerBtn = "Lớp Fn"
    keysResetLayer = "Đặt lại lớp"
    keysReadFromDevice = { layer -> "Đọc lớp $layer từ phím" }
    keysApplyKeymap = { layer -> "Áp dụng Keymap $layer" }
    keysAssignSelectedTitle = { name -> "Gán phím: $name" }
    keysAssignTitle = "Gán chức năng phím"
    keysHidCurrentFmt = { code, act -> "Mã HID 0x%02X · Hiện tại: %s".format(code, act) }
    keysClickToAssignHint = "Nhấp vào một phím bất kỳ trên sơ đồ để gán chức năng"
    keysNoKeySelectedBody = "Chưa chọn phím nào. Hãy nhấp chuột trái vào một phím trên sơ đồ 80 phím để xem và đổi chức năng lớp chuẩn hoặc Fn."
    keysCatStandard = "Cơ bản"
    keysCatMedia = "Media"
    keysCatMouse = "Chuột"
    keysOptDefault = "Mặc định của bàn phím"
    keysOptDisable = "Vô hiệu hóa phím"
    keysOptVolUp = "Tăng âm lượng"
    keysOptVolDown = "Giảm âm lượng"
    keysOptMute = "Tắt tiếng (Mute)"
    keysOptPlayPause = "Phát / Tạm dừng"
    keysOptNextTrack = "Bài tiếp theo"
    keysOptPrevTrack = "Bài trước đó"
    keysOptMouseLeft = "Chuột trái"
    keysOptMouseRight = "Chuột phải"
    keysOptMouseMiddle = "Chuột giữa"
    keysActionDefaultShort = "Mặc định"
    keysActionDisabledShort = "Đã tắt"
    keysActionMediaShort = { u -> "Media (0x%04X)".format(u) }
    keysActionMouseShort = { id -> "Chuột (#$id)" }
    keysActionMacroShort = { idx -> "Macro M$idx" }
    keysActionKeyShort = { c -> "Phím (0x%02X)".format(c) }

    macrosListTitle = { n -> "Danh sách Macro ($n)" }
    macrosNewBtn = "Tạo Macro"
    macrosDefaultNameFmt = { idx -> "Macro $idx" }
    macrosEmptyHint = "Chưa có Macro nào. Nhấn Tạo Macro để bắt đầu chuỗi thao tác."
    macrosStepsCount = { n -> "$n bước" }
    macrosEditorTitle = "Trình chỉnh sửa Macro"
    macrosUnintegratedBadge = "Khung UI · Chờ nối Macro Driver"
    macrosSelectHint = "Chọn hoặc tạo mới một Macro từ danh sách bên trái."
    macrosPlayOnce = "Phát 1 lần"
    macrosRepeatHeld = "Lặp khi giữ phím"
    macrosToggleLoop = "Bật / Tắt lặp"
    macrosRecordBtn = "Ghi phím (Chờ tích hợp)"
    macrosRecordNotice = "Tính năng thu phím trực tiếp sẽ được nối ở giai đoạn Macro Engine."
    macrosAddDelayBtn = "+ Trễ 50ms"
    macrosClearStepsBtn = "Xóa các bước"
    macrosDeleteBtn = "Xóa Macro"
    macrosTimelineHeader = { n -> "DÒNG SỰ KIỆN ($n SỰ KIỆN)" }
    macrosTimelineEmpty = "Chưa có sự kiện nào trong chuỗi. Hãy thêm bước hoặc độ trễ ở trên."
    macrosRemoveStepTooltip = "Xóa bước này"

    screenPreviewTitle = "Xem trước màn hình TFT"
    screenPreviewSubtitle = "1.14\" IPS · 135 × 240 px · RGB565"
    screenSlotFmt = { slot -> "Ô NHỚ $slot · 135×240" }
    screenScaleCover = "Tỷ lệ: Lấp đầy"
    screenScaleContain = "Tỷ lệ: Vừa khung"
    screenTargetSlotLabel = "Ô nhớ hiển thị"
    screenSlot1 = "Ô nhớ 1"
    screenSlot2 = "Ô nhớ 2"
    screenAspectLabel = "Chế độ khung hình"
    screenCover = "Lấp đầy"
    screenFit = "Vừa khung"
    screenBrightnessLabel = "Độ sáng màn hình"
    screenApplyBrightnessBtn = "Áp dụng độ sáng"
    screenSyncClockBtn = "Đồng bộ giờ"
    screenUploadCardTitle = "Tải ảnh & Hoạt ảnh lên màn hình"
    screenUploadCardSubtitle = "Tối đa 141 khung hình · Gói USB Interrupt 4096B · Độ trễ tối thiểu 30ms"
    screenUploadTestBtn = "Tải khung màu RGB565 mẫu"
    screenUploadSelectedBtn = "Tải ảnh lên màn hình TFT"
    screenRechooseMediaBtn = "Chọn lại"
    screenSourceSizeFmt = { w, h -> "Ảnh gốc: $w × $h → Đích TFT: 135 × 240" }
    screenDecodingMedia = "Đang giải mã ảnh / GIF…"
    screenCancelUploadBtn = "Hủy truyền"
    screenPreviewDraftBadge = "Xem trước cục bộ (Chưa gửi)"
    screenPreviewUploadedBadge = { slot -> "Đã gửi Ô nhớ $slot (Chưa xác nhận)" }
    screenFramesInfoFmt = { n -> "135 × 240 · $n khung hình" }
    screenBrightnessUnsupported = "Giao thức aula04 của S75 Pro không hỗ trợ chỉnh độ sáng TFT riêng"
    screenInvalidImageErr = "Không thể giải mã tệp ảnh hoặc GIF đã chọn"
    screenPreparingFrame = "Đang tạo khung hình 135×240 RGB565…"
    screenStageAcquiring = "Đang mở interface USB riêng cho màn hình…"
    screenStageWaitingAck = "Đang chờ ACK từ bàn phím…"
    screenStageFinalizing = "Đang hoàn tất truyền TFT (END 0x02)…"
    screenUploadingProgressFmt = { done, total, pct -> "Đang truyền: %d / %d gói (%d%%)".format(done, total, pct) }
    screenChooseMediaBtn = "Chọn Ảnh / GIF"
    screenChooseMediaNotice = "Bộ giải mã tệp ảnh/GIF sẽ được nối ở giai đoạn Screen Media."
    screenUsbRequiredNote = "Tải khung hình TFT dung lượng lớn yêu cầu kết nối cáp USB trực tiếp (gói 4KB aula04)."
    screenLibraryTitle = "Thư viện Ảnh / GIF & Quản lý ô nhớ"
    screenLibrarySubtitle = "Không gian quản lý media cục bộ"
    screenLibraryUnintegrated = "Khung UI · Chờ nối Thư viện"
    screenLibSlot1 = "Ô 1 · Trạng thái hệ thống"
    screenLibSlot2 = "Ô 2 · Ảnh tùy chỉnh"
    screenLibEmpty = "Thư viện · Trống"

    cfgBehaviorTitle = "Cấu hình bàn phím & Khóa phím tắt"
    cfgBehaviorSubtitle = "Khóa phím khi chơi game, chế độ phím Fn, ngủ tự động & thời gian Debounce"
    cfgWinLockLabel = "Khóa phím Windows"
    cfgWinLockDesc = "Ngăn vô tình bấm phím Start/Meta khi đang dùng toàn màn hình"
    cfgAltF4Label = "Vô hiệu hóa Alt + F4"
    cfgAltF4Desc = "Chặn tổ hợp đóng nhanh cửa sổ ứng dụng"
    cfgAltTabLabel = "Vô hiệu hóa Alt + Tab"
    cfgAltTabDesc = "Chặn vô tình chuyển cửa sổ khi thao tác nhanh"
    cfgFnModeLabel = "Chế độ chuyển lớp Fn"
    cfgFnModeDesc = "Nhấn giữ tạm thời hoặc bấm để khóa lớp Fn"
    cfgFnMomentary = "Nhấn giữ"
    cfgFnToggle = "Bật / Tắt"
    cfgSleepLabel = "Thời gian chờ ngủ không dây"
    cfgSleepNever = "Không bao giờ tắt"
    cfgSleep1m = "1 phút"
    cfgSleep5m = "5 phút"
    cfgSleep30m = "30 phút"
    cfgDebounceLabel = "Thời gian Debounce / Độ nhạy phím"
    cfgResp1 = "Mức 1 (Nhanh nhất)"
    cfgResp2 = "Mức 2"
    cfgResp3 = "Mức 3 (Cân bằng)"
    cfgResp4 = "Mức 4"
    cfgResp5 = "Mức 5 (Chống dội tối đa)"
    cfgApplyBtn = "Áp dụng cấu hình"
    cfgHostIntegrationTitle = "Đồng bộ màn hình hệ thống"
    cfgHostUnintegratedBadge = "Khung UI · Chờ nối ScreenState"
    cfgBlackoutLabel = "Tắt đèn khi màn hình ngoài nghỉ"
    cfgBlackoutDesc = "Tự động tắt LED phím & màn hình TFT khi màn hình Samsung DeX tắt nguồn"
    cfgSnapshotsTitle = "Sao lưu cấu hình Onboard (Snapshot)"
    cfgSnapshotsSubtitle = { n -> "Đang lưu $n tệp sao lưu trong bộ nhớ ứng dụng" }
    cfgDumpSaveBtn = "Đọc & Lưu bản sao lưu Onboard mới"
    cfgSnapshotsEmpty = "Chưa có bản sao lưu nào. Nên tạo bản sao lưu Onboard trước khi ghi đè cấu hình."
    cfgSelectedBackupLabel = "Bản sao lưu đang chọn"
    cfgImportFileBtn = "Nhập tệp…"
    cfgExportSelectedBtn = "Xuất tệp…"
    cfgFlashSelectedBtn = "Ghi bản sao lưu vào phím"
    cfgFactoryResetBtn = "Khôi phục gốc…"
    cfgClockSyncTitle = "Đồng bộ đồng hồ hệ thống"
    cfgClockSyncSubtitle = "Cập nhật ngày giờ của thiết bị Android / DeX xuống đồng hồ bàn phím"
    cfgSyncNowBtn = "Đồng bộ giờ ngay"

    devHwInfoTitle = "Thông tin phần cứng & Kết nối"
    devHwProtocolFmt = { brand, name, proto -> "$brand $name · Giao thức $proto" }
    devModelIdLabel = "Mã Model"
    devModelIdDesc = "Định danh thiết bị trong hệ thống"
    devConnStateLabel = "Trạng thái kết nối"
    devFirmwareLabel = "Firmware"
    devClickRefresh = "Nhấn Đọc thông tin"
    devBatteryLabel = "Mức pin"
    devBatteryWired = "Không báo cáo / Đang cắm dây"
    devUsbRulesLabel = "Định danh USB hỗ trợ"
    devReadInfoBtn = "Đọc thông tin thiết bị"
    devDumpBackupBtn = "Sao lưu bộ nhớ Onboard"
    devResetCardTitle = "Đặt lại & Khôi phục thiết bị"
    devResetCardSubtitle = "Đưa sơ đồ phím, hiệu ứng đèn, cài đặt hoặc toàn bộ bộ nhớ về mặc định"
    devResetCardBody = { name -> "Đặt lại cấu hình lưu trên $name. Hãy tạo bản sao lưu Onboard trước khi khôi phục cài đặt gốc." }
    devRestoreDefaultsBtn = "Khôi phục mặc định / Cài đặt gốc…"
    devUsbInterfacesTitle = "Giao diện USB HID"
    devUsbInterfacesHint = "Kết nối qua cáp USB OTG để kiểm tra danh sách interface & endpoint"
    devNoActiveUsb = "Chưa có kết nối USB hoạt động."
    devControlEpOnly = "Chỉ dùng Control EP0"
    devDiagnosticsTitle = "Chẩn đoán giao thức nâng cao"
    devDiagnosticsSubtitle = "Theo dõi gói tin TX/RX thời gian thực hoặc gửi khung lệnh HID thô"
    devOpenHexConsoleBtn = "Mở bảng điều khiển Raw Hex & Nhật ký gói tin"

    settingsCategory = "Tùy chọn hệ thống"
    settingsPageTitle = "Cài đặt"
    settingsPageSubtitle = "Ngôn ngữ hiển thị, giao diện làm việc Samsung DeX & các mô-đun giao thức"
    settingsLanguageCardTitle = "Ngôn ngữ / Language"
    settingsLanguageLabel = "Ngôn ngữ ứng dụng"
    settingsLanguageDesc = "Chuyển đổi ngôn ngữ hiển thị tức thì không cần khởi động lại ứng dụng"
    settingsInterfaceTitle = "Giao diện & Hiển thị"
    settingsThemeLabel = "Chủ đề giao diện"
    settingsThemeDesc = "Giao diện tối chuyên dụng cho màn hình máy tính"
    settingsThemeValue = "Tối (#0B0D12)"
    settingsAccentLabel = "Màu nhấn thương hiệu"
    settingsAccentDesc = "Thanh điều hướng đang chọn, tiêu điểm & nút tác vụ chính"
    settingsAccentValue = "Cam AULA (#FF5A1F)"
    settingsWindowModeLabel = "Chế độ bố cục cửa sổ"
    settingsWindowModeDesc = "Tối ưu cho Samsung DeX, màn hình rời & điều khiển chuột"
    settingsWindowModeValue = "Đa khung máy tính (Multi-Pane)"
    settingsDriversTitle = { n -> "Trình điều khiển thiết bị đã đăng ký ($n)" }
    settingsDriverDescFmt = { kind, proto -> "$kind · Giao thức $proto" }
    settingsDiagnosticsTitle = { n -> "Chẩn đoán & Nhật ký gói tin ($n dòng)" }
    settingsClearLogsBtn = "Xóa nhật ký"

    toastNoSavedBackup = "Chưa có tệp sao lưu Onboard nào — hãy tạo bản sao lưu trước."
    toastConnectUsbFirst = "Hãy kết nối thiết bị USB OTG trước."
    toastConnectKeyboardFirst = "Hãy kết nối bàn phím qua cổng USB OTG trước."
    toastAppliedKeyboard = "Đã áp dụng thay đổi xuống bàn phím."
    toastSavedFileFmt = { name -> "Đã lưu $name" }
    toastExportedFileFmt = { name -> "Đã xuất $name" }
    toastLoadErrorFmt = { err -> "Lỗi đọc tệp: $err" }
    toastErrorFmt = { err -> "Lỗi: $err" }
    toastCopiedLogsFmt = { n -> "Đã sao chép $n dòng nhật ký" }
    dlgFlashTitle = "Xác nhận ghi bản sao lưu Onboard"
    dlgFlashBodyFmt = { modelId, blocks, devName, role ->
        "Ghi bản sao lưu cấu hình '$modelId' ($blocks) xuống thiết bị $devName ($role)?"
    }
    dlgFlashConfirm = "Ghi ngay"
    dlgRestoreTitle = "Khôi phục mặc định thiết bị"
    dlgRestoreBodyFmt = { devName -> "Đặt lại sơ đồ phím, hiệu ứng đèn và cài đặt trên $devName về mặc định?" }
    dlgFullFactoryCheck = "Khôi phục cài đặt gốc toàn phần (xóa cả LED từng phím & đèn viền)"
    dlgRestoreConfirm = "Khôi phục"
    hexModalTitle = "Trình gỡ lỗi Raw Hex & Nhật ký gói tin"
    hexModalSubtitleFmt = { brand, name, proto -> "Bộ giải mã đang dùng: $brand $name ($proto)" }
    hexReportIdLabel = "rId (hex)"
    hexPayloadLabel = "Dữ liệu Hex gửi đi (TX)"
    hexSendTxBtn = "Gửi TX"
    hexLiveStreamHeader = { n -> "LUỒNG GÓI TIN TRỰC TIẾP ($n)" }
    hexEmptyLogs = "Chưa có gói tin TX/RX nào được ghi nhận."
    liveStatusSelected = "Nháp (Chưa kết nối)"
    liveStatusPending = "Đang chờ gửi…"
    liveStatusApplying = "Đang áp dụng…"
    liveStatusApplied = "Đã áp dụng"
    liveStatusSentUnconfirmed = "Đã gửi (Chưa xác nhận)"
    liveStatusReadback = "Đã đọc từ thiết bị"
    liveStatusFailed = "Gửi thất bại"
    liveStatusUnsupported = "Driver chưa hỗ trợ"
    liveStatusUnknown = "Chưa rõ hỗ trợ"
}

fun stringsForLanguage(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.VI -> ViStrings
    AppLanguage.EN -> EnStrings
}

/**
 * Non-static CompositionLocal so switching languages updates only text readers
 * without recreating child compositions or resetting local UI state.
 */
val LocalAppStrings = compositionLocalOf { EnStrings }

object I18n {
    val S: AppStrings
        @Composable
        @ReadOnlyComposable
        get() = LocalAppStrings.current
}
