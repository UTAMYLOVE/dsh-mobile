package app.dshmobile.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.agency.core.city.Festival
import app.agency.core.city.FestivalKind
import app.dshmobile.ui.pages.CityPage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h828dp-xhdpi")
class CityPageTest {
    @get:Rule val rule = createComposeRule()

    private fun count(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().size

    @Test
    fun cityWindowAppearsOnHomeFoldsWithStickersAndOpensCityPage() {
        rule.show { UiRoot(demoGraph(DemoCompany(), MemoryPanelPrefs(), clock = fixedDemoClock(12))) }
        rule.until { count("cityWindow") > 0 }
        rule.onNodeWithTag("cityWindow").assertIsDisplayed()
        rule.onNodeWithText("霧城 · 白天").assertIsDisplayed()
        rule.onNodeWithText("繁榮度 75%").assertIsDisplayed()

        // Folds away with stickers
        rule.onNodeWithTag("toggle_stickers").performClick()
        assertEquals(0, count("cityWindow"))
        rule.onNodeWithTag("toggle_stickers").performClick()
        rule.onNodeWithTag("cityWindow").assertIsDisplayed()

        // Tapping opens CityPage
        rule.onNodeWithTag("cityWindow").performClick()
        rule.until { count("city_page") > 0 }
        rule.onNodeWithText("我的家").assertExists()
        rule.onNodeWithText("商店").assertExists()
    }

    @Test
    fun homeCityWindowShowsNightLabelAtNight() {
        rule.show { UiRoot(demoGraph(DemoCompany(), MemoryPanelPrefs(), clock = fixedDemoClock(22))) }
        rule.until { count("cityWindow") > 0 }
        rule.onNodeWithText("霧城 · 深夜").assertIsDisplayed()
    }

    @Test
    fun cityPageShowsFestivalAndBuysDecorThroughConfirmSheet() {
        val city = DemoCity(coins = 20, festival = Festival(FestivalKind.LEVEL_UP))
        rule.show { CityPage(city, fixedDemoClock(12), {}) }
        rule.until { count("city_stats") > 0 }
        rule.onNodeWithTag("city_festival").assertExists()
        rule.onNodeWithText("今天霧城辦慶典").assertExists()
        rule.onNodeWithText("土地 2 塊").assertExists()

        // Tap an unowned item (succulent, price 5) -> confirm sheet -> buy
        rule.onNodeWithTag("shop_succulent").performScrollTo().performClick()
        rule.until { count("city_buy_confirm") > 0 }
        rule.onNodeWithTag("city_buy_confirm").performClick()
        rule.until { city.state().coins == 15 }
        assertEquals(15, city.state().coins)
    }
}
