package devagent

import java.util.concurrent.ConcurrentHashMap

class InMemoryCheckpointRepository : CheckpointRepository {
    private val checkpoints = ConcurrentHashMap<String, Execution>()

    override fun create(execution: Execution): Boolean = checkpoints.putIfAbsent(execution.id, execution) == null

    override fun update(execution: Execution) {
        check(checkpoints.replace(execution.id, execution) != null) { "Execução não encontrada." }
    }

    override fun findById(executionId: String): Execution? = checkpoints[executionId]
}

class SimulatedTaskExecutor(private val result: ExecutionResult) : TaskExecutor {
    override fun execute(task: Task): ExecutionResult = result
}
