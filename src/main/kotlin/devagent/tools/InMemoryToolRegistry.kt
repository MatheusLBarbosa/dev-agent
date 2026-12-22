package devagent.tools

class InMemoryToolRegistry : ToolRegistry {
    private val tools = mutableMapOf<String, Tool>()

    override fun register(tool: Tool) {
        val name = tool.definition.name
        require(name !in tools) { "Ferramenta já registrada: $name" }
        tools[name] = tool
    }

    override fun findByName(name: String): Tool? = tools[name]
}
