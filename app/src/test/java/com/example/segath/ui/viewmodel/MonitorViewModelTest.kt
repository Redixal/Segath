package com.example.segath.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.segath.domain.AlertSeverity
import com.example.segath.domain.AlertType
import com.example.segath.domain.AuthUser
import com.example.segath.domain.Level
import com.example.segath.domain.SensorReading
import com.example.segath.domain.UserSettings
import com.example.segath.fakes.FakeAlertRepository
import com.example.segath.fakes.FakeAuthRepository
import com.example.segath.fakes.FakeDeviceRepository
import com.example.segath.fakes.FakeNotifier
import com.example.segath.fakes.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MonitorViewModelTest {

    private val auth = FakeAuthRepository()
    private val devices = FakeDeviceRepository()
    private val alerts = FakeAlertRepository()
    private val settings = FakeSettingsRepository()
    private val notifier = FakeNotifier()

    private var nowMs = 10_000_000L
    private val user1 = AuthUser("u1", "a@b.co", null)
    private val user2 = AuthUser("u2", "c@d.co", null)

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val vms = mutableListOf<MonitorViewModel>()

    private fun newVm() = MonitorViewModel(auth, devices, alerts, settings, notifier) { nowMs }
        .also { vms += it }

    /** El ViewModel tiene un temporizador infinito: se cancela al terminar para que runTest no se quede esperando. */
    private fun runVmTest(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            vms.forEach { it.viewModelScope.cancel() }
        }
    }

    private fun reading(gas: Float, temp: Float = 20f, ageMs: Long = 1_000L) =
        SensorReading(gas, temp, nowMs - ageMs)

    private fun linkUser1(deviceId: String = "dev1") {
        auth.state.value = user1
        devices.links.value = mapOf("u1" to deviceId)
    }

    @Test
    fun noUser_emitsNoDevice() = runVmTest {
        val vm = newVm()
        runCurrent()
        assertEquals(MonitorUiState.NoDevice, vm.state.value)
    }

    @Test
    fun userWithoutLink_emitsNoDevice() = runVmTest {
        auth.state.value = user1
        val vm = newVm()
        runCurrent()
        assertEquals(MonitorUiState.NoDevice, vm.state.value)
    }

    @Test
    fun linkedWithoutReading_emitsReadyWithNullReading() = runVmTest {
        linkUser1()
        val vm = newVm()
        runCurrent()
        assertEquals(MonitorUiState.Ready(null, emptyList(), false, null), vm.state.value)
    }

    @Test
    fun freshReading_isNotStale_andHasLevel() = runVmTest {
        linkUser1()
        devices.latest.value = mapOf("dev1" to reading(gas = 100f))
        val vm = newVm()
        runCurrent()
        val ready = vm.state.value as MonitorUiState.Ready
        assertFalse(ready.stale)
        assertEquals(Level.NORMAL, ready.level)
        assertNotNull(ready.reading)
    }

    @Test
    fun readingOlderThan120s_isStale_afterClockAdvances() = runVmTest {
        linkUser1()
        devices.latest.value = mapOf("dev1" to reading(gas = 100f, ageMs = 100_000L))
        val vm = newVm()
        runCurrent()
        assertFalse((vm.state.value as MonitorUiState.Ready).stale)

        nowMs += 30_000L // la lectura ya tiene 130 s
        advanceTimeBy(16_000L)
        runCurrent()
        assertTrue((vm.state.value as MonitorUiState.Ready).stale)
    }

    @Test
    fun firstReading_createsNoAlert_thenRisingGas_createsOneAlertAndNotifies() = runVmTest {
        linkUser1()
        devices.latest.value = mapOf("dev1" to reading(gas = 100f))
        newVm()
        runCurrent()
        assertTrue(alerts.added.isEmpty())

        devices.latest.value = mapOf("dev1" to reading(gas = 920f, ageMs = 0L))
        runCurrent()
        assertEquals(1, alerts.added.size)
        assertEquals("u1", alerts.added[0].first)
        assertEquals(AlertType.GAS, alerts.added[0].second.type)
        assertEquals(AlertSeverity.WARNING, alerts.added[0].second.severity)
        assertEquals(1, notifier.messages.size)
    }

    @Test
    fun pushDisabled_savesAlert_butDoesNotNotify() = runVmTest {
        linkUser1()
        settings.settings.value = mapOf("u1" to UserSettings(push = false))
        devices.latest.value = mapOf("dev1" to reading(gas = 100f))
        newVm()
        runCurrent()

        devices.latest.value = mapOf("dev1" to reading(gas = 920f, ageMs = 0L))
        runCurrent()
        assertEquals(1, alerts.added.size)
        assertTrue(notifier.messages.isEmpty())
    }

    @Test
    fun staleFirstReading_createsNoAlert() = runVmTest {
        linkUser1()
        devices.latest.value = mapOf("dev1" to reading(gas = 980f, ageMs = 200_000L))
        val vm = newVm()
        runCurrent()
        assertTrue(alerts.added.isEmpty())
        assertTrue((vm.state.value as MonitorUiState.Ready).stale)
    }

    @Test
    fun sameLevelRedelivered_createsNoDuplicateAlert() = runVmTest {
        linkUser1()
        devices.latest.value = mapOf("dev1" to reading(gas = 100f))
        newVm()
        runCurrent()

        devices.latest.value = mapOf("dev1" to reading(gas = 920f, ageMs = 0L))
        runCurrent()
        assertEquals(1, alerts.added.size)

        nowMs += 5_000L
        devices.latest.value = mapOf("dev1" to reading(gas = 920f, ageMs = 0L))
        runCurrent()
        devices.latest.value = mapOf("dev1" to reading(gas = 930f, ageMs = 0L))
        runCurrent()
        assertEquals(1, alerts.added.size)
    }

    @Test
    fun switchingUser_resetsBaseline_andShowsNothingFromPreviousUser() = runVmTest {
        auth.state.value = user1
        devices.links.value = mapOf("u1" to "dev1", "u2" to "dev2")
        devices.latest.value = mapOf(
            "dev1" to reading(gas = 100f),
            "dev2" to reading(gas = 980f)
        )
        val vm = newVm()
        runCurrent()
        assertEquals(100f, (vm.state.value as MonitorUiState.Ready).reading!!.gasPpm, 0f)

        auth.state.value = user2
        runCurrent()
        assertTrue(alerts.added.isEmpty())
        assertEquals(980f, (vm.state.value as MonitorUiState.Ready).reading!!.gasPpm, 0f)

        auth.state.value = null
        runCurrent()
        assertEquals(MonitorUiState.NoDevice, vm.state.value)
    }

    @Test
    fun link_rejectsInvalidIdWithoutCallingRepository() = runVmTest {
        auth.state.value = user1
        val vm = newVm()
        runCurrent()
        val result = vm.link("a/b", "abc123")
        assertTrue(result.isFailure)
        assertTrue(devices.linkCalls.isEmpty())
    }

    @Test
    fun link_rejectsShortCodeWithoutCallingRepository() = runVmTest {
        auth.state.value = user1
        val vm = newVm()
        runCurrent()
        assertTrue(vm.link("segath-01", "abc").isFailure)
        assertTrue(devices.linkCalls.isEmpty())
    }

    @Test
    fun link_withValidData_callsRepositoryAndMovesToReady() = runVmTest {
        auth.state.value = user1
        val vm = newVm()
        runCurrent()
        assertTrue(vm.link(" segath-01 ", "abc123").isSuccess)
        runCurrent()
        assertEquals(listOf(Triple("u1", "segath-01", "abc123")), devices.linkCalls)
        assertTrue(vm.state.value is MonitorUiState.Ready)
    }
}
