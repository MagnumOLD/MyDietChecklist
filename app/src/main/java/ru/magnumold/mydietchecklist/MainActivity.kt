package ru.magnumold.mydietchecklist

import android.os.Bundle
import android.os.Build
import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlinx.coroutines.launch
import java.util.Locale

private val InterFamily = FontFamily(
    Font(R.font.inter_variable, weight = FontWeight.Normal),
    Font(R.font.inter_variable, weight = FontWeight.Medium),
    Font(R.font.inter_variable, weight = FontWeight.SemiBold),
    Font(R.font.inter_variable, weight = FontWeight.Bold)
)

private val InterTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = InterFamily),
        displayMedium = base.displayMedium.copy(fontFamily = InterFamily),
        displaySmall = base.displaySmall.copy(fontFamily = InterFamily),
        headlineLarge = base.headlineLarge.copy(fontFamily = InterFamily),
        headlineMedium = base.headlineMedium.copy(fontFamily = InterFamily),
        headlineSmall = base.headlineSmall.copy(fontFamily = InterFamily),
        titleLarge = base.titleLarge.copy(fontFamily = InterFamily),
        titleMedium = base.titleMedium.copy(fontFamily = InterFamily),
        titleSmall = base.titleSmall.copy(fontFamily = InterFamily),
        bodyLarge = base.bodyLarge.copy(fontFamily = InterFamily),
        bodyMedium = base.bodyMedium.copy(fontFamily = InterFamily),
        bodySmall = base.bodySmall.copy(fontFamily = InterFamily),
        labelLarge = base.labelLarge.copy(fontFamily = InterFamily),
        labelMedium = base.labelMedium.copy(fontFamily = InterFamily),
        labelSmall = base.labelSmall.copy(fontFamily = InterFamily)
    )
}

private data class FoodGroup(val id: Long, val name: String, val collapsed: Boolean = false)
private data class Food(val id: Long, val name: String, val groupId: Long? = null, val status: Int = -1)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { DietApp() }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun DietApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("diet_data", 0) }
    var groups by remember { mutableStateOf(loadGroups(prefs)) }
    var foods by remember { mutableStateOf(loadFoods(prefs)) }
    var readingMode by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<Long?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var sortingMode by remember { mutableStateOf(false) }
    var showGroups by remember { mutableStateOf(prefs.getBoolean("show_groups", true)) }
    var darkChoice by remember { mutableStateOf(prefs.getString("theme", "system") ?: "system") }
    var lastAddedGroup by remember { mutableStateOf<Long?>(null) }
    var groupDeleteTarget by remember { mutableStateOf<Long?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    val quickAddFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current


    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (darkChoice) { "dark" -> true; "light" -> false; else -> systemDark }
    val bg = if (dark) Color(0xFF000000) else Color(0xFFFFFFFF)
    val statusBarBg = bg
    val textColor = if (dark) Color(0xFFE5E5E5) else Color(0xFF000000)
    val muted = Color(0xFF8E8E93)
    val dividerColor = if (dark) Color(0xFF303238) else Color(0xFFE2E3E6)
    val foodCenters = remember { mutableStateMapOf<Long, Float>() }
    val groupCenters = remember { mutableStateMapOf<Long, Float>() }
    val listState = rememberLazyListState()
    var listViewport by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    fun save() {
        prefs.edit()
            .putString("groups", JSONArray().apply {
                groups.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("collapsed", it.collapsed)) }
            }.toString())
            .putString("foods", JSONArray().apply {
                foods.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("group", it.groupId ?: -1).put("status", it.status)) }
            }.toString())
            .apply()
    }
    fun updateGroups(value: List<FoodGroup>) { groups = value; save() }
    fun updateFoods(value: List<Food>) { foods = value; save() }
    fun addQuickFoods(names: List<String>) {
        val cleanNames = names.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanNames.isEmpty()) return
        var nextId = maxOf(System.currentTimeMillis(), (foods.maxOfOrNull { it.id } ?: 0L) + 1L)
        val additions = cleanNames.map { name -> Food(nextId++, name, selectedGroup) }
        updateFoods(foods + additions)
        lastAddedGroup = selectedGroup
    }

    fun finishQuickAdd() {
        val names = nameInput.lines().map { it.trim() }.filter { it.isNotEmpty() }
        addQuickFoods(names)
        nameInput = ""
        dialog = ""
    }
    fun deleteFood(foodId: Long) {
        val index = foods.indexOfFirst { it.id == foodId }
        if (index < 0) return
        val removed = foods[index]
        updateFoods(foods.filterNot { it.id == foodId })
        uiScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Продукт удалён",
                actionLabel = "Отменить",
                withDismissAction = true
            )
            if (result == SnackbarResult.ActionPerformed && foods.none { it.id == removed.id }) {
                val restored = foods.toMutableList()
                restored.add(index.coerceIn(0, restored.size), removed)
                updateFoods(restored)
            }
        }
    }
    fun moveFood(movingId: Long, targetId: Long, insertAfter: Boolean) {
        val moving = foods.firstOrNull { it.id == movingId } ?: return
        val target = foods.firstOrNull { it.id == targetId } ?: return
        if (movingId == targetId || moving.groupId != target.groupId) return
        val updated = moving
        val reordered = foods.filterNot { it.id == movingId }.toMutableList()
        val targetIndex = reordered.indexOfFirst { it.id == targetId }
        if (targetIndex < 0) return
        reordered.add((targetIndex + if (insertAfter) 1 else 0).coerceIn(0, reordered.size), updated)
        updateFoods(reordered)
    }

    SideEffect {
        val activity = context as? Activity
        activity?.window?.let { window ->
            window.statusBarColor = if (Build.VERSION.SDK_INT >= 35) android.graphics.Color.TRANSPARENT else
                android.graphics.Color.rgb(
                    (statusBarBg.red * 255).toInt(),
                    (statusBarBg.green * 255).toInt(),
                    (statusBarBg.blue * 255).toInt()
                )
            WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !dark
        }
    }

    MaterialTheme(
        colorScheme = if (dark)
            darkColorScheme(background = bg, surface = Color(0xFF1B1D22), onSurface = textColor, onBackground = textColor, primary = Color(0xFF9ABCFB))
        else lightColorScheme(background = bg, surface = Color.White, onSurface = textColor, onBackground = textColor, primary = Color(0xFF315FA8)),
        typography = InterTypography
    ) {
        Surface(Modifier.fillMaxSize(), color = bg) {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
                if (searchOpen) {
                    OutlinedTextField(value = query, onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 48.dp, bottom = 10.dp),
                        placeholder = { Text("Поиск продуктов") }, singleLine = true)
                }

                val filtered = foods.filter { it.name.contains(query.trim(), true) }
                val foodGroupIds = remember(foods) { foods.associate { it.id to it.groupId } }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().onGloballyPositioned {
                        val bounds = it.boundsInRoot()
                        listViewport = bounds.top to bounds.bottom
                    },
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    if (showGroups) {
                        groups.forEach { group ->
                            val groupFoods = filtered.filter { it.groupId == group.id }
                            if (query.isBlank() || groupFoods.isNotEmpty()) {
                                item(key = "group-${group.id}") {
                                    DisposableEffect(group.id) {
                                        onDispose { groupCenters.remove(group.id) }
                                    }
                                    Row(
                                        Modifier.fillMaxWidth().clickable {
                                            updateGroups(groups.map { if (it.id == group.id) it.copy(collapsed = !it.collapsed) else it })
                                        }.padding(top = 14.dp, bottom = 7.dp)
                                            .onGloballyPositioned { groupCenters[group.id] = it.boundsInRoot().center.y },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!readingMode) {
                                            var groupMenu by remember { mutableStateOf(false) }
                                            if (sortingMode) {
                                                var groupDragY by remember { mutableFloatStateOf(0f) }
                                                Icon(Icons.Default.DragHandle, contentDescription = "Переместить группу", tint = muted,
                                                    modifier = Modifier.size(24.dp).pointerInput(group.id) {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = { groupDragY = groupCenters[group.id] ?: 0f },
                                                            onDragEnd = {},
                                                            onDragCancel = {},
                                                            onDrag = { change, amount ->
                                                                change.consume()
                                                                groupDragY += amount.y
                                                                val ordered = groupCenters.entries.sortedBy { it.value }
                                                                val currentIndex = ordered.indexOfFirst { it.key == group.id }
                                                                if (currentIndex >= 0) {
                                                                    val currentY = ordered[currentIndex].value
                                                                    val next = if (groupDragY > currentY) ordered.getOrNull(currentIndex + 1) else ordered.getOrNull(currentIndex - 1)
                                                                    if (next != null && ((groupDragY > currentY && groupDragY > next.value) || (groupDragY < currentY && groupDragY < next.value))) {
                                                                        val from = groups.indexOfFirst { it.id == group.id }
                                                                        val to = groups.indexOfFirst { it.id == next.key }
                                                                        if (from >= 0 && to >= 0 && from != to) updateGroups(groups.toMutableList().apply { add(to, removeAt(from)) })
                                                                    }
                                                                }
                                                            }
                                                        )
                                                    })
                                            }
                                            Box {
                                                IconButton(onClick = { groupMenu = true }, modifier = Modifier.size(32.dp)) {
                                                    Icon(Icons.Default.MoreVert, contentDescription = "Действия группы", tint = muted)
                                                }
                                                DropdownMenu(expanded = groupMenu, onDismissRequest = { groupMenu = false }) {
                                                    DropdownMenuItem(text = { Text("Переименовать") }, onClick = {
                                                        nameInput = group.name; editingId = group.id; dialog = "renameGroup"; groupMenu = false
                                                    })
                                                    DropdownMenuItem(text = { Text("Переместить выше") }, enabled = groups.indexOfFirst { it.id == group.id } > 0, onClick = {
                                                        val index = groups.indexOfFirst { it.id == group.id }
                                                        if (index > 0) updateGroups(groups.toMutableList().apply { add(index - 1, removeAt(index)) })
                                                        groupMenu = false
                                                    })
                                                    DropdownMenuItem(text = { Text("Переместить ниже") }, enabled = groups.indexOfFirst { it.id == group.id } >= 0 && groups.indexOfFirst { it.id == group.id } < groups.lastIndex, onClick = {
                                                        val index = groups.indexOfFirst { it.id == group.id }
                                                        if (index >= 0 && index < groups.lastIndex) updateGroups(groups.toMutableList().apply { add(index + 1, removeAt(index)) })
                                                        groupMenu = false
                                                    })
                                                    DropdownMenuItem(text = { Text("Удалить группу…") }, onClick = {
                                                        groupDeleteTarget = group.id
                                                        groupMenu = false
                                                    })
                                                }
                                            }
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Text(foods.count { it.groupId == group.id }.toString(), fontSize = 12.sp, color = muted)
                                        Icon(Icons.Default.ExpandMore,
                                            contentDescription = if (group.collapsed) "Развернуть группу" else "Свернуть группу",
                                            tint = muted, modifier = Modifier.padding(start = 4.dp).size(18.dp))
                                        Text(group.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = muted,
                                            modifier = Modifier.padding(start = 2.dp))
                                    }
                                }
                            }
                            if (!group.collapsed || query.isNotBlank()) {
                                items(groupFoods, key = { it.id }) { food ->
                                    FoodRow(food, readingMode, !readingMode, sortingMode && !readingMode, dark, textColor, muted, dividerColor, groups, foodGroupIds, groupCenters, foodCenters, listState, listViewport,
                                        centerY = { y -> foodCenters[food.id] = y },
                                        onMove = { targetId, after -> moveFood(food.id, targetId, after) },
                                        onStatus = { status -> updateFoods(foods.map { if (it.id == food.id) it.copy(status = if (it.status == status) -1 else status) else it }) },
                                        onRename = { value -> updateFoods(foods.map { if (it.id == food.id) it.copy(name = value) else it }) },
                                        onEdit = { nameInput = food.name; editingId = food.id; selectedGroup = food.groupId; dialog = "editFood" },
                                        onMoveToGroup = { groupId -> updateFoods(foods.map { if (it.id == food.id) it.copy(groupId = groupId) else it }) },
                                        onDelete = { deleteFood(food.id) })
                                }
                            }
                        }
                        val loose = filtered.filter { it.groupId == null }
                        if (loose.isNotEmpty() || (query.isBlank() && foods.any { it.groupId == null })) {
                            item(key = "ungrouped-heading") {
                                Text("Без группы", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = textColor,
                                    modifier = Modifier.padding(top = 14.dp, bottom = 7.dp))
                            }
                            items(loose, key = { it.id }) { food ->
                                FoodRow(food, readingMode, !readingMode, sortingMode && !readingMode, dark, textColor, muted, dividerColor, groups, foodGroupIds, groupCenters, foodCenters, listState, listViewport,
                                    centerY = { y -> foodCenters[food.id] = y },
                                    onMove = { targetId, after -> moveFood(food.id, targetId, after) },
                                    onStatus = { status -> updateFoods(foods.map { if (it.id == food.id) it.copy(status = if (it.status == status) -1 else status) else it }) },
                                    onRename = { value -> updateFoods(foods.map { if (it.id == food.id) it.copy(name = value) else it }) },
                                    onEdit = { nameInput = food.name; editingId = food.id; selectedGroup = null; dialog = "editFood" },
                                    onMoveToGroup = { groupId -> updateFoods(foods.map { if (it.id == food.id) it.copy(groupId = groupId) else it }) },
                                    onDelete = { deleteFood(food.id) })
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { food ->
                            FoodRow(food, readingMode, !readingMode, sortingMode && !readingMode, dark, textColor, muted, dividerColor, groups, foodGroupIds, groupCenters, foodCenters, listState, listViewport,
                                centerY = { y -> foodCenters[food.id] = y },
                                onMove = { targetId, after -> moveFood(food.id, targetId, after) },
                                onStatus = { status -> updateFoods(foods.map { if (it.id == food.id) it.copy(status = if (it.status == status) -1 else status) else it }) },
                                onRename = { value -> updateFoods(foods.map { if (it.id == food.id) it.copy(name = value) else it }) },
                                onEdit = { nameInput = food.name; editingId = food.id; selectedGroup = food.groupId; dialog = "editFood" },
                                onMoveToGroup = { groupId -> updateFoods(foods.map { if (it.id == food.id) it.copy(groupId = groupId) else it }) },
                                onDelete = { deleteFood(food.id) })
                        }
                    }
                    if (filtered.isEmpty() && query.isNotBlank()) item {
                        Text("Ничего не найдено", color = muted, modifier = Modifier.padding(20.dp))
                    }
                    if (foods.isEmpty() && query.isBlank()) item {
                        Text(if (readingMode) "Список пока пуст" else "Нажмите +, чтобы добавить первый продукт", color = muted, modifier = Modifier.padding(top = 24.dp))
                    }
                }

                }
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.statusBars).padding(top = 8.dp, end = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!readingMode) Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Settings, contentDescription = "Настройки",
                                tint = if (dark) Color(0xFF66686E) else Color(0xFF777980),
                                modifier = Modifier.size(21.dp))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Новая группа") },
                                leadingIcon = { Icon(Icons.Default.Add, null) },
                                onClick = { nameInput = ""; dialog = "group"; menuOpen = false })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("ПОИСК И СПИСОК", color = muted, fontSize = 11.sp) }, enabled = false, onClick = {})
                            DropdownMenuItem(text = { Text(if (searchOpen) "Закрыть поиск" else "Поиск продуктов") },
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                onClick = { searchOpen = !searchOpen; query = ""; menuOpen = false })
                            if (!readingMode) DropdownMenuItem(text = { Text(if (sortingMode) "Завершить сортировку" else "Изменить порядок") },
                                onClick = { sortingMode = !sortingMode; menuOpen = false })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("ОТОБРАЖЕНИЕ", color = muted, fontSize = 11.sp) }, enabled = false, onClick = {})
                            DropdownMenuItem(text = { Text("Отображать группы") },
                                trailingIcon = { Switch(checked = showGroups, onCheckedChange = {
                                    showGroups = it
                                    prefs.edit().putBoolean("show_groups", it).apply()
                                }) },
                                onClick = {
                                    showGroups = !showGroups
                                    prefs.edit().putBoolean("show_groups", showGroups).apply()
                                })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("ТЕМА", color = muted, fontSize = 11.sp) }, enabled = false, onClick = {})
                            DropdownMenuItem(text = { Text("Системная тема", color = if (darkChoice == "system") MaterialTheme.colorScheme.primary else textColor) }, onClick = {
                                darkChoice = "system"; prefs.edit().putString("theme", "system").apply(); menuOpen = false
                            })
                            DropdownMenuItem(text = { Text("Светлая тема", color = if (darkChoice == "light") MaterialTheme.colorScheme.primary else textColor) }, onClick = {
                                darkChoice = "light"; prefs.edit().putString("theme", "light").apply(); menuOpen = false
                            })
                            DropdownMenuItem(text = { Text("Тёмная тема", color = if (darkChoice == "dark") MaterialTheme.colorScheme.primary else textColor) }, onClick = {
                                darkChoice = "dark"; prefs.edit().putString("theme", "dark").apply(); menuOpen = false
                            })
                        }
                    }
                    IconButton(onClick = { readingMode = !readingMode; sortingMode = false }, modifier = Modifier.size(44.dp)) {
                        Icon(imageVector = if (readingMode) Icons.Default.Edit else Icons.Default.Book,
                            contentDescription = if (readingMode) "Редактирование" else "Чтение",
                            tint = if (dark) Color(0xFF77797F) else Color(0xFF85878D),
                            modifier = Modifier.size(21.dp))
                    }
                }
                if (!readingMode && dialog != "quickFood") {
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.navigationBars).padding(end = 22.dp, bottom = 20.dp)
                            .clickable {
                                dialog = "quickFood"
                                nameInput = ""
                                selectedGroup = lastAddedGroup
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Добавить продукт; удержать для создания группы",
                            tint = if (dark) Color(0xFF9A9CA2) else Color(0xFF777980), modifier = Modifier.size(19.dp))
                        Text("Добавить", color = if (dark) Color(0xFF9A9CA2) else Color(0xFF777980),
                            fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if (!readingMode && dialog == "quickFood") {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .imePadding()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        shadowElevation = 6.dp
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                modifier = Modifier.fillMaxWidth().focusRequester(quickAddFocusRequester),
                                label = { Text("Название продукта") },
                                placeholder = { Text("Можно вставить несколько строк") },
                                singleLine = false,
                                maxLines = 4,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { finishQuickAdd() })
                            )
                            val previewNames = nameInput.lines().map { it.trim() }.filter { it.isNotEmpty() }
                            if (previewNames.size > 1) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        "Будет добавлено: ${previewNames.size}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    previewNames.take(5).forEach { previewName ->
                                        Text(
                                            "• $previewName",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                    }
                                    if (previewNames.size > 5) {
                                        Text(
                                            "И ещё ${previewNames.size - 5}",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                            var groupExpanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(
                                expanded = groupExpanded,
                                onExpandedChange = { groupExpanded = !groupExpanded }
                            ) {
                                OutlinedTextField(
                                    value = groups.firstOrNull { it.id == selectedGroup }?.name ?: "Без группы",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Группа") },
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = groupExpanded,
                                    onDismissRequest = { groupExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Без группы") },
                                        onClick = { selectedGroup = null; groupExpanded = false }
                                    )
                                    groups.forEach { group ->
                                        DropdownMenuItem(
                                            text = { Text(group.name) },
                                            onClick = { selectedGroup = group.id; groupExpanded = false }
                                        )
                                    }
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { nameInput = ""; dialog = "" }) { Text("Отмена") }
                                Button(
                                    onClick = { finishQuickAdd() },
                                    enabled = nameInput.lines().any { it.isNotBlank() }
                                ) { Text("Добавить") }
                            }
                        }
                    }
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = 76.dp)
                )
                Box(
                    Modifier.align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(statusBarBg)
                )
            }
        }

        LaunchedEffect(dialog) {
            if (dialog == "quickFood") {
                quickAddFocusRequester.requestFocus()
                keyboardController?.show()
            }
        }

        groupDeleteTarget?.let { targetId ->
            val targetGroup = groups.firstOrNull { it.id == targetId }
            if (targetGroup != null) {
                AlertDialog(
                    onDismissRequest = { groupDeleteTarget = null },
                    title = { Text("Удалить группу «${targetGroup.name}»?") },
                    text = { Text("Что сделать с продуктами внутри группы?") },
                    confirmButton = {
                        TextButton(onClick = {
                            updateFoods(foods.filterNot { it.groupId == targetId })
                            updateGroups(groups.filterNot { it.id == targetId })
                            if (lastAddedGroup == targetId) lastAddedGroup = null
                            groupDeleteTarget = null
                        }) { Text("Удалить вместе с продуктами") }
                    },
                    dismissButton = {
                        Row {
                            TextButton(onClick = {
                                updateFoods(foods.map { if (it.groupId == targetId) it.copy(groupId = null) else it })
                                updateGroups(groups.filterNot { it.id == targetId })
                                if (lastAddedGroup == targetId) lastAddedGroup = null
                                groupDeleteTarget = null
                            }) { Text("Оставить продукты") }
                            TextButton(onClick = { groupDeleteTarget = null }) { Text("Отмена") }
                        }
                    }
                )
            } else groupDeleteTarget = null
        }

        if (dialog.isNotEmpty() && dialog != "quickFood") {
            AlertDialog(
                onDismissRequest = { dialog = "" },
                title = { Text(when (dialog) {
                    "food", "quickFood" -> "Добавить продукты"
                    "group" -> "Новая группа"
                    "renameGroup" -> "Название группы"
                    else -> "Изменить продукт"
                }) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            modifier = Modifier,
                            label = { Text("Название") },
                            singleLine = true,
                            maxLines = 1
                        )
                        if (dialog == "food" || dialog == "quickFood" || dialog == "editFood") {
                            var expanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                                OutlinedTextField(
                                    value = groups.firstOrNull { it.id == selectedGroup }?.name ?: "Без группы",
                                    onValueChange = {}, readOnly = true, label = { Text("Группа") },
                                    modifier = Modifier.menuAnchor().fillMaxWidth())
                                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    DropdownMenuItem(text = { Text("Без группы") }, onClick = { selectedGroup = null; expanded = false })
                                    groups.forEach { group ->
                                        DropdownMenuItem(text = { Text(group.name) }, onClick = { selectedGroup = group.id; expanded = false })
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val value = nameInput.trim()
                        if (value.isNotEmpty()) when (dialog) {
                            "group" -> updateGroups(groups + FoodGroup(System.currentTimeMillis(), value))
                            "renameGroup" -> updateGroups(groups.map { if (it.id == editingId) it.copy(name = value) else it })
                            "food" -> updateFoods(foods + Food(System.currentTimeMillis(), value, selectedGroup))
                            "editFood" -> updateFoods(foods.map { if (it.id == editingId) it.copy(name = value, groupId = selectedGroup) else it })
                        }
                        dialog = ""
                    }) { Text("Сохранить") }
                },
                dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Отмена") } }
            )
        }
    }
}

@Composable
private fun FoodRow(
    food: Food,
    readingEnabled: Boolean,
    editing: Boolean,
    sortingEnabled: Boolean,
    dark: Boolean,
    text: Color,
    muted: Color,
    divider: Color,
    groups: List<FoodGroup>,
    foodGroupIds: Map<Long, Long?>,
    groupCenters: Map<Long, Float>,
    foodCenters: MutableMap<Long, Float>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    listViewport: Pair<Float, Float>?,
    centerY: (Float) -> Unit,
    onMove: (Long, Boolean) -> Unit,
    onStatus: (Int) -> Unit,
    onRename: (String) -> Unit,
    onEdit: () -> Unit,
    onMoveToGroup: (Long?) -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var moveMenu by remember { mutableStateOf(false) }
    var renaming by remember(food.id) { mutableStateOf(false) }
    var draftName by remember(food.id) { mutableStateOf(food.name) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var lastTarget by remember { mutableStateOf<Long?>(null) }
    var dropGroupTarget by remember { mutableStateOf<Long?>(null) }
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(food.id) {
        onDispose { foodCenters.remove(food.id) }
    }

    Column(Modifier.fillMaxWidth().onGloballyPositioned { centerY(it.boundsInRoot().center.y) }.padding(vertical = 15.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (sortingEnabled) {
                Icon(Icons.Default.DragHandle, contentDescription = "Переместить продукт", tint = muted,
                    modifier = Modifier.padding(end = 8.dp).pointerInput(food.id, sortingEnabled) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                dragY = foodCenters[food.id] ?: 0f
                                lastTarget = food.id
                                dropGroupTarget = null
                            },
                            onDragEnd = {
                                dropGroupTarget?.let { onMoveToGroup(it) }
                                dropGroupTarget = null
                                lastTarget = null
                            },
                            onDragCancel = { dropGroupTarget = null; lastTarget = null },
                            onDrag = { change, amount ->
                                change.consume()
                                dragY += amount.y
                                val nearestGroup = groupCenters.entries.minByOrNull { abs(it.value - dragY) }
                                val groupTarget = nearestGroup?.takeIf { abs(it.value - dragY) < 44f }
                                if (groupTarget != null) {
                                    dropGroupTarget = groupTarget.key
                                } else {
                                    dropGroupTarget = null
                                    val ordered = foodCenters.entries.filter { foodGroupIds[it.key] == food.groupId }.sortedBy { it.value }
                                    val currentIndex = ordered.indexOfFirst { it.key == food.id }
                                    if (currentIndex >= 0) {
                                        val currentCenter = ordered[currentIndex].value
                                        val next = if (dragY > currentCenter) ordered.getOrNull(currentIndex + 1)
                                                   else ordered.getOrNull(currentIndex - 1)
                                        if (next != null && next.key != lastTarget &&
                                            ((dragY > currentCenter && dragY > next.value) || (dragY < currentCenter && dragY < next.value))) {
                                            lastTarget = next.key
                                            onMove(next.key, dragY > next.value)
                                        }
                                    }
                                }
                                listViewport?.let { (top, bottom) ->
                                    if (dragY < top + 64f) coroutineScope.launch { listState.scrollBy(-24f) }
                                    else if (dragY > bottom - 64f) coroutineScope.launch { listState.scrollBy(24f) }
                                }
                            }
                        )
                    })
            }
            if (editing && renaming) {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        val value = draftName.trim()
                        if (value.isNotEmpty()) onRename(value)
                        renaming = false
                    })
                )
                IconButton(onClick = {
                    val value = draftName.trim()
                    if (value.isNotEmpty()) onRename(value)
                    renaming = false
                }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Check, contentDescription = "Сохранить название", tint = muted)
                }
            } else {
                Text(
                    food.name.uppercase(Locale.ROOT),
                    Modifier.weight(1f).clickable(enabled = editing) {
                        draftName = food.name
                        renaming = true
                    },
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = text
                )
            }
            if (editing) {
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Действия с продуктом", tint = muted)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Переместить в группу") }, onClick = { moveMenu = true; menu = false })
                        DropdownMenuItem(text = { Text("Удалить") }, onClick = { menu = false; onDelete() })
                    }
                    DropdownMenu(expanded = moveMenu, onDismissRequest = { moveMenu = false }) {
                        DropdownMenuItem(text = { Text("Без группы") }, onClick = { onMoveToGroup(null); moveMenu = false })
                        groups.forEach { group ->
                            DropdownMenuItem(text = { Text(group.name) }, onClick = { onMoveToGroup(group.id); moveMenu = false })
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
            val hasSelection = food.status >= 0
            val statusLabels = listOf("Можно", "Позже", "Мало", "Нельзя")
            val statusOrder = if (hasSelection) listOf(food.status) + statusLabels.indices.filter { it != food.status } else statusLabels.indices.toList()
            statusOrder.forEach { index ->
                val label = statusLabels[index]
                val selected = food.status == index
                val colors = listOf(Color(0xFF287B50), Color(0xFF9A7624), Color(0xFF3977B7), Color(0xFFB34343))
                val selectedColor = colors[index]
                Surface(
                    modifier = Modifier.weight(1f).heightIn(min = 34.dp).clickable(enabled = readingEnabled) { onStatus(if (selected) -1 else index) },
                    shape = RoundedCornerShape(6.dp),
                    color = when {
                        selected && dark -> mixStatusColor(Color(0xFF202124), selectedColor, 0.28f)
                        selected -> selectedColor.copy(alpha = 0.10f)
                        dark && hasSelection -> Color(0xFF101113)
                        dark -> Color(0xFF252629)
                        else -> Color(0xFFEDEEF0)
                    },
                    border = null
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 1.dp, vertical = 5.dp)) {
                        Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            color = when {
                                selected && dark -> mixStatusColor(Color(0xFFD0D0D0), selectedColor, 0.22f)
                                selected -> selectedColor.copy(alpha = 0.82f)
                                dark && hasSelection -> Color(0xFF55575D)
                                dark -> Color(0xFF9A9CA2)
                                else -> muted
                            })
                    }
                }
            }
        }
    }
}

private fun loadGroups(prefs: android.content.SharedPreferences): List<FoodGroup> = runCatching {
    val array = JSONArray(prefs.getString("groups", "[]"))
    (0 until array.length()).map {
        val obj = array.getJSONObject(it)
        FoodGroup(obj.getLong("id"), obj.getString("name"), obj.optBoolean("collapsed"))
    }
}.getOrDefault(emptyList())

private fun loadFoods(prefs: android.content.SharedPreferences): List<Food> = runCatching {
    val array = JSONArray(prefs.getString("foods", "[]"))
    (0 until array.length()).map {
        val obj = array.getJSONObject(it)
        val group = obj.optLong("group", -1)
        Food(obj.getLong("id"), obj.getString("name"), if (group < 0) null else group, obj.optInt("status", -1))
    }
}.getOrDefault(emptyList())


private fun mixStatusColor(base: Color, tint: Color, amount: Float): Color = Color(
    red = base.red + (tint.red - base.red) * amount,
    green = base.green + (tint.green - base.green) * amount,
    blue = base.blue + (tint.blue - base.blue) * amount,
    alpha = 1f
)
