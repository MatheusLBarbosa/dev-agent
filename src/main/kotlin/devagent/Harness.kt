package devagent

fun interface TaskExecutor {
    fun execute(task: Task): ExecutionResult
}

interface CheckpointRepository {
    /** Cria somente se o ID ainda não existir; a verificação e a criação são atômicas. */
    fun create(execution: Execution): Boolean
    /** Atualiza um checkpoint existente ou lança uma exceção se não existir. */
    fun update(execution: Execution)
    fun findById(executionId: String): Execution?
}

class Harness(private val executor: TaskExecutor, private val checkpoints: CheckpointRepository) {
    fun execute(task: Task, executionId: String): Execution {
        val pending = Execution(executionId, task, ExecutionStatus.PENDING)
        require(checkpoints.create(pending)) { "Já existe uma execução com esse ID." }
        val running = pending.copy(status = ExecutionStatus.RUNNING)
        checkpoints.update(running)
        val result = try {
            executor.execute(task)
        } catch (_: Exception) {
            ExecutionResult.Unknown("O executor lançou uma exceção inesperada.")
        }
        val status = when (result) {
            is ExecutionResult.Success -> ExecutionStatus.COMPLETED
            is ExecutionResult.Failure -> ExecutionStatus.FAILED
            is ExecutionResult.Unknown -> ExecutionStatus.UNKNOWN
        }
        return running.copy(status = status, result = result).also(checkpoints::update)
    }
}
