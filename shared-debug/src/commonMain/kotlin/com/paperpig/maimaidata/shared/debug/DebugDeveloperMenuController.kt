package com.paperpig.maimaidata.shared.debug

import com.paperpig.maimaidata.shared.finaletodx.FinaleToDxUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface DebugScenarioStorage {
    fun loadSelectedScenarioKey(): String?
    fun saveSelectedScenarioKey(key: String)
    fun clearAllDebugData()
}

class InMemoryDebugScenarioStorage(
    initialScenarioKey: String? = null
) : DebugScenarioStorage {
    private var scenarioKey: String? = initialScenarioKey
    var clearAllCount: Int = 0
        private set

    override fun loadSelectedScenarioKey(): String? = scenarioKey

    override fun saveSelectedScenarioKey(key: String) {
        scenarioKey = key
    }

    override fun clearAllDebugData() {
        clearAllCount += 1
        scenarioKey = null
    }
}

data class DebugDeveloperMenuState(
    val activeScenario: DebugScenarioId,
    val pendingScenario: DebugScenarioId,
    val generation: Long,
    val finaleOverrideState: FinaleToDxUiState? = null,
    val statusMessage: String? = null
)

class DebugDeveloperMenuController(
    private val storage: DebugScenarioStorage
) {
    private val initialScenario = DebugScenarioId.fromStorageKey(storage.loadSelectedScenarioKey())

    private val _state = MutableStateFlow(
        DebugDeveloperMenuState(
            activeScenario = initialScenario,
            pendingScenario = initialScenario,
            generation = 0L
        )
    )
    val state: StateFlow<DebugDeveloperMenuState> = _state.asStateFlow()

    fun selectScenario(id: DebugScenarioId) {
        _state.update { current ->
            current.copy(
                pendingScenario = id,
                statusMessage = null
            )
        }
    }

    fun applySelectedScenario(): DebugScenarioId {
        val target = _state.value.pendingScenario
        storage.saveSelectedScenarioKey(target.storageKey)
        _state.update { current ->
            current.copy(
                activeScenario = target,
                pendingScenario = target,
                generation = current.generation + 1L,
                finaleOverrideState = null,
                statusMessage = null
            )
        }
        return target
    }

    fun restoreDefaultScenario() {
        val defaultScenario = DebugScenarioId.DEFAULT_EMPTY
        storage.saveSelectedScenarioKey(defaultScenario.storageKey)
        _state.update { current ->
            current.copy(
                activeScenario = defaultScenario,
                pendingScenario = defaultScenario,
                generation = current.generation + 1L,
                finaleOverrideState = null,
                statusMessage = "已恢复默认场景"
            )
        }
    }

    fun resetTestData() {
        storage.clearAllDebugData()
        val defaultScenario = DebugScenarioId.DEFAULT_EMPTY
        _state.update { current ->
            current.copy(
                activeScenario = defaultScenario,
                pendingScenario = defaultScenario,
                generation = current.generation + 1L,
                finaleOverrideState = null,
                statusMessage = "已重置体验包测试数据"
            )
        }
    }

    fun clearFinaleInputs() {
        _state.update { current ->
            current.copy(
                generation = current.generation + 1L,
                finaleOverrideState = FinaleToDxUiState(),
                statusMessage = null
            )
        }
    }

    fun currentFinaleInitialState(): FinaleToDxUiState {
        val current = _state.value
        return current.finaleOverrideState ?: DebugFixtures.finaleInitialState(current.activeScenario)
    }
}
