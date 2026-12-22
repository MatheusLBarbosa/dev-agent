package devagent.tools

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DefaultArgumentValidatorTest {
    private val validator = DefaultArgumentValidator()

    @Test fun `argumentos opcionais e nonBlank seguem a definicao`() {
        val definition = ToolDefinition("test", "test", mapOf(
            "optional" to ArgumentDefinition(ArgumentType.STRING, required = false),
            "required" to ArgumentDefinition(ArgumentType.STRING, required = true),
        ))
        assertTrue(validator.isValid(definition, mapOf("required" to "")))
        assertTrue(validator.isValid(definition, mapOf("required" to " ", "optional" to "")))
        assertFalse(validator.isValid(definition, mapOf("required" to "value", "optional" to null)))
        assertFalse(validator.isValid(definition, mapOf("optional" to "value")))
    }
}
