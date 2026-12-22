package devagent.tools

class AllowlistPermissionPolicy(allowedNames: Set<String>) : PermissionPolicy {
    private val allowedNames = allowedNames.toSet()
    override fun isAllowed(toolName: String): Boolean = toolName in allowedNames
}
