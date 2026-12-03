package app.agency.core.city

/** Categories of decor items in 霧城. */
enum class DecorKind(val label: String) {
    FURNITURE("家具"),
    CURTAIN("窗簾"),
    LAMP("燈"),
    PLANT("植物"),
    CITY("城市"),
}

/** One item he can buy with 霧城 tax coins and place in his home or city. */
data class DecorItem(
    val id: String,
    val name: String,
    val price: Int,
    val kind: DecorKind,
)

/** Fixed catalogue of 20 霧城 decor items (four per category, Traditional Chinese names). */
object DecorCatalog {
    val items: List<DecorItem> = listOf(
        // 家具
        DecorItem("wood_desk", "原木書桌", 10, DecorKind.FURNITURE),
        DecorItem("bookshelf", "矮木書架", 15, DecorKind.FURNITURE),
        DecorItem("soft_sofa", "奶油沙發", 18, DecorKind.FURNITURE),
        DecorItem("practice_mirror", "全身練舞鏡", 25, DecorKind.FURNITURE),
        // 窗簾
        DecorItem("linen_curtain", "亞麻白紗簾", 8, DecorKind.CURTAIN),
        DecorItem("lavender_curtain", "薰衣草窗簾", 12, DecorKind.CURTAIN),
        DecorItem("lace_curtain", "蕾絲薄窗簾", 14, DecorKind.CURTAIN),
        DecorItem("star_curtain", "星夜遮光簾", 16, DecorKind.CURTAIN),
        // 燈
        DecorItem("warm_desk_lamp", "暖黃小桌燈", 6, DecorKind.LAMP),
        DecorItem("fairy_lights", "串燈星星", 10, DecorKind.LAMP),
        DecorItem("moon_lamp", "月亮夜燈", 12, DecorKind.LAMP),
        DecorItem("floor_lamp", "紙罩落地燈", 20, DecorKind.LAMP),
        // 植物
        DecorItem("succulent", "小多肉盆栽", 5, DecorKind.PLANT),
        DecorItem("monstera", "龜背芋", 12, DecorKind.PLANT),
        DecorItem("sunflower_vase", "向日葵花瓶", 14, DecorKind.PLANT),
        DecorItem("olive_tree", "窗邊橄欖樹", 22, DecorKind.PLANT),
        // 城市
        DecorItem("street_lamp", "街角暖光路燈", 25, DecorKind.CITY),
        DecorItem("flower_stall", "巷口小花攤", 35, DecorKind.CITY),
        DecorItem("clock_tower", "霧城小鐘樓", 50, DecorKind.CITY),
        DecorItem("rooftop_stage", "天台小舞台", 60, DecorKind.CITY),
    )

    private val byId: Map<String, DecorItem> = items.associateBy { it.id }

    fun find(id: String): DecorItem? = byId[id]
}
