package edu.bistu.cs4029.ibistu.food

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val defaultFoodOptions = listOf(
    "麻辣香锅", "兰州拉面", "黄焖鸡", "饺子",
    "烤肉拌饭", "盖浇饭", "汉堡炸鸡", "食堂盲盒"
)

private const val MODE_CUSTOM = "custom"
private const val MODE_CANTEEN = "canteen"
private const val MAX_WHEEL_SLICES = 10

@Composable
fun EatWhatPage(
    modifier: Modifier = Modifier,
    isThursday: Boolean = LocalDate.now().dayOfWeek == DayOfWeek.THURSDAY,
    showThursdayReminder: Boolean = true,
    initialOptions: List<String>? = null,
    persistChanges: Boolean = true,
    pickIndex: (Int) -> Int = { Random.nextInt(it) },
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("eat_what_preferences", 0)
    }

    var mode by rememberSaveable {
        mutableStateOf(
            if (initialOptions != null) MODE_CUSTOM
            else preferences.getString("eat_mode", MODE_CUSTOM) ?: MODE_CUSTOM
        )
    }

    // 自定义候选模式数据
    val options = remember {
        mutableStateListOf<String>().apply {
            addAll(initialOptions ?: loadFoodOptions(preferences.getString("food_options", null)))
        }
    }
    var newOption by rememberSaveable { mutableStateOf("") }

    // 全校两食堂模式数据
    val canteenStalls = remember {
        mutableStateListOf<CanteenStall>().apply {
            addAll(loadCanteenStalls(preferences.getString("canteen_stalls", null)))
        }
    }
    var selectedCanteen by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFloor by rememberSaveable { mutableStateOf<Int?>(null) }
    var newStallName by rememberSaveable { mutableStateOf("") }
    var newStallNote by rememberSaveable { mutableStateOf("") }
    var newStallCanteen by rememberSaveable { mutableStateOf(CANTEEN_ONE) }
    var newStallFloor by rememberSaveable { mutableIntStateOf(1) }

    val availableFloors = remember(selectedCanteen) {
        if (selectedCanteen == CANTEEN_ONE) listOf(1, 2, 3) else listOf(1, 2, 3, 4)
    }
    val filteredStalls = remember(canteenStalls.toList(), selectedCanteen, selectedFloor) {
        filterCanteenStalls(canteenStalls, selectedCanteen, selectedFloor)
    }

    // 轮盘状态
    var hasSpun by rememberSaveable { mutableStateOf(false) }
    var rotationTarget by remember { mutableFloatStateOf(0f) }
    var chosenStall by remember { mutableStateOf<CanteenStall?>(null) }
    var canteenWheelStalls by remember { mutableStateOf<List<CanteenStall>>(emptyList()) }

    val wheelRotation by animateFloatAsState(
        targetValue = rotationTarget,
        animationSpec = tween(durationMillis = 1600),
        label = "food-wheel"
    )

    val activeWheelStalls = remember(mode, filteredStalls, canteenWheelStalls) {
        if (mode != MODE_CANTEEN) emptyList()
        else if (canteenWheelStalls.isNotEmpty() && canteenWheelStalls.all { it in filteredStalls }) {
            canteenWheelStalls
        } else {
            buildWheelSliceStalls(filteredStalls, null)
        }
    }

    val wheelLabels = remember(mode, options.toList(), activeWheelStalls) {
        if (mode == MODE_CANTEEN) activeWheelStalls.map { it.name } else options.toList()
    }

    val displayFood by remember {
        derivedStateOf {
            if (!hasSpun) {
                "点一下，让命运替你决定"
            } else if (wheelLabels.isEmpty()) {
                "候选已更新，再转一次吧"
            } else {
                val sweep = 360f / wheelLabels.size
                val norm = ((-wheelRotation % 360f) + 360f) % 360f
                val index = (norm / sweep).toInt().coerceIn(0, wheelLabels.size - 1)
                wheelLabels[index]
            }
        }
    }

    fun switchMode(newMode: String) {
        if (mode == newMode) return
        mode = newMode
        hasSpun = false
        chosenStall = null
        canteenWheelStalls = emptyList()
        if (persistChanges) {
            preferences.edit().putString("eat_mode", newMode).apply()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (onBack != null) {
            Box(modifier = Modifier.fillMaxWidth()) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text(
                    "今天吃啥？",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        } else {
            Text("今天吃啥？", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        Text(
            "别纠结了，把午饭交给幸运轮盘",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            FilterChip(
                selected = mode == MODE_CUSTOM,
                onClick = { switchMode(MODE_CUSTOM) },
                label = { Text("自定义候选") }
            )
            FilterChip(
                selected = mode == MODE_CANTEEN,
                onClick = { switchMode(MODE_CANTEEN) },
                label = { Text("全校两食堂") }
            )
        }

        if (isThursday && showThursdayReminder) {
            Spacer(Modifier.height(14.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("🍗 今天是疯狂星期四", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("给自己一个合理吃炸鸡的理由——当然，理性消费也很酷。")
                }
            }
        }

        if (mode == MODE_CANTEEN) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCanteen == null,
                    onClick = {
                        selectedCanteen = null
                        hasSpun = false
                        chosenStall = null
                        canteenWheelStalls = emptyList()
                    },
                    label = { Text("全部食堂") }
                )
                listOf(CANTEEN_ONE, CANTEEN_TWO).forEach { c ->
                    FilterChip(
                        selected = selectedCanteen == c,
                        onClick = {
                            selectedCanteen = c
                            if (c == CANTEEN_ONE && selectedFloor == 4) selectedFloor = null
                            hasSpun = false
                            chosenStall = null
                            canteenWheelStalls = emptyList()
                        },
                        label = { Text(c) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFloor == null,
                    onClick = {
                        selectedFloor = null
                        hasSpun = false
                        chosenStall = null
                        canteenWheelStalls = emptyList()
                    },
                    label = { Text("全部楼层") }
                )
                availableFloors.forEach { floor ->
                    FilterChip(
                        selected = selectedFloor == floor,
                        onClick = {
                            selectedFloor = floor
                            hasSpun = false
                            chosenStall = null
                            canteenWheelStalls = emptyList()
                        },
                        label = { Text("${floor}楼") }
                    )
                }
            }
            Text(
                "当前筛选 ${filteredStalls.size} 个档口（轮盘展示最多 $MAX_WHEEL_SLICES 项，但抽签覆盖全部筛选结果）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }

        Spacer(Modifier.height(20.dp))
        if (wheelLabels.size >= 2) {
            FoodWheel(
                options = wheelLabels,
                rotation = wheelRotation,
                result = displayFood,
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .aspectRatio(1f)
            )
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Text(
                    "当前筛选档口少于 2 个，请切换筛选条件或新增档口",
                    modifier = Modifier.padding(20.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val wheelSettled = kotlin.math.abs(wheelRotation - rotationTarget) < 1f
        if (mode == MODE_CANTEEN && hasSpun && wheelSettled && chosenStall != null) {
            val stall = chosenStall!!
            Spacer(Modifier.height(14.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        stall.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "📍 ${stall.locationBadge}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (stall.note.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stall.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                if (mode == MODE_CANTEEN) {
                    if (filteredStalls.size < 2) return@Button
                    val pickedGlobalIndex = pickIndex(filteredStalls.size).coerceIn(0, filteredStalls.lastIndex)
                    val picked = filteredStalls[pickedGlobalIndex]
                    val slices = buildWheelSliceStalls(filteredStalls, picked)
                    val sliceIndex = slices.indexOf(picked).coerceAtLeast(0)
                    canteenWheelStalls = slices
                    chosenStall = picked
                    hasSpun = true
                    val sweep = 360f / slices.size
                    val targetModulo = normalizeDegrees(-sliceIndex * sweep - sweep / 2f)
                    val currentModulo = normalizeDegrees(rotationTarget)
                    rotationTarget += 1440f + normalizeDegrees(targetModulo - currentModulo)
                } else {
                    val selectedIndex = pickIndex(options.size)
                    hasSpun = true
                    val sweep = 360f / options.size
                    val targetModulo = normalizeDegrees(-selectedIndex * sweep - sweep / 2f)
                    val currentModulo = normalizeDegrees(rotationTarget)
                    rotationTarget += 1440f + normalizeDegrees(targetModulo - currentModulo)
                }
            },
            enabled = if (mode == MODE_CANTEEN) filteredStalls.size >= 2 else options.size >= 2,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (hasSpun) "不服，再转一次" else "开始转盘")
        }

        Spacer(Modifier.height(20.dp))
        if (mode == MODE_CUSTOM) {
            CustomFoodSection(
                options = options,
                newOption = newOption,
                onNewOptionChange = { newOption = it.take(12) },
                onAdd = {
                    val option = newOption.trim()
                    if (option.isEmpty() || option in options || options.size >= MAX_OPTIONS) return@CustomFoodSection
                    options.add(option)
                    newOption = ""
                    if (persistChanges) saveFoodOptions(preferences, options)
                },
                onRemove = { food ->
                    if (options.size > MIN_OPTIONS) {
                        val wasDisplayed = displayFood
                        options.remove(food)
                        if (wasDisplayed == food) hasSpun = false
                        if (persistChanges) saveFoodOptions(preferences, options)
                    }
                }
            )
        } else {
            CanteenCatalogSection(
                filteredStalls = filteredStalls,
                totalCount = canteenStalls.size,
                newStallName = newStallName,
                onNameChange = { newStallName = it.take(16) },
                newStallNote = newStallNote,
                onNoteChange = { newStallNote = it.take(20) },
                newStallCanteen = newStallCanteen,
                onCanteenChange = {
                    newStallCanteen = it
                    if (it == CANTEEN_ONE && newStallFloor == 4) newStallFloor = 3
                },
                newStallFloor = newStallFloor,
                onFloorChange = { newStallFloor = it },
                onAddStall = {
                    val name = newStallName.trim()
                    if (name.isBlank()) return@CanteenCatalogSection
                    val exists = canteenStalls.any {
                        it.canteen == newStallCanteen &&
                            it.floor == newStallFloor &&
                            it.name.equals(name, ignoreCase = true)
                    }
                    if (exists) return@CanteenCatalogSection
                    val added = CanteenStall(
                        id = "user-${UUID.randomUUID()}",
                        name = name,
                        canteen = newStallCanteen,
                        floor = newStallFloor,
                        note = newStallNote.trim()
                    )
                    canteenStalls.add(added)
                    newStallName = ""
                    newStallNote = ""
                    canteenWheelStalls = emptyList()
                    if (persistChanges) saveCanteenStalls(preferences, canteenStalls)
                },
                onDeleteStall = { stall ->
                    if (canteenStalls.size > MIN_OPTIONS) {
                        canteenStalls.remove(stall)
                        if (chosenStall?.id == stall.id) {
                            chosenStall = null
                            hasSpun = false
                        }
                        canteenWheelStalls = emptyList()
                        if (persistChanges) saveCanteenStalls(preferences, canteenStalls)
                    }
                },
                onRestoreDefaults = {
                    canteenStalls.clear()
                    canteenStalls.addAll(defaultCanteenStalls)
                    chosenStall = null
                    hasSpun = false
                    canteenWheelStalls = emptyList()
                    if (persistChanges) saveCanteenStalls(preferences, canteenStalls)
                }
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "小提示：轮盘只负责消灭选择困难，过敏和饮食禁忌还是要听自己的。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CustomFoodSection(
    options: List<String>,
    newOption: String,
    onNewOptionChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit
) {
    Text("今日候选", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = newOption,
            onValueChange = onNewOptionChange,
            label = { Text("添加想吃的") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = onAdd,
            enabled = newOption.trim().isNotEmpty() &&
                newOption.trim() !in options && options.size < MAX_OPTIONS
        ) {
            Text("添加")
        }
    }
    Text(
        "可保留 2–$MAX_OPTIONS 个候选，修改后会自动保存",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(10.dp))
    options.chunked(2).forEach { rowItems ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rowItems.forEach { food ->
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(food, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        IconButton(
                            onClick = { onRemove(food) },
                            enabled = options.size > MIN_OPTIONS
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "删除 $food")
                        }
                    }
                }
            }
            if (rowItems.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun CanteenCatalogSection(
    filteredStalls: List<CanteenStall>,
    totalCount: Int,
    newStallName: String,
    onNameChange: (String) -> Unit,
    newStallNote: String,
    onNoteChange: (String) -> Unit,
    newStallCanteen: String,
    onCanteenChange: (String) -> Unit,
    newStallFloor: Int,
    onFloorChange: (Int) -> Unit,
    onAddStall: () -> Unit,
    onDeleteStall: (CanteenStall) -> Unit,
    onRestoreDefaults: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("食堂档口库（$totalCount）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        TextButton(onClick = onRestoreDefaults) {
            Text("恢复默认食堂列表")
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("新增档口", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newStallName,
                    onValueChange = onNameChange,
                    label = { Text("档口名") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = newStallNote,
                    onValueChange = onNoteChange,
                    label = { Text("备注(可选)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(CANTEEN_ONE, CANTEEN_TWO).forEach { c ->
                    FilterChip(
                        selected = newStallCanteen == c,
                        onClick = { onCanteenChange(c) },
                        label = { Text(c) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val floors = if (newStallCanteen == CANTEEN_ONE) listOf(1, 2, 3) else listOf(1, 2, 3, 4)
                    floors.forEach { f ->
                        FilterChip(
                            selected = newStallFloor == f,
                            onClick = { onFloorChange(f) },
                            label = { Text("${f}楼") }
                        )
                    }
                }
                Button(
                    onClick = onAddStall,
                    enabled = newStallName.isNotBlank()
                ) {
                    Text("添加")
                }
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    val grouped = remember(filteredStalls) {
        filteredStalls
            .sortedWith(compareBy({ it.canteen }, { it.floor }, { it.name }))
            .groupBy { it.locationBadge }
    }
    grouped.forEach { (location, stalls) ->
        Text(
            location,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp)
        )
        stalls.forEach { stall ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            stall.shortTag,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    ) {
                        Text(
                            stall.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (stall.note.isNotBlank()) {
                            Text(
                                stall.note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = { onDeleteStall(stall) },
                        enabled = totalCount > MIN_OPTIONS
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "删除 ${stall.name}")
                    }
                }
            }
        }
    }
}

private fun buildWheelSliceStalls(
    filtered: List<CanteenStall>,
    requiredStall: CanteenStall?
): List<CanteenStall> {
    if (filtered.size <= MAX_WHEEL_SLICES) return filtered
    val others = filtered.filter { it != requiredStall }.shuffled()
    val picked = if (requiredStall != null) {
        (listOf(requiredStall) + others.take(MAX_WHEEL_SLICES - 1))
    } else {
        others.take(MAX_WHEEL_SLICES)
    }
    return picked.sortedBy { filtered.indexOf(it) }
}

@Composable
private fun FoodWheel(
    options: List<String>,
    rotation: Float,
    result: String,
    modifier: Modifier = Modifier
) {
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer,
        MaterialTheme.colorScheme.inversePrimary,
        MaterialTheme.colorScheme.surfaceVariant
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sweep = 360f / options.size
            options.forEachIndexed { index, _ ->
                val color = colors[index % colors.size]
                drawArc(
                    color = color,
                    startAngle = index * sweep - 90f + rotation,
                    sweepAngle = sweep,
                    useCenter = true
                )
            }
            drawCircle(
                color = colors.first(),
                radius = size.minDimension * 0.23f,
                center = center
            )
            val labelPaint = android.graphics.Paint().apply {
                color = Color.White.toArgb()
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = size.minDimension * if (options.size > 8) 0.035f else 0.045f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                isAntiAlias = true
                setShadowLayer(4f, 0f, 1f, android.graphics.Color.BLACK)
            }
            drawIntoCanvas { canvas ->
                options.forEachIndexed { index, option ->
                    val angle = Math.toRadians(
                        (index * sweep + sweep / 2f - 90f + rotation).toDouble()
                    )
                    val radius = size.minDimension * 0.36f
                    canvas.nativeCanvas.drawText(
                        option.take(6),
                        center.x + cos(angle).toFloat() * radius,
                        center.y + sin(angle).toFloat() * radius + labelPaint.textSize / 3f,
                        labelPaint
                    )
                }
            }
        }
        Text(
            result,
            modifier = Modifier.padding(46.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
            lineHeight = 22.sp
        )
        Text(
            "▼",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp),
            color = MaterialTheme.colorScheme.error,
            fontSize = 28.sp
        )
    }
}

private fun loadFoodOptions(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return defaultFoodOptions
    return runCatching {
        val array = JSONArray(raw)
        List(array.length()) { index -> array.getString(index) }
            .filter { it.isNotBlank() }
            .take(MAX_OPTIONS)
            .takeIf { it.size >= MIN_OPTIONS }
            ?: defaultFoodOptions
    }.getOrDefault(defaultFoodOptions)
}

private fun saveFoodOptions(
    preferences: android.content.SharedPreferences,
    options: List<String>
) {
    preferences.edit().putString("food_options", JSONArray(options).toString()).apply()
}

private fun saveCanteenStalls(
    preferences: android.content.SharedPreferences,
    stalls: List<CanteenStall>
) {
    preferences.edit().putString("canteen_stalls", serializeCanteenStalls(stalls)).apply()
}

private const val MIN_OPTIONS = 2
private const val MAX_OPTIONS = 12

private fun normalizeDegrees(value: Float): Float = ((value % 360f) + 360f) % 360f
