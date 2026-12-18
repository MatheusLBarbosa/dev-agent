package devagent

data class Task(val id: String, val description: String)

enum class ExecutionStatus { PENDING, RUNNING, COMPLETED, FAILED, UNKNOWN }

sealed interface ExecutionResult {
    data class Success(val output: String) : ExecutionResult
    data class Failure(val reason: String) : ExecutionResult
    data class Unknown(val reason: String) : ExecutionResult
}

data class Execution(
    val id: String,
    val task: Task,
    val status: ExecutionStatus,
    val result: ExecutionResult? = null,
) {
    init {
        require(when (status) {
            ExecutionStatus.PENDING, ExecutionStatus.RUNNING -> result == null
            ExecutionStatus.COMPLETED -> result is ExecutionResult.Success
            ExecutionStatus.FAILED -> result is ExecutionResult.Failure
            ExecutionStatus.UNKNOWN -> result is ExecutionResult.Unknown
        }) { "O resultado deve corresponder ao estado da execução." }
    }
}
