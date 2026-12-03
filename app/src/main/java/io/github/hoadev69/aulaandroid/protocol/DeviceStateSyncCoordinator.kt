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

enum class DeviceSyncStatus {
    IDLE,
    SYNCING,
    SYNCED,
    PARTIAL_ERROR,
    FAILED
}

data class DeviceSyncSnapshot(
    val sessionKey: String? = null,
    val status: DeviceSyncStatus = DeviceSyncStatus.IDLE,
    val deviceInfo: DeviceInfoResult? = null,
    val featureValues: Map<DeviceFeature, Any> = emptyMap(),
    val errors: Map<DeviceFeature, String> = emptyMap()
)

/**
 * Coordinates one-shot initial device-state reading on connect and user-triggered refresh.
 * Reads only verified-supported features, never fabricates defaults, and cancels on disconnect.
 */
class DeviceStateSyncCoordinator(
    private val scope: CoroutineScope,
    private val readInfoAction: suspend (ActiveDeviceSession) -> DeviceInfoResult?,
    private val readFeatureAction: suspend (ActiveDeviceSession, DeviceFeature) -> FeatureReadOutcome,
    private val onReadback: (DeviceDriver, DeviceFeature, Any) -> Unit = { _, _, _ -> },
    private val logger: (isError: Boolean, message: String) -> Unit = { _, _ -> },
    private val allowConnectedCandidate: Boolean = false
) {
    constructor(
        scope: CoroutineScope,
        usbHostManager: UsbHostManager,
        liveApplyEngine: LiveApplyEngine,
        allowConnectedCandidate: Boolean = false
    ) : this(
        scope = scope,
        readInfoAction = { session ->
            withContext(Dispatchers.IO) {
                session.driver.readDeviceInfo(usbHostManager, session.linkRole)
            }
        },
        readFeatureAction = { session, feature ->
            withContext(Dispatchers.IO) {
                session.driver.readFeature(usbHostManager, session.linkRole, feature)
            }
        },
        onReadback = { driver, feature, value ->
            liveApplyEngine.recordReadback(driver, feature, value)
        },
        allowConnectedCandidate = allowConnectedCandidate,
        logger = { isError, msg ->
            usbHostManager.log(if (isError) LogLevel.ERROR else LogLevel.INFO, msg)
        }
    )

    private val lock = Any()
    private var currentSessionKey: String? = null
    private var sessionGen: Long = 0L
    private var inFlightJob: Job? = null

    private val _snapshot = MutableStateFlow(DeviceSyncSnapshot())
    val snapshot: StateFlow<DeviceSyncSnapshot> = _snapshot.asStateFlow()

    fun onSessionChanged(session: ActiveDeviceSession?) {
        if (session == null) {
            synchronized(lock) {
                currentSessionKey = null
                sessionGen++
                inFlightJob?.cancel()
                inFlightJob = null
            }
            _snapshot.value = DeviceSyncSnapshot()
            return
        }

        val nextKey = "${session.deviceId}:${session.driver.profile.id}:${session.linkRole.name}:${session.interfaceIndex}"
        synchronized(lock) {
            if (nextKey == currentSessionKey) return // Duplicate connect event; do not re-read.
            inFlightJob?.cancel()
            inFlightJob = null
            currentSessionKey = nextKey
            sessionGen++
        }
        startRead(session, nextKey)
    }

    fun refresh(session: ActiveDeviceSession?) {
        if (session == null) return
        val key = "${session.deviceId}:${session.driver.profile.id}:${session.linkRole.name}"
        synchronized(lock) {
            inFlightJob?.cancel()
            inFlightJob = null
            currentSessionKey = key
            sessionGen++
        }
        startRead(session, key)
    }

    private fun startRead(session: ActiveDeviceSession, sessionKey: String) {
        if (!session.driver.profile.verified && !allowConnectedCandidate) {
            _snapshot.value = DeviceSyncSnapshot(sessionKey = sessionKey, status = DeviceSyncStatus.IDLE)
            return
        }

        val expectedGen = synchronized(lock) { sessionGen }
        val readableFeatures = session.driver.capabilities().values
            .filter { it.verified && it.support.canRead }
            .map { it.feature }

        _snapshot.value = _snapshot.value.copy(
            sessionKey = sessionKey,
            status = DeviceSyncStatus.SYNCING
        )

        val job = scope.launch {
            val info = try {
                readInfoAction(session)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                logger(true, "Device info read error: ${e.message}")
                null
            }

            if (isStale(expectedGen)) return@launch

            val values = linkedMapOf<DeviceFeature, Any>()
            val errors = linkedMapOf<DeviceFeature, String>()
            for (feature in readableFeatures) {
                if (isStale(expectedGen)) return@launch
                val outcome = try {
                    readFeatureAction(session, feature)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    FeatureReadOutcome.Failed(e.message ?: "Read error")
                }
                if (isStale(expectedGen)) return@launch
                when (outcome) {
                    is FeatureReadOutcome.Value -> {
                        values[feature] = outcome.value
                        onReadback(session.driver, feature, outcome.value)
                    }
                    is FeatureReadOutcome.Failed -> {
                        errors[feature] = outcome.reason
                        logger(true, "Read ${feature.key} failed: ${outcome.reason}")
                    }
                    is FeatureReadOutcome.Unsupported -> Unit
                }
            }

            if (isStale(expectedGen)) return@launch

            val finalStatus = when {
                info == null && values.isEmpty() && errors.isNotEmpty() -> DeviceSyncStatus.FAILED
                errors.isNotEmpty() -> DeviceSyncStatus.PARTIAL_ERROR
                else -> DeviceSyncStatus.SYNCED
            }
            _snapshot.value = DeviceSyncSnapshot(
                sessionKey = sessionKey,
                status = finalStatus,
                deviceInfo = info,
                featureValues = values,
                errors = errors
            )
            if (values.isNotEmpty()) {
                logger(false, "Synced ${values.size} readable feature(s) from ${session.driver.profile.name}")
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

    private fun isStale(expectedGen: Long): Boolean = synchronized(lock) { expectedGen != sessionGen }

    fun dispose() {
        synchronized(lock) {
            currentSessionKey = null
            sessionGen++
            inFlightJob?.cancel()
            inFlightJob = null
        }
        _snapshot.value = DeviceSyncSnapshot()
    }
}
