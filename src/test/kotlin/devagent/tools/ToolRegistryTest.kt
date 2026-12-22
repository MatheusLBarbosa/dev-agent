package devagent.tools

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ToolRegistryTest {
    @Test fun `registra consulta e rejeita duplicata preservando a original`() {
        val registry = InMemoryToolRegistry()
        val original = testTool("example")
        registry.register(original)
        assertSame(original, registry.findByName("example"))
        assertNull(registry.findByName("missing"))
        assertThrows(IllegalArgumentException::class.java) { registry.register(testTool("example")) }
        assertSame(original, registry.findByName("example"))
    }
}

internal fun testTool(name: String = "example", operation: (Map<String, Any?>) -> ToolOutcome = { ToolOutcome.Success("ok") }): Tool =
    object : Tool {
        override val definition = ToolDefinition(name, "example", mapOf("cardId" to ArgumentDefinition(ArgumentType.STRING, required = true, nonBlank = true)))
        override fun execute(arguments: Map<String, Any?>): ToolOutcome = operation(arguments)
    }
