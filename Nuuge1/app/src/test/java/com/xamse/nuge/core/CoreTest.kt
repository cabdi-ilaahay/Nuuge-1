package com.xamse.nuge.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class CoreTest {
    private fun type(s: String) = ResponseParser.parse(s).type
    private fun zaad(n: String) = PhoneNumbers.normalize(n, Service.ZAAD)

    @Test fun numbersAreCleaned() {
        assertEquals("634442120", zaad("+252 63 444-2120"))
        assertEquals("634442120", zaad("0634442120"))
        assertEquals("654442120", PhoneNumbers.normalize("4442120", Service.EDAHAB))
        assertNull(zaad("4442120"))
        assertNull(zaad("63444212x"))
        assertNull(zaad("63444212012"))
    }

    @Test fun bulkPasteFindsDuplicatesAndInvalid() {
        val r = PhoneNumbers.parseBulk(
            "634442120\n63 444 2121, 634442120\n634442122 634442123\nabc\n\n634442124",
            Service.ZAAD, setOf("634442124")
        )
        assertEquals(listOf("634442120", "634442121", "634442122", "634442123"), r.added)
        assertEquals(listOf("634442120", "634442124"), r.duplicates)
        assertEquals(listOf("abc"), r.invalid)
    }

    @Test fun bulkHandlesThousands() {
        val text = (0 until 5000).joinToString("\n") { "63" + (1000000 + it) }
        assertEquals(5000, PhoneNumbers.parseBulk(text, Service.ZAAD, emptySet()).added.size)
    }

    @Test fun amounts() {
        assertEquals(20000L, Amounts.parse("20,000"))
        assertEquals(20000L, Amounts.parse(" 20000 "))
        for (bad in listOf("", "0", "-5", "1.5", "20.000", "2,00", "abc")) assertNull(bad, Amounts.parse(bad))
    }

    @Test fun ussdCodes() {
        val z = Ussd.defaultTemplate(Service.ZAAD)
        val e = Ussd.defaultTemplate(Service.EDAHAB)
        assertEquals("*277*654442120*20000#", Ussd.build(Service.ZAAD, z, "654442120", 20000))
        // 65 hal mar: number 9-lambar ah oo 65 ku bilaabma looma darayo mar kale.
        assertEquals("*119*654442120*20000#", Ussd.build(Service.EDAHAB, e, "654442120", 20000))
        assertEquals("*119*654442120*20000#", Ussd.build(Service.EDAHAB, e, "65654442120", 20000))
        assertEquals("*119*654442120*20000#", Ussd.build(Service.EDAHAB, e, "4442120", 20000))
        assertEquals("*119*658888555*20000#", Ussd.build(Service.EDAHAB, e, "658888555", 20000))
        assertNotNull(Ussd.templateError("277{number}*{amount}#"))
        assertNotNull(Ussd.templateError("*277*{number}#"))
    }

    @Test fun specMessages() {
        assertEquals(
            ResponseType.NO_FUNDS,
            type("Dhaqdhaqaaqan laguma Guulaysan... Sababtoo ah Hadhaa Kugu Filani Kuuguma Jiro.")
        )
        assertEquals(ResponseType.UNWORK, type("Sariflahan ma shaqayno."))
        assertEquals(ResponseType.DAILY_LIMIT, type("Waxaad gaadhay xadka maalinlaha ah"))
        assertEquals(ResponseType.DAILY_LIMIT, type("Daily limit exceeded"))
    }

    @Test fun neverGuessesSuccess() {
        assertEquals(ResponseType.UNKNOWN, type(""))
        assertEquals(ResponseType.UNKNOWN, type("Fadlan geli PIN-kaaga"))
        // Sabab aan la aqoonsan: Unwork looma qoro, waxay aadaysaa Review.
        assertEquals(ResponseType.UNKNOWN, type("Dhaqdhaqaaqan laguma guulaysan"))
        assertEquals(ResponseType.UNKNOWN, type("Dhaqdhaqaaqan laguma guulaysan, system busy"))
        assertEquals(ResponseType.UNWORK, type("Dhaqdhaqaaqan laguma guulaysan. Sariflahan ma shaqayno."))
        assertEquals(ResponseType.UNKNOWN, type("Transaction not successful"))
        assertEquals(ResponseType.UNKNOWN, type("Hadhaagaagu waa SLSH 50,000"))
    }

    // Tusaale la malo-awaalay: ku beddel jawaab dhab ah marka la helo.
    @Test fun successFields() {
        val p = ResponseParser.parse(
            "Waxaad SLSH 20,000 u dirtay AHMED ALI(252654442120), Tix: 88123456, " +
                "rate: 10,500, $1.90. Hadhaagaagu waa SLSH 5,000. 10/12/2026 22:10"
        )
        assertEquals(ResponseType.SUCCESS, p.type)
        assertEquals("88123456", p.reference)
        assertEquals(190L, p.usdCents)
        assertEquals(20000L, p.slsh)
        assertEquals("10500", p.rate)
        assertEquals("654442120", p.phone)
        assertEquals("SLSH 5,000", p.balance)
        assertEquals("10/12/2026 22:10", p.dateTime)
        assertNull(ResponseParser.mismatch(p, "654442120", 20000))
        assertNotNull(ResponseParser.mismatch(p, "654442121", 20000))
        assertNotNull(ResponseParser.mismatch(p, "654442120", 30000))
    }

    @Test fun realEdahabSuccess() {
        val p = ResponseParser.parse(
            "Tix: EE261210.2104.27564676.Waxaad ka sarrifatay 1.81 Dollar oo u dhiganta 20,000 Shilling " +
                "Sarriflaha BULSHO MONEY EXCHANGE (654442120)  Hadhagaagu waa : 102.2 Dollar. " +
                "Tar: 10-12-2026 21:04 PM [eDahab Service-Dollar]  La soo dag App-ka DahabPlus https://onelink.to/dahabpluss"
        )
        assertEquals(ResponseType.SUCCESS, p.type)
        assertEquals("EE261210.2104.27564676", p.reference)
        assertEquals(181L, p.usdCents)
        assertEquals(20000L, p.slsh)
        assertEquals("BULSHO MONEY EXCHANGE", p.name)
        assertEquals("654442120", p.phone)
        assertEquals("102.2 Dollar", p.balance)
        assertEquals("10-12-2026 21:04", p.dateTime)
        assertNull(ResponseParser.mismatch(p, "654442120", 20000))
    }

    @Test fun realEdahabNoFunds() {
        val p = ResponseParser.parse(
            "Dhaqdhaqaaqan laguma Guulaysan Tix: EE261210.2107.52788956 Sababtoo ah Hadhaa Kugu " +
                "Filani Kuuguma Jiro..[eDahab Service-Dollar]"
        )
        assertEquals(ResponseType.NO_FUNDS, p.type)
        assertEquals("EE261210.2107.52788956", p.reference)
    }

    @Test fun notWorkingAndWrongPin() {
        assertEquals(ResponseType.UNWORK, type("Ma shaqaynayo sarifkani"))
        assertEquals(ResponseType.WRONG_PIN, type("Pinku waa qalad"))
        assertEquals(ResponseType.WRONG_PIN, type("Dhaqdhaqaaqan laguma guulaysan, PIN-ka waa khalad"))
    }

    @Test fun statusCanFlipAndStaysInRotation() {
        val a = Candidate(1, NumberStatus.NO_FUNDS, 5)
        assertEquals(1L, Rotation.next(listOf(a), 0)!!.id)
        assertEquals(1L, Rotation.next(listOf(a.copy(status = NumberStatus.SUCCESSFUL)), 2)!!.id)
    }

    @Test fun pinOnlyForPinPrompt() {
        assertTrue(AutoPin.shouldEnter("Fadlan geli PIN-kaaga", "654442120", 20000))
        assertTrue(AutoPin.shouldEnter("Geli numberka sirta ah", "654442120", 20000))
        assertTrue(!AutoPin.shouldEnter("Pinku waa qalad", "654442120", 20000))
        assertTrue(!AutoPin.shouldEnter("Dooro 1. Haa 2. Maya", "654442120", 20000))
        assertTrue(!AutoPin.shouldEnter("Geli PIN si aad SLSH 50,000 u dirto", "654442120", 20000))
        assertTrue(AutoPin.validPin("1234"))
        assertTrue(!AutoPin.validPin("12a4"))
    }

    @Test fun okOnlyForThisTransfer() {
        val ask = "Ma hubtaa inaad 20,000 SLSh u dirto 654442120? 1. OK 2. Cancel"
        assertTrue(AutoPin.shouldConfirm(ask, "654442120", 20000))
        assertTrue(!AutoPin.shouldConfirm(ask, "654442121", 20000))
        assertTrue(!AutoPin.shouldConfirm(ask, "654442120", 30000))
        assertTrue(!AutoPin.shouldConfirm("Waxaad SLSH 20,000 u dirtay (654442120)", "654442120", 20000))
    }

    @Test fun pinEnteredOnAnyInputDialog() {
        assertTrue(AutoPin.shouldEnterAny("Waxaad ka sarrifanaysaa Rate: 11,050. 9 Next", "654442120"))
        assertTrue(AutoPin.shouldEnterAny(
            "Waxaad ka sarrifanaysaa BEDDEL MONEY EXCHANGE Rate: Dollar 1 = 11,050 Shilling " +
                "Amount: Shillings 1 oo u dhiganta : Dollar 0. Fadlan Geli 9 Next",
            "654442120"
        ))
        assertTrue(AutoPin.shouldEnterAny("Fadlan geli PIN-kaaga", "654442120"))
        assertTrue(!AutoPin.shouldEnterAny("Pinku waa qalad", "654442120"))
        assertTrue(!AutoPin.shouldEnterAny("Fadlan geli 654442121", "654442120"))
    }

    @Test fun raiseLadder() {
        val max = 100_000L
        assertEquals(listOf(1_000L, 10_000L, 20_000L, 40_000L, 60_000L, 80_000L, 100_000L), Raise.ladder(1_000, max))
        var a = 1_000L
        val seen = ArrayList<Long>()
        repeat(7) { a = Raise.afterSuccess(a, 1_000, max); seen.add(a) }
        assertEquals(listOf(10_000L, 20_000L, 40_000L, 60_000L, 80_000L, 100_000L, 100_000L), seen)
        assertEquals(60_000L, Raise.afterNoFunds(80_000, 1_000, max))
        assertEquals(80_000L, Raise.afterNoFunds(100_000, 1_000, max))
        assertEquals(1_000L, Raise.afterNoFunds(10_000, 1_000, max))
        assertEquals(1_000L, Raise.afterNoFunds(1_000, 1_000, max))
        val down = listOf(100_000L, 80_000L, 60_000L, 40_000L, 20_000L, 10_000L, 1_000L)
        assertEquals(listOf(80_000L, 60_000L, 40_000L, 20_000L, 10_000L, 1_000L, 1_000L),
            down.map { Raise.afterNoFunds(it, 1_000, max) })
        assertEquals(20_000L, Raise.afterSuccess(5_000, 5_000, max).let { Raise.afterSuccess(it, 5_000, max) })
    }

    @Test fun dailyLimitMessageDetected() {
        val t = "Dirihu wuxuu Gaadhay Xadiga Lacagta Loo Ogol yahay ee Maalinle."
        assertEquals(ResponseType.DAILY_LIMIT, ResponseParser.parse(t).type)
        assertEquals(ResponseType.UNKNOWN, ResponseParser.parse("Fadlan geli PIN-kaaga").type)
    }

    @Test fun menuPromptDetection() {
        val menu = "Waxaad ka sarrifanaysaa BEDDEL MONEY EXCHANGE Rate: Dollar 1 = 11,050 Shilling " +
            "Amount: Shillings 1 oo u dhiganta : Dollar 0. Fadlan Geli 9 Next"
        // Waa daaqad menu ah oo ka hadlaysa numberkan iyo lacagtan: waa la aqoonsaday.
        assertTrue(AutoPin.isMenuPrompt(menu, "654442120", 20000))
        // Daaqad PIN weydiinaysa ma aha menu, xitaa haddii ay leedahay "Fadlan Geli".
        assertTrue(!AutoPin.isMenuPrompt("Fadlan geli PIN-kaaga", "654442120", 20000))
        // Natiijo (guul/fashilan) ma aha menu mar dambe.
        assertTrue(!AutoPin.isMenuPrompt("Dhaqdhaqaaqan laguma Guulaysan.", "654442120", 20000))
        // Jawaab aan ka hadlaynin wax la aqoonsaday (text madhan) ma aha menu.
        assertTrue(!AutoPin.isMenuPrompt("", "654442120", 20000))
    }

    @Test fun customKeywords() {
        val k = Keywords(success = listOf("waa la fuliyay"))
        assertEquals(ResponseType.SUCCESS, ResponseParser.parse("Codsigaaga waa la fuliyay", k).type)
        assertEquals(ResponseType.UNKNOWN, ResponseParser.parse("Khalad: waa la fuliyay", k).type)
    }

    private fun run(list: MutableList<Candidate>, turns: Int): List<Long> {
        val picked = ArrayList<Long>()
        for (turn in 1..turns) {
            val c = Rotation.next(list, (turn - 1).toLong()) ?: break
            picked.add(c.id)
            list[list.indexOfFirst { it.id == c.id }] = c.copy(lastAttempt = turn.toLong())
        }
        return picked
    }

    @Test fun rotationPrioritisesSuccessButKeepsNoFunds() {
        val list = mutableListOf(
            Candidate(1, NumberStatus.SUCCESSFUL, 0),
            Candidate(2, NumberStatus.NO_FUNDS, 0),
            Candidate(3, NumberStatus.UNWORK, 0),
            Candidate(4, NumberStatus.SUCCESSFUL, 0)
        )
        val p = run(list, 9)
        assertEquals(listOf(1L, 4L, 2L, 1L, 4L, 2L, 1L, 4L, 2L), p)
    }

    @Test fun rotationVisitsEveryNumber() {
        val list = MutableList(100) {
            Candidate(it + 1L, if (it % 2 == 0) NumberStatus.NEW else NumberStatus.NO_FUNDS, 0)
        }
        assertEquals(100, run(list, 150).toSet().size)
    }

    @Test fun rotationSkipsUnworkAndBlocked() {
        val list = listOf(Candidate(1, NumberStatus.NEW, 0), Candidate(2, NumberStatus.UNWORK, 0))
        assertNull(Rotation.next(list, 0, setOf(1L)))
        assertEquals(1L, Rotation.next(list, 2)!!.id)
    }

    @Test fun stopTimeAndDailyLimitDay() {
        val utc = TimeZone.getTimeZone("UTC")
        val noon = 12 * 3_600_000L
        assertEquals(13 * 3_600_000L, Schedule.nextStop(noon, 13, 0, utc))
        assertEquals(35 * 3_600_000L, Schedule.nextStop(noon, 11, 0, utc))
        assertTrue(Schedule.reached(noon, noon))
        assertTrue(!Schedule.reached(noon, 0))
        assertTrue(Schedule.sameDay(0, noon, utc))
        assertTrue(!Schedule.sameDay(noon, noon + 24 * 3_600_000L, utc))
    }
}
