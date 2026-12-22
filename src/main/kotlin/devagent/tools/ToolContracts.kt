package devagent.tools

interface Tool {
    val definition: ToolDefinition
    fun execute(arguments: Map<String, Any?>): ToolOutcome
}

interface ToolRegistry {
    fun register(tool: Tool)
    fun findByName(name: String): Tool?
}

fun interface ArgumentValidator {
    fun isValid(definition: ToolDefinition, arguments: Map<String, Any?>): Boolean
}

fun interface PermissionPolicy {
    fun isAllowed(toolName: String): Boolean
}
