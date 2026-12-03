package app.dshmobile.ui.pages

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.agency.core.base.Clock
import app.agency.core.city.BuyResult
import app.agency.core.city.CityState
import app.agency.core.city.DecorCatalog
import app.agency.core.city.DecorItem
import app.agency.core.city.DecorKind
import app.agency.core.city.FestivalKind
import app.dshmobile.R
import app.dshmobile.ui.CityUi
import app.dshmobile.ui.LocalIo
import app.dshmobile.ui.theme.Corner14
import app.dshmobile.ui.theme.Corner18
import app.dshmobile.ui.theme.Corner22
import app.dshmobile.ui.theme.KText
import app.dshmobile.ui.theme.PageFrame
import app.dshmobile.ui.theme.Pal
import app.dshmobile.ui.theme.PillButton
import app.dshmobile.ui.theme.PillShape
import app.dshmobile.ui.theme.SheetFrame
import app.dshmobile.ui.theme.Type
import app.dshmobile.ui.theme.isNightHour
import app.dshmobile.ui.theme.sticker
import app.dshmobile.ui.theme.tap
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Drawable and time-of-day label for 霧城 at local [hour] (0..23). */
fun cityScene(hour: Int): Pair<Int, Int> = when {
    hour in 6..16 -> R.drawable.city_day to R.string.city_time_day
    hour in 17..18 || hour == 5 -> R.drawable.city_dusk to R.string.city_time_dusk
    else -> R.drawable.city_night to R.string.city_time_night
}

private fun kindFill(kind: DecorKind): Color = when (kind) {
    DecorKind.FURNITURE -> Pal.Butter
    DecorKind.CURTAIN -> Pal.Lavender
    DecorKind.LAMP -> Pal.Pink
    DecorKind.PLANT -> Pal.Mint
    DecorKind.CITY -> Pal.LavenderBack
}

/**
 * 霧城 page: full city picture for the time of day, festival banner (with 小葵 full body) on festival days,
 * prosperity bar, coins, land plots, 「我的家」 owned decor stickers, and 「商店」 catalogue grid with confirm sheet.
 */
@Composable
fun CityPage(city: CityUi, clock: Clock, onBack: () -> Unit) {
    val io = LocalIo.current
    val scope = rememberCoroutineScope()
    val hour = remember(clock) { clock.now().atZone(clock.zone).hour }
    val night = isNightHour(hour)
    val shadow = if (night) Pal.NightShadow else Pal.Ink
    val inkOnPaper = if (night) Pal.NightText else Pal.Ink
    val (art, timeLabel) = cityScene(hour)

    var state by remember { mutableStateOf<CityState?>(null) }
    var pending by remember { mutableStateOf<DecorItem?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(city) {
        state = withContext(io) { city.state() }
    }

    Box(Modifier.fillMaxSize().testTag("city_page")) {
        PageFrame(stringResource(R.string.city_title), onBack, night = night) {
            // Top city picture
            Box(
                Modifier.fillMaxWidth().height(220.dp)
                    .sticker(Pal.White, Corner22, shadow = 4.dp, outline = 3.dp, shadowColor = shadow)
                    .clip(Corner22)
                    .testTag("city_hero"),
            ) {
                Image(
                    painter = painterResource(art),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.align(Alignment.TopStart).padding(10.dp)
                        .sticker(Pal.Butter, PillShape, shadow = 2.dp, outline = 1.5.dp, shadowColor = shadow)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    KText(stringResource(timeLabel), size = 12.5.sp, bold = true)
                }
            }

            val st = state
            if (st != null) {
                // Festival banner with 小葵 full body
                st.festival?.let { fest ->
                    Row(
                        Modifier.fillMaxWidth()
                            .sticker(Pal.Pink, Corner18, shadow = 3.dp, shadowColor = shadow)
                            .padding(14.dp)
                            .testTag("city_festival"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.xiaokui_full),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(84.dp).height(126.dp)
                                .sticker(Pal.White, Corner14, shadow = 2.dp, shadowColor = shadow)
                                .clip(Corner14),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            KText(stringResource(R.string.city_festival_banner), size = Type.Heading, bold = true)
                            val sub = if (fest.kind == FestivalKind.LEVEL_UP) {
                                R.string.city_festival_level
                            } else {
                                R.string.city_festival_week
                            }
                            KText(stringResource(sub), size = Type.Small, alpha = 0.85f)
                        }
                    }
                }

                // Stats card: prosperity bar, coins, plots, next plot
                Column(
                    Modifier.fillMaxWidth()
                        .sticker(Pal.White, Corner18, shadow = 3.dp, shadowColor = shadow)
                        .padding(14.dp)
                        .testTag("city_stats"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        KText(stringResource(R.string.city_prosperity_label), size = Type.Body, bold = true)
                        KText("${st.prosperity}%", size = Type.Heading, bold = true)
                    }
                    // Prosperity bar
                    val frac = (st.prosperity.coerceIn(0, 100) / 100f)
                    Box(
                        Modifier.fillMaxWidth().height(16.dp)
                            .background(Pal.Paper, PillShape)
                            .border(2.dp, Pal.Ink, PillShape)
                            .clip(PillShape),
                    ) {
                        if (frac > 0f) {
                            Box(
                                Modifier.fillMaxHeight().fillMaxWidth(frac)
                                    .background(Pal.PinkStrong, PillShape),
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            Modifier.weight(1f)
                                .sticker(Pal.Butter, Corner14, shadow = 2.dp, shadowColor = shadow)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            KText(stringResource(R.string.city_coins_label), size = 12.sp, alpha = 0.8f)
                            KText(stringResource(R.string.city_coins_value, st.coins), size = Type.Heading, bold = true)
                        }
                        Column(
                            Modifier.weight(1f)
                                .sticker(Pal.Mint, Corner14, shadow = 2.dp, shadowColor = shadow)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            KText(stringResource(R.string.city_plots, st.plots), size = Type.Heading, bold = true)
                        }
                    }
                    val nextLine = st.nextPlotAt?.let { stringResource(R.string.city_next_plot, it) }
                        ?: stringResource(R.string.city_plot_unset)
                    KText(nextLine, size = Type.Small, alpha = 0.75f)
                }

                notice?.let { msg ->
                    Box(
                        Modifier.fillMaxWidth()
                            .sticker(Pal.Lavender, Corner14, shadow = 2.dp, shadowColor = shadow)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("city_notice"),
                    ) {
                        KText(msg, size = Type.Small, bold = true)
                    }
                }

                // 「我的家」 section
                KText(stringResource(R.string.city_home_title), size = Type.Heading, bold = true, color = inkOnPaper)
                if (st.home.isEmpty()) {
                    Box(
                        Modifier.fillMaxWidth()
                            .sticker(Pal.White, Corner18, shadow = 2.dp, shadowColor = shadow)
                            .padding(14.dp),
                    ) {
                        KText(stringResource(R.string.city_home_empty), size = Type.Small, alpha = 0.7f)
                    }
                } else {
                    Column(Modifier.fillMaxWidth().testTag("city_home"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        st.home.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { item ->
                                    Column(
                                        Modifier.weight(1f)
                                            .sticker(kindFill(item.kind), Corner14, shadow = 2.dp, shadowColor = shadow)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        KText(item.kind.label, size = 12.sp, alpha = 0.75f)
                                        KText(item.name, size = Type.Body, bold = true, maxLines = 1)
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                // 「商店」 catalogue grid
                KText(stringResource(R.string.city_shop_title), size = Type.Heading, bold = true, color = inkOnPaper)
                val ownedIds = remember(st.home) { st.home.map { it.id }.toSet() }
                Column(Modifier.fillMaxWidth().testTag("city_shop"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecorCatalog.items.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { item ->
                                val owned = item.id in ownedIds
                                val cardFill = if (owned) Pal.Paper else Pal.White
                                Column(
                                    Modifier.weight(1f)
                                        .sticker(cardFill, Corner14, shadow = if (owned) 0.dp else 2.dp, shadowColor = shadow)
                                        .let { if (owned) it else it.tap({ pending = item }) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("shop_${item.id}"),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    KText(item.kind.label, size = 12.sp, alpha = if (owned) 0.5f else 0.75f)
                                    KText(item.name, size = Type.Body, bold = true, alpha = if (owned) 0.55f else 1f, maxLines = 1)
                                    val priceText = if (owned) {
                                        stringResource(R.string.city_owned)
                                    } else {
                                        stringResource(R.string.city_coins_value, item.price)
                                    }
                                    KText(priceText, size = Type.Small, bold = !owned, alpha = if (owned) 0.55f else 0.9f)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Confirm purchase sheet
        val chosen = pending
        val st = state
        if (chosen != null && st != null) {
            val boughtFmt = stringResource(R.string.city_bought_notice, chosen.name)
            SheetFrame(stringResource(R.string.city_buy_title), onClose = { pending = null }) {
                KText(
                    stringResource(R.string.city_buy_body, chosen.name, chosen.kind.label, chosen.price, st.coins),
                    size = Type.Body,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(
                        text = stringResource(R.string.city_buy_cancel),
                        onClick = { pending = null },
                        fill = Pal.White,
                        modifier = Modifier.testTag("city_buy_cancel"),
                    )
                    PillButton(
                        text = stringResource(R.string.city_buy_confirm),
                        onClick = {
                            val id = chosen.id
                            pending = null
                            scope.launch {
                                val res = withContext(io) { city.buy(id) }
                                when (res) {
                                    is BuyResult.Ok -> {
                                        state = res.state
                                        notice = boughtFmt
                                    }
                                    is BuyResult.Refused -> notice = res.reason
                                }
                            }
                        },
                        fill = Pal.PinkStrong,
                        modifier = Modifier.testTag("city_buy_confirm"),
                    )
                }
            }
        }
    }
}
