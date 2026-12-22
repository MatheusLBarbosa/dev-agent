package devagent.tools

import java.util.Collections

class ToolExecutor(
    private val registry: ToolRegistry,
    private val validator: ArgumentValidator,
    private val permissionPolicy: PermissionPolicy,
) {
    fun execute(call: ToolCall): ToolResult {
        if (!permissionPolicy.isAllowed(call.toolName)) return ToolResult.Rejected(call.id, RejectionReason.PERMISSION_DENIED)
        val tool = registry.findByName(call.toolName) ?: return ToolResult.Rejected(call.id, RejectionReason.TOOL_NOT_FOUND)
        val arguments = Collections.unmodifiableMap(LinkedHashMap(call.arguments))
        if (!validator.isValid(tool.definition, arguments)) return ToolResult.Rejected(call.id, RejectionReason.INVALID_ARGUMENTS)

        val outcome = try {
            tool.execute(arguments)
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            throw exception
        } catch (_: Exception) {
            ToolOutcome.Unknown("A ferramenta lançou uma exceção inesperada.")
        }
        return when (outcome) {
            is ToolOutcome.Success -> ToolResult.Success(call.id, outcome.output)
            is ToolOutcome.Failure -> ToolResult.Failure(call.id, outcome.reason)
            is ToolOutcome.Unknown -> ToolResult.Unknown(call.id, outcome.reason)
        }
    }
}
