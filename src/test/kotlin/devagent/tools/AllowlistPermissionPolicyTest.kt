package devagent.tools

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.opentest4j.AssertionFailedError

class AllowlistPermissionPolicyTest {
    @Test fun `permite somente o nome explicitamente autorizado`() {
        assertNameRestrictions(AllowlistPermissionPolicy(setOf("get_trello_card")))
    }

    @Test fun `alteracoes no conjunto original nao modificam a politica`() {
        val names = mutableSetOf("get_trello_card")
        val policy = AllowlistPermissionPolicy(names)

        names.remove("get_trello_card")
        names.add("outra_ferramenta")

        assertNameRestrictions(policy)
    }

    @Test fun `allowlist vazia nega por padrao`() {
        val policy = AllowlistPermissionPolicy(emptySet())
        assertFalse(policy.isAllowed("get_trello_card"))
        assertFalse(policy.isAllowed("outra_ferramenta"))
    }

    @Test fun `verificacao por nome detecta politica defeituosa que permite qualquer nome`() {
        val names = setOf("get_trello_card")
        val defectivePolicy = PermissionPolicy { names.isNotEmpty() }

        assertThrows(AssertionFailedError::class.java) { assertNameRestrictions(defectivePolicy) }
    }

    private fun assertNameRestrictions(policy: PermissionPolicy) {
        assertTrue(policy.isAllowed("get_trello_card"))
        assertFalse(policy.isAllowed("outra_ferramenta"))
    }
}
