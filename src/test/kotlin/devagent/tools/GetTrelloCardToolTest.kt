package devagent.tools

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class GetTrelloCardToolTest {
    @Test fun `consulta simulada pelo executor encontra card e informa ausencia`() {
        val registry = InMemoryToolRegistry().apply { register(GetTrelloCardTool()) }
        val executor = ToolExecutor(registry, DefaultArgumentValidator(), AllowlistPermissionPolicy(setOf("get_trello_card")))
        assertEquals(ToolResult.Success("a", "Card fictício: Planejar incremento"), executor.execute(ToolCall("a", "get_trello_card", mapOf("cardId" to "card-1"))))
        assertEquals(ToolResult.Failure("b", "Card não encontrado."), executor.execute(ToolCall("b", "get_trello_card", mapOf("cardId" to "inexistente"))))
        assertEquals(ToolResult.Rejected("c", RejectionReason.INVALID_ARGUMENTS), executor.execute(ToolCall("c", "get_trello_card", mapOf("cardId" to "card-1", "extra" to 1))))
    }
}
