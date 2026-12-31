package edu.bistu.cs4029.ibistu.grades

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.bistu.cs4029.ibistu.common.state.AppState
import kotlinx.coroutines.launch
import java.util.Locale

/** 成绩单页面：支持切换学期、按学期内存缓存、展示真实成绩与加权绩点。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradePage(
    state: AppState,
    onOpenLogin: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var selectedTermCode by remember(state.termCode) { mutableStateOf(state.termCode) }
    var loading by remember { mutableStateOf(false) }

    val activeResult = state.gradesByTerm[selectedTermCode]

    suspend fun loadGrades(termCode: String, force: Boolean) {
        if (!state.isLoggedIn || termCode.isBlank()) return
        if (!force && state.gradesByTerm.containsKey(termCode)) return
        loading = true
        val res = fetchGrades(state.login, termCode)
        state.gradesByTerm = state.gradesByTerm + (termCode to res)
        loading = false
    }

    LaunchedEffect(state.isLoggedIn, selectedTermCode) {
        if (state.isLoggedIn) {
            if (state.termOptions.isEmpty()) state.loadTermList()
            if (selectedTermCode.isBlank() && state.termCode.isNotBlank()) {
                selectedTermCode = state.termCode
            }
            if (selectedTermCode.isNotBlank() && !state.gradesByTerm.containsKey(selectedTermCode)) {
                loadGrades(selectedTermCode, force = false)
            }
        }
    }

    if (!state.isLoggedIn) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("请先登录教务账号", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "登录后可查看各学期成绩与加权绩点",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onOpenLogin) { Text("去登录") }
            }
        }
        return
    }

    val selectedTermName = remember(state.termOptions, selectedTermCode, state.termName) {
        state.termOptions.firstOrNull { it.termCode == selectedTermCode }?.termName
            ?: if (selectedTermCode == state.termCode) state.termName.ifBlank { selectedTermCode } else selectedTermCode
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 顶部标题与学期切换栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("成绩单", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(12.dp))
            if (state.termOptions.isNotEmpty()) {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = selectedTermName,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        state.termOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.termName) },
                                onClick = {
                                    expanded = false
                                    selectedTermCode = option.termCode
                                }
                            )
                        }
                    }
                }
            } else {
                Text(
                    selectedTermName.ifBlank { "—" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                enabled = !loading && selectedTermCode.isNotBlank(),
                onClick = { scope.launch { loadGrades(selectedTermCode, force = true) } }
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新成绩")
                }
            }
        }

        when {
            loading && activeResult == null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("正在获取成绩...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            activeResult?.status == GradeLoadStatus.ERROR -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("⚠️", style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(8.dp))
                        Text("获取失败", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            activeResult.error ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { scope.launch { loadGrades(selectedTermCode, force = true) } }) {
                            Text("重试")
                        }
                    }
                }
            }

            activeResult == null || activeResult.items.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📭", style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "本学期暂无成绩",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            enabled = !loading && selectedTermCode.isNotBlank(),
                            onClick = { scope.launch { loadGrades(selectedTermCode, force = true) } }
                        ) {
                            Text("刷新")
                        }
                    }
                }
            }

            else -> {
                val gradeItems = activeResult.items
                val (gpa, weightedAvg) = remember(gradeItems) { computeGpa(gradeItems) }
                val totalCredits = remember(gradeItems) {
                    gradeItems.filter { it.isPassed && it.credit > 0.0 }.sumOf { it.credit }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                SummaryMetric("加权绩点", String.format(Locale.US, "%.2f", gpa))
                                SummaryMetric("加权平均分", String.format(Locale.US, "%.1f", weightedAvg))
                                SummaryMetric("已获学分", formatGradeCredit(totalCredits))
                            }
                        }
                    }
                    item {
                        GpaWhatIfSandboxCard(
                            currentGpa = gpa,
                            currentCredits = totalCredits
                        )
                    }
                    item {
                        Text(
                            "共 ${gradeItems.size} 门课程",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    itemsIndexed(gradeItems, key = { idx, it -> "${it.semester}-${it.courseCode}-${it.courseName}-$idx" }) { _, gradeItem ->
                        GradeCard(gradeItem)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
        )
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
private fun GradeCard(item: GradeItem) {
    val accent = if (item.isPassed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val badgeText = item.grade.takeIf { it.isNotBlank() }
        ?: if (item.score >= 0.0) String.format(Locale.US, "%.0f", item.score) else "—"
    val badgeFontSize = when {
        badgeText.length >= 4 -> 12.sp
        badgeText.length == 3 -> 15.sp
        else -> 18.sp
    }
    val gpText = effectiveGradePoint(item)?.let {
        String.format(Locale.US, "%.1f", it)
    } ?: "—"

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    badgeText,
                    fontSize = badgeFontSize,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.courseName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${item.courseCode.ifBlank { "—" }} · 学分 ${formatGradeCredit(item.credit)} · ${item.type.ifBlank { "—" }} · ${item.semesterGrade}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                modifier = Modifier.width(42.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    gpText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.isPassed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Text(
                    "绩点",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatGradeCredit(credit: Double): String =
    if (credit % 1.0 == 0.0) credit.toInt().toString() else String.format(Locale.US, "%.1f", credit)

/** 蒸馏自口碑校园助手的 GPA What-If 预测沙盘（北信科 5.0 线性制）。 */
@Composable
private fun GpaWhatIfSandboxCard(
    currentGpa: Double,
    currentCredits: Double
) {
    var expanded by remember { mutableStateOf(false) }
    var targetGpaText by remember { mutableStateOf("4.0") }
    var remainingCreditsText by remember { mutableStateOf("12") }
    var newCourseCreditText by remember { mutableStateOf("3") }
    var newCourseScoreText by remember { mutableStateOf("90") }

    val targetGpa = targetGpaText.toDoubleOrNull()
    val remCredits = remainingCreditsText.toDoubleOrNull()
    val newCredit = newCourseCreditText.toDoubleOrNull()
    val newScore = newCourseScoreText.toDoubleOrNull()

    val requiredAvgText = remember(currentGpa, currentCredits, targetGpa, remCredits) {
        if (targetGpa == null || remCredits == null || remCredits <= 0.0) {
            "请输入有效的目标绩点与待考学分"
        } else {
            val needJd = (targetGpa * (currentCredits + remCredits) - currentGpa * currentCredits) / remCredits
            val needScore = needJd * 10.0 + 50.0
            when {
                needJd <= 0.0 -> "已达标！保持正常发挥即可达到目标绩点"
                needScore > 100.0 -> "需均分约 ${String.format(Locale.US, "%.1f", needScore)}（超出满分，建议适当拉长周期或加选高把握课）"
                needScore < 60.0 -> "剩余课程均分只需及格（60 分以上）即可达标"
                else -> "剩余 ${formatGradeCredit(remCredits)} 学分平均约需考 ${String.format(Locale.US, "%.1f", needScore)} 分（对应绩点 ${String.format(Locale.US, "%.2f", needJd)}）"
            }
        }
    }

    val simulatedGpaText = remember(currentGpa, currentCredits, newCredit, newScore) {
        if (newCredit == null || newCredit <= 0.0 || newScore == null) {
            "请输入学分与预估分数"
        } else {
            val addedJd = scoreToGradePoint(newScore)
            val newGpa = (currentGpa * currentCredits + addedJd * newCredit) / (currentCredits + newCredit)
            val diff = newGpa - currentGpa
            val sign = if (diff >= 0) "+" else ""
            "新增后总绩点：${String.format(Locale.US, "%.2f", newGpa)}（$sign${String.format(Locale.US, "%.2f", diff)}）"
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "GPA 预测沙盘（What-If）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        "反推目标均分 · 模拟单门课对总绩点的影响",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                    )
                }
                Text(if (expanded) "▾" else "▸", color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetGpaText,
                            onValueChange = { targetGpaText = it },
                            label = { Text("目标绩点(0-5)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = remainingCreditsText,
                            onValueChange = { remainingCreditsText = it },
                            label = { Text("待考学分") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        requiredAvgText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCourseCreditText,
                            onValueChange = { newCourseCreditText = it },
                            label = { Text("试算课学分") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newCourseScoreText,
                            onValueChange = { newCourseScoreText = it },
                            label = { Text("预估分数") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        simulatedGpaText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}
