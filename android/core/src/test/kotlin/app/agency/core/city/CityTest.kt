package app.agency.core.city

import app.agency.core.base.Days
import app.agency.core.base.TestClock
import app.agency.core.rules.CityRule
import app.agency.core.rules.LevelRule
import app.agency.core.rules.Rules
import app.agency.core.stage.Feature
import app.agency.core.stage.Rollover
import app.agency.core.stage.StageRound
import app.agency.core.stage.StageState
import app.agency.core.stage.Stages
import app.agency.core.store.Bucket
import app.agency.core.store.Doc
import app.agency.core.store.Kind
import app.agency.core.store.MemStore
import app.agency.core.store.Money
import app.agency.core.store.add
import app.agency.core.store.writeDoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CityTest {
    private val day1: LocalDate = TestClock.MONDAY

    @Test
    fun prosperityStartsAt50AndFollowsWeeklyJudgementRules() {
        assertEquals(50, City.prosperity(null))
        assertEquals(50, City.prosperity(StageState(joinedOn = day1.toString())))

        // 90% passed, 0 violations -> 90 + 10 = 100
        assertEquals(100, City.prosperityOf(StageRound(1, "2026-01-05", "2026-01-11", 90, 0, true)))
        // 100% passed, 0 violations -> clamped to 100
        assertEquals(100, City.prosperityOf(StageRound(1, "2026-01-05", "2026-01-11", 100, 0, true)))
        // 80% failed, 1 violation -> 80 - 10 = 70
        assertEquals(70, City.prosperityOf(StageRound(1, "2026-01-05", "2026-01-11", 80, 1, false)))
        // 20% failed, 5 violations -> clamped to 0
        assertEquals(0, City.prosperityOf(StageRound(1, "2026-01-05", "2026-01-11", 20, 5, false)))
    }

    @Test
    fun taxIsCollectedOncePerLogicalDayAtRollover() {
        val store = MemStore()
        val clock = TestClock()
        val rules = Rules()
        Stages.join(store, day1)

        clock.set(day1, "08:00")
        Rollover.run(store, clock, rules)
        Rollover.run(store, clock, rules) // idempotent on same day
        assertEquals(1, store.entries(day1, Kind.CITY_TAX).size)
        assertEquals(5, City.state(store, rules, day1).coins) // 50 / 10 = 5

        // Next day adds another 5 coins
        val day2 = day1.plusDays(1)
        clock.set(day2, "08:00")
        Rollover.run(store, clock, rules)
        Rollover.run(store, clock, rules)
        assertEquals(1, store.entries(day2, Kind.CITY_TAX).size)
        assertEquals(10, City.state(store, rules, day2).coins)
    }

    @Test
    fun plotsUnlockWithSavingsAndStayOneWhenNotSetUp() {
        val store = MemStore()
        val unconfigured = Rules()
        val state0 = City.state(store, unconfigured, day1)
        assertEquals(1, state0.plots)
        assertNull(state0.nextPlotAt)

        val configured = Rules(city = CityRule(plotStep = 5000))
        val atZero = City.state(store, configured, day1)
        assertEquals(1, atZero.plots)
        assertEquals(5000, atZero.nextPlotAt)

        // Add income 12000 and living expense 2000 -> net savings 10000 -> plots = 3, next = 15000
        store.add(day1, Days.at(day1, java.time.LocalTime.of(12, 0), TestClock().zone), Kind.MONEY, Money(12_000, Bucket.INCOME, "收入"))
        store.add(day1, Days.at(day1, java.time.LocalTime.of(13, 0), TestClock().zone), Kind.MONEY, Money(2_000, Bucket.LIVING, "餐費"))
        val afterSavings = City.state(store, configured, day1)
        assertEquals(3, afterSavings.plots)
        assertEquals(15_000, afterSavings.nextPlotAt)
    }

    @Test
    fun buyingDecorDeductsCoinsAndRefusesWhenShortOrOwned() {
        val store = MemStore()
        val clock = TestClock()
        val rules = Rules()
        Stages.join(store, day1)
        clock.set(day1, "08:00")
        Rollover.run(store, clock, rules) // 5 coins

        // Price 10 > 5 coins -> refused
        val tooExpensive = City.buy(store, clock, rules, "wood_desk")
        assertTrue(tooExpensive is BuyResult.Refused)
        assertEquals(5, City.state(store, rules, day1).coins)

        // Price 5 <= 5 coins -> ok
        val ok = City.buy(store, clock, rules, "succulent")
        assertTrue(ok is BuyResult.Ok)
        val after = (ok as BuyResult.Ok).state
        assertEquals(0, after.coins)
        assertEquals(listOf("succulent"), after.home.map { it.id })

        // Buying the same item again -> refused
        val dup = City.buy(store, clock, rules, "succulent")
        assertTrue(dup is BuyResult.Refused)

        // Catalogue has 20 items
        assertEquals(20, DecorCatalog.items.size)
    }

    @Test
    fun festivalTriggersOnStagePassAndLevelUpDayOnly() {
        val store = MemStore()
        val rules = Rules(level = LevelRule(passPct = 90, weeksToB = 1, weeksToA = 4))
        val passedRound = StageRound(1, day1.toString(), day1.plusDays(6).toString(), 95, 0, true)
        val stStagePass = StageState(joinedOn = day1.toString(), stage = 2, startedOn = day1.plusDays(7).toString(), rounds = listOf(passedRound))
        store.writeDoc(Doc.STAGE, stStagePass)

        val passDay = day1.plusDays(7)
        assertEquals(Festival(FestivalKind.WEEK_PASS), City.state(store, rules, passDay).festival)
        assertNull(City.state(store, rules, passDay.plusDays(1)).festival)

        // Level up at stage 4
        val s4Round = StageRound(4, day1.toString(), day1.plusDays(6).toString(), 100, 0, true)
        val stLevelUp = StageState(
            joinedOn = day1.toString(), stage = 4, startedOn = passDay.toString(),
            rounds = listOf(s4Round), passStreak = 1, passedWeeks = 1, level = "B",
        )
        store.writeDoc(Doc.STAGE, stLevelUp)
        assertEquals(Festival(FestivalKind.LEVEL_UP), City.state(store, rules, passDay).festival)
        assertNotNull(Feature.CITY)
        assertEquals(0, Feature.CITY.stage)
    }
}
