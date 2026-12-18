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
