package com.example.danallacalendar.estimate

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.danallacalendar.data.EstimatePdf
import com.example.danallacalendar.data.EstimatePdfDao
import com.example.danallacalendar.data.local.UserPreferences
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import java.io.File

sealed class SaveState {
    object Idle : SaveState()
    object Loading : SaveState()
    object Success : SaveState()
    data class Error(val message: String) : SaveState()
}

@HiltViewModel
class EstimateViewModel @Inject constructor(
    private val repository: EstimateRepository,
    private val estimatePdfDao: EstimatePdfDao,
    private val savedStateHandle: SavedStateHandle,
    private val userPreferences: UserPreferences,
    private val calendarRepository: com.example.danallacalendar.data.repository.CalendarRepository,
    private val firestore: com.google.firebase.firestore.FirebaseFirestore
) : ViewModel() {

    var isSaved = false

    // Form fields
    val customerName = MutableStateFlow("")
    val phoneNumber = MutableStateFlow("")
    val departure = MutableStateFlow("")
    val destination = MutableStateFlow("")
    val departureFloorType = MutableStateFlow("")
    val destinationFloorType = MutableStateFlow("")
    val moveDate = MutableStateFlow("")
    val moveType = MutableStateFlow("가정이사")
    val cargoSize = MutableStateFlow("중")
    val amount = MutableStateFlow("")
    val memo = MutableStateFlow("")
    val estimateDate = MutableStateFlow("")
    val startTime = MutableStateFlow("07시 00분")
    val visitDate = MutableStateFlow(SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(java.util.Date()))
    val moveInfo = MutableStateFlow("포장이사")
    val totalVolume = MutableStateFlow("")
    val workersM = MutableStateFlow("4")
    val workersF = MutableStateFlow("1")
    val laddersStartFloor = MutableStateFlow("")
    val laddersStartCost = MutableStateFlow("")
    val laddersEndFloor = MutableStateFlow("")
    val laddersEndCost = MutableStateFlow("")
    val extraTruck = MutableStateFlow("")
    val moveCost = MutableStateFlow("")
    val totalCost = MutableStateFlow("")
    val deposit = MutableStateFlow("10")
    val balance = MutableStateFlow("")
    val optionCost = MutableStateFlow("")
    val outDate = MutableStateFlow("미정")
    val moveCostOut = MutableStateFlow("")
    val balanceOut = MutableStateFlow("")
    val storageCost = MutableStateFlow("")

    // Room-specific cargo items: Map<SpaceName, Map<ItemName, Count>>
    private val _roomItems = MutableStateFlow<Map<String, Map<String, Int>>>(emptyMap())
    val roomItems = _roomItems.asStateFlow()

    // Room volumes map: Map<SpaceName, String>
    private val _roomVolumes = MutableStateFlow<Map<String, String>>(emptyMap())
    val roomVolumes = _roomVolumes.asStateFlow()

    fun updateRoomVolume(space: String, volume: String) {
        val current = _roomVolumes.value.toMutableMap()
        if (volume.isBlank()) {
            current.remove(space)
        } else {
            current[space] = volume
        }
        _roomVolumes.value = current
        debounceAutoSave()
    }

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState = _saveState.asStateFlow()

    // 구글 드라이브 업로드 진행 중 여부 (나가기 버튼 로딩 표시용)
    private val _isDriveUploading = MutableStateFlow(false)
    val isDriveUploading = _isDriveUploading.asStateFlow()

    private var estimateId: String = ""
    private var copiedScheduleId: String? = null

    // 텍스트 입력 debounce용: 빠른 타이핑/한글 IME 조합 중 중복 저장 방지
    private var debounceJob: Job? = null

    /**
     * 텍스트 필드 입력 시 호출하는 debounce 자동저장.
     * 마지막 호출 후 400ms 이내에 새 호출이 오면 이전 저장을 취소하고 다시 대기합니다.
     * 한글 IME 조합 문자 중복 저장 문제를 방지합니다.
     */
    fun debounceAutoSave() {
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(400L)
            autoSaveToFirestore()
        }
    }

    val copyFromEstimateJson: String?
        get() {
            val json = savedStateHandle.get<String>("copyFromEstimateJson")
            return if (json.isNullOrBlank() || json == "null") null else json
        }

    val isCopyMode: Boolean
        get() = copyFromEstimateJson != null

    var originalMoveInfo: String? = null
        private set

    init {
        // 기존 견적서 복사 처리 인자 획득
        val copyFromEstimateJson = savedStateHandle.get<String>("copyFromEstimateJson")
        val isCopyMode = !copyFromEstimateJson.isNullOrBlank() && copyFromEstimateJson != "null"

        // 복사 모드가 아닐 때만 오늘 날짜로 초기화 (복사 모드에서는 loadAndCopyEstimateFromJson이 직접 설정)
        if (!isCopyMode) {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(java.util.Date())
            estimateDate.value = today
        }

        if (!isCopyMode) {
            // 캘린더 일정 연동 인자 파싱 및 바인딩 (복사 모드가 아닐 때만 적용)
            try {
                val argMoveDate = savedStateHandle.get<String>("moveDate")
                val argDeparture = savedStateHandle.get<String>("departure")
                val argDestination = savedStateHandle.get<String>("destination")
                val argPhone = savedStateHandle.get<String>("phone")
                val argCustomerName = savedStateHandle.get<String>("customerName")

                val decodeParam = { value: String? ->
                    if (value == null) ""
                    else {
                        try {
                            java.net.URLDecoder.decode(value, "UTF-8")
                        } catch (e: Exception) {
                            value
                        }
                    }
                }

                if (!isCopyMode) {
                    if (!argMoveDate.isNullOrBlank()) {
                        moveDate.value = decodeParam(argMoveDate)
                    }
                    if (!argDeparture.isNullOrBlank()) {
                        departure.value = decodeParam(argDeparture)
                    }
                    if (!argDestination.isNullOrBlank()) {
                        destination.value = decodeParam(argDestination)
                    }
                    if (!argPhone.isNullOrBlank()) {
                        phoneNumber.value = decodeParam(argPhone)
                    }
                    if (!argCustomerName.isNullOrBlank()) {
                        val decodedName = decodeParam(argCustomerName).trim()
                        if (decodedName.isNotBlank()) {
                            customerName.value = decodedName
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("EstimateViewModel", "Error decoding navigation arguments", e)
            }
        }

        // 기존 견적서 복사 처리
        android.util.Log.d("EstimateViewModel", "[COPY] copyFromEstimateJson parameter received: ${copyFromEstimateJson?.length ?: 0} chars, isCopyMode = $isCopyMode")
        if (isCopyMode) {
            loadAndCopyEstimateFromJson(copyFromEstimateJson!!)
            val argCustomerName = savedStateHandle.get<String>("customerName")
            if (customerName.value.isBlank() && !argCustomerName.isNullOrBlank()) {
                val decodedName = try {
                    java.net.URLDecoder.decode(argCustomerName, "UTF-8").trim()
                } catch (e: Exception) {
                    argCustomerName.trim()
                }
                if (decodedName.isNotBlank()) {
                    customerName.value = decodedName
                }
            }
        }
    }

    private fun loadAndCopyEstimateFromJson(estimateJson: String) {
        try {
            android.util.Log.d("EstimateViewModel", "[COPY] Decoding and parsing estimateJson directly (Synchronously)...")
            val decodedJson = try {
                java.net.URLDecoder.decode(estimateJson, "UTF-8")
            } catch (e: Exception) {
                estimateJson
            }

            val gson = com.google.gson.Gson()
            val originalEstimate = gson.fromJson(decodedJson, Estimate::class.java)
            android.util.Log.d("EstimateViewModel", "[COPY] Deserialized originalEstimate: ${originalEstimate.customerName}, phone: ${originalEstimate.phoneNumber}")

            // 모든 텍스트/입력 필드를 우선 빈 값으로 안전하게 초기화 (기존 값 누적 방지)
            customerName.value = ""
            phoneNumber.value = ""
            departure.value = ""
            destination.value = ""
            departureFloorType.value = ""
            destinationFloorType.value = ""
            moveDate.value = ""
            moveType.value = "가정이사"
            cargoSize.value = "중"
            amount.value = ""
            memo.value = ""
            estimateDate.value = ""
            startTime.value = "07시 00분"
            visitDate.value = ""
            moveInfo.value = "포장이사"
            outDate.value = "미정"
            moveCostOut.value = ""
            balanceOut.value = ""
            storageCost.value = ""
            totalVolume.value = ""
            workersM.value = "4"
            workersF.value = "1"
            laddersStartFloor.value = ""
            laddersStartCost.value = ""
            laddersEndFloor.value = ""
            laddersEndCost.value = ""
            extraTruck.value = ""
            moveCost.value = ""
            totalCost.value = ""
            deposit.value = "10"
            balance.value = ""
            optionCost.value = ""

            // UI 필드 복사 (ID는 기존 수정을 위해 originalEstimate.id 세팅)
            estimateId = originalEstimate.id 
            copiedScheduleId = originalEstimate.scheduleId
            originalMoveInfo = originalEstimate.moveInfo.ifBlank { originalEstimate.moveType }
                .trim()
                .takeIf { it.isNotBlank() }
            customerName.value = originalEstimate.customerName
            phoneNumber.value = originalEstimate.phoneNumber
            departure.value = originalEstimate.departure
            destination.value = originalEstimate.destination
            departureFloorType.value = originalEstimate.departureFloorType
            destinationFloorType.value = originalEstimate.destinationFloorType
            moveDate.value = originalEstimate.moveDate
            moveType.value = originalEstimate.moveType
            cargoSize.value = originalEstimate.cargoSize
            amount.value = if (originalEstimate.amount > 0) originalEstimate.amount.toString() else ""
            memo.value = originalEstimate.memo
            estimateDate.value = originalEstimate.estimateDate
            startTime.value = originalEstimate.startTime
            visitDate.value = originalEstimate.visitDate
            moveInfo.value = originalEstimate.moveInfo
            totalVolume.value = originalEstimate.totalVolume
            workersM.value = originalEstimate.workersM
            workersF.value = originalEstimate.workersF
            laddersStartFloor.value = originalEstimate.laddersStartFloor
            laddersStartCost.value = originalEstimate.laddersStartCost
            laddersEndFloor.value = originalEstimate.laddersEndFloor
            laddersEndCost.value = originalEstimate.laddersEndCost
            extraTruck.value = originalEstimate.extraTruck
            moveCost.value = originalEstimate.moveCost
            totalCost.value = originalEstimate.totalCost
            deposit.value = originalEstimate.deposit.ifBlank { "10" }
            balance.value = originalEstimate.balance
            optionCost.value = originalEstimate.optionCost
            outDate.value = originalEstimate.outDate.ifBlank { "미정" }
            moveCostOut.value = originalEstimate.moveCostOut
            balanceOut.value = originalEstimate.balanceOut
            storageCost.value = originalEstimate.storageCost

            // roomItems 복사 (Long -> Int 변환)
            val convertedItems = originalEstimate.roomItems.mapValues { (_, innerMap) ->
                innerMap.mapValues { (_, value) -> value.toInt() }
            }
            _roomItems.value = convertedItems
            _roomVolumes.value = originalEstimate.roomVolumes
            android.util.Log.d("EstimateViewModel", "[COPY] All fields assigned synchronously successfully.")

            // 복제본 생성 시점에 Firestore에 바로 자동 저장하여 새로운 ID 획득
            autoSaveToFirestore()
        } catch (e: Exception) {
            android.util.Log.e("EstimateViewModel", "[COPY] Failed to parse and copy estimate from JSON", e)
        }
    }

    fun updateItemCount(space: String, item: String, count: Int) {
        val current = _roomItems.value.toMutableMap()
        val spaceMap = current[space]?.toMutableMap() ?: mutableMapOf()
        if (count <= 0) {
            spaceMap.remove(item)
        } else {
            spaceMap[item] = count
        }
        if (spaceMap.isEmpty()) {
            current.remove(space)
        } else {
            current[space] = spaceMap
        }
        _roomItems.value = current
        debounceAutoSave()
    }

    fun renameSpace(oldName: String, newName: String) {
        if (oldName == newName || newName.isBlank()) return
        val current = _roomItems.value.toMutableMap()
        val spaceMap = current.remove(oldName)
        if (spaceMap != null) {
            current[newName] = spaceMap
        }
        _roomItems.value = current

        val currentVols = _roomVolumes.value.toMutableMap()
        val vol = currentVols.remove(oldName)
        if (vol != null) {
            currentVols[newName] = vol
        }
        _roomVolumes.value = currentVols

        debounceAutoSave()
    }

    fun formatRoomItemsSummary(): String {
        val sb = StringBuilder()
        _roomItems.value.forEach { (space, items) ->
            if (items.isNotEmpty()) {
                sb.append("[$space] ")
                val itemsStr = items.map { "${it.key}:${it.value}개" }.joinToString(", ")
                sb.append(itemsStr).append("\n")
            }
        }
        return sb.toString().trim()
    }

    // 소수점 1자리까지 허용하는 금액 입력 정제
    fun sanitizeDecimalCost(input: String, allowNegative: Boolean = false): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder()
        var hasDot = false
        var decimalsCount = 0
        for (i in input.indices) {
            val c = input[i]
            when {
                c == '-' && allowNegative && sb.isEmpty() -> sb.append(c)
                c.isDigit() -> {
                    if (hasDot) {
                        if (decimalsCount < 1) {
                            sb.append(c)
                            decimalsCount++
                        }
                    } else {
                        sb.append(c)
                    }
                }
                c == '.' && !hasDot -> {
                    hasDot = true
                    if (sb.isEmpty() || (sb.length == 1 && sb[0] == '-')) {
                        sb.append('0')
                    }
                    sb.append('.')
                }
            }
        }
        return sb.toString()
    }

    // 소수점 1자리 반올림 포맷 (정수면 소수점 생략)
    private fun formatCostValue(value: Double): String {
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        return if (rounded == kotlin.math.truncate(rounded)) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }

    // 이사비용 또는 옵션비용 변경 시 총비용 및 잔금 자동계산 (이사비용 변경 시 계약금 10% 자동입력)
    fun onMoveCostOrOptionChanged(updateDeposit: Boolean = false) {
        val move = moveCost.value.toDoubleOrNull() ?: 0.0
        val moveOut = if (moveInfo.value == "보관이사") moveCostOut.value.toDoubleOrNull() ?: 0.0 else 0.0
        val moveTotal = move + moveOut
        if (updateDeposit) {
            deposit.value = if (moveTotal > 0.0) formatCostValue(moveTotal * 0.1) else ""
        }
        val option = optionCost.value.toDoubleOrNull() ?: 0.0
        val total = moveTotal + option
        totalCost.value = if (total > 0.0) formatCostValue(total) else ""
        // 잔금 자동계산
        val depositVal = deposit.value.toDoubleOrNull() ?: 0.0
        val remaining = if (total > 0.0) total - depositVal else 0.0
        if (moveInfo.value == "보관이사") {
            val half = remaining / 2.0
            balance.value = if (total > 0.0) formatCostValue(half) else ""
            balanceOut.value = if (total > 0.0) formatCostValue(half) else ""
        } else {
            balance.value = if (total > 0.0) formatCostValue(remaining) else ""
        }
    }

    // 계약금 또는 총비용 변경 시 잔금 자동계산
    fun onDepositChanged() {
        val total = totalCost.value.toDoubleOrNull() ?: 0.0
        val dep = deposit.value.toDoubleOrNull() ?: 0.0
        val remaining = if (total > 0.0) total - dep else 0.0
        if (moveInfo.value == "보관이사") {
            val half = remaining / 2.0
            balance.value = if (total > 0.0) formatCostValue(half) else ""
            balanceOut.value = if (total > 0.0) formatCostValue(half) else ""
        } else {
            balance.value = if (total > 0.0) formatCostValue(remaining) else ""
        }
    }

    // 이사 종류 변경 시 계약금/보관료/메모 기본값 설정
    fun onMoveInfoChanged() {
        val isStoring = moveInfo.value == "보관이사"
        
        // 만약 복사/수정 모드(isCopyMode)이거나 기존 값이 이미 채워져 있다면 초기화를 스킵합니다.
        if (!isCopyMode) {
            deposit.value = if (isStoring) "20" else "10"
            storageCost.value = if (isStoring) "20" else ""
            memo.value = if (isStoring) " - 보관료는 별도이며 출고일에 잔금과 함께 추가로 계산됩니다." else ""
        } else {
            // 복사/수정 모드여도 기존 값이 완전히 비어있는 경우에만 기본값을 적용해 줍니다.
            if (deposit.value.isBlank()) {
                deposit.value = if (isStoring) "20" else "10"
            }
            if (isStoring) {
                if (storageCost.value.isBlank()) {
                    storageCost.value = "20"
                }
                if (memo.value.isBlank()) {
                    memo.value = " - 보관료는 별도이며 출고일에 잔금과 함께 추가로 계산됩니다."
                }
            }
        }
        onDepositChanged()
    }

    // 출발지사다리 금액 또는 도착지사다리 금액 변경 시 옵션비용 자동계산
    fun onLadderCostChanged() {
        val start = laddersStartCost.value.toDoubleOrNull() ?: 0.0
        val end = laddersEndCost.value.toDoubleOrNull() ?: 0.0
        val option = start + end
        optionCost.value = if (option > 0.0) formatCostValue(option) else ""
        // 옵션비용 변경됐으니 총비용/잔금도 연쇄 자동계산
        onMoveCostOrOptionChanged(updateDeposit = false)
    }

    private fun convertRoomItemsToLong(map: Map<String, Map<String, Int>>): Map<String, Map<String, Long>> {
        return map.mapValues { (_, innerMap) ->
            innerMap.mapValues { (_, value) -> value.toLong() }
        }
    }

    /** 현재 ViewModel 상태를 Estimate 객체로 빌드합니다. (인쇄/재생성 용도) */
    fun buildCurrentEstimate(): Estimate {
        return Estimate(
            id = estimateId,
            customerName = customerName.value,
            phoneNumber = phoneNumber.value,
            departure = departure.value,
            destination = destination.value,
            departureFloorType = departureFloorType.value,
            destinationFloorType = destinationFloorType.value,
            moveDate = moveDate.value,
            moveType = moveType.value,
            cargoSize = cargoSize.value,
            amount = amount.value.toLongOrNull() ?: 0L,
            memo = memo.value.trim(),
            estimateDate = estimateDate.value,
            startTime = startTime.value,
            visitDate = visitDate.value,
            moveInfo = moveInfo.value,
            totalVolume = totalVolume.value,
            workersM = workersM.value,
            workersF = workersF.value,
            laddersStartFloor = laddersStartFloor.value,
            laddersStartCost = laddersStartCost.value,
            laddersEndFloor = laddersEndFloor.value,
            laddersEndCost = laddersEndCost.value,
            extraTruck = extraTruck.value,
            moveCost = moveCost.value,
            totalCost = totalCost.value,
            deposit = deposit.value,
            balance = balance.value,
            optionCost = optionCost.value,
            roomItems = convertRoomItemsToLong(roomItems.value),
            roomVolumes = roomVolumes.value,
            outDate = outDate.value,
            moveCostOut = moveCostOut.value,
            balanceOut = balanceOut.value,
            storageCost = storageCost.value,
            scheduleId = savedStateHandle.get<String>("scheduleId") ?: copiedScheduleId
        )
    }

    fun getDraftEstimateJson(): String {
        return userPreferences.getDraftEstimateJson()
    }

    fun clearDraftEstimate() {
        userPreferences.setDraftEstimateJson("")
    }

    fun loadDraftEstimate(draftJson: String) {
        try {
            val gson = com.google.gson.Gson()
            val originalEstimate = gson.fromJson(draftJson, Estimate::class.java)

            customerName.value = originalEstimate.customerName
            phoneNumber.value = originalEstimate.phoneNumber
            departure.value = originalEstimate.departure
            destination.value = originalEstimate.destination
            departureFloorType.value = originalEstimate.departureFloorType
            destinationFloorType.value = originalEstimate.destinationFloorType
            moveDate.value = originalEstimate.moveDate
            moveType.value = originalEstimate.moveType
            cargoSize.value = originalEstimate.cargoSize
            amount.value = if (originalEstimate.amount > 0) originalEstimate.amount.toString() else ""
            memo.value = originalEstimate.memo
            estimateDate.value = originalEstimate.estimateDate
            startTime.value = originalEstimate.startTime
            visitDate.value = originalEstimate.visitDate
            moveInfo.value = originalEstimate.moveInfo
            totalVolume.value = originalEstimate.totalVolume
            workersM.value = originalEstimate.workersM
            workersF.value = originalEstimate.workersF
            laddersStartFloor.value = originalEstimate.laddersStartFloor
            laddersStartCost.value = originalEstimate.laddersStartCost
            laddersEndFloor.value = originalEstimate.laddersEndFloor
            laddersEndCost.value = originalEstimate.laddersEndCost
            extraTruck.value = originalEstimate.extraTruck
            moveCost.value = originalEstimate.moveCost
            totalCost.value = originalEstimate.totalCost
            deposit.value = originalEstimate.deposit.ifBlank { "10" }
            balance.value = originalEstimate.balance
            optionCost.value = originalEstimate.optionCost
            outDate.value = originalEstimate.outDate.ifBlank { "미정" }
            moveCostOut.value = originalEstimate.moveCostOut
            balanceOut.value = originalEstimate.balanceOut
            storageCost.value = originalEstimate.storageCost

            val convertedItems = originalEstimate.roomItems.mapValues { (_, innerMap) ->
                innerMap.mapValues { (_, value) -> value.toInt() }
            }
            _roomItems.value = convertedItems
            _roomVolumes.value = originalEstimate.roomVolumes
            estimateId = originalEstimate.id
            copiedScheduleId = originalEstimate.scheduleId
            android.util.Log.d("EstimateViewModel", "Draft loaded successfully: customerName=${originalEstimate.customerName}")
        } catch (e: Exception) {
            android.util.Log.e("EstimateViewModel", "Failed to load draft estimate", e)
        }
    }

    fun autoSaveToFirestore() {
        try {
            val current = buildCurrentEstimate()
            val gson = com.google.gson.Gson()
            val json = gson.toJson(current)
            userPreferences.setDraftEstimateJson(json)
            android.util.Log.d("EstimateViewModel", "Draft auto-saved locally successfully.")
        } catch (e: Exception) {
            android.util.Log.e("EstimateViewModel", "Failed to auto-save draft locally", e)
        }
    }

    fun saveEstimate(context: android.content.Context, onCompleted: (smsBody: String, pdfPath: String?) -> Unit) {
        android.util.Log.d("EstimateViewModel", "[LOG] saveEstimate function entered")
        val amt = amount.value.toLongOrNull() ?: 0L
        val formattedCargo = formatRoomItemsSummary()
        val actualMemo = memo.value.trim()

        val scheduleIdParam = savedStateHandle.get<String>("scheduleId")
        val resolvedScheduleId = scheduleIdParam.takeIf { !it.isNullOrBlank() } ?: copiedScheduleId

        val estimate = Estimate(
            id = estimateId,
            customerName = customerName.value,
            phoneNumber = phoneNumber.value,
            departure = departure.value,
            destination = destination.value,
            departureFloorType = departureFloorType.value,
            destinationFloorType = destinationFloorType.value,
            moveDate = moveDate.value,
            moveType = moveType.value,
            cargoSize = cargoSize.value,
            amount = amt,
            memo = actualMemo,
            estimateDate = estimateDate.value,
            startTime = startTime.value,
            visitDate = visitDate.value,
            moveInfo = moveInfo.value,
            totalVolume = totalVolume.value,
            workersM = workersM.value,
            workersF = workersF.value,
            laddersStartFloor = laddersStartFloor.value,
            laddersStartCost = laddersStartCost.value,
            laddersEndFloor = laddersEndFloor.value,
            laddersEndCost = laddersEndCost.value,
            extraTruck = extraTruck.value,
            moveCost = moveCost.value,
            totalCost = totalCost.value,
            deposit = deposit.value,
            balance = balance.value,
            optionCost = optionCost.value,
            roomItems = convertRoomItemsToLong(roomItems.value),
            roomVolumes = roomVolumes.value,
            outDate = outDate.value,
            moveCostOut = moveCostOut.value,
            balanceOut = balanceOut.value,
            storageCost = storageCost.value,
            scheduleId = resolvedScheduleId
        )

        _saveState.value = SaveState.Loading

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val finalEstimate: Estimate
                if (userPreferences.isShareEnabled()) {
                    android.util.Log.d("EstimateViewModel", "[LOG] [THREAD: ${Thread.currentThread().name}] Step 1: Saving to Firestore starting...")
                    // 1. Save to Firestore under room collection path
                    val savedId = repository.saveToFirestore(estimate)
                    android.util.Log.d("EstimateViewModel", "[LOG] [THREAD: ${Thread.currentThread().name}] Step 1: Saving to Firestore success, ID = $savedId")
                    finalEstimate = estimate.copy(id = savedId)
                    estimateId = savedId
                } else {
                    android.util.Log.d("EstimateViewModel", "[LOG] [THREAD: ${Thread.currentThread().name}] Step 1: Saving to Firestore skipped (sharing disabled).")
                    val tempId = estimate.id.ifBlank { java.util.UUID.randomUUID().toString() }
                    finalEstimate = estimate.copy(id = tempId)
                    estimateId = tempId
                }

                android.util.Log.d("EstimateViewModel", "[LOG] [THREAD: ${Thread.currentThread().name}] Step 2: Generating HTML template starting...")
                // 2. Generate populated HTML template locally
                val printedEstimate = finalEstimate.copy(
                    departure = finalEstimate.departure.replace("|", " "),
                    destination = finalEstimate.destination.replace("|", " ")
                )
                val htmlContent = EstimateHtmlGenerator.generateEstimateHtml(context, printedEstimate)
                android.util.Log.d("EstimateViewModel", "[LOG] [THREAD: ${Thread.currentThread().name}] Step 2: Generating HTML template success (size: ${htmlContent.length} chars)")

                android.util.Log.d("EstimateViewModel", "[LOG] [THREAD: ${Thread.currentThread().name}] Step 3: Rendering HTML to JPG starting...")
                // 3. Render HTML to PDF and convert to JPG programmatically on main thread
                val jpgPath = EstimatePrintHelper.renderHtmlToJpg(context, htmlContent, printedEstimate)
                android.util.Log.d("EstimateViewModel", "[LOG] [THREAD: ${Thread.currentThread().name}] Step 3: Rendering HTML to JPG success, path = $jpgPath")

                // 4. Save metadata to Room database (legacy support)
                if (jpgPath != null) {
                    try {
                        android.util.Log.d("EstimateViewModel", "[LOG] [THREAD: ${Thread.currentThread().name}] Step 4: Caching metadata to Room starting...")
                        val jpgFile = File(jpgPath)
                        val monthDay = if (finalEstimate.estimateDate.length >= 10) {
                            finalEstimate.estimateDate.substring(5, 10)
                        } else {
                            "00-00"
                        }
                        val fileName = jpgFile.name

                        val gson = com.google.gson.Gson()
                        val estimateJson = gson.toJson(finalEstimate)

                        val existingPdf = estimatePdfDao.getPdfByEstimateId(finalEstimate.id)
                        val estimatePdf = EstimatePdf(
                            id = existingPdf?.id ?: 0,
                            date = monthDay,
                            fileName = fileName,
                            filePath = jpgPath,
                            createdAt = existingPdf?.createdAt ?: System.currentTimeMillis(),
                            estimateId = finalEstimate.id,
                            customerName = finalEstimate.customerName,
                            phoneNumber = finalEstimate.phoneNumber,
                            moveDate = finalEstimate.moveDate,
                            departure = finalEstimate.departure,
                            estimateJson = estimateJson,
                            isSynced = userPreferences.isShareEnabled()
                        )
                        estimatePdfDao.insertPdf(estimatePdf)
                        android.util.Log.d("EstimateViewModel", "JPG Cached locally at: ${jpgFile.absolutePath}")

                    } catch (pdfEx: Throwable) {
                        android.util.Log.e("EstimateViewModel", "Local DB cache failed", pdfEx)
                    }
                }

                try {
                    val scheduleIdStr = resolvedScheduleId
                    if (!scheduleIdStr.isNullOrBlank()) {
                        val event = calendarRepository.eventDao.getEventBySyncId(scheduleIdStr)
                            ?: scheduleIdStr.toIntOrNull()?.let { calendarRepository.getEventById(it) }
                        if (event != null) {
                            val eventPhoneClean = event.notes.split("|||").firstOrNull { it.isNotBlank() }?.replace(Regex("[^0-9]"), "") ?: ""
                            val estPhoneClean = finalEstimate.phoneNumber.replace(Regex("[^0-9]"), "")
                            
                            if (eventPhoneClean.isEmpty() || estPhoneClean.isEmpty() || eventPhoneClean == estPhoneClean) {
                                val updatedEvent = event.copy(linkedEstimateId = finalEstimate.id)
                                calendarRepository.updateEvent(updatedEvent)
                                android.util.Log.d("EstimateViewModel", "Schedule linked success by scheduleId: eventId=${event.id}, estimateId=${finalEstimate.id}")
                                
                                // Firestore의 해당 일정 도큐먼트도 함께 업데이트
                                val roomCode = userPreferences.getLastRoomCode()
                                if (roomCode.isNotEmpty()) {
                                    val syncId = event.syncId ?: scheduleIdStr
                                    if (syncId.toIntOrNull() == null) { // 로컬 ID(숫자)가 아닌 Firestore syncId 형태인 경우에만 업데이트
                                        firestore.collection("rooms")
                                            .document(roomCode)
                                            .collection("events")
                                            .document(syncId)
                                            .update("linkedEstimateId", finalEstimate.id)
                                            .addOnSuccessListener {
                                                android.util.Log.d("EstimateViewModel", "Firestore event linkedEstimateId updated successfully: syncId=$syncId, estimateId=${finalEstimate.id}")
                                            }
                                            .addOnFailureListener { e ->
                                                android.util.Log.e("EstimateViewModel", "Failed to update linkedEstimateId in Firestore for syncId=$syncId", e)
                                            }
                                    }
                                }
                            } else {
                                // 전화번호가 다른 경우: 기존 연결이 있는 경우 해제 처리
                                if (event.linkedEstimateId == finalEstimate.id) {
                                    val updatedEvent = event.copy(linkedEstimateId = null)
                                    calendarRepository.updateEvent(updatedEvent)
                                    
                                    val roomCode = userPreferences.getLastRoomCode()
                                    if (roomCode.isNotEmpty()) {
                                        val syncId = event.syncId ?: scheduleIdStr
                                        if (syncId.toIntOrNull() == null) {
                                            firestore.collection("rooms")
                                                .document(roomCode)
                                                .collection("events")
                                                .document(syncId)
                                                .update("linkedEstimateId", null)
                                        }
                                    }
                                    android.util.Log.d("EstimateViewModel", "Severed link due to phone number mismatch: eventId=${event.id}, eventPhone=$eventPhoneClean, estPhone=$estPhoneClean")
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("EstimateViewModel", "Failed to link schedule with estimate", e)
                }

                isSaved = true
                userPreferences.setDraftEstimateJson("")
                _saveState.value = SaveState.Success
                android.util.Log.d("EstimateViewModel", "[LOG] [THREAD: ${Thread.currentThread().name}] SaveState updated to Success")

                val smsBody = userPreferences.getSmsBodyTemplate()

                viewModelScope.launch(Dispatchers.Main) {
                    onCompleted(smsBody, jpgPath)
                }
            } catch (e: Throwable) {
                android.util.Log.e("EstimateViewModel", "Exception occurred during saveEstimate", e)
                _saveState.value = SaveState.Error(e.stackTraceToString())
            }
        }
    }


    /**
     * 구글 드라이브 업로드 후 onDone 콜백을 호출합니다.
     * - 드라이브가 비활성화되어 있거나 권한이 없으면 즉시 onDone()을 호출합니다.
     * - 활성화된 경우 업로드 완료(성공/실패) 후 onDone()을 호출합니다.
     * - isDriveUploading 상태로 UI에 로딩 표시를 할 수 있습니다.
     */
    fun uploadToGoogleDrive(context: android.content.Context, jpgPath: String, onDone: () -> Unit = {}) {
        // 드라이브 비활성화 또는 권한 없음 → 즉시 완료
        if (!userPreferences.isGoogleDriveSaveEnabled() && !userPreferences.isAutoDriveSyncEnabled()) {
            android.util.Log.d("EstimateViewModel", "Google Drive save/sync is disabled in preferences.")
            onDone()
            return
        }
        if (!GoogleDriveHelper.hasDrivePermission(context)) {
            android.util.Log.w("EstimateViewModel", "Google Drive upload skipped: Drive permission not granted.")
            onDone()
            return
        }

        val appContext = context.applicationContext
        _isDriveUploading.value = true

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val jpgFile = File(jpgPath)
                if (!jpgFile.exists()) {
                    android.util.Log.e("EstimateViewModel", "Upload failed: File does not exist at $jpgPath")
                    withContext(Dispatchers.Main) {
                        _isDriveUploading.value = false
                        onDone()
                    }
                    return@launch
                }
                val fileName = jpgFile.name
                val account = GoogleDriveHelper.getSignedInAccount(appContext)
                if (account == null) {
                    android.util.Log.w("EstimateViewModel", "Google Drive upload skipped: No signed-in account")
                    withContext(Dispatchers.Main) {
                        _isDriveUploading.value = false
                        onDone()
                    }
                    return@launch
                }

                val dateVal = estimateDate.value
                android.util.Log.d("EstimateViewModel", "Google Drive upload starting: $fileName, date=$dateVal")

                val result = GoogleDriveHelper.uploadEstimateJpgWithResult(appContext, account, jpgFile, fileName, dateVal)

                withContext(Dispatchers.Main) {
                    when (result) {
                        is GoogleDriveHelper.UploadResult.Success -> {
                            android.util.Log.d("EstimateViewModel", "Drive upload success: ${result.fileId}")
                            android.widget.Toast.makeText(appContext, "구글 드라이브 업로드 완료", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        is GoogleDriveHelper.UploadResult.NoPermission -> {
                            android.util.Log.w("EstimateViewModel", "Drive upload skipped: No Drive permission")
                            android.widget.Toast.makeText(appContext, "구글 드라이브 권한이 없습니다. 설정에서 다시 연결해 주세요.", android.widget.Toast.LENGTH_LONG).show()
                        }
                        is GoogleDriveHelper.UploadResult.UserRecoverable -> {
                            android.util.Log.w("EstimateViewModel", "Drive upload failed: User recoverable auth error")
                            android.widget.Toast.makeText(appContext, "구글 드라이브 로그인이 만료되었습니다.\n견적 목록 설정에서 다시 연결해 주세요.", android.widget.Toast.LENGTH_LONG).show()
                        }
                        is GoogleDriveHelper.UploadResult.Failure -> {
                            android.util.Log.e("EstimateViewModel", "Drive upload failed: ${result.error}")
                            android.widget.Toast.makeText(appContext, "드라이브 업로드 실패. 다시 시도해 주세요.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                    _isDriveUploading.value = false
                    onDone()
                }
            } catch (e: Throwable) {
                android.util.Log.e("EstimateViewModel", "Background Google Drive upload failed", e)
                withContext(Dispatchers.Main) {
                    _isDriveUploading.value = false
                    onDone()
                }
            }
        }
    }

    fun resetSaveState() {
        _saveState.value = SaveState.Idle
    }
}
