package app.agency.core.agent.tools

import app.agency.core.agent.Card
import app.agency.core.agent.Persona
import app.agency.core.rules.CityRule
import app.agency.core.rules.Fixtures
import app.agency.core.stage.Rollover
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CityToolsTest {
    @Test
    fun cityStatusAndBuyWorkThroughTools() {
        val rig = ToolRig(stage = 1, rules = Fixtures.rules().copy(city = CityRule(plotStep = 3000)))
        Rollover.run(rig.store, rig.clock, rig.rules) // grants 5 coins

        val status = rig.run("city_status", "{}")
        assertTrue(status.ok)
        assertEquals(50, status.facts["prosperity"]?.jsonPrimitive?.int)
        assertEquals(5, status.facts["coins"]?.jsonPrimitive?.int)
        assertEquals(1, status.facts["plots"]?.jsonPrimitive?.int)
        assertEquals(3000, status.facts["next_plot_at"]?.jsonPrimitive?.int)

        val tooShort = rig.run("city_buy", """{"item_id":"wood_desk"}""")
        assertFalse(tooShort.ok)

        val bought = rig.run("city_buy", """{"item_id":"succulent"}""")
        assertTrue(bought.ok)
        assertEquals(0, bought.facts["coins"]?.jsonPrimitive?.int)

        val after = rig.run("city_status", "{}")
        assertEquals(listOf("小多肉盆栽"), after.facts["owned_decor"]?.jsonArray?.map { it.jsonPrimitive.content })

        val open = rig.run("open_screen", """{"screen":"city","arg":""}""")
        assertTrue(open.ok)
        val card = open.cards.single() as Card.Open
        assertEquals("CITY", card.screen)
    }

    @Test
    fun personaIncludesCityGuidanceWithoutThreats() {
        val prompt = Persona.system(Fixtures.rules(), "", "", emptyList())
        assertTrue(prompt.contains("霧城"))
        assertTrue(prompt.contains("威脅"))
    }
}
