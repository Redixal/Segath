package com.example.segath.ui.viewmodel

import com.example.segath.domain.AlertItem
import com.example.segath.domain.AlertSeverity
import com.example.segath.domain.AlertType
import com.example.segath.domain.AuthUser
import com.example.segath.fakes.FakeAlertRepository
import com.example.segath.fakes.FakeAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AlertsViewModelTest {

    private val auth = FakeAuthRepository()
    private val repo = FakeAlertRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        auth.state.value = AuthUser("u1", "a@b.co", null)
        repo.items.value = listOf(
            alert("1", read = false),
            alert("2", read = true),
            alert("3", read = false)
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun alert(id: String, read: Boolean) = AlertItem(
        id = id,
        title = "t$id",
        description = "d$id",
        tsMillis = id.toLong(),
        severity = AlertSeverity.WARNING,
        type = AlertType.GAS,
        read = read
    )

    @Test
    fun unreadCount_countsOnlyUnread() = runTest {
        val vm = AlertsViewModel(auth, repo)
        runCurrent()
        assertEquals(2, vm.unreadCount.value)
    }

    @Test
    fun markAllRead_clearsBadge() = runTest {
        val vm = AlertsViewModel(auth, repo)
        runCurrent()
        vm.markAllRead()
        runCurrent()
        assertEquals(0, vm.unreadCount.value)
        assertEquals(3, vm.alerts.value.size)
    }

    @Test
    fun clear_emptiesList() = runTest {
        val vm = AlertsViewModel(auth, repo)
        runCurrent()
        vm.clear()
        runCurrent()
        assertTrue(vm.alerts.value.isEmpty())
    }

    @Test
    fun noUser_showsNoAlerts() = runTest {
        auth.state.value = null
        val vm = AlertsViewModel(auth, repo)
        runCurrent()
        assertTrue(vm.alerts.value.isEmpty())
        assertEquals(0, vm.unreadCount.value)
    }
}
