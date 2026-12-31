package edu.bistu.cs4029.ibistu.food

import org.json.JSONArray
import org.json.JSONObject

/** 食堂档口条目（标明所属食堂与楼层）。 */
data class CanteenStall(
    val id: String,
    val name: String,
    val canteen: String,
    val floor: Int,
    val note: String = ""
) {
    val locationBadge: String
        get() = "$canteen · ${floor}楼"

    val shortTag: String
        get() = when (canteen) {
            CANTEEN_ONE -> "一食${floor}F"
            CANTEEN_TWO -> "二食${floor}F"
            else -> "${canteen}${floor}F"
        }
}

const val CANTEEN_ONE = "第一食堂"
const val CANTEEN_TWO = "第二食堂"

val defaultCanteenStalls: List<CanteenStall> = listOf(
    // 第一食堂 1楼
    CanteenStall("c1-1-1", "西部马华", CANTEEN_ONE, 1, "牛肉面 / 盖饭"),
    CanteenStall("c1-1-2", "基本伙自选", CANTEEN_ONE, 1, "家常菜"),
    CanteenStall("c1-1-3", "手工面食", CANTEEN_ONE, 1, "拉面 / 刀削面"),
    CanteenStall("c1-1-4", "现包水饺", CANTEEN_ONE, 1, "水饺 / 馄饨"),
    CanteenStall("c1-1-5", "广式猪脚饭", CANTEEN_ONE, 1, "卤味饭"),
    CanteenStall("c1-1-6", "小吃粥铺", CANTEEN_ONE, 1, "包子 / 粥 / 煎饼"),

    // 第一食堂 2楼
    CanteenStall("c1-2-1", "黄焖鸡米饭", CANTEEN_ONE, 2, "经典下饭"),
    CanteenStall("c1-2-2", "麻辣香锅", CANTEEN_ONE, 2, "自选炒锅"),
    CanteenStall("c1-2-3", "麻辣烫", CANTEEN_ONE, 2, "自选汤锅"),
    CanteenStall("c1-2-4", "重庆鸡公煲", CANTEEN_ONE, 2, "煲仔 / 拌面"),
    CanteenStall("c1-2-5", "照烧鸡排饭", CANTEEN_ONE, 2, "脆皮鸡排"),
    CanteenStall("c1-2-6", "老北京卤煮", CANTEEN_ONE, 2, "重口热乎"),
    CanteenStall("c1-2-7", "滋滋烤盘饭", CANTEEN_ONE, 2, "铁板饭"),
    CanteenStall("c1-2-8", "意面披萨", CANTEEN_ONE, 2, "西式简餐"),
    CanteenStall("c1-2-9", "茶饮果茶", CANTEEN_ONE, 2, "饮品甜点"),

    // 第一食堂 3楼
    CanteenStall("c1-3-1", "轻食减脂餐", CANTEEN_ONE, 3, "鸡胸沙拉"),
    CanteenStall("c1-3-2", "小炒盖浇饭", CANTEEN_ONE, 3, "现炒盖饭"),
    CanteenStall("c1-3-3", "砂锅米线", CANTEEN_ONE, 3, "热汤米线"),
    CanteenStall("c1-3-4", "炸串小吃", CANTEEN_ONE, 3, "解馋加餐"),
    CanteenStall("c1-3-5", "铁板拌饭", CANTEEN_ONE, 3, "酱香拌饭"),

    // 第二食堂 1楼
    CanteenStall("c2-1-1", "自选称重快餐", CANTEEN_TWO, 1, "丰俭由人"),
    CanteenStall("c2-1-2", "猪脚烧腊饭", CANTEEN_TWO, 1, "港式烧腊"),
    CanteenStall("c2-1-3", "柳州螺蛳粉", CANTEEN_TWO, 1, "酸辣臭香"),
    CanteenStall("c2-1-4", "锡纸花甲粉", CANTEEN_TWO, 1, "锡纸汤粉"),
    CanteenStall("c2-1-5", "烤肉拌饭", CANTEEN_TWO, 1, "脆皮/五花"),
    CanteenStall("c2-1-6", "基本伙家常菜", CANTEEN_TWO, 1, "实惠套餐"),

    // 第二食堂 2楼（清真 / 民族餐厅）
    CanteenStall("c2-2-1", "兰州牛肉面", CANTEEN_TWO, 2, "清真"),
    CanteenStall("c2-2-2", "新疆大盘鸡拌面", CANTEEN_TWO, 2, "清真 / 份足"),
    CanteenStall("c2-2-3", "牛肉盖饭烩面", CANTEEN_TWO, 2, "清真"),
    CanteenStall("c2-2-4", "泡馍肉夹馍", CANTEEN_TWO, 2, "清真 / 西北"),
    CanteenStall("c2-2-5", "清真麻辣烫", CANTEEN_TWO, 2, "清真"),
    CanteenStall("c2-2-6", "清真基本伙", CANTEEN_TWO, 2, "清真"),

    // 第二食堂 3楼
    CanteenStall("c2-3-1", "烤鱼酸菜鱼", CANTEEN_TWO, 3, "下饭硬菜"),
    CanteenStall("c2-3-2", "石锅拌饭", CANTEEN_TWO, 3, "韩式石锅"),
    CanteenStall("c2-3-3", "木桶饭锅包肉", CANTEEN_TWO, 3, "东北口味"),
    CanteenStall("c2-3-4", "瓦罐煨汤", CANTEEN_TWO, 3, "清淡暖胃"),

    // 第二食堂 4楼（55号餐厅）
    CanteenStall("c2-4-1", "55号小碗菜", CANTEEN_TWO, 4, "55号餐厅"),
    CanteenStall("c2-4-2", "铁板牛排简餐", CANTEEN_TWO, 4, "55号餐厅")
)

fun filterCanteenStalls(
    stalls: List<CanteenStall>,
    canteen: String? = null,
    floor: Int? = null
): List<CanteenStall> = stalls.filter { stall ->
    (canteen == null || stall.canteen == canteen) &&
        (floor == null || stall.floor == floor)
}

fun serializeCanteenStalls(stalls: List<CanteenStall>): String {
    val array = JSONArray()
    stalls.forEach { stall ->
        array.put(
            JSONObject()
                .put("id", stall.id)
                .put("name", stall.name)
                .put("canteen", stall.canteen)
                .put("floor", stall.floor)
                .put("note", stall.note)
        )
    }
    return array.toString()
}

fun loadCanteenStalls(raw: String?): List<CanteenStall> {
    if (raw.isNullOrBlank()) return defaultCanteenStalls
    return runCatching {
        val array = JSONArray(raw)
        val parsed = List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            CanteenStall(
                id = obj.optString("id", "custom-$i"),
                name = obj.optString("name", "").trim(),
                canteen = obj.optString("canteen", CANTEEN_ONE).trim().ifBlank { CANTEEN_ONE },
                floor = obj.optInt("floor", 1).coerceIn(1, 4),
                note = obj.optString("note", "").trim()
            )
        }.filter { it.name.isNotBlank() }
        parsed.takeIf { it.size >= 2 } ?: defaultCanteenStalls
    }.getOrDefault(defaultCanteenStalls)
}
