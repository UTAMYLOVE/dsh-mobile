package app.dshmobile.wire.ui

import app.agency.core.agent.CompanyAdmin
import app.agency.core.city.BuyResult
import app.agency.core.city.CityState
import app.dshmobile.ui.CityUi

/** Connects [CityPage] to the pure [CompanyAdmin] city operations. */
class CityAdapter(private val admin: CompanyAdmin) : CityUi {
    override fun state(): CityState = admin.cityState()
    override fun buy(itemId: String): BuyResult = admin.buyDecor(itemId)
}
