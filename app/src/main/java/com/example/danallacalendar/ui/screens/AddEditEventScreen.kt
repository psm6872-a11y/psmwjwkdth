package com.example.danallacalendar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.BorderStroke
import com.example.danallacalendar.estimate.LocalEstimateViewerDialog


import com.example.danallacalendar.ui.components.formatPhoneNumber
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import com.example.danallacalendar.ui.components.RecentCallsPickerDialog
import com.example.danallacalendar.data.CalendarCategory
import com.example.danallacalendar.data.Event
import com.example.danallacalendar.ui.viewmodel.CalendarViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

val calendarColors = listOf(
    "#ff3b30", // Red
    "#ff9500", // Orange
    "#ffcc00", // Yellow
    "#34c759", // Green
    "#5ac8fa", // Light Blue
    "#007aff", // Blue
    "#5856d6", // Indigo
    "#af52de", // Purple
    "#ff2d55", // Pink
    "#a2845e", // Brown
    "#8e8e93", // Gray
    "#008080", // Teal
    "#e67e22", // Pumpkin
    "#1abc9c"  // Turquoise
)

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    ExperimentalFoundationApi::class
)
@Composable
fun AddEditEventScreen(
    eventId: Int?,
    onNavigateBack: () -> Unit,
    onNavigateToEstimate: (moveDate: String, departure: String, destination: String, phone: String, customerName: String, scheduleId: String?, copyFromEstimateJson: String?) -> Unit,
    viewModel: CalendarViewModel,
    modifier: Modifier = Modifier
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val prefs: SharedPreferences = remember { context.getSharedPreferences("calendar_prefs", Context.MODE_PRIVATE) }
    val userPreferences = remember { com.example.danallacalendar.data.local.UserPreferences(context) }



    var focusedField by remember { mutableStateOf<String?>(null) }
    var originalValue by remember { mutableStateOf("") }



    // Form States
    var title by remember { mutableStateOf("") }
    var selectedTitleYear by remember { mutableStateOf<Int?>(null) }
    var customerName by remember { mutableStateOf("") }
    var linkedEstimateId by remember { mutableStateOf<String?>(null) }
    var isAllDay by remember { mutableStateOf(false) }
    var startMillis by remember { mutableStateOf(selectedDate) }
    var endMillis by remember { mutableStateOf(selectedDate) } // Default same as start
    var location by remember { mutableStateOf("") }   // 위치 1 상단
    var location1b by remember { mutableStateOf("") } // 위치 1 하단
    var location2 by remember { mutableStateOf("") }  // 위치 2 상단
    var location2b by remember { mutableStateOf("") } // 위치 2 하단
    var notesList by remember { mutableStateOf(listOf("")) }
    var activeRecentCallsIndex by remember { mutableStateOf(-1) }
    var selectedCategory by remember { mutableStateOf<CalendarCategory?>(null) }
    var selectedColorHex by remember { mutableStateOf(prefs.getString("last_used_color_hex", "#ff3b30") ?: "#ff3b30") }
    var repeatType by remember { mutableStateOf("NONE") }
    var reminderMinutes by remember { mutableStateOf(60) }
    var syncId by remember { mutableStateOf<String?>(null) }
    var isSynced by remember { mutableStateOf(false) }
    var isCompleted by remember { mutableStateOf(false) }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var updatedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var createdBy by remember { mutableStateOf("") }
    var updatedBy by remember { mutableStateOf("") }
    var editHistory by remember { mutableStateOf("") }
    var isDestinationExpanded by remember { mutableStateOf(false) }
    var isEndExpanded by remember { mutableStateOf(false) }

    var teamId by remember { mutableStateOf<Int?>(null) }
    var slotPosition by remember { mutableStateOf<String?>(null) }

    var showChangeTeamSlotDialog by remember { mutableStateOf(false) }
    var showSwapConfirmDialog by remember { mutableStateOf(false) }
    var isDateSwap by remember { mutableStateOf(false) }
    var preConflictStartMillis by remember { mutableStateOf(0L) }
    var preConflictEndMillis by remember { mutableStateOf(0L) }
    var swapTargetEvents by remember { mutableStateOf<List<Event>>(emptyList()) }
    var swapTargetTeamId by remember { mutableStateOf<Int?>(null) }
    var swapTargetSlotPos by remember { mutableStateOf<String?>(null) }
    var swapMessage by remember { mutableStateOf("") }
    var pendingSwappedEvents by remember { mutableStateOf<List<Event>>(emptyList()) }

    var tempTeamId by remember { mutableStateOf<Int?>(null) }
    var tempIsAmSelected by remember { mutableStateOf(false) }
    var tempIsPmSelected by remember { mutableStateOf(false) }

    val isReadOnly = remember(userPreferences) { !userPreferences.hasWritePermission() }
    val localScope = rememberCoroutineScope()

    // Dialog control states
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showRecentCallsDialog by remember { mutableStateOf(false) }
    var showTitleDatePicker by remember { mutableStateOf(false) }
    var showEstimateDetailDialog by remember { mutableStateOf(false) }
    var selectedEstimateForDetail by remember { mutableStateOf<com.example.danallacalendar.estimate.Estimate?>(null) }

    // Dropdown control states
    var showCategoryDropdown by remember { mutableStateOf(false) }
    var showTitleCategoryDropdown by remember { mutableStateOf(false) }
    var showRepeatDropdown by remember { mutableStateOf(false) }
    var showReminderDropdown by remember { mutableStateOf(false) }

    // Set default category and color when categories load
    LaunchedEffect(categories) {
        if (selectedCategory == null && categories.isNotEmpty()) {
            val defaultCat = categories.find { it.name == "공유 캘린더" }
                ?: categories.find { it.name == "내 캘린더" }
                ?: categories.first()
            selectedCategory = defaultCat
        }
    }

    val teamCountFlow = remember(context) {
        context.settingsDataStore.data.map { preferences ->
            preferences[TEAM_COUNT_KEY] ?: 1
        }
    }
    val slotCount by teamCountFlow.collectAsState(initial = 1)

    val teamConfigsFlow = remember(context) {
        context.settingsDataStore.data.map { preferences ->
            TeamConfigs.map { config ->
                val name = preferences[config.nameKey] ?: config.defaultName
                val color = preferences[config.colorKey] ?: config.defaultColor
                name to color
            }
        }
    }
    val teamPrefsList by teamConfigsFlow.collectAsState(
        initial = TeamConfigs.map { it.defaultName to it.defaultColor }
    )

    var isTimeInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(selectedDate) {
        if (eventId == null && !isTimeInitialized) {
            val calStart = Calendar.getInstance().apply { timeInMillis = selectedDate }
            val now = Calendar.getInstance()
            calStart.set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY) + 1)
            calStart.set(Calendar.MINUTE, 0)
            calStart.set(Calendar.SECOND, 0)
            calStart.set(Calendar.MILLISECOND, 0)
            
            startMillis = calStart.timeInMillis
            endMillis = calStart.timeInMillis
            isTimeInitialized = true
        }
    }

    var isLoaded by remember { mutableStateOf(false) }
    var originalEvent by remember { mutableStateOf<Event?>(null) }
    LaunchedEffect(eventId, categories) {
        if (eventId != null && !isLoaded && categories.isNotEmpty()) {
            val event = viewModel.getEventById(eventId)
            if (event != null) {
                originalEvent = event
                title = event.title
                teamId = event.teamId
                slotPosition = event.slotPosition
                isAllDay = event.isAllDay
                startMillis = event.startMillis
                endMillis = event.endMillis
                val locationParts = event.location.split("|||")
                location  = locationParts.getOrNull(0) ?: ""
                location1b = locationParts.getOrNull(1) ?: ""
                location2  = locationParts.getOrNull(2) ?: ""
                location2b = locationParts.getOrNull(3) ?: ""
                isDestinationExpanded = location2.isNotBlank() || location2b.isNotBlank()
                val calStart = Calendar.getInstance().apply { timeInMillis = event.startMillis }
                val calEnd = Calendar.getInstance().apply { timeInMillis = event.endMillis }
                isEndExpanded = calStart.get(Calendar.YEAR) != calEnd.get(Calendar.YEAR) ||
                        calStart.get(Calendar.DAY_OF_YEAR) != calEnd.get(Calendar.DAY_OF_YEAR)
                val notesParts = event.notes.split("|||")
                notesList = if (notesParts.isNotEmpty()) notesParts else listOf("")
                repeatType = event.repeatType
                reminderMinutes = event.reminderMinutes
                val cat = categories.find { cat -> cat.id == event.calendarId } ?: categories.firstOrNull()
                selectedCategory = cat
                selectedColorHex = event.colorHex ?: cat?.colorHex ?: "#ff3b30"
                syncId = event.syncId
                isSynced = event.isSynced
                isCompleted = event.isCompleted
                createdAt = if (event.createdAt <= 0L) System.currentTimeMillis() else event.createdAt
                updatedAt = if (event.updatedAt <= 0L) System.currentTimeMillis() else event.updatedAt
                createdBy = event.createdBy
                updatedBy = event.updatedBy
                customerName = event.customerName
                editHistory = event.editHistory
                // linkedEstimateId로 찾은 견적서 (기존 연결)
                val estById = event.linkedEstimateId?.let { viewModel.getEstimateById(it) }
                // scheduleId로 가장 최신 견적서 조회 (수정 이력 반영)
                val estBySchedule = viewModel.getEstimateByScheduleId(event.syncId ?: eventId.toString())
                // 둘 다 있으면 createdAt 기준으로 최신 것 선택, 하나만 있으면 그걸 사용
                var est = when {
                    estById != null && estBySchedule != null ->
                        if (estBySchedule.createdAt >= estById.createdAt) estBySchedule else estById
                    estBySchedule != null -> estBySchedule
                    estById != null -> estById
                    else -> null
                }
                if (est != null) {
                    val eventPhoneClean = (notesList.firstOrNull { it.isNotBlank() } ?: "").replace(Regex("[^0-9]"), "")
                    val estPhoneClean = est.phoneNumber.replace(Regex("[^0-9]"), "")
                    if (eventPhoneClean.isNotEmpty() && estPhoneClean.isNotEmpty() && eventPhoneClean != estPhoneClean) {
                        est = null
                    }
                }
                if (est != null) {
                    linkedEstimateId = est.id
                    selectedEstimateForDetail = est
                } else {
                    linkedEstimateId = null
                }

                val initStart: Long
                val initEnd: Long
                if (isAllDay) {
                    val calStart = Calendar.getInstance().apply {
                        timeInMillis = startMillis
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val calEnd = Calendar.getInstance().apply {
                        timeInMillis = endMillis
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }
                    if (calEnd.timeInMillis < calStart.timeInMillis) {
                        calEnd.timeInMillis = calStart.timeInMillis + 24 * 60 * 60 * 1000L - 1000L
                    }
                    initStart = calStart.timeInMillis
                    initEnd = calEnd.timeInMillis
                } else {
                    initStart = startMillis
                    initEnd = endMillis
                }

                originalEvent = Event(
                    id = event.id,
                    title = title,
                    startMillis = initStart,
                    endMillis = initEnd,
                    isAllDay = isAllDay,
                    location = listOf(location, location1b, location2, location2b).joinToString("|||"),
                    notes = notesList.filter { it.isNotBlank() }.joinToString("|||"),
                    repeatType = repeatType,
                    reminderMinutes = reminderMinutes,
                    calendarId = selectedCategory?.id ?: event.calendarId,
                    syncId = syncId,
                    isSynced = isSynced,
                    colorHex = selectedColorHex,
                    isCompleted = isCompleted,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                    linkedEstimateId = linkedEstimateId,
                    teamId = teamId,
                    slotPosition = slotPosition,
                    createdBy = createdBy,
                    updatedBy = updatedBy,
                    customerName = customerName,
                    editHistory = editHistory
                )
                isLoaded = true
            }
        }
    }

    val onSaveClick = {
        if (!userPreferences.hasWritePermission()) {
            Toast.makeText(context, "쓰기 권한이 없습니다. 방장에게 권한을 요청하세요.", Toast.LENGTH_SHORT).show()
        } else if (title.isNotBlank() && selectedCategory != null) {
            val now = System.currentTimeMillis()
            
            val finalStart: Long
            val finalEnd: Long
            if (isAllDay) {
                val calStart = Calendar.getInstance().apply {
                    timeInMillis = startMillis
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val calEnd = Calendar.getInstance().apply {
                    timeInMillis = endMillis
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                if (calEnd.timeInMillis < calStart.timeInMillis) {
                    calEnd.timeInMillis = calStart.timeInMillis + 24 * 60 * 60 * 1000L - 1000L
                }
                finalStart = calStart.timeInMillis
                finalEnd = calEnd.timeInMillis
            } else {
                finalStart = startMillis
                finalEnd = endMillis
            }

            val event = Event(
                id = eventId ?: 0,
                title = title,
                startMillis = finalStart,
                endMillis = finalEnd,
                isAllDay = isAllDay,
                location = listOf(location, location1b, location2, location2b)
                    .joinToString("|||"),
                notes = notesList.filter { it.isNotBlank() }.joinToString("|||"),
                repeatType = repeatType,
                reminderMinutes = reminderMinutes,
                calendarId = selectedCategory!!.id,
                syncId = syncId,
                isSynced = isSynced,
                colorHex = selectedColorHex,
                isCompleted = isCompleted,
                createdAt = if (eventId == null) now else createdAt,
                updatedAt = now,
                linkedEstimateId = linkedEstimateId,
                teamId = teamId,
                slotPosition = slotPosition,
                createdBy = if (eventId == null) viewModel.userName.value else createdBy,
                updatedBy = viewModel.userName.value,
                customerName = customerName,
                editHistory = editHistory
            )
            val hasChanged = if (eventId != null && originalEvent != null) {
                hasEventSubstantiallyChanged(originalEvent!!, event) || pendingSwappedEvents.isNotEmpty()
            } else {
                true
            }

            if (hasChanged) {
                if (pendingSwappedEvents.isNotEmpty()) {
                    pendingSwappedEvents.forEach { swapped ->
                        viewModel.updateEvent(swapped)
                    }
                    pendingSwappedEvents = emptyList()
                }
                if (eventId == null) {
                    viewModel.addEvent(event)
                } else {
                    viewModel.updateEvent(event)
                }
            }
            prefs.edit()
                .putString("last_used_color_hex", selectedColorHex)
                .apply()
            onNavigateBack()
        }
    }


    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.wrapContentHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (eventId == null) "일정 추가" else "일정 편집",
                            fontWeight = FontWeight.Bold
                        )
                        var showEstimateMenu by remember { mutableStateOf(false) }
                        var pressOffset by remember { mutableStateOf(androidx.compose.ui.unit.DpOffset.Zero) }
                        val density = androidx.compose.ui.platform.LocalDensity.current
                        val coroutineScope = rememberCoroutineScope()

                        if (linkedEstimateId == null) {
                            Box(
                                modifier = Modifier
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFF3E5F5))
                                    .border(1.dp, Color(0xFFAB47BC), RoundedCornerShape(6.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onTap = {
                                                if (isReadOnly) {
                                                    Toast.makeText(context, "읽기 전용 멤버는 견적서를 작성할 수 없습니다.", Toast.LENGTH_SHORT).show()
                                                } else {
                                                // 1. 일정 제목 첫줄이 날짜 형식(yyyy-MM-dd 또는 MM-dd)이면 스텝3 이사날짜에 자동입력
                                                val firstLine = title.lineSequence().firstOrNull()?.trim() ?: ""
                                                val isFullDatePattern = firstLine.matches(Regex("""^\d{4}-\d{2}-\d{2}$"""))
                                                val isDatePattern = firstLine.matches(Regex("""^\d{2}-\d{2}$"""))
                                                val resolvedMoveDate = when {
                                                    isFullDatePattern -> firstLine
                                                    isDatePattern -> {
                                                        val resolvedYear = selectedTitleYear ?: run {
                                                            val baseCal = java.util.Calendar.getInstance().apply {
                                                                timeInMillis = if (startMillis > 0L) startMillis else System.currentTimeMillis()
                                                            }
                                                            val baseYear = baseCal.get(java.util.Calendar.YEAR)
                                                            val baseMonth = baseCal.get(java.util.Calendar.MONTH) + 1
                                                            val baseDay = baseCal.get(java.util.Calendar.DAY_OF_MONTH)
                                                            val parts = firstLine.split("-")
                                                            val pickedMonth = parts[0].toIntOrNull() ?: baseMonth
                                                            val pickedDay = parts[1].toIntOrNull() ?: baseDay
                                                            if (pickedMonth < baseMonth || (pickedMonth == baseMonth && pickedDay < baseDay)) {
                                                                baseYear + 1
                                                            } else {
                                                                baseYear
                                                            }
                                                        }
                                                        "$resolvedYear-$firstLine"
                                                    }
                                                    else -> ""
                                                }

                                                // 2. 일정의 출발지 주소 + 동/호수 구분자(|)로 결합하여 자동입력
                                                val resolvedDeparture = if (location1b.isNotBlank()) {
                                                    "$location|$location1b"
                                                } else {
                                                    location
                                                }

                                                // 3. 일정의 도착지 주소 + 동/호수 구분자(|)로 결합하여 자동입력
                                                val resolvedDestination = if (location2b.isNotBlank()) {
                                                    "$location2|$location2b"
                                                } else {
                                                    location2
                                                }

                                                // 4. 일정의 전화번호를 스텝3 연락처에 자동입력
                                                val resolvedPhone = notesList.firstOrNull { it.isNotBlank() } ?: ""

                                                onNavigateToEstimate(resolvedMoveDate, resolvedDeparture, resolvedDestination, resolvedPhone, customerName.trim(), syncId ?: eventId?.toString(), null)
                                                }
                                            },
                                            onLongPress = {
                                                val phone = notesList.firstOrNull { it.isNotBlank() } ?: ""
                                                if (phone.isBlank()) {
                                                    Toast.makeText(context, "전화번호(메모 첫 줄)가 비어있어 매칭할 수 없습니다.", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    coroutineScope.launch {
                                                        val matched = viewModel.findEstimateByPhoneNumber(phone)
                                                        if (matched != null) {
                                                            linkedEstimateId = matched.id
                                                            eventId?.let { id ->
                                                                viewModel.getEventById(id)?.let { currentEvent ->
                                                                    viewModel.updateEvent(currentEvent.copy(linkedEstimateId = matched.id))
                                                                }
                                                            }
                                                            Toast.makeText(context, "전화번호가 같은 견적서(${matched.customerName})를 찾아서 연결했습니다.", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            Toast.makeText(context, "매칭되는 견적서를 찾을 수 없습니다.", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "견적내기",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF8E24AA),
                                    style = androidx.compose.ui.text.TextStyle(
                                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(
                                            includeFontPadding = false
                                        )
                                    ),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFE8F5E9))
                                    .border(1.dp, Color(0xFF4CAF50), RoundedCornerShape(6.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onTap = {
                                                coroutineScope.launch {
                                                    android.util.Log.d("TEST", "견적서 보기 버튼 클릭됨 linkedEstimateId=$linkedEstimateId")
                                                    val est = viewModel.getEstimateById(linkedEstimateId!!)
                                                    if (est != null) {
                                                        selectedEstimateForDetail = est
                                                        showEstimateDetailDialog = true
                                                    } else {
                                                        Toast.makeText(context, "견적서를 찾을 수 없습니다.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            onLongPress = { offset ->
                                                val xDp = with(density) { offset.x.toDp() }
                                                val yDp = with(density) { offset.y.toDp() }
                                                pressOffset = androidx.compose.ui.unit.DpOffset(xDp, yDp)
                                                showEstimateMenu = true
                                            }
                                        )
                                    }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "견적서 보기",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E7D32),
                                    style = androidx.compose.ui.text.TextStyle(
                                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(
                                            includeFontPadding = false
                                        )
                                    ),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                            
                            DropdownMenu(
                                expanded = showEstimateMenu,
                                onDismissRequest = { showEstimateMenu = false },
                                offset = pressOffset,
                                modifier = Modifier
                                    .background(Color(0xFF1E1045))
                                    .border(1.dp, Color(0xFFE040FB).copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "수정",
                                                tint = Color(0xFFE040FB),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "수정",
                                                color = Color.White,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    },
                                    onClick = {
                                        showEstimateMenu = false
                                        if (isReadOnly) {
                                            Toast.makeText(context, "읽기 전용 멤버는 견적서를 수정할 수 없습니다.", Toast.LENGTH_SHORT).show()
                                        } else {
                                        coroutineScope.launch {
                                            val est = viewModel.getEstimateById(linkedEstimateId!!)
                                            if (est != null) {
                                                val estimateJson = com.google.gson.Gson().toJson(est)
                                                onNavigateToEstimate("", "", "", "", customerName.trim(), syncId ?: eventId?.toString(), estimateJson)
                                            } else {
                                                Toast.makeText(context, "견적서를 찾을 수 없습니다.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.5.dp)
                                        .background(Color.White.copy(alpha = 0.12f))
                                )
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "취소",
                                                tint = Color.White.copy(alpha = 0.4f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "취소",
                                                color = Color.White.copy(alpha = 0.6f),
                                                fontSize = 15.sp
                                            )
                                        }
                                    },
                                    onClick = { showEstimateMenu = false },
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "취소")
                    }
                },
                actions = {
                    Button(
                        onClick = onSaveClick,
                        enabled = title.isNotBlank() && !isReadOnly,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(end = 8.dp).height(40.dp)
                    ) {
                        Text("저장", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },

        modifier = modifier
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {


            // Title Input
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text("제목", fontSize = 18.sp) },
                        singleLine = false,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                        enabled = !isReadOnly,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    focusedField = "title"
                                    originalValue = title
                                }
                            }
                    )

                    IconButton(
                        onClick = { if (!isReadOnly) showTitleDatePicker = true },
                        enabled = !isReadOnly,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "날짜 선택",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    
                    val displayColorHex = selectedColorHex
                    Box(
                        modifier = Modifier.padding(end = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(displayColorHex)))
                                .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable(enabled = !isReadOnly) { showTitleCategoryDropdown = true }
                        )
                        DropdownMenu(
                            expanded = showTitleCategoryDropdown,
                            onDismissRequest = { showTitleCategoryDropdown = false }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                calendarColors.chunked(7).forEach { chunk ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        chunk.forEach { colorOption ->
                                            val isSelected = selectedColorHex.equals(colorOption, ignoreCase = true)
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(android.graphics.Color.parseColor(colorOption)))
                                                    .border(
                                                        width = if (isSelected) 2.5.dp else 0.dp,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        selectedColorHex = colorOption
                                                        showTitleCategoryDropdown = false
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }


            // Memo & Location Card (위치 위, 전화번호 아래)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {


                    // ── 위치 1 상단 ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (location.isEmpty()) {
                                Text(
                                    text = "출발지 주소",
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                            BasicTextField(
                                value = location,
                                onValueChange = { location = it },
                                singleLine = false,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                                enabled = !isReadOnly,
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 15.sp,
                                    color = if (isReadOnly) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 28.dp)
                                    .padding(vertical = 4.dp)
                                    .onFocusChanged { focusState ->
                                        if (focusState.isFocused) {
                                            focusedField = "location"
                                            originalValue = location
                                        }
                                    }
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (location.isNotBlank()) {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("nmap://search?query=${Uri.encode(location)}&appname=com.example.danallacalendar"))
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://m.map.naver.com/search2/search.naver?query=${Uri.encode(location)}"))
                                        context.startActivity(webIntent)
                                    }
                                } else {
                                    Toast.makeText(context, "위치를 입력해주세요.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("지도", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    // ── 위치 1 하단 ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (location1b.isEmpty()) {
                                Text(
                                    text = "동/호수",
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                            BasicTextField(
                                value = location1b,
                                onValueChange = { location1b = it },
                                singleLine = false,
                                enabled = !isReadOnly,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Default
                                ),
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 15.sp,
                                    color = if (isReadOnly) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 28.dp)
                                    .padding(vertical = 4.dp)
                                    .onFocusChanged { focusState ->
                                        if (focusState.isFocused) {
                                            focusedField = "location1b"
                                            originalValue = location1b
                                        }
                                    }
                            )
                        }
                    }

                    // ── 위치 2 접기/펼치기 토글 ──
                    Column(
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            thickness = 1.5.dp
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isReadOnly) { isDestinationExpanded = !isDestinationExpanded }
                                .padding(vertical = 0.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Spacer(modifier = Modifier.width(32.dp))
                            Icon(
                                imageVector = if (isDestinationExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "토글",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    if (isDestinationExpanded) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            thickness = 1.dp
                        )

                        // ── 위치 2 상단 ──
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (location2.isEmpty()) {
                                    Text(
                                        text = "도착지 주소",
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                                BasicTextField(
                                    value = location2,
                                    onValueChange = { location2 = it },
                                    singleLine = false,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                                    enabled = !isReadOnly,
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        fontSize = 15.sp,
                                        color = if (isReadOnly) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 28.dp)
                                        .padding(vertical = 4.dp)
                                        .onFocusChanged { focusState ->
                                            if (focusState.isFocused) {
                                                focusedField = "location2"
                                                originalValue = location2
                                            }
                                        }
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (location2.isNotBlank()) {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("nmap://search?query=${Uri.encode(location2)}&appname=com.example.danallacalendar"))
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://m.map.naver.com/search2/search.naver?query=${Uri.encode(location2)}"))
                                            context.startActivity(webIntent)
                                        }
                                    } else {
                                        Toast.makeText(context, "위치 2 (상)을 입력해주세요.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("지도", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                        // ── 위치 2 하단 ──
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (location2b.isEmpty()) {
                                    Text(
                                        text = "동/호수",
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                                BasicTextField(
                                    value = location2b,
                                    onValueChange = { location2b = it },
                                    singleLine = false,
                                    enabled = !isReadOnly,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Default
                                    ),
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        fontSize = 15.sp,
                                        color = if (isReadOnly) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 28.dp)
                                        .padding(vertical = 4.dp)
                                        .onFocusChanged { focusState ->
                                            if (focusState.isFocused) {
                                                focusedField = "location2b"
                                                originalValue = location2b
                                            }
                                        }
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }

                    notesList.forEachIndexed { index, phone ->
                        key(index) {
                            var showPhoneMenu by remember { mutableStateOf(false) }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .combinedClickable(
                                            onClick = {
                                                if (phone.isNotBlank()) {
                                                    try {
                                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.trim()}"))
                                                        context.startActivity(intent)
                                                    } catch (e: Exception) {
                                                        Toast.makeText(context, "전화 기능을 실행할 수 없습니다.", Toast.LENGTH_SHORT).show()
                                                    }
                                                } else {
                                                    Toast.makeText(context, "전화번호를 입력해주세요.", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            onLongClick = {
                                                if (!isReadOnly) {
                                                    showPhoneMenu = true
                                                }
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Phone,
                                        contentDescription = "전화 걸기",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )

                                    DropdownMenu(
                                        expanded = showPhoneMenu,
                                        onDismissRequest = { showPhoneMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("전화번호 추가", fontSize = 14.sp) },
                                            onClick = {
                                                showPhoneMenu = false
                                                if (!isReadOnly) {
                                                    notesList = notesList + ""
                                                }
                                            }
                                        )
                                        if (index > 0) {
                                            DropdownMenuItem(
                                                text = { Text("전화번호 삭제", fontSize = 14.sp, color = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    showPhoneMenu = false
                                                    if (!isReadOnly) {
                                                        notesList = notesList.toMutableList().apply {
                                                            removeAt(index)
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (phone.isEmpty()) {
                                        Text("전화번호", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    PhoneInputField(
                                        value = phone,
                                        onValueChange = { newValue ->
                                            notesList = notesList.toMutableList().apply {
                                                this[index] = newValue
                                            }
                                        },
                                        isReadOnly = isReadOnly,
                                        focusManager = focusManager
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (!isReadOnly) {
                                            activeRecentCallsIndex = index
                                            showRecentCallsDialog = true
                                        }
                                    },
                                    enabled = !isReadOnly,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "최근 통화",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    // ── 고객명 (전화번호 바로 아래) ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "고객명",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (customerName.isEmpty()) {
                                Text(
                                    text = "고객명",
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = customerName,
                                onValueChange = { customerName = it },
                                singleLine = true,
                                enabled = !isReadOnly,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.clearFocus() }
                                ),
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 15.sp,
                                    color = if (isReadOnly) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { focusState ->
                                        if (focusState.isFocused) {
                                            focusedField = "customerName"
                                            originalValue = customerName
                                        }
                                    }
                            )
                        }
                    }
                }
            }

            // Period Selectors Card (Samsung Style Date-Time layout)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Start Time Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "시작", 
                            fontSize = 13.sp, 
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.width(42.dp)
                        )
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Start Date Button
                            DateButton(
                                millis = startMillis,
                                modifier = Modifier.weight(1.3f)
                            ) { if (!isReadOnly) showStartDatePicker = true }
                            // Start Time Button
                            if (!isAllDay) {
                                TimeButton(
                                    millis = startMillis,
                                    modifier = Modifier.weight(2f)
                                ) {
                                    if (!isReadOnly) {
                                        showStartTimePicker = !showStartTimePicker
                                        if (showStartTimePicker) showEndTimePicker = false
                                    }
                                }
                            }
                        }
                    }

                    // Start Time Picker Inline
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showStartTimePicker && !isAllDay
                    ) {
                        if (showStartTimePicker) {
                            val calendar = remember(startMillis) { Calendar.getInstance().apply { timeInMillis = startMillis } }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                WheelTimePicker(
                                    initialHour = calendar.get(Calendar.HOUR_OF_DAY),
                                    initialMinute = calendar.get(Calendar.MINUTE),
                                    modifier = Modifier.width(160.dp),
                                    onTimeChanged = { hour, minute ->
                                        val cal = Calendar.getInstance().apply {
                                            timeInMillis = startMillis
                                            set(Calendar.HOUR_OF_DAY, hour)
                                            set(Calendar.MINUTE, minute)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }
                                        startMillis = cal.timeInMillis
                                        endMillis = startMillis
                                    }
                                )
                            }
                        }
                    }

                    // ── 종료 접기/펼치기 토글 ──
                    Column(
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            thickness = 1.5.dp
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isReadOnly) { isEndExpanded = !isEndExpanded }
                                .padding(vertical = 0.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Spacer(modifier = Modifier.width(32.dp))
                            Icon(
                                imageVector = if (isEndExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "종료 토글",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    if (isEndExpanded) {
                        // End Time Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "종료", 
                                fontSize = 13.sp, 
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.width(42.dp)
                            )
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // End Date Button
                                DateButton(
                                    millis = endMillis,
                                    modifier = Modifier.weight(1.3f)
                                ) { if (!isReadOnly) showEndDatePicker = true }
                                // End Time Button
                                if (!isAllDay) {
                                    TimeButton(
                                        millis = endMillis,
                                        modifier = Modifier.weight(2f)
                                    ) {
                                        if (!isReadOnly) {
                                            showEndTimePicker = !showEndTimePicker
                                            if (showEndTimePicker) showStartTimePicker = false
                                        }
                                    }
                                }
                            }
                        }

                        // End Time Picker Inline
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showEndTimePicker && !isAllDay
                        ) {
                            if (showEndTimePicker) {
                                val calendar = remember(endMillis) { Calendar.getInstance().apply { timeInMillis = endMillis } }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    WheelTimePicker(
                                        initialHour = calendar.get(Calendar.HOUR_OF_DAY),
                                        initialMinute = calendar.get(Calendar.MINUTE),
                                        modifier = Modifier.width(160.dp),
                                        onTimeChanged = { hour, minute ->
                                            val cal = Calendar.getInstance().apply {
                                                timeInMillis = endMillis
                                                set(Calendar.HOUR_OF_DAY, hour)
                                                set(Calendar.MINUTE, minute)
                                                set(Calendar.SECOND, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }
                                            endMillis = cal.timeInMillis
                                            if (endMillis < startMillis) {
                                                endMillis = startMillis
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    // All Day switch & Team Assignment Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left half: All Day switch
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("하루 종일", fontSize = 14.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = isAllDay,
                                onCheckedChange = { isAllDay = it },
                                enabled = !isReadOnly,
                                modifier = Modifier.scale(0.75f)
                            )
                        }

                        // Right half: Team Assignment Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.weight(1f)
                        ) {
                            val currentTeamName = teamId?.let { teamPrefsList.getOrNull(it - 1)?.first } ?: "미배정"
                            val currentSlotText = when (slotPosition) {
                                "top" -> "오전"
                                "bottom" -> "오후"
                                "both" -> "하루종일"
                                else -> "미배정"
                            }
                            val displayText = if (teamId == null) "팀배정" else "$currentTeamName($currentSlotText)"

                            Button(
                                onClick = {
                                    tempTeamId = teamId ?: 1
                                    tempIsAmSelected = slotPosition == "top" || slotPosition == "both"
                                    tempIsPmSelected = slotPosition == "bottom" || slotPosition == "both"
                                    showChangeTeamSlotDialog = true
                                },
                                enabled = !isReadOnly,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(36.dp)
                            ) {
                                Text(displayText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Category & Repeat & Alerts Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Calendar Category Selection
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isReadOnly) { showCategoryDropdown = true },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("캘린더", fontSize = 16.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            selectedCategory?.let {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(android.graphics.Color.parseColor(it.colorHex)))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(it.name, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    // Category Dropdown
                    Box(modifier = Modifier.fillMaxWidth().wrapContentSize(Alignment.TopEnd)) {
                        DropdownMenu(
                            expanded = showCategoryDropdown,
                            onDismissRequest = { showCategoryDropdown = false }
                        ) {
                            categories.filter { !it.name.endsWith("색 캘린더") }.forEach { category ->
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(android.graphics.Color.parseColor(category.colorHex)))
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(category.name)
                                        }
                                    },
                                    onClick = {
                                        selectedCategory = category
                                        showCategoryDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    // 2. Repeat Settings
                    val repeatLabels = mapOf("NONE" to "반복 안 함", "DAILY" to "매일", "WEEKLY" to "매주", "MONTHLY" to "매월", "YEARLY" to "매년")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isReadOnly) { showRepeatDropdown = true },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("반복", fontSize = 16.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(repeatLabels[repeatType] ?: "반복 안 함", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    // Repeat Dropdown
                    Box(modifier = Modifier.fillMaxWidth().wrapContentSize(Alignment.TopEnd)) {
                        DropdownMenu(
                            expanded = showRepeatDropdown,
                            onDismissRequest = { showRepeatDropdown = false }
                        ) {
                            repeatLabels.forEach { (type, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        repeatType = type
                                        showRepeatDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    // 3. Reminder / Alerts
                    val reminderLabels = mapOf(-1 to "알림 없음", 0 to "정각", 10 to "10분 전", 60 to "1시간 전", 1440 to "1일 전")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isReadOnly) { showReminderDropdown = true },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("알림", fontSize = 16.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(reminderLabels[reminderMinutes] ?: "알림 없음", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    // Reminder Dropdown
                    Box(modifier = Modifier.fillMaxWidth().wrapContentSize(Alignment.TopEnd)) {
                        DropdownMenu(
                            expanded = showReminderDropdown,
                            onDismissRequest = { showReminderDropdown = false }
                        ) {
                            reminderLabels.forEach { (mins, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        reminderMinutes = mins
                                        showReminderDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val sdf = remember { SimpleDateFormat("yyyy년 M월 d일 HH:mm:ss", Locale.KOREAN) }
                
                Text(
                    text = "생성: ${sdf.format(Date(createdAt))}${if (createdBy.isNotBlank()) " ($createdBy)" else ""}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
                
                val historyLines = remember(editHistory) {
                    editHistory.split("\n")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .mapNotNull { line ->
                            val parts = line.split("|")
                            val millis = parts.getOrNull(0)?.toLongOrNull()
                            val author = parts.getOrNull(1)?.trim() ?: ""
                            val summary = parts.getOrNull(2)?.trim() ?: ""
                            if (millis != null && millis > 0L) Triple(millis, author, summary) else null
                        }
                }

                if (eventId != null && historyLines.isNotEmpty()) {
                    historyLines.forEach { (millis, author, summary) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = "수정: ${sdf.format(Date(millis))}${if (author.isNotBlank()) " ($author)" else ""}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            if (summary.isNotBlank()) {
                                Text(
                                    text = "($summary)",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }
                } else if (eventId != null && (updatedAt - createdAt >= 1000L)) {
                    Text(
                        text = "수정: ${sdf.format(Date(updatedAt))}${if (updatedBy.isNotBlank()) " ($updatedBy)" else ""}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
                }
                }
            }

        }
    }

    // --- DIALOGS ---
    
    // Title Date Picker Dialog
    if (showTitleDatePicker) {
        val initialDialogMillis = remember(title, selectedTitleYear) {
            val fallbackMillis = System.currentTimeMillis()
            try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.KOREAN)
                sdf.parse(title)?.time ?: fallbackMillis
            } catch (e: Exception) {
                try {
                    val sdf2 = SimpleDateFormat("MM-dd", Locale.KOREAN)
                    val parsedDate = sdf2.parse(title)
                    if (parsedDate != null) {
                        val calParsed = Calendar.getInstance().apply {
                            time = parsedDate
                            val targetYear = selectedTitleYear ?: Calendar.getInstance().get(Calendar.YEAR)
                            set(Calendar.YEAR, targetYear)
                        }
                        calParsed.timeInMillis
                    } else {
                        fallbackMillis
                    }
                } catch (e2: Exception) {
                    fallbackMillis
                }
            }
        }
        MyDatePickerDialog(
            initialMillis = initialDialogMillis,
            onDismiss = { showTitleDatePicker = false },
            onDateSelected = { selectedDateMillis ->
                val pickedCal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
                selectedTitleYear = pickedCal.get(Calendar.YEAR)
                val formatter = SimpleDateFormat("MM-dd", Locale.KOREAN)
                title = formatter.format(Date(selectedDateMillis))
                showTitleDatePicker = false
            }
        )
    }

    // Start Date Picker Dialog
    if (showStartDatePicker) {
        MyDatePickerDialog(
            initialMillis = startMillis,
            onDismiss = { showStartDatePicker = false },
            onDateSelected = { selectedDateMillis ->
                // Adjust start date, keeping time
                val currentCal = Calendar.getInstance().apply { timeInMillis = startMillis }
                val newCal = Calendar.getInstance().apply {
                    timeInMillis = selectedDateMillis
                    set(Calendar.HOUR_OF_DAY, currentCal.get(Calendar.HOUR_OF_DAY))
                    set(Calendar.MINUTE, currentCal.get(Calendar.MINUTE))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                
                val currentTeamId = teamId
                if (currentTeamId != null) {
                    val finalSlotPos = slotPosition ?: "both"
                    val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.KOREAN)
                    val dateStr = sdfDate.format(Date(newCal.timeInMillis))
                    
                    localScope.launch {
                        val conflicts = viewModel.checkContractConflict(
                            dateStr = dateStr,
                            teamId = currentTeamId,
                            slotPos = finalSlotPos,
                            excludeEventId = eventId
                        )
                        if (conflicts.isNotEmpty()) {
                            swapTargetEvents = conflicts
                            swapTargetTeamId = currentTeamId
                            swapTargetSlotPos = finalSlotPos
                            isDateSwap = true
                            
                            // Save original dates to revert if canceled
                            preConflictStartMillis = startMillis
                            preConflictEndMillis = endMillis
                            
                            // Temporarily update local start/end millis so swapTargetEvents knows we want to swap to this new date
                            val duration = endMillis - startMillis
                            startMillis = newCal.timeInMillis
                            endMillis = startMillis + duration
                            
                            val confTitles = conflicts.joinToString(", ") {
                                it.title.split("\n").firstOrNull()?.trim().orEmpty()
                            }
                            swapMessage = "주의: 선택하신 날짜와 팀/시간대에 이미 확정된 일정이 있습니다.\n(기존 일정: $confTitles)\n\n어떤 작업을 수행하시겠습니까?"
                            showSwapConfirmDialog = true
                        } else {
                            pendingSwappedEvents = emptyList()
                            val duration = endMillis - startMillis
                            startMillis = newCal.timeInMillis
                            endMillis = startMillis + duration
                        }
                    }
                } else {
                    val duration = endMillis - startMillis
                    startMillis = newCal.timeInMillis
                    endMillis = startMillis + duration
                }
                showStartDatePicker = false
            }
        )
    }

    // End Date Picker Dialog
    if (showEndDatePicker) {
        MyDatePickerDialog(
            initialMillis = endMillis,
            onDismiss = { showEndDatePicker = false },
            onDateSelected = { selectedDateMillis ->
                val currentCal = Calendar.getInstance().apply { timeInMillis = endMillis }
                val newCal = Calendar.getInstance().apply {
                    timeInMillis = selectedDateMillis
                    set(Calendar.HOUR_OF_DAY, currentCal.get(Calendar.HOUR_OF_DAY))
                    set(Calendar.MINUTE, currentCal.get(Calendar.MINUTE))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                endMillis = newCal.timeInMillis
                if (endMillis < startMillis) {
                    endMillis = startMillis
                }
                showEndDatePicker = false
            }
        )
    }

    // Start/End Time Pickers are now inline, no dialog triggers needed.

    // Recent Calls Picker Dialog
    if (showRecentCallsDialog) {
        RecentCallsPickerDialog(
            onCallSelected = { number ->
                notesList = notesList.toMutableList().apply {
                    if (activeRecentCallsIndex in indices) {
                        this[activeRecentCallsIndex] = number
                    }
                }
                showRecentCallsDialog = false
            },
            onDismiss = { showRecentCallsDialog = false }
        )
    }

    // Estimate Detail Dialog
    if (showEstimateDetailDialog && selectedEstimateForDetail != null) {
        LocalEstimateViewerDialog(
            estimate = selectedEstimateForDetail!!,
            onDismiss = { showEstimateDetailDialog = false },
            onEditClick = if (!isReadOnly) {
                {
                    showEstimateDetailDialog = false
                    val estimateJson = com.google.gson.Gson().toJson(selectedEstimateForDetail)
                    onNavigateToEstimate("", "", "", "", customerName.trim(), eventId?.toString(), estimateJson)
                }
            } else null
        )
    }

    // 배정 변경 / 맞교환 다이얼로그
    if (showChangeTeamSlotDialog) {
        Dialog(onDismissRequest = { showChangeTeamSlotDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text(
                        text = "배정 팀 및 시간대 변경",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )

                    // 팀 선택
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "팀 선택",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val teamChunks = (0 until slotCount).chunked(3)
                        teamChunks.forEach { chunk ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                chunk.forEach { index ->
                                    val teamIdVal = index + 1
                                    val teamPref = teamPrefsList.getOrNull(index) ?: (TeamConfigs[index].defaultName to TeamConfigs[index].defaultColor)
                                    val teamName = teamPref.first
                                    val teamColor = teamPref.second
                                    val isSelected = tempTeamId == teamIdVal

                                    val containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent

                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(containerColor)
                                            .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                                            .clickable { tempTeamId = teamIdVal }
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(teamColor))
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = teamName,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (chunk.size < 3) {
                                    repeat(3 - chunk.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    // 오전/오후 선택
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "오전/오후 선택",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val amContainerColor = if (tempIsAmSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            val amBorderColor = if (tempIsAmSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(amContainerColor)
                                    .border(1.5.dp, amBorderColor, RoundedCornerShape(12.dp))
                                    .clickable { tempIsAmSelected = !tempIsAmSelected }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "오전",
                                    fontSize = 13.sp,
                                    fontWeight = if (tempIsAmSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (tempIsAmSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            val pmContainerColor = if (tempIsPmSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            val pmBorderColor = if (tempIsPmSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(pmContainerColor)
                                    .border(1.5.dp, pmBorderColor, RoundedCornerShape(12.dp))
                                    .clickable { tempIsPmSelected = !tempIsPmSelected }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "오후",
                                    fontSize = 13.sp,
                                    fontWeight = if (tempIsPmSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (tempIsPmSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // 확인 / 취소 버튼
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showChangeTeamSlotDialog = false },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("취소")
                        }
                        val coroutineScope = rememberCoroutineScope()
                        Button(
                            onClick = {
                                if (tempTeamId == null || (!tempIsAmSelected && !tempIsPmSelected)) {
                                    Toast.makeText(context, "팀과 시간대를 선택해주세요.", Toast.LENGTH_SHORT).show()
                                } else {
                                    val finalSlotPos = when {
                                        tempIsAmSelected && tempIsPmSelected -> "both"
                                        tempIsAmSelected -> "top"
                                        tempIsPmSelected -> "bottom"
                                        else -> "both"
                                    }
                                    val targetTeamId = tempTeamId ?: 1
                                    
                                    val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.KOREAN)
                                    val dateStr = sdfDate.format(Date(startMillis))
                                    
                                    coroutineScope.launch {
                                        val conflicts = viewModel.checkContractConflict(
                                            dateStr = dateStr,
                                            teamId = targetTeamId,
                                            slotPos = finalSlotPos,
                                            excludeEventId = eventId
                                        )
                                        if (conflicts.isNotEmpty()) {
                                            swapTargetEvents = conflicts
                                            swapTargetTeamId = targetTeamId
                                            swapTargetSlotPos = finalSlotPos
                                            isDateSwap = false
                                            val confTitles = conflicts.joinToString(", ") {
                                                it.title.split("\n").firstOrNull()?.trim().orEmpty()
                                            }
                                            swapMessage = "주의: 선택하신 날짜와 팀/시간대에 이미 확정된 일정이 있습니다.\n(기존 일정: $confTitles)\n\n어떤 작업을 수행하시겠습니까?"
                                            showSwapConfirmDialog = true
                                            showChangeTeamSlotDialog = false
                                        } else {
                                            // 충돌 없음 -> 제목 팀명 접두사 자동 치환 및 보류 맞교환 초기화
                                            pendingSwappedEvents = emptyList()
                                            val oldTeamName = teamId?.let { teamPrefsList.getOrNull(it - 1)?.first } ?: ""
                                            val newTeamName = teamPrefsList.getOrNull(targetTeamId - 1)?.first ?: ""
                                            title = replaceTeamPrefix(title, oldTeamName, newTeamName, addIfMissing = true)
                                            teamId = targetTeamId
                                            slotPosition = finalSlotPos
                                            resolveTeamColorHex(targetTeamId, teamPrefsList)?.let {
                                                selectedColorHex = it
                                            }
                                            showChangeTeamSlotDialog = false
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("확인")
                        }
                    }
                }
            }
        }
    }

    // 중복 및 맞교환 처리 다이얼로그
    if (showSwapConfirmDialog && swapTargetEvents.isNotEmpty()) {
        val canSwap = eventId != null && teamId != null
        AlertDialog(
            onDismissRequest = {
                if (isDateSwap && preConflictStartMillis > 0L) {
                    startMillis = preConflictStartMillis
                    endMillis = preConflictEndMillis
                }
                showSwapConfirmDialog = false
                swapTargetEvents = emptyList()
                swapTargetTeamId = null
                swapTargetSlotPos = null
                isDateSwap = false
            },
            title = { Text("배정 중복 발생", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text(swapMessage, color = Color.White.copy(alpha = 0.8f)) },
            confirmButton = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 1. 맞교환 (Swap) — 기존 팀 배정이 있는 편집 일정에서만 노출
                    if (canSwap) {
                        Button(
                            onClick = {
                                val targets = swapTargetEvents
                                val targetTeam = swapTargetTeamId
                                val targetSlot = swapTargetSlotPos
                                val myCurrentTeamId = teamId
                                if (targets.isNotEmpty() && targetTeam != null && targetSlot != null && myCurrentTeamId != null) {
                                    // 이전에 맞교환 보류 상태였다면 최초 원본 자리를 기준으로 교환해 중복 방지
                                    val baseTeamId = if (pendingSwappedEvents.isNotEmpty() && originalEvent?.teamId != null) {
                                        originalEvent!!.teamId!!
                                    } else {
                                        myCurrentTeamId
                                    }
                                    val baseSlotPos = if (pendingSwappedEvents.isNotEmpty() && originalEvent?.slotPosition != null) {
                                        originalEvent!!.slotPosition!!
                                    } else {
                                        slotPosition ?: "both"
                                    }
                                    val baseDateMillis = if (isDateSwap && preConflictStartMillis > 0L) {
                                        if (pendingSwappedEvents.isNotEmpty() && originalEvent != null) {
                                            originalEvent!!.startMillis
                                        } else {
                                            preConflictStartMillis
                                        }
                                    } else {
                                        startMillis
                                    }

                                    val myOldTeamName = teamPrefsList.getOrNull(baseTeamId - 1)?.first ?: ""
                                    val targetOldTeamName = teamPrefsList.getOrNull(targetTeam - 1)?.first ?: ""
                                    val targetNewColorHex = resolveTeamColorHex(baseTeamId, teamPrefsList)
                                    val now = System.currentTimeMillis()

                                    if (isDateSwap && preConflictStartMillis > 0L) {
                                        // ── 날짜 맞교환 (Date Swap) ──
                                        val updatedTargets = targets.map { targetEvent ->
                                            val (movedStart, movedEnd) = moveEventToDateKeepingTime(targetEvent, baseDateMillis)
                                            val newTargetSlot = if (targets.size >= 2 && baseSlotPos == "both") {
                                                targetEvent.slotPosition ?: baseSlotPos
                                            } else {
                                                baseSlotPos
                                            }
                                            val newTargetTitle = replaceTeamPrefix(
                                                currentTitle = targetEvent.title,
                                                oldTeamName = targetOldTeamName,
                                                newTeamName = myOldTeamName,
                                                addIfMissing = false
                                            )
                                            targetEvent.copy(
                                                startMillis = movedStart,
                                                endMillis = movedEnd,
                                                teamId = baseTeamId,
                                                slotPosition = newTargetSlot,
                                                title = newTargetTitle,
                                                colorHex = if (baseTeamId != targetTeam && targetNewColorHex != null) targetNewColorHex else targetEvent.colorHex,
                                                updatedAt = now
                                            )
                                        }
                                        pendingSwappedEvents = updatedTargets

                                        // 내 슬롯도 상대방 슬롯과 일관되게 반영 (1:1 교환 시 상대 슬롯 승계)
                                        if (targets.size == 1) {
                                            targets.first().slotPosition?.takeIf { it.isNotBlank() }?.let {
                                                slotPosition = it
                                            }
                                        }
                                        // 같은 팀 날짜 맞교환 시 팀명 중복 추가 방지 (다른 팀일 때만 치환)
                                        title = replaceTeamPrefix(
                                            currentTitle = title,
                                            oldTeamName = myOldTeamName,
                                            newTeamName = targetOldTeamName,
                                            addIfMissing = false
                                        )
                                    } else {
                                        // ── 팀/시간대 맞교환 (Team/Slot Swap) ──
                                        val updatedTargets = targets.map { targetEvent ->
                                            val (movedStart, movedEnd) = if (pendingSwappedEvents.isNotEmpty() && originalEvent != null) {
                                                moveEventToDateKeepingTime(targetEvent, originalEvent!!.startMillis)
                                            } else {
                                                targetEvent.startMillis to targetEvent.endMillis
                                            }
                                            val newTargetSlot = if (targets.size >= 2 && baseSlotPos == "both") {
                                                targetEvent.slotPosition ?: baseSlotPos
                                            } else {
                                                baseSlotPos
                                            }
                                            val newTargetTitle = replaceTeamPrefix(
                                                currentTitle = targetEvent.title,
                                                oldTeamName = targetOldTeamName,
                                                newTeamName = myOldTeamName,
                                                addIfMissing = false
                                            )
                                            targetEvent.copy(
                                                startMillis = movedStart,
                                                endMillis = movedEnd,
                                                teamId = baseTeamId,
                                                slotPosition = newTargetSlot,
                                                title = newTargetTitle,
                                                colorHex = targetNewColorHex ?: targetEvent.colorHex,
                                                updatedAt = now
                                            )
                                        }
                                        pendingSwappedEvents = updatedTargets

                                        // 나의 타이틀 팀명 접두사를 상대방 팀명으로 변경
                                        title = replaceTeamPrefix(
                                            currentTitle = title,
                                            oldTeamName = myOldTeamName,
                                            newTeamName = targetOldTeamName,
                                            addIfMissing = true
                                        )

                                        // 나의 배정 정보를 업데이트 (로컬 상태)
                                        teamId = targetTeam
                                        slotPosition = targetSlot
                                        resolveTeamColorHex(targetTeam, teamPrefsList)?.let {
                                            selectedColorHex = it
                                        }
                                    }

                                    Toast.makeText(context, "저장 버튼을 누르면 맞교환이 반영됩니다.", Toast.LENGTH_SHORT).show()
                                }
                                showSwapConfirmDialog = false
                                swapTargetEvents = emptyList()
                                swapTargetTeamId = null
                                swapTargetSlotPos = null
                                isDateSwap = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("맞교환 (Swap)", fontWeight = FontWeight.Bold)
                        }
                    }

                    // 2. 동시 배정 (Double-book)
                    Button(
                        onClick = {
                            val targetTeam = swapTargetTeamId
                            val targetSlot = swapTargetSlotPos
                            if (targetTeam != null && targetSlot != null) {
                                pendingSwappedEvents = emptyList()
                                val myOldTeamName = teamId?.let { teamPrefsList.getOrNull(it - 1)?.first } ?: ""
                                val myNewTeamName = teamPrefsList.getOrNull(targetTeam - 1)?.first ?: ""
                                if (!isDateSwap) {
                                    title = replaceTeamPrefix(
                                        currentTitle = title,
                                        oldTeamName = myOldTeamName,
                                        newTeamName = myNewTeamName,
                                        addIfMissing = true
                                    )
                                }
                                teamId = targetTeam
                                slotPosition = targetSlot
                                resolveTeamColorHex(targetTeam, teamPrefsList)?.let {
                                    selectedColorHex = it
                                }
                                Toast.makeText(context, "동시 배정되었습니다.", Toast.LENGTH_SHORT).show()
                            }
                            showSwapConfirmDialog = false
                            swapTargetEvents = emptyList()
                            swapTargetTeamId = null
                            swapTargetSlotPos = null
                            isDateSwap = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB74D)), // Orange accent
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("동시 배정 (Double-book)", color = Color.Black, fontWeight = FontWeight.Bold)
                    }

                    // 3. 취소
                    OutlinedButton(
                        onClick = {
                            if (isDateSwap && preConflictStartMillis > 0L) {
                                startMillis = preConflictStartMillis
                                endMillis = preConflictEndMillis
                            }
                            showSwapConfirmDialog = false
                            swapTargetEvents = emptyList()
                            swapTargetTeamId = null
                            swapTargetSlotPos = null
                            isDateSwap = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("취소", color = Color.White)
                    }
                }
            },
            dismissButton = null,
            containerColor = Color(0xFF1E1045),
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
fun DateButton(millis: Long, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val formatter = SimpleDateFormat("M월 d일 (E)", Locale.KOREAN)
    val label = formatter.format(Date(millis))
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label, 
            fontSize = 12.sp,
            maxLines = 1,
            softWrap = false,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
fun TimeButton(millis: Long, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val formatter = SimpleDateFormat("HH:mm", Locale.KOREAN)
    val label = formatter.format(Date(millis))
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label, 
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
fun MyDatePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit
) {
    val koreanDayNames = listOf("일", "월", "화", "수", "목", "금", "토")
    val today = remember { Calendar.getInstance() }

    val initialCal = remember { Calendar.getInstance().apply { timeInMillis = initialMillis } }
    var selectedYear by remember { mutableStateOf(initialCal.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableStateOf(initialCal.get(Calendar.DAY_OF_MONTH)) }

    // 기준 페이지: 1200 = 현재 달. 각 페이지는 기준에서 +/- 월 수
    val baseYear = initialCal.get(Calendar.YEAR)
    val baseMonth = initialCal.get(Calendar.MONTH)
    val basePage = 1200
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = basePage,
        pageCount = { 2400 }
    )
    val coroutineScope = rememberCoroutineScope()

    // 현재 표시 중인 페이지에서 년/월 계산
    val currentPage = pagerState.currentPage
    val offsetMonths = currentPage - basePage
    val displayCal = remember(currentPage) {
        Calendar.getInstance().apply {
            set(baseYear, baseMonth, 1)
            add(Calendar.MONTH, offsetMonths)
        }
    }
    val displayYear = displayCal.get(Calendar.YEAR)
    val displayMonth = displayCal.get(Calendar.MONTH)

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val cal = Calendar.getInstance().apply {
                    set(selectedYear, selectedMonth, selectedDay, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onDateSelected(cal.timeInMillis)
            }) { Text("선택", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        },
        title = null,
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {

                // ── 월 네비게이션 헤더 ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                        }
                    }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "이전 달")
                    }
                    Text(
                        text = "${displayYear}년 ${displayMonth + 1}월",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "다음 달")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // ── 요일 헤더 ──
                Row(modifier = Modifier.fillMaxWidth()) {
                    koreanDayNames.forEachIndexed { idx, day ->
                        Text(
                            text = day,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = when (idx) {
                                0 -> Color(0xFFE53935)
                                6 -> Color(0xFF1E88E5)
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // ── 스와이프 달력 그리드 ──
                androidx.compose.foundation.pager.HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) { page ->
                    val offsetM = page - basePage
                    val pageCal = remember(page) {
                        Calendar.getInstance().apply {
                            set(baseYear, baseMonth, 1)
                            add(Calendar.MONTH, offsetM)
                        }
                    }
                    val pYear = pageCal.get(Calendar.YEAR)
                    val pMonth = pageCal.get(Calendar.MONTH)
                    val firstDayOfWeek = (pageCal.get(Calendar.DAY_OF_WEEK) - 1)
                    val daysInMonth = pageCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val totalCells = firstDayOfWeek + daysInMonth
                    val rows = (totalCells + 6) / 7

                    Column(modifier = Modifier.fillMaxWidth()) {
                        for (row in 0 until rows) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (col in 0 until 7) {
                                    val dayNum = row * 7 + col - firstDayOfWeek + 1
                                    if (dayNum < 1 || dayNum > daysInMonth) {
                                        Box(modifier = Modifier.weight(1f).height(38.dp))
                                    } else {
                                        val isSelected = dayNum == selectedDay &&
                                                pMonth == selectedMonth &&
                                                pYear == selectedYear
                                        val isToday = dayNum == today.get(Calendar.DAY_OF_MONTH) &&
                                                pMonth == today.get(Calendar.MONTH) &&
                                                pYear == today.get(Calendar.YEAR)

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .padding(2.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isSelected -> MaterialTheme.colorScheme.primary
                                                        isToday -> MaterialTheme.colorScheme.primaryContainer
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .clickable {
                                                    selectedDay = dayNum
                                                    selectedMonth = pMonth
                                                    selectedYear = pYear
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                fontSize = 14.sp,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    isToday -> MaterialTheme.colorScheme.primary
                                                    col == 0 -> Color(0xFFE53935)
                                                    col == 6 -> Color(0xFF1E88E5)
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

// MyTimePickerDialog has been replaced by inline WheelTimePicker inside Period Selectors Card.

@Composable
fun WheelTimePicker(
    initialHour: Int,
    initialMinute: Int,
    modifier: Modifier = Modifier,
    onTimeChanged: (Int, Int) -> Unit
) {
    // 24시간제: 0~23
    val hourList = (0..23).map { String.format("%02d", it) }
    val minuteList = listOf("00", "10", "20", "30", "40", "50")

    val initialHourIndex = initialHour.coerceIn(0, 23)

    // Map initialMinute to the nearest 10 minutes step (00, 10, 20, 30, 40, 50)
    val roundedMinute = ((initialMinute + 5) / 10 * 10) % 60
    val initialMinuteIndex = roundedMinute / 10

    var selectedHourIndex by remember { mutableStateOf(initialHourIndex) }
    var selectedMinuteIndex by remember { mutableStateOf(initialMinuteIndex) }

    LaunchedEffect(selectedHourIndex, selectedMinuteIndex) {
        val hour = selectedHourIndex
        val minute = minuteList[selectedMinuteIndex].toInt()
        onTimeChanged(hour, minute)
    }

    Row(
        modifier = modifier
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        WheelPicker(
            items = hourList,
            initialIndex = initialHourIndex,
            onIndexSelected = { selectedHourIndex = it },
            modifier = Modifier.weight(1f)
        )
        Text(
            text = ":",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        WheelPicker(
            items = minuteList,
            initialIndex = initialMinuteIndex,
            onIndexSelected = { selectedMinuteIndex = it },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun WheelPicker(
    items: List<String>,
    initialIndex: Int,
    onIndexSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    visibleItemsCount: Int = 5,
    itemHeight: androidx.compose.ui.unit.Dp = 48.dp
) {
    val lazyListState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState)

    val selectedIndex by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex
        }
    }

    LaunchedEffect(initialIndex) {
        if (initialIndex in items.indices && initialIndex != lazyListState.firstVisibleItemIndex) {
            lazyListState.scrollToItem(initialIndex)
        }
    }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex in items.indices) {
            onIndexSelected(selectedIndex)
        }
    }

    val verticalPadding = itemHeight * ((visibleItemsCount - 1) / 2)

    Box(
        modifier = modifier.height(itemHeight * visibleItemsCount),
        contentAlignment = Alignment.Center
    ) {
        // Selection capsule styling (Samsung One UI style)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(8.dp)
                )
        )

        LazyColumn(
            state = lazyListState,
            flingBehavior = snapFlingBehavior,
            contentPadding = PaddingValues(vertical = verticalPadding),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(items.size) { index ->
                val indexDiff = abs(index - selectedIndex)
                val alpha = when (indexDiff) {
                    0 -> 1.0f
                    1 -> 0.5f
                    2 -> 0.2f
                    else -> 0.0f
                }
                val scale = when (indexDiff) {
                    0 -> 1.15f
                    1 -> 1.0f
                    2 -> 0.85f
                    else -> 0.7f
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = items[index],
                        fontSize = 20.sp,
                        fontWeight = if (indexDiff == 0) FontWeight.Bold else FontWeight.Medium,
                        color = if (indexDiff == 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.graphicsLayer {
                            this.alpha = alpha
                            this.scaleX = scale
                            this.scaleY = scale
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PhoneInputField(
    value: String,
    onValueChange: (String) -> Unit,
    isReadOnly: Boolean,
    focusManager: androidx.compose.ui.focus.FocusManager,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = false,
        enabled = !isReadOnly,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Default
        ),
        keyboardActions = KeyboardActions(
            onDone = { focusManager.clearFocus() }
        ),
        textStyle = androidx.compose.ui.text.TextStyle(
            fontSize = 15.sp,
            color = if (isReadOnly) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier.fillMaxWidth()
    )
}

fun resolveTeamColorHex(
    targetTeamId: Int,
    teamPrefsList: List<Pair<String, Long>>
): String? {
    val colorLong = teamPrefsList.getOrNull(targetTeamId - 1)?.second
    return when {
        colorLong != null -> String.format("#%08X", colorLong)
        targetTeamId == 1 -> "#FF4CAF50"
        targetTeamId == 2 -> "#FFFFEB3B"
        else -> null
    }
}

fun replaceTeamPrefix(
    currentTitle: String,
    oldTeamName: String,
    newTeamName: String,
    addIfMissing: Boolean
): String {
    if (oldTeamName == newTeamName) return currentTitle
    if (oldTeamName.isNotEmpty() && currentTitle.startsWith("$oldTeamName.")) {
        return currentTitle.replaceFirst(
            "$oldTeamName.",
            if (newTeamName.isNotEmpty()) "$newTeamName." else ""
        )
    }
    if (oldTeamName.isNotEmpty() && currentTitle.startsWith("$oldTeamName ")) {
        return currentTitle.replaceFirst(
            "$oldTeamName ",
            if (newTeamName.isNotEmpty()) "$newTeamName " else ""
        )
    }
    val dotIndex = currentTitle.indexOf('.')
    if (dotIndex in 1..10 && newTeamName.isNotEmpty()) {
        return newTeamName + currentTitle.substring(dotIndex)
    }
    return if (addIfMissing && newTeamName.isNotEmpty()) {
        "$newTeamName. $currentTitle"
    } else {
        currentTitle
    }
}

fun moveEventToDateKeepingTime(event: Event, targetDateMillis: Long): Pair<Long, Long> {
    val targetCal = Calendar.getInstance().apply { timeInMillis = targetDateMillis }
    val targetYear = targetCal.get(Calendar.YEAR)
    val targetMonth = targetCal.get(Calendar.MONTH)
    val targetDay = targetCal.get(Calendar.DAY_OF_MONTH)

    if (event.isAllDay) {
        val origStartCal = Calendar.getInstance().apply {
            timeInMillis = event.startMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val origEndCal = Calendar.getInstance().apply {
            timeInMillis = event.endMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daySpan = ((origEndCal.timeInMillis - origStartCal.timeInMillis) / (24 * 60 * 60 * 1000L))
            .toInt()
            .coerceAtLeast(0)

        val newStartCal = Calendar.getInstance().apply {
            set(targetYear, targetMonth, targetDay, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val newEndCal = Calendar.getInstance().apply {
            timeInMillis = newStartCal.timeInMillis
            add(Calendar.DAY_OF_YEAR, daySpan)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return newStartCal.timeInMillis to newEndCal.timeInMillis
    } else {
        val origStartCal = Calendar.getInstance().apply { timeInMillis = event.startMillis }
        val duration = (event.endMillis - event.startMillis).coerceAtLeast(0L)
        val newStartCal = Calendar.getInstance().apply {
            set(
                targetYear,
                targetMonth,
                targetDay,
                origStartCal.get(Calendar.HOUR_OF_DAY),
                origStartCal.get(Calendar.MINUTE),
                origStartCal.get(Calendar.SECOND)
            )
            set(Calendar.MILLISECOND, origStartCal.get(Calendar.MILLISECOND))
        }
        return newStartCal.timeInMillis to (newStartCal.timeInMillis + duration)
    }
}

fun hasEventSubstantiallyChanged(orig: Event, newEvent: Event): Boolean {
    // 1. Title & Customer Name
    if (orig.title.trim() != newEvent.title.trim()) return true
    if (orig.customerName.trim() != newEvent.customerName.trim()) return true

    // 2. Dates & Times
    if (orig.isAllDay != newEvent.isAllDay) return true
    if (newEvent.isAllDay) {
        val cal1 = Calendar.getInstance().apply { timeInMillis = orig.startMillis }
        val cal2 = Calendar.getInstance().apply { timeInMillis = newEvent.startMillis }
        if (cal1.get(Calendar.YEAR) != cal2.get(Calendar.YEAR) ||
            cal1.get(Calendar.DAY_OF_YEAR) != cal2.get(Calendar.DAY_OF_YEAR)) return true

        val calEnd1 = Calendar.getInstance().apply { timeInMillis = orig.endMillis }
        val calEnd2 = Calendar.getInstance().apply { timeInMillis = newEvent.endMillis }
        if (calEnd1.get(Calendar.YEAR) != calEnd2.get(Calendar.YEAR) ||
            calEnd1.get(Calendar.DAY_OF_YEAR) != calEnd2.get(Calendar.DAY_OF_YEAR)) return true
    } else {
        if (kotlin.math.abs(orig.startMillis - newEvent.startMillis) >= 1000L) return true
        if (kotlin.math.abs(orig.endMillis - newEvent.endMillis) >= 1000L) return true
    }

    // 3. Location (normalize empty trailing parts)
    val normOrigLoc = orig.location.split("|||").map { it.trim() }.dropLastWhile { it.isEmpty() }.joinToString("|||")
    val normNewLoc = newEvent.location.split("|||").map { it.trim() }.dropLastWhile { it.isEmpty() }.joinToString("|||")
    if (normOrigLoc != normNewLoc) return true

    // 4. Notes (normalize non-blank lines)
    val normOrigNotes = orig.notes.split("|||").map { it.trim() }.filter { it.isNotEmpty() }.joinToString("|||")
    val normNewNotes = newEvent.notes.split("|||").map { it.trim() }.filter { it.isNotEmpty() }.joinToString("|||")
    if (normOrigNotes != normNewNotes) return true

    // 5. Category & Color
    if (orig.calendarId != newEvent.calendarId) return true
    val origColor = (orig.colorHex ?: "").uppercase()
    val newColor = (newEvent.colorHex ?: "").uppercase()
    if (origColor.isNotEmpty() && newColor.isNotEmpty() && origColor != newColor) return true

    // 6. Other flags
    if (orig.repeatType != newEvent.repeatType) return true
    if (orig.reminderMinutes != newEvent.reminderMinutes) return true
    if (orig.isCompleted != newEvent.isCompleted) return true
    if ((orig.linkedEstimateId ?: "") != (newEvent.linkedEstimateId ?: "")) return true
    if (orig.teamId != newEvent.teamId) return true
    if ((orig.slotPosition ?: "") != (newEvent.slotPosition ?: "")) return true

    return false
}

