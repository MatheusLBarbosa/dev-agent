package devagent.tools

class DefaultArgumentValidator : ArgumentValidator {
    override fun isValid(definition: ToolDefinition, arguments: Map<String, Any?>): Boolean {
        if (arguments.keys.any { it !in definition.arguments }) return false
        return definition.arguments.all { (name, argument) ->
            if (!arguments.containsKey(name)) {
                !argument.required
            } else {
                when (argument.type) {
                    ArgumentType.STRING -> {
                        val value = arguments[name]
                        value is String && (!argument.nonBlank || value.isNotBlank())
                    }
                }
            }
        }
    }
}
