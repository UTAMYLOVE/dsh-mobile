package app.agency.core.city

import app.agency.core.base.Clock
import app.agency.core.base.Days
import app.agency.core.rules.Rules
import app.agency.core.stage.StageRound
import app.agency.core.stage.StageState
import app.agency.core.store.Bucket
import app.agency.core.store.CityBuy
import app.agency.core.store.CityTax
import app.agency.core.store.Doc
import app.agency.core.store.Kind
import app.agency.core.store.Money
import app.agency.core.store.Store
import app.agency.core.store.add
import app.agency.core.store.readDoc
import java.time.Instant
import java.time.LocalDate

enum class FestivalKind { LEVEL_UP, WEEK_PASS }

/** A celebration active on today's logical day in 霧城. */
data class Festival(val kind: FestivalKind)

/**
 * Pure derived state of 霧城, recomputed from stored entries and documents like every other state in `:core`.
 */
data class CityState(
    val prosperity: Int,
    val coins: Int,
    val plots: Int,
    val nextPlotAt: Int?,
    val home: List<DecorItem>,
    val festival: Festival?,
)

/** Outcome of trying to buy a decor item in 霧城. */
sealed interface BuyResult {
    data class Ok(val item: DecorItem, val state: CityState) : BuyResult
    data class Refused(val reason: String) : BuyResult
}

/**
 * Pure rules of 霧城: prosperity from weekly judgements, daily tax coins, land plots from real savings,
 * decor purchases, and festival days on stage passes or level-ups.
 */
object City {
    const val INITIAL_PROSPERITY = 50
    private val EARLIEST = LocalDate.of(2000, 1, 1)
    private val LEVELS = listOf("C", "B", "A")

    /** Prosperity after one judged weekly round (0..100). */
    fun prosperityOf(round: StageRound): Int {
        val base = round.completionPct.coerceIn(0, 100)
        return (base - round.violations * 10 + if (round.passed) 10 else 0).coerceIn(0, 100)
    }

    /** Current prosperity from [stage] (50 before the first weekly judgement). */
    fun prosperity(stage: StageState?): Int = stage?.rounds?.lastOrNull()?.let(::prosperityOf) ?: INITIAL_PROSPERITY

    /** Daily tax coins for a given [prosperity]. */
    fun dailyTax(prosperity: Int): Int = prosperity.coerceIn(0, 100) / 10

    /**
     * Writes today's `CITY_TAX` entry once per logical [day] (idempotent). Returns the entry written, or null if
     * tax for [day] was already recorded.
     */
    fun collectTax(store: Store, day: LocalDate, now: Instant, stage: StageState?): CityTax? {
        if (store.entries(day, Kind.CITY_TAX).isNotEmpty()) return null
        val p = prosperity(stage)
        val tax = CityTax(coins = dailyTax(p), prosperity = p)
        store.add(day, now, Kind.CITY_TAX, tax)
        return tax
    }

    /** Total net savings across all `Kind.MONEY` entries up to [today] (income minus living and fun, min 0). */
    fun totalSavings(store: Store, today: LocalDate): Int {
        var income = 0
        var spent = 0
        for (e in store.entries(EARLIEST, today, Kind.MONEY)) {
            val m = runCatching { e.read<Money>() }.getOrNull() ?: continue
            when (m.bucket) {
                Bucket.INCOME -> income += m.amount
                Bucket.LIVING, Bucket.FUN -> spent += m.amount
            }
        }
        return (income - spent).coerceAtLeast(0)
    }

    /** Derives [CityState] as of logical [today]. */
    fun state(store: Store, rules: Rules, today: LocalDate, stage: StageState? = store.readDoc<StageState>(Doc.STAGE)): CityState {
        val p = prosperity(stage)
        val earned = store.entries(EARLIEST, today, Kind.CITY_TAX)
            .mapNotNull { runCatching { it.read<CityTax>() }.getOrNull() }
            .sumOf { it.coins }
        val buys = store.entries(EARLIEST, today, Kind.CITY_BUY)
            .mapNotNull { runCatching { it.read<CityBuy>() }.getOrNull() }
        val spent = buys.sumOf { it.price }
        val coins = (earned - spent).coerceAtLeast(0)
        val home = buys.mapNotNull { DecorCatalog.find(it.itemId) }.distinctBy { it.id }

        val step = rules.city.plotStep
        val plots: Int
        val nextPlotAt: Int?
        if (step <= 0) {
            plots = 1
            nextPlotAt = null
        } else {
            val savings = totalSavings(store, today)
            plots = 1 + (savings / step)
            nextPlotAt = step * plots
        }

        val festival = festivalOn(stage, rules, today)
        return CityState(
            prosperity = p,
            coins = coins,
            plots = plots,
            nextPlotAt = nextPlotAt,
            home = home,
            festival = festival,
        )
    }

    /** Buys [itemId] in 霧城, refusing when unknown, already owned, or coins are short. */
    fun buy(store: Store, clock: Clock, rules: Rules, itemId: String): BuyResult {
        val item = DecorCatalog.find(itemId.trim()) ?: return BuyResult.Refused("商店裡沒有這個項目。")
        val today = Days.today(clock)
        val before = state(store, rules, today)
        if (before.home.any { it.id == item.id }) {
            return BuyResult.Refused("已經買過「${item.name}」了。")
        }
        if (before.coins < item.price) {
            return BuyResult.Refused("金幣不夠，需要 ${item.price} 枚，目前只有 ${before.coins} 枚。")
        }
        store.add(today, clock.now(), Kind.CITY_BUY, CityBuy(item.id, item.price))
        return BuyResult.Ok(item, state(store, rules, today))
    }

    /**
     * Festival on [today]: active on the logical day a stage passes or a trainee level rises (the day after the
     * passed round's `to` date).
     */
    fun festivalOn(stage: StageState?, rules: Rules, today: LocalDate): Festival? {
        val st = stage ?: return null
        val rounds = st.rounds
        if (rounds.isEmpty()) return null
        val last = rounds.last()
        if (!last.passed) return null
        val judgedDay = runCatching { LocalDate.parse(last.to).plusDays(1) }.getOrNull() ?: return null
        if (judgedDay != today) return null

        if (last.stage >= StageState.LAST_STAGE) {
            val beforeLevel = levelAfter(rounds.dropLast(1), rules)
            val afterLevel = levelAfter(rounds, rules)
            if (afterLevel != beforeLevel) return Festival(FestivalKind.LEVEL_UP)
        }
        return Festival(FestivalKind.WEEK_PASS)
    }

    private fun levelAfter(rounds: List<StageRound>, rules: Rules): String {
        var level = "C"
        var streak = 0
        for (r in rounds) {
            if (r.stage < StageState.LAST_STAGE) continue
            streak = if (r.passed) streak + 1 else 0
            val reached = when {
                rules.level.weeksToA > 0 && streak >= rules.level.weeksToA -> "A"
                rules.level.weeksToB > 0 && streak >= rules.level.weeksToB -> "B"
                else -> "C"
            }
            if (LEVELS.indexOf(reached) > LEVELS.indexOf(level)) level = reached
        }
        return level
    }
}
