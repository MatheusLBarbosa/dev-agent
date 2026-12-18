package devagent

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class InMemoryCheckpointRepositoryTest {
    @Test fun `criacao concorrente aceita apenas um checkpoint para o mesmo id`() {
        val repository = InMemoryCheckpointRepository()
        val participants = 8
        val ready = CountDownLatch(participants)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(participants)
        try {
            val attempts = (1..participants).map { number ->
                val execution = Execution("id", Task("task-$number", "descricao"), ExecutionStatus.PENDING)
                pool.submit<Pair<Execution, Boolean>> {
                    ready.countDown()
                    check(start.await(5, TimeUnit.SECONDS))
                    execution to repository.create(execution)
                }
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            val results = attempts.map { it.get(5, TimeUnit.SECONDS) }
            val accepted = results.filter { it.second }
            assertEquals(1, accepted.size)
            assertEquals(participants - 1, results.count { !it.second })
            assertEquals(accepted.single().first, repository.findById("id"))
        } finally {
            start.countDown()
            pool.shutdownNow()
        }
    }

    @Test fun `cria atualiza e recupera checkpoint`() {
        val repository = InMemoryCheckpointRepository()
        val initial = Execution("id", Task("task", "descricao"), ExecutionStatus.PENDING)
        assertNull(repository.findById("id"))
        assertTrue(repository.create(initial))
        assertFalse(repository.create(initial.copy(task = Task("other", "other"))))
        assertEquals(initial, repository.findById("id"))
        val running = initial.copy(status = ExecutionStatus.RUNNING)
        repository.update(running)
        assertEquals(running, repository.findById("id"))
        assertThrows(IllegalStateException::class.java) { repository.update(running.copy(id = "ausente")) }
    }
}
