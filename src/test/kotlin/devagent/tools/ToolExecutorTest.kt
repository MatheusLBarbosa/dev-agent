package devagent.tools

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger

class ToolExecutorTest {
    private val args = mapOf<String, Any?>("cardId" to "1")
    private val allow = AllowlistPermissionPolicy(setOf("example"))

    @Test fun `ordem e politica registry validacao e invocacao`() {
        val events = mutableListOf<String>()
        val delegate = InMemoryToolRegistry().apply { register(testTool { events.add("tool"); ToolOutcome.Success("ok") }) }
        val registry = object : ToolRegistry {
            override fun register(tool: Tool) = delegate.register(tool)
            override fun findByName(name: String): Tool? { events.add("registry"); return delegate.findByName(name) }
        }
        val policy = PermissionPolicy { events.add("policy"); true }
        val validator = ArgumentValidator { definition, arguments -> events.add("validator"); DefaultArgumentValidator().isValid(definition, arguments) }
        assertEquals(ToolResult.Success("id", "ok"), ToolExecutor(registry, validator, policy).execute(ToolCall("id", "example", args)))
        assertEquals(listOf("policy", "registry", "validator", "tool"), events)
    }

    @Test fun `negacao precede registry validacao e invocacao inclusive para nome inexistente`() {
        val registry = object : ToolRegistry {
            override fun register(tool: Tool) = error("não deve registrar")
            override fun findByName(name: String): Tool? = error("não deve consultar")
        }
        val validator = ArgumentValidator { _, _ -> error("não deve validar") }
        val executor = ToolExecutor(registry, validator, AllowlistPermissionPolicy(emptySet()))
        assertEquals(ToolResult.Rejected("c", RejectionReason.PERMISSION_DENIED), executor.execute(ToolCall("c", "missing", emptyMap())))
    }

    @Test fun `autorizada ausente retorna tool not found sem validar`() {
        val executor = ToolExecutor(InMemoryToolRegistry(), ArgumentValidator { _, _ -> error("não deve validar") }, AllowlistPermissionPolicy(setOf("missing")))
        assertEquals(ToolResult.Rejected("c", RejectionReason.TOOL_NOT_FOUND), executor.execute(ToolCall("c", "missing", emptyMap())))
    }

    @Test fun `validacao e permissao rejeitam sem invocar ferramenta`() {
        val calls = AtomicInteger()
        val registry = InMemoryToolRegistry().apply { register(testTool { calls.incrementAndGet(); ToolOutcome.Success("ok") }) }
        val validator = DefaultArgumentValidator()
        val allowed = ToolExecutor(registry, validator, allow)
        val invalid = listOf(emptyMap(), mapOf("cardId" to null), mapOf("cardId" to ""), mapOf("cardId" to "  "), mapOf("cardId" to 1), mapOf("cardId" to "1", "extra" to "x"))
        for (arguments in invalid) assertEquals(ToolResult.Rejected("c", RejectionReason.INVALID_ARGUMENTS), allowed.execute(ToolCall("c", "example", arguments)))
        val denied = ToolExecutor(registry, validator, AllowlistPermissionPolicy(emptySet()))
        assertEquals(ToolResult.Rejected("c", RejectionReason.PERMISSION_DENIED), denied.execute(ToolCall("c", "example", args)))
        assertEquals(0, calls.get())
    }

    @Test fun `preserva categorias detalhes id e invoca uma vez`() {
        val cases = listOf(
            ToolOutcome.Success("out") to ToolResult.Success("id", "out"),
            ToolOutcome.Failure("failure") to ToolResult.Failure("id", "failure"),
            ToolOutcome.Unknown("unknown") to ToolResult.Unknown("id", "unknown")
        )
        for ((outcome, expected) in cases) {
            val calls = AtomicInteger()
            val registry = InMemoryToolRegistry().apply { register(testTool { calls.incrementAndGet(); outcome }) }
            assertEquals(expected, ToolExecutor(registry, DefaultArgumentValidator(), allow).execute(ToolCall("id", "example", args)))
            assertEquals(1, calls.get())
        }
    }

    @Test fun `excecao da ferramenta gera desconhecido sanitizado sem retry`() {
        val calls = AtomicInteger()
        val registry = InMemoryToolRegistry().apply { register(testTool { calls.incrementAndGet(); error("segredo") }) }
        val result = ToolExecutor(registry, DefaultArgumentValidator(), allow).execute(ToolCall("id", "example", args))
        assertEquals(ToolResult.Unknown("id", "A ferramenta lançou uma exceção inesperada."), result)
        assertEquals(1, calls.get())
    }

    @Test fun `interrupcao e propagada e indicador restaurado`() {
        val registry = InMemoryToolRegistry().apply { register(testTool { throw InterruptedException("parada") }) }
        try {
            assertThrows(InterruptedException::class.java) { ToolExecutor(registry, DefaultArgumentValidator(), allow).execute(ToolCall("id", "example", args)) }
            assertTrue(Thread.currentThread().isInterrupted)
        } finally {
            Thread.interrupted()
        }
        assertFalse(Thread.currentThread().isInterrupted)
    }

    @Test fun `erros anteriores a invocacao sao propagados sem chamar ferramenta`() {
        for (failing in listOf("policy", "registry", "validator")) {
            val calls = AtomicInteger()
            val delegate = InMemoryToolRegistry().apply { register(testTool { calls.incrementAndGet(); ToolOutcome.Success("ok") }) }
            val registry = object : ToolRegistry {
                override fun register(tool: Tool) = delegate.register(tool)
                override fun findByName(name: String): Tool? { if (failing == "registry") error("registry"); return delegate.findByName(name) }
            }
            val validator = ArgumentValidator { definition, arguments -> if (failing == "validator") error("validator"); DefaultArgumentValidator().isValid(definition, arguments) }
            val policy = PermissionPolicy { name -> if (failing == "policy") error("policy"); allow.isAllowed(name) }
            val ex = assertThrows(IllegalStateException::class.java) { ToolExecutor(registry, validator, policy).execute(ToolCall("id", "example", args)) }
            assertEquals(failing, ex.message)
            assertEquals(0, calls.get())
        }
    }

    @Test fun `snapshot e imutavel e isolado do mapa original`() {
        val original = mutableMapOf<String, Any?>("cardId" to "  card-1  ")
        var checked: Map<String, Any?>? = null
        val validator = ArgumentValidator { definition, arguments ->
            checked = arguments
            original["cardId"] = "alterado"
            assertThrows(UnsupportedOperationException::class.java) { (arguments as MutableMap<String, Any?>)["cardId"] = "fraude" }
            DefaultArgumentValidator().isValid(definition, arguments)
        }
        val registry = InMemoryToolRegistry().apply { register(testTool { arguments ->
            assertSame(checked, arguments)
            assertEquals("  card-1  ", arguments["cardId"])
            assertThrows(UnsupportedOperationException::class.java) { (arguments as MutableMap<String, Any?>)["cardId"] = "fraude" }
            ToolOutcome.Success("ok")
        }) }
        assertEquals(ToolResult.Success("id", "ok"), ToolExecutor(registry, validator, allow).execute(ToolCall("id", "example", original)))
    }

    @Test fun `error da ferramenta nao e capturado`() {
        val registry = InMemoryToolRegistry().apply { register(testTool { throw AssertionError("erro") }) }
        assertThrows(AssertionError::class.java) { ToolExecutor(registry, DefaultArgumentValidator(), allow).execute(ToolCall("id", "example", args)) }
    }
}
