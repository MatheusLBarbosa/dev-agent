# Dev Agent

Primeiro incremento: harness determinístico com executor simulado e checkpoints em memória, sem integração com serviços externos.

Requisitos: JDK 25 e acesso à rede para baixar o Gradle e as dependências. Para usar um diretório temporário exclusivo e removê-lo ao terminar, execute em Bash:

```bash
(
  gradle_temp_dir=$(mktemp -d "${TMPDIR:-/tmp}/dev-agent-gradle.XXXXXXXX") || exit 1
  trap 'rm -rf -- "$gradle_temp_dir"' EXIT
  GRADLE_USER_HOME="$gradle_temp_dir" ./gradlew test --no-daemon
)
```

O comando remove apenas o diretório temporário criado por essa execução; os arquivos de build continuam no projeto. Uma interrupção que não possa ser capturada, como `SIGKILL`, pode impedir a limpeza.

O harness cria `PENDING`, registra `RUNNING` antes de invocar o executor e registra `COMPLETED`, `FAILED` ou `UNKNOWN` conforme o resultado. Exceções do executor são tratadas como resultado desconhecido sem salvar a mensagem nem o stack trace. O chamador do executor deve fornecer apenas detalhes apropriados para armazenamento, sem credenciais ou outros dados sensíveis. Não há retry automático.

A criação é atômica por ID e rejeita duplicatas na mesma instância do repositório. Essa garantia é limitada ao mesmo `executionId` e à mesma instância; não garante idempotência geral das operações. O repositório em memória não tem durabilidade: todos os checkpoints desaparecem quando o processo termina. Uma interrupção após um efeito externo e antes do checkpoint final pode deixar a execução em `RUNNING`. Não há recuperação automatizada.

## Execução controlada de ferramentas

O segundo incremento fornece uma fundação independente para registrar ferramentas, validar argumentos e autorizar chamadas, sem integração com o harness. `ToolDefinition` descreve a ferramenta e seus argumentos; `ToolCall` identifica a solicitação. `ToolRegistry` localiza a implementação, `ArgumentValidator` confere os argumentos e `PermissionPolicy` decide a autorização. `ToolExecutor` coordena essas verificações e a invocação.

A ordem é política de permissão, consulta ao registro, validação e invocação. A política inicial usa allowlist por nome e nega por padrão. Uma ferramenta não autorizada é rejeitada antes de consultar o registro, mesmo que não exista. Argumentos obrigatórios ausentes, argumentos nulos, de tipo incorreto ou não declarados, e strings em branco quando `nonBlank` está habilitado são rejeitados, sem coerção. Argumentos opcionais podem estar ausentes.

O `callId` permite identificar e correlacionar chamadas, mas não garante deduplicação nem idempotência.

Uma ferramenta retorna `ToolOutcome`: `Success`, `Failure` ou `Unknown`. O executor converte esse resultado em `ToolResult`, associando o ID original da chamada. Solicitações barradas antes da invocação produzem `Rejected`, com `PERMISSION_DENIED`, `TOOL_NOT_FOUND` ou `INVALID_ARGUMENTS`. Exceções inesperadas da ferramenta produzem `Unknown` com mensagem genérica. Exceções no registro, na validação ou na política são propagadas. No `ToolExecutor`, uma `InterruptedException` é propagada após restaurar o indicador de interrupção; esse tratamento específico não se estende automaticamente ao harness do primeiro incremento. Uma interrupção não comprova ausência de efeitos colaterais. Não há retry automático.

O executor cria um snapshot protegido contra modificações do mapa de argumentos e usa o mesmo snapshot para validar e executar. Não há suporte a valores mutáveis aninhados nem garantia diante de modificações concorrentes do mapa original durante a criação do snapshot. O registro e a política não oferecem suporte a alterações concorrentes durante uma chamada.

Exemplo de consulta simulada, com dados exclusivamente fictícios:

```kotlin
val registry = InMemoryToolRegistry().apply { register(GetTrelloCardTool()) }
val executor = ToolExecutor(registry, DefaultArgumentValidator(), AllowlistPermissionPolicy(setOf("get_trello_card")))
val result = executor.execute(ToolCall("call-1", "get_trello_card", mapOf("cardId" to "card-1")))
// ToolResult.Success("call-1", "Card fictício: Planejar incremento")
```

As classes do exemplo pertencem ao pacote `devagent.tools`. A ferramenta não acessa o Trello nem qualquer serviço externo. A autorização centralizada se aplica somente a chamadas feitas pelo `ToolExecutor`; chamadas diretas a uma `Tool` não passam por ela. O executor não constitui uma sandbox. Ferramentas futuras devem evitar retornar dados sensíveis indiscriminadamente.
