package com.joduextended.app.ops

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeHttpClient(
    private val responses: Map<String, HttpResponse>,
) : OduHttpClient {
    var loggedIn = false
    val requestedPaths = mutableListOf<String>()

    override suspend fun get(pathAndQuery: String, extraHeaders: Map<String, String>, timeoutMs: Long): HttpResponse {
        requestedPaths += pathAndQuery
        val key = responses.keys.firstOrNull { pathAndQuery.startsWith(it) }
        return key?.let { responses[it] } ?: HttpResponse(404, "")
    }

    override suspend fun postRawForm(pathAndQuery: String, rawBody: String, extraHeaders: Map<String, String>, timeoutMs: Long): HttpResponse {
        requestedPaths += pathAndQuery
        loggedIn = true
        return HttpResponse(200, "{}", mapOf("QSESSIONID" to "abc123"))
    }

    override fun hasCookie(nameIgnoreCase: String): Boolean = loggedIn && nameIgnoreCase.equals("QSESSIONID", ignoreCase = true)

    override fun clearSession() {
        loggedIn = false
    }
}

private class FakeTelnetClient : OduTelnetClient {
    var execCount = 0
    override suspend fun exec(command: String, timeoutMs: Long): String {
        execCount++
        return when {
            command.contains("cell_location") -> "___ONYX_S___:LOC\n---------- NR5G Info ----------\ntac: 0x3A1F\nglobal cell id: 343390016\n___ONYX_E___:LOC\n___ONYX_S___:TA\nTIMING ADVANCE: 3\n___ONYX_E___:TA"
            command.contains("cricli signal") -> "SS-RSRP: -68 dBm"
            else -> "OK"
        }
    }

    override suspend fun disconnect() {}
}

class OduDriversTest {

    @Test
    fun telnetDisabledSkipsTelnetAndReportsDisabledStatus() = runTest {
        val fakeHttp = FakeHttpClient(
            mapOf(
                "/data/network_status_cell_parameters.json" to HttpResponse(
                    200,
                    """{"operating_mode":"SA","signal_strength":"4","band":"n78","bandwidth":"100 MHz","nr_earcn":"638016","physical_cell_id":"241","ss_rsrp":"-72 dBm","ss_rsrq":"-10 dB","ss_sinr":"18 dB"}""",
                ),
                "/data/network_status_secondary_cell_parameters.json" to HttpResponse(200, "{}"),
                "/data/network_status_lan.json" to HttpResponse(200, """{"link_status":"Up","speed":"1000","duplex_mode":"Full"}"""),
            )
        )
        val fakeTelnet = FakeTelnetClient()
        val creds = OduCredentials(host = "192.168.225.1", webPassword = "secret", telnetEnabled = false)
        val driver = Jodu5164xOnyxDriver(creds, fakeHttp, null, fakeTelnet)

        driver.refreshTelnet(setOf(WidgetId.SUMMARY, WidgetId.PRIMARY_CELL, WidgetId.NEARBY_CELLS), aimingMode = false)
        val snap = driver.poll(setOf(WidgetId.SUMMARY, WidgetId.PRIMARY_CELL, WidgetId.ETH_MGMT), aimingMode = false)

        assertEquals(0, fakeTelnet.execCount)
        assertEquals(OduLinkState.ONLINE, snap.linkState)
        assertFalse(snap.diagnostics.telnetEnabled)
        assertEquals("disabled", snap.diagnostics.telnetStatus)
        // Cell lock/unlock and reboot now work over WebUI HTTPS even when Telnet is disabled
        assertTrue(driver.lockCell("241", "638016").ok)
        assertTrue(driver.unlockCell().ok)
        assertTrue(driver.reboot().ok)
        // CLI diagnostics still require Telnet
        assertFalse(driver.runDiagnostic(DiagCommandId.SIGNAL).ok)
    }

    @Test
    fun telnetEnabledFetchesCellLocationAndDiagnostics() = runTest {
        val fakeHttp = FakeHttpClient(
            mapOf(
                "/data/network_status_cell_parameters.json" to HttpResponse(
                    200,
                    """{"operating_mode":"SA","signal_strength":"4","band":"n78","bandwidth":"100 MHz","nr_earcn":"638016","physical_cell_id":"241","ss_rsrp":"-70 dBm","ss_rsrq":"-11 dB","ss_sinr":"17 dB"}""",
                ),
            )
        )
        val fakeTelnet = FakeTelnetClient()
        val creds = OduCredentials(host = "192.168.225.1", webPassword = "secret", telnetEnabled = true)
        val driver = Jodu5164xOnyxDriver(creds, fakeHttp, null, fakeTelnet)

        driver.refreshTelnet(setOf(WidgetId.PRIMARY_CELL), aimingMode = false)
        val snap = driver.poll(setOf(WidgetId.PRIMARY_CELL), aimingMode = false)

        assertTrue(fakeTelnet.execCount > 0)
        assertEquals("0x3A1F", snap.tac)
        assertEquals("343390016", snap.globalCellId)
        assertEquals(3, snap.timingAdvance)
        assertEquals("ok", snap.diagnostics.telnetStatus)
        val diagRes = driver.runDiagnostic(DiagCommandId.SIGNAL)
        assertTrue(diagRes.ok)
        assertTrue(diagRes.output.contains("-68 dBm"))
    }
}
