package io.github.hoadev69.aulaandroid.protocol

import io.github.hoadev69.aulaandroid.usb.LogLevel
import io.github.hoadev69.aulaandroid.usb.UsbHostManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AutoClockSyncStatus {
    IDLE,
    SYNCING,
    CONFIRMED,
    SENT_UNCONFIRMED,
    FAILED
}

/**
 * Coordinates one-shot automatic keyboard RTC/Clock synchronization per USB connection session.
 * Runs at the Activity/transport lifecycle level (never triggered by Compose recomposition).
 */
class AutoClockSyncCoordinator(
    private val scope: CoroutineScope,
    private val syncAction: suspend (ActiveDeviceSession) -> FeatureApplyOutcome,
    private val logger: (isError: Boolean, message: String) -> Unit = { _, _ -> }
) {
    constructor(
        scope: CoroutineScope,
        usbHostManager: UsbHostManager
    ) : this(
        scope = scope,
        syncAction = { session ->
            withContext(Dispatchers.IO) {
                session.driver.applyFeature(usbHostManager, session.linkRole, DeviceFeature.KB_CLOCK_SYNC, Unit)
            }
        },
        logger = { isError, msg ->
            usbHostManager.log(if (isError) LogLevel.ERROR else LogLevel.INFO, msg)
        }
    )

    private val lock = Any()
    private var currentSessionKey: String? = null
    private var sessionGen: Long = 0L
    private var syncedGen: Long? = null
    private var inFlightJob: Job? = null

    private val _status = MutableStateFlow(AutoClockSyncStatus.IDLE)
    val status: StateFlow<AutoClockSyncStatus> = _status.asStateFlow()

    fun onSessionChanged(session: ActiveDeviceSession?) {
        if (session == null) {
            val hadWork: Boolean
            synchronized(lock) {
                hadWork = currentSessionKey != null || inFlightJob != null
                currentSessionKey = null
                syncedGen = null
                sessionGen++
                inFlightJob?.cancel()
                inFlightJob = null
            }
            if (hadWork) _status.value = AutoClockSyncStatus.IDLE
            return
        }

        val nextKey = "${session.deviceId}:${session.driver.profile.id}:${session.linkRole.name}"
        val expectedGen: Long
        synchronized(lock) {
            if (nextKey == currentSessionKey) {
                // Duplicate event or UI refresh for the same active session — do not re-sync.
                return
            }
            inFlightJob?.cancel()
            inFlightJob = null
            currentSessionKey = nextKey
            syncedGen = null
            sessionGen++
            expectedGen = sessionGen
        }

        val cap = session.driver.capabilities()[DeviceFeature.KB_CLOCK_SYNC]
        val eligible = session.driver.profile.kind == DeviceKind.KEYBOARD &&
            session.driver.profile.verified &&
            cap != null &&
            cap.verified &&
            cap.support.canWrite
        if (!eligible) {
            _status.value = AutoClockSyncStatus.IDLE
            return
        }

        _status.value = AutoClockSyncStatus.SYNCING
        val job = scope.launch {
            val outcome = try {
                syncAction(session)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                FeatureApplyOutcome.Failed(e.message ?: "Clock sync error")
            }

            val stillValid = synchronized(lock) {
                if (expectedGen != sessionGen || syncedGen == expectedGen) {
                    false
                } else {
                    syncedGen = expectedGen
                    true
                }
            }
            if (!stillValid) return@launch

            when (outcome) {
                is FeatureApplyOutcome.Confirmed -> {
                    _status.value = AutoClockSyncStatus.CONFIRMED
                    logger(false, "Auto clock sync confirmed for ${session.driver.profile.name} (${session.linkRole.label})")
                }
                is FeatureApplyOutcome.SentUnconfirmed -> {
                    _status.value = AutoClockSyncStatus.SENT_UNCONFIRMED
                    logger(false, "Auto clock sync sent to ${session.driver.profile.name} (${session.linkRole.label}) [unconfirmed]")
                }
                is FeatureApplyOutcome.Failed -> {
                    _status.value = AutoClockSyncStatus.FAILED
                    logger(true, "Auto clock sync failed for ${session.driver.profile.name}: ${outcome.reason}")
                }
                is FeatureApplyOutcome.Unsupported -> {
                    _status.value = AutoClockSyncStatus.IDLE
                }
            }
        }

        synchronized(lock) {
            if (expectedGen == sessionGen) {
                inFlightJob = job
            } else {
                job.cancel()
            }
        }
    }

    fun dispose() {
        synchronized(lock) {
            currentSessionKey = null
            syncedGen = null
            sessionGen++
            inFlightJob?.cancel()
            inFlightJob = null
        }
        _status.value = AutoClockSyncStatus.IDLE
    }
}
