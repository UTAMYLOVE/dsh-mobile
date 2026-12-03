package app.agency.core.agent.tools

import app.agency.core.agent.ToolCtx
import app.agency.core.agent.ToolOut
import app.agency.core.city.BuyResult
import app.agency.core.city.City
import app.agency.core.city.DecorCatalog
import app.agency.core.city.FestivalKind
import app.agency.core.stage.Feature
import kotlinx.serialization.json.put

internal class CityStatusTool : BaseTool(
    "city_status",
    "查霧城現在的狀態：繁榮度、金幣、土地塊數、下一塊地要存多少、今天有沒有慶典、家裡已經買的佈置。",
    S.obj(),
    Feature.CITY,
) {
    override suspend fun exec(a: Args, ctx: ToolCtx): ToolOut {
        val state = City.state(ctx.store, ctx.rules, F.day(ctx), ctx.stage)
        return ToolOut(F.obj {
            put("prosperity", state.prosperity)
            put("coins", state.coins)
            put("plots", state.plots)
            state.nextPlotAt?.let { put("next_plot_at", it) }
            if (state.nextPlotAt == null) put("plots_note", "每多一塊地要存多少還沒設定，可以到 設定 → 公司規章 填。")
            state.festival?.let { f ->
                put("festival", if (f.kind == FestivalKind.LEVEL_UP) "升等慶典" else "過關慶典")
            }
            put("owned_decor", F.strs(state.home.map { it.name }))
            put("catalog_count", DecorCatalog.items.size)
        })
    }
}

internal class CityBuyTool : BaseTool(
    "city_buy",
    "用霧城稅收金幣買一件佈置品放進家裡或霧城。item_id 是商品編號。金幣不夠或已經買過時，程式會拒絕並說明原因。",
    S.obj("item_id" to S.enum("商品編號", DecorCatalog.items.map { it.id })),
    Feature.CITY,
    direct = true,
) {
    override suspend fun exec(a: Args, ctx: ToolCtx): ToolOut {
        val id = a.str("item_id", "商品編號")
        return when (val r = City.buy(ctx.store, ctx.clock, ctx.rules, id)) {
            is BuyResult.Ok -> ToolOut(F.obj {
                put("item_id", r.item.id)
                put("item_name", r.item.name)
                put("price", r.item.price)
                put("coins", r.state.coins)
                put("note", "霧城買了「${r.item.name}」（花 ${r.item.price} 枚金幣，剩 ${r.state.coins} 枚）")
            })
            is BuyResult.Refused -> throw BadArg(r.reason)
        }
    }
}
