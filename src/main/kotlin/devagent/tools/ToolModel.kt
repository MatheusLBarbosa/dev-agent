package devagent.tools

data class ToolCall(val id: String, val toolName: String, val arguments: Map<String, Any?>)
data class ToolDefinition(val name: String, val description: String, val arguments: Map<String, ArgumentDefinition>)
data class ArgumentDefinition(val type: ArgumentType, val required: Boolean, val nonBlank: Boolean = false)
enum class ArgumentType { STRING }
enum class RejectionReason { TOOL_NOT_FOUND, INVALID_ARGUMENTS, PERMISSION_DENIED }

sealed interface ToolOutcome {
    data class Success(val output: String) : ToolOutcome
    data class Failure(val reason: String) : ToolOutcome
    data class Unknown(val reason: String) : ToolOutcome
}

sealed interface ToolResult {
    val callId: String
    data class Success(override val callId: String, val output: String) : ToolResult
    data class Failure(override val callId: String, val reason: String) : ToolResult
    data class Unknown(override val callId: String, val reason: String) : ToolResult
    data class Rejected(override val callId: String, val reason: RejectionReason) : ToolResult
}
