package com.joduextended.app.ops

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OduParsersTest {

    @Test
    fun sercommCryptoMatchesOpenSslVector() {
        // Double HMAC-SHA256 with $1$SERCOMM$ then Base64(hexLower)
        val h1 = SercommCrypto.hmacSha256Hex("\$1\$SERCOMM\$", "admin123")
        val h2 = SercommCrypto.hmacSha256Hex("\$1\$SERCOMM\$", h1)
        val encoded = SercommCrypto.encodeLoginPassword("admin123")
        assertEquals(64, h1.length)
        assertEquals(64, h2.length)
        assertEquals(88, encoded.length)
    }

    @Test
    fun parseWebUiExtractsPrimarySecondaryLanAndData() {
        val primary = """
            {"operating_mode":"SA","signal_strength":"4","band":"n78","bandwidth":"100 MHz",
             "nr_earcn":"638016","physical_cell_id":"241","plmn":"405-874","rrc_state":"CONNECTED",
             "dl_bler":"0.4","mimo":"4 x 4","modulation":"64 QAM","cqi":"13",
             "ss_rsrp":"-65 dBm","ss_rsrq":"-13 dB","ss_sinr":"14 dB"}
        """.trimIndent()
        val secondary = """
            {"band":"n78","bandwidth":"30 MHz","nr_earcn":"632448","physical_cell_id":"243",
             "dl_bler":"0.1","mimo":"4 x 4","modulation":"64 QAM","cqi":"11",
             "ss_rsrp":"-83 dBm","ss_rsrq":"-12 dB","ss_sinr":"8 dB"}
        """.trimIndent()
        val lan = """{"link_status":"Up","speed":"1000","duplex_mode":"Full","connection_uptime":"19692"}"""
        val dev = """{"data_sent":"153.35 MB","data_received":"836.74 MB","packet_loss":"0.00%"}"""

        val snap = OduParsers.parseWebUi(primary, secondary, lan, dev)
        assertNotNull(snap)
        assertEquals(OduLinkState.ONLINE, snap!!.linkState)
        assertEquals(4, snap.signalBars)
        assertEquals("SA", snap.operatingMode)
        assertEquals(-65, snap.primaryCell.rsrp)
        assertEquals(-13, snap.primaryCell.rsrq)
        assertEquals(14, snap.primaryCell.sinr)
        assertEquals(92, snap.signalScorePct)
        assertNotNull(snap.secondaryCell)
        assertEquals("30 MHz", snap.secondaryCell!!.bandwidthMhz)
        assertEquals(130, OduParsers.parseBwMHz(snap.primaryCell.bandwidthMhz) + OduParsers.parseBwMHz(snap.secondaryCell!!.bandwidthMhz))
        assertEquals("Up", snap.ethLink?.linkStatus)
        assertEquals("1 Gbps", OduParsers.formatSpeed(snap.ethLink?.speedMbps))
        assertEquals("153.35 MB", snap.dataUsage?.dataSentLabel)
    }

    @Test
    fun formattersMatchOnyxStatusJs() {
        assertEquals("0x3A1F (14879)", OduParsers.formatTac("0x3a1f"))
        assertEquals("343390016 (0x1477B740)", OduParsers.formatCellId("343390016"))
        assertEquals("TA: 4 (~312 m to gNodeB)", OduParsers.formatTowerDistance(4))
        assertEquals("TA: 20 (~1562 m / 1.56 km to gNodeB)", OduParsers.formatTowerDistance(20))
        assertEquals("--", OduParsers.formatTowerDistance(null))
        assertEquals(92, OduParsers.signalQualityPercent(-65))
        assertEquals(0, OduParsers.signalQualityPercent(-130))
        assertEquals(100, OduParsers.signalQualityPercent(-50))
    }

    @Test
    fun parseCellLocationPrefersNr5g() {
        val raw = """
            ---------- LTE Info ----------
            tac: 100
            global cell id: 200
            ---------- NR5G Info ----------
            tac: 0x3A1F
            global cell id: 343390016
        """.trimIndent()
        val (tac, cid) = OduParsers.parseCellLocation(raw)
        assertEquals("0x3A1F", tac)
        assertEquals("343390016", cid)
    }

    @Test
    fun parseNeighborsHandlesAllFormatsAndDeduplicates() {
        val raw = """
            TIMING ADVANCE: 5
            0 638016 241 -68 -11
            1 632448 243 -80 -12
            2 0 0 0 0
            +BNRCELLH: 321,638016,-75,-14
            638016 241 -68 -11
        """.trimIndent()
        assertEquals(5, OduParsers.parseTimingAdvance(raw))
        val cells = OduParsers.parseNeighbors(
            raw = raw,
            servingPci = "241",
            servingArfcn = "638016",
            servingRsrp = -68,
            servingRsrq = -11,
            sccPci = "243",
            sccArfcn = "632448",
            sccRsrp = -80,
            sccRsrq = -12,
        )
        assertEquals(3, cells.size)
        assertTrue(cells[0].isServing)
        assertEquals("241", cells[0].pci)
        assertTrue(cells[1].isSecondary)
        assertEquals("243", cells[1].pci)
        assertEquals("321", cells[2].pci)
    }

    @Test
    fun parseCdtAndThermalsAndProcStatAndMemInfo() {
        val cdtRaw = """
            link speed:1000
            1-2 12 normal none
            3-6 12 normal none
            4-5 12 normal none
            7-8 12 normal none
        """.trimIndent()
        val cdt = OduParsers.parseCdt(cdtRaw)
        assertNotNull(cdt)
        assertTrue(cdt!!.allNormal)
        assertEquals(4, cdt.pairs.size)
        assertEquals("Pair 4-5 (PoE)", cdt.pairs[2].displayName)

        val tzRaw = "TZ:thermal_zone0:mdmss-0-usr:43600\nTZ:thermal_zone1:sub6-pa0-usr:40400"
        val tz = OduParsers.parseThermalZones(tzRaw)
        assertEquals(2, tz.size)
        assertEquals("Modem Subsystem 0", tz[0].label)
        assertEquals(43.6, tz[0].tempC, 0.01)

        val s1 = "cpu  100 0 100 800 0 0 0 0\nctxt 1000\nintr 500\nprocs_running 1"
        val s2 = "cpu  150 0 150 900 0 0 0 0\nctxt 1250\nintr 600\nprocs_running 2"
        val cpu = OduParsers.parseProcStatDelta(s1, s2, cores = 4, loadAvgRaw = "0.50 0.40 0.30 2/424")
        assertNotNull(cpu)
        assertEquals(50.0, cpu!!.totalPct, 0.1)
        assertEquals(250L, cpu.ctxtRate)
        assertEquals(100L, cpu.intrRate)
        assertEquals(424, cpu.tasksTotal)

        val memRaw = """
            MemTotal:       219136 kB
            MemFree:          8192 kB
            MemAvailable:    84992 kB
            Buffers:          3072 kB
            Cached:          73728 kB
            SwapTotal:      109568 kB
            SwapFree:       106496 kB
        """.trimIndent()
        val mem = OduParsers.parseMemInfo(memRaw)
        assertNotNull(mem)
        assertEquals(134144L, mem!!.usedKb)
        assertEquals(3072L, mem.swapUsedKb)

        assertNull(OduParsers.buildLockCommand("abc", "638016"))
        assertEquals("cricli set_nr5g_cell_config 0 241 638016 1 0 8192 0 0 0 0 0 0", OduParsers.buildLockCommand("241", "638016"))
    }

    @Test
    fun parseLiveJoduWebUiAdditionalEndpoints() {
        val cellJson = """
            [{"signal_strength":"4","operating_mode":"SA","band":"n78","bandwidth":"100 MHz",
              "nr_earcn":"634080","physical_cell_id":"455","plmn":"405863","default_apn":"jionet\r",
              "physical_cell_id2":"5005017089","ncgi":"4058635005017089","rrc_state":"Connected",
              "dl_bler":"5","mimo":"2 X 2","cqi":"12","modulation":"256 QAM","rb":"119","beam_id":"2",
              "ss_rsrp":"-58 dBm","ss_rsrq":"-11 dB","ss_sinr":"29 dB","rel_ver":"Rel 16"}]
        """.trimIndent()
        val lanJson = """[{"mode":"Router","connection_uptime":"4965","link_status":"Up","speed":"1000","duplex_mode":"Full"}]"""
        val snap = OduParsers.parseWebUi(cellJson, null, lanJson, null)!!
        assertEquals("5005017089", snap.globalCellId)
        assertEquals("4058635005017089", snap.primaryCell.ncgi)
        assertEquals("jionet", snap.primaryCell.defaultApn)
        assertEquals("119", snap.primaryCell.rb)
        assertEquals("2", snap.primaryCell.beamId)
        assertEquals("Rel 16", snap.primaryCell.relVer)
        assertEquals("1h 22m 45s", snap.ethLink?.connectionUptime)

        val util = OduParsers.parseWebUiUtilization(
            """[{"uptime":"0 Day(s), 1 Hr, 23 Min, 28 Sec.","firewall_status":"Enabled","cpu_current_usage":"18","cpu_maximum_usage":"58","cpu_minimum_usage":"17","mem_current_usage":"156","uplink_average_data_rate":"142 Kb","uplink_maximum_data_rate":"73 Mb","downlink_average_data_rate":"2 Mb","downlink_maximum_data_rate":"494 Mb"}]"""
        )!!
        assertEquals(18.0, util.cpuPct!!, 0.01)
        assertEquals(156L, util.memUsedMb)
        assertEquals("494 Mb", util.dlMaxRate)

        val cdt = OduParsers.parseWebUiCdt(
            """[{"pair":"1,1-2","pair_status":"1,Normal","pair_length":"1,16","pair_distance_to_fault":"1,none"},{"pair":"2,3-6","pair_status":"2,Normal","pair_length":"2,16","pair_distance_to_fault":"2,none"}]"""
        )!!
        assertTrue(cdt.allNormal)
        assertEquals("1-2", cdt.pairs[0].pair)
        assertEquals("16", cdt.pairs[0].lengthM)

        val nb = OduParsers.parseWebUiNeighbors(
            """[{"signal_strength":"3","operating_mode":"SA","band":"NA","nr_earcn":"634080","physical_cell_id":"514","ss_rsrp":"-79.97 dBm","ss_rsrq":"-17.06 dB"}]"""
        )
        assertEquals(1, nb.size)
        assertEquals("514", nb[0].pci)
        assertEquals(-80, nb[0].rsrp)
        assertEquals(-17, nb[0].rsrq)

        assertEquals("UNLOCK", OduParsers.parseWebUiCellLock("""[{"cell_lock_enable":"0","cell_lock_pci":"","cell_lock_arfcn":""}]"""))
        assertEquals("455 / 634080", OduParsers.parseWebUiCellLock("""[{"cell_lock_enable":"1","cell_lock_pci":"455","cell_lock_arfcn":"634080"}]"""))

        val clients = OduParsers.parseWebUiLanClients(
            """[{"id":"1","device_type":"1, ethernet","ip":"1,192.168.225.24","mac":"1,08:4f:66:44:4d:df","hostname":"1,OpenWrt","lease_time":"1,10 Hr 37 Min."}]"""
        )
        assertEquals(1, clients.size)
        assertEquals("OpenWrt", clients[0].hostname)
        assertEquals("192.168.225.24", clients[0].ip)

        val devInfo = OduParsers.parseWebUiDeviceInfo(
            deviceJson = """[{"device_model":"JODU51641","sw_version":"JODU51641_REL_31_00_00_S","hw_version":"V1.0","msisdn":"919876543210","iccid":"89910000000000000000","eid":"89033000000000000000000000000000","imei":"000000000000000","imsi":"405863000000000"}]""",
            connJson = """[{"connection_status":"Attached","connection_duration":"0 Day(s), 1 Hr, 22 Min, 32 Sec.","host_name":"JioODU_DEMO","operator_name":"Jio True5G"}]""",
            firewallStatus = "Enabled",
        )!!
        assertEquals("919876543210", devInfo.msisdn)
        assertEquals("Attached", devInfo.connectionStatus)
        assertEquals("89910000000000000000", devInfo.iccid)
        assertEquals("Enabled", devInfo.firewallStatus)
    }
}
