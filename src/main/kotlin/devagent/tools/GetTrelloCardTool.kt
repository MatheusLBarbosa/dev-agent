package devagent.tools

class GetTrelloCardTool : Tool {
    override val definition = ToolDefinition(
        name = "get_trello_card",
        description = "Consulta um card fictício.",
        arguments = mapOf("cardId" to ArgumentDefinition(ArgumentType.STRING, required = true, nonBlank = true)),
    )

    private val cards = mapOf("card-1" to "Card fictício: Planejar incremento")

    override fun execute(arguments: Map<String, Any?>): ToolOutcome {
        val card = cards[arguments.getValue("cardId") as String]
        return if (card == null) ToolOutcome.Failure("Card não encontrado.") else ToolOutcome.Success(card)
    }
}
