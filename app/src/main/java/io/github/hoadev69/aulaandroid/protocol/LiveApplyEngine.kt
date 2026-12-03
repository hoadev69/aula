package io.github.hoadev69.aulaandroid.protocol

import io.github.hoadev69.aulaandroid.usb.UsbConnectionState
import io.github.hoadev69.aulaandroid.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Trạng thái đồng bộ thực tế của một tính năng (tách biệt rõ Selected, Pending, Applying, Applied, Readback).
 */
enum class LiveApplyStatus {
    SELECTED,
    PENDING,
    APPLYING,
    APPLIED,
    SENT_UNCONFIRMED,
    READBACK,
    FAILED,
    UNSUPPORTED,
    UNKNOWN
}

data class FeatureSyncState(
    val feature: DeviceFeature,
    val status: LiveApplyStatus,
    val selectedValue: Any? = null,
    val appliedValue: Any? = null,
    val readbackValue: Any? = null,
    val errorMessage: String? = null
)

data class ActiveDeviceSession(
    val deviceId: Int,
    val driver: DeviceDriver,
    val linkRole: LinkRole,
    val interfaceIndex: Int = -1
)

fun UsbConnectionState.toActiveSession(): ActiveDeviceSession? {
    val conn = this as? UsbConnectionState.Connected ?: return null
    val drv = conn.device.matchedDriver ?: conn.device.candidateDriver ?: return null
    return ActiveDeviceSession(
        deviceId = conn.device.device.deviceId,
        driver = drv,
        linkRole = conn.device.linkRole,
        interfaceIndex = conn.activeInterfaceIndex
    )
}

/**
 * Shared, device-agnostic Live Apply orchestrator for Mouse and Keyboard.
 * Enforces capability checks, kind isolation, debounce, duplicate suppression, and session cancellation.
 */
class LiveApplyEngine(
    private val scope: CoroutineScope,
    private val sessionProvider: () -> ActiveDeviceSession?,
    private val dispatcher: suspend (ActiveDeviceSession, DeviceFeature, Any) -> FeatureApplyOutcome,
    private val allowConnectedCandidate: Boolean = false
) {
    constructor(
        scope: CoroutineScope,
        usbHostManager: UsbHostManager,
        allowConnectedCandidate: Boolean = false
    ) : this(
        scope = scope,
        sessionProvider = { usbHostManager.connectionState.value.toActiveSession() },
        dispatcher = { session, feature, value ->
            withContext(Dispatchers.IO) {
                session.driver.applyFeature(usbHostManager, session.linkRole, feature, value)
            }
        },
        allowConnectedCandidate = allowConnectedCandidate
    )

    private val lock = Any()
    private val pendingJobs = mutableMapOf<Pair<String, DeviceFeature>, Job>()
    private var activeSessionKey: String? = null
    private var sessionGeneration: Long = 0L

    private val _featureStates = MutableStateFlow<Map<Pair<String, DeviceFeature>, FeatureSyncState>>(emptyMap())
    val featureStates: StateFlow<Map<Pair<String, DeviceFeature>, FeatureSyncState>> = _featureStates.asStateFlow()

    fun stateFor(driver: DeviceDriver, feature: DeviceFeature): FeatureSyncState {
        val existing = _featureStates.value[driver.profile.id to feature]
        if (existing != null) return existing
        val cap = driver.capabilities()[feature]
        val initialStatus = when {
            cap == null || cap.support == FeatureSupport.UNKNOWN -> LiveApplyStatus.UNKNOWN
            !cap.verified || !cap.support.canWrite -> LiveApplyStatus.UNSUPPORTED
            else -> LiveApplyStatus.SELECTED
        }
        return FeatureSyncState(feature = feature, status = initialStatus)
    }

    /**
     * Must be called whenever USB connection state changes so stale pending/in-flight jobs
     * are cancelled and cannot apply to a disconnected or different device.
     */
    fun onSessionChanged(session: ActiveDeviceSession?) {
        val nextKey = session?.let { "${it.deviceId}:${it.driver.profile.id}:${it.interfaceIndex}" }
        synchronized(lock) {
            if (nextKey == activeSessionKey) return
            activeSessionKey = nextKey
            sessionGeneration++
            pendingJobs.values.forEach { it.cancel() }
            pendingJobs.clear()
        }
        // Reset any transient PENDING/APPLYING states back to SELECTED when session drops or switches.
        val updated = _featureStates.value.mapValues { (_, st) ->
            if (st.status == LiveApplyStatus.PENDING || st.status == LiveApplyStatus.APPLYING) {
                st.copy(status = LiveApplyStatus.SELECTED)
            } else {
                st
            }
        }
        _featureStates.value = updated
    }

    fun submit(
        driver: DeviceDriver,
        feature: DeviceFeature,
        value: Any,
        debounceMs: Long = 0L,
        force: Boolean = false,
        validator: (Any) -> String? = { null }
    ) {
        val driverId = driver.profile.id
        val stateKey = driverId to feature

        // Strict isolation: never route Mouse requests to Keyboard drivers or vice-versa.
        if (driver.profile.kind != feature.kind) {
            setState(stateKey, FeatureSyncState(feature, LiveApplyStatus.UNSUPPORTED, selectedValue = value))
            return
        }

        val cap = driver.capabilities()[feature]
        if (cap == null || cap.support == FeatureSupport.UNKNOWN) {
            setState(stateKey, FeatureSyncState(feature, LiveApplyStatus.UNKNOWN, selectedValue = value))
            return
        }
        val canRunCandidate = allowConnectedCandidate && sessionProvider()?.driver?.profile?.id == driverId
        if (!cap.verified || !cap.support.canWrite || (!driver.profile.verified && !canRunCandidate)) {
            setState(stateKey, FeatureSyncState(feature, LiveApplyStatus.UNSUPPORTED, selectedValue = value))
            return
        }

        val validationError = validator(value)
        if (validationError != null) {
            val prev = _featureStates.value[stateKey]
            setState(
                stateKey,
                FeatureSyncState(
                    feature = feature,
                    status = LiveApplyStatus.FAILED,
                    selectedValue = value,
                    appliedValue = prev?.appliedValue,
                    readbackValue = prev?.readbackValue,
                    errorMessage = validationError
                )
            )
            return
        }

        val live = sessionProvider()
        if (live == null || live.driver.profile.id != driverId) {
            cancelJob(stateKey)
            val prev = _featureStates.value[stateKey]
            setState(
                stateKey,
                FeatureSyncState(
                    feature = feature,
                    status = LiveApplyStatus.SELECTED,
                    selectedValue = value,
                    appliedValue = prev?.appliedValue,
                    readbackValue = prev?.readbackValue
                )
            )
            return
        }

        val current = _featureStates.value[stateKey]
        if (!force &&
            current != null &&
            current.selectedValue == value &&
            (current.status == LiveApplyStatus.APPLIED ||
                current.status == LiveApplyStatus.SENT_UNCONFIRMED ||
                current.status == LiveApplyStatus.APPLYING ||
                current.status == LiveApplyStatus.PENDING)
        ) {
            return // Duplicate suppression
        }

        val capturedGen: Long
        val expectedDeviceId = live.deviceId
        synchronized(lock) {
            pendingJobs.remove(stateKey)?.cancel()
            capturedGen = sessionGeneration
        }

        setState(
            stateKey,
            FeatureSyncState(
                feature = feature,
                status = LiveApplyStatus.PENDING,
                selectedValue = value,
                appliedValue = current?.appliedValue,
                readbackValue = current?.readbackValue
            )
        )

        val job = scope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val sessionAtDispatch = verifySession(capturedGen, expectedDeviceId, driverId) ?: run {
                setState(
                    stateKey,
                    FeatureSyncState(
                        feature = feature,
                        status = LiveApplyStatus.SELECTED,
                        selectedValue = value,
                        appliedValue = _featureStates.value[stateKey]?.appliedValue
                    )
                )
                return@launch
            }

            setState(
                stateKey,
                FeatureSyncState(
                    feature = feature,
                    status = LiveApplyStatus.APPLYING,
                    selectedValue = value,
                    appliedValue = _featureStates.value[stateKey]?.appliedValue
                )
            )

            val outcome = runCatching {
                dispatcher(sessionAtDispatch, feature, value)
            }.getOrElse { err ->
                FeatureApplyOutcome.Failed(err.message ?: "Dispatch error")
            }

            // Do not mark Applied if disconnected or switched device during IO.
            if (verifySession(capturedGen, expectedDeviceId, driverId) == null) {
                setState(
                    stateKey,
                    FeatureSyncState(
                        feature = feature,
                        status = LiveApplyStatus.FAILED,
                        selectedValue = value,
                        appliedValue = _featureStates.value[stateKey]?.appliedValue,
                        errorMessage = "Disconnected during apply"
                    )
                )
                return@launch
            }

            val prevApplied = _featureStates.value[stateKey]?.appliedValue
            val nextState = when (outcome) {
                is FeatureApplyOutcome.Confirmed -> FeatureSyncState(
                    feature = feature,
                    status = LiveApplyStatus.APPLIED,
                    selectedValue = value,
                    appliedValue = value
                )
                is FeatureApplyOutcome.SentUnconfirmed -> FeatureSyncState(
                    feature = feature,
                    status = LiveApplyStatus.SENT_UNCONFIRMED,
                    selectedValue = value,
                    appliedValue = prevApplied
                )
                is FeatureApplyOutcome.Failed -> FeatureSyncState(
                    feature = feature,
                    status = LiveApplyStatus.FAILED,
                    selectedValue = value,
                    appliedValue = prevApplied,
                    errorMessage = outcome.reason
                )
                is FeatureApplyOutcome.Unsupported -> FeatureSyncState(
                    feature = feature,
                    status = LiveApplyStatus.UNSUPPORTED,
                    selectedValue = value,
                    appliedValue = prevApplied
                )
            }
            setState(stateKey, nextState)
        }

        synchronized(lock) {
            if (capturedGen == sessionGeneration) {
                pendingJobs[stateKey] = job
            } else {
                job.cancel()
            }
        }
    }

    fun recordReadback(driver: DeviceDriver, feature: DeviceFeature, value: Any) {
        val stateKey = driver.profile.id to feature
        val prev = _featureStates.value[stateKey]
        val keepPending = prev != null &&
            (prev.status == LiveApplyStatus.PENDING || prev.status == LiveApplyStatus.APPLYING)
        val next = FeatureSyncState(
            feature = feature,
            status = if (keepPending) prev!!.status else LiveApplyStatus.READBACK,
            selectedValue = if (keepPending) prev!!.selectedValue else value,
            appliedValue = prev?.appliedValue,
            readbackValue = value
        )
        setState(stateKey, next)
    }

    fun cancelAll() {
        synchronized(lock) {
            sessionGeneration++
            pendingJobs.values.forEach { it.cancel() }
            pendingJobs.clear()
        }
    }

    private fun cancelJob(key: Pair<String, DeviceFeature>) {
        synchronized(lock) {
            pendingJobs.remove(key)?.cancel()
        }
    }

    private fun verifySession(expectedGen: Long, expectedDeviceId: Int, expectedDriverId: String): ActiveDeviceSession? {
        synchronized(lock) {
            if (expectedGen != sessionGeneration) return null
        }
        val live = sessionProvider() ?: return null
        if (live.deviceId != expectedDeviceId || live.driver.profile.id != expectedDriverId) return null
        return live
    }

    private fun setState(key: Pair<String, DeviceFeature>, state: FeatureSyncState) {
        _featureStates.value = _featureStates.value + (key to state)
    }
}
