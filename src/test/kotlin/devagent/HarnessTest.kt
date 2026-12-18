package devagent

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class HarnessTest {
    private val task = Task("task-1", "atividade")

    @Test fun `registra estados e resultado antes e depois da chamada`() {
        val repository = RecordingRepository()
        val result = ExecutionResult.Success("concluído")
        val harness = Harness(TaskExecutor {
            assertEquals(listOf(ExecutionStatus.PENDING, ExecutionStatus.RUNNING), repository.states)
            assertNull(repository.findById("exec-1")!!.result)
            result
        }, repository)
        val execution = harness.execute(task, "exec-1")
        assertEquals(task, execution.task)
        assertEquals("exec-1", execution.id)
        assertEquals(ExecutionStatus.COMPLETED, execution.status)
        assertEquals(result, execution.result)
        assertEquals(execution, repository.findById("exec-1"))
        assertEquals(listOf(ExecutionStatus.PENDING, ExecutionStatus.RUNNING, ExecutionStatus.COMPLETED), repository.states)
    }

    @Test fun `preserva falha confirmada e resultado desconhecido`() {
        for ((result, status) in listOf(
            ExecutionResult.Failure("falha") to ExecutionStatus.FAILED,
            ExecutionResult.Unknown("incerto") to ExecutionStatus.UNKNOWN
        )) {
            val calls = AtomicInteger()
            val repository = InMemoryCheckpointRepository()
            val execution = Harness(TaskExecutor { calls.incrementAndGet(); result }, repository).execute(task, "id")
            assertEquals(status, execution.status)
            assertEquals(result, execution.result)
            assertEquals(execution, repository.findById("id"))
            assertEquals(1, calls.get())
        }
    }

    @Test fun `excecao inesperada e desconhecida sem expor detalhes`() {
        val calls = AtomicInteger()
        val result = Harness(TaskExecutor { calls.incrementAndGet(); throw IllegalStateException("segredo") }, InMemoryCheckpointRepository()).execute(task, "id")
        assertEquals(ExecutionStatus.UNKNOWN, result.status)
        assertEquals(ExecutionResult.Unknown("O executor lançou uma exceção inesperada."), result.result)
        assertEquals(1, calls.get())
    }

    @Test fun `id duplicado sequencial preserva checkpoint original`() {
        val repo = InMemoryCheckpointRepository()
        val calls = AtomicInteger()
        val harness = Harness(TaskExecutor { calls.incrementAndGet(); ExecutionResult.Success("ok") }, repo)
        val original = harness.execute(task, "id")
        assertThrows(IllegalArgumentException::class.java) { harness.execute(Task("outra", "outra"), "id") }
        assertEquals(1, calls.get())
        assertEquals(original, repo.findById("id"))
    }

    @Test fun `id duplicado concorrente invoca executor uma vez e preserva original`() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        val repo = InMemoryCheckpointRepository()
        val harness = Harness(TaskExecutor {
            calls.incrementAndGet()
            entered.countDown()
            check(release.await(5, TimeUnit.SECONDS))
            ExecutionResult.Success("ok")
        }, repo)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val first = pool.submit<Execution> { harness.execute(task, "id") }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val before = repo.findById("id")
            val duplicate = pool.submit<Boolean> {
                try { harness.execute(Task("other", "other"), "id"); false }
                catch (_: IllegalArgumentException) { true }
            }
            assertTrue(duplicate.get(5, TimeUnit.SECONDS))
            assertEquals(before, repo.findById("id"))
            release.countDown()
            val accepted = first.get(5, TimeUnit.SECONDS)
            assertEquals(1, calls.get())
            assertEquals(accepted, repo.findById("id"))
            assertEquals(task, accepted.task)
        } finally {
            release.countDown()
            pool.shutdownNow()
        }
    }

    @Test fun `estados e resultados inconsistentes sao rejeitados`() {
        assertThrows(IllegalArgumentException::class.java) { Execution("id", task, ExecutionStatus.RUNNING, ExecutionResult.Success("ok")) }
        assertThrows(IllegalArgumentException::class.java) { Execution("id", task, ExecutionStatus.COMPLETED, null) }
        assertThrows(IllegalArgumentException::class.java) { Execution("id", task, ExecutionStatus.FAILED, ExecutionResult.Unknown("incerto")) }
    }

    @Test fun `falhas de armazenamento nao provocam chamadas indevidas`() {
        for (failureAt in 1..3) {
            val calls = AtomicInteger()
            val repo = object : CheckpointRepository {
                private val delegate = InMemoryCheckpointRepository()
                var writes = 0
                override fun create(execution: Execution): Boolean {
                    if (++writes == failureAt) error("armazenamento")
                    return delegate.create(execution)
                }
                override fun update(execution: Execution) {
                    if (++writes == failureAt) error("armazenamento")
                    delegate.update(execution)
                }
                override fun findById(executionId: String): Execution? = delegate.findById(executionId)
            }
            val exception = assertThrows(IllegalStateException::class.java) { Harness(TaskExecutor { calls.incrementAndGet(); ExecutionResult.Success("ok") }, repo).execute(task, "id") }
            assertEquals("armazenamento", exception.message)
            assertEquals(if (failureAt < 3) 0 else 1, calls.get())
            val expected = when (failureAt) {
                1 -> null
                2 -> Execution("id", task, ExecutionStatus.PENDING)
                else -> Execution("id", task, ExecutionStatus.RUNNING)
            }
            assertEquals(expected, repo.findById("id"))
            assertEquals(failureAt, repo.writes)
        }
    }

    private class RecordingRepository : CheckpointRepository {
        private val delegate = InMemoryCheckpointRepository()
        val states = mutableListOf<ExecutionStatus>()
        override fun create(execution: Execution): Boolean = delegate.create(execution).also { if (it) states.add(execution.status) }
        override fun update(execution: Execution) { delegate.update(execution); states.add(execution.status) }
        override fun findById(executionId: String) = delegate.findById(executionId)
    }
}
