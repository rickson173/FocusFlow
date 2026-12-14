# Desktop 076 — motor de classificação e caixa de entrada durável

Pré-requisito: Desktop 075. Feche o aplicativo, exporte um backup e copie o `focusflow.db` com o aplicativo fechado. O SQLite passa de versão 2 para 3; as tabelas de documentos e eventos locais são preservadas. Não abra o banco atualizado com versões anteriores. Nenhum projeto Android é alterado.

## O que funciona nesta etapa

- `core/SyncPlanner`: classificador Java sem dependência de JavaFX ou SQLite. Usa UUID do evento pai, tipo e ID da entidade, versão e conteúdo anterior; não ordena ações pelo horário de parede. Ações simultâneas na entidade `FOCUS/active` são concorrentes mesmo se o relógio de um dispositivo estiver adiantado.
- `sync_inbox`: armazena eventos recebidos em transação independente. UUID repetido com conteúdo idêntico é ignorado; UUID reutilizado com conteúdo diferente, sequência repetida do mesmo dispositivo e falsa identidade local desconhecida são rejeitados. Um lote inválido não é aceito parcialmente. Limite de 500 eventos e 64 Mi de unidades UTF-16 de payload total por lote; não substitui limites de transporte.
- `sync_decisions`: armazena intenção KEEP_LOCAL ou KEEP_REMOTE com UUID da versão local comparada e data. A intenção fica indisponível se a versão local mudar ou se chegar um descendente conflitante da versão remota. Os payloads permanecem preservados.
- `LocalData.receiveEvents`, `pendingSync`, `syncConflicts`, `decideSync`: API interna para integrar a comunicação e a futura tela. A lista de conflitos mostra as pontas dos ramos conflitantes, não todos os eventos intermediários. Várias entidades divergentes podem coexistir.

| Estado | Significado |
| --- | --- |
| READY | Pai coincide com o head local ou nova entidade sem concorrência. Candidato à futura aplicação, não significa dados aplicados. |
| WAITING_PARENT | Pai ainda ausente ou ainda na caixa de entrada. |
| CONFLICT | Ramos concorrentes conhecidos, incluindo exclusão contra edição e sessões simultâneas. |
| MAINTENANCE | Evento de restauração/limpeza ou descendente remoto bloqueado; não aplicar automaticamente. |
| INVALID | Ancestralidade conhecida incompatível (entidade, versão ou conteúdo anterior). |

## Limites importantes

Esta etapa não abre portas de rede, não autentica dispositivos e não aplica eventos remotos aos documentos, cronômetro ou histórico. A escolha é uma intenção, não uma resolução final; não deve ser apresentada ao usuário como sincronização concluída. O próximo complemento do motor deve materializar os eventos válidos na transação de negócio e criar uma resolução convergente que referencie ambos os ramos, incluindo o tratamento conjunto de histórico e foco. Eventos de manutenção exigem aprovação do lote inteiro; pares com dois ou mais ramos remotos sem head local exigem seleção explícita entre ramos. O classificador usa igualdade do JSON canônico produzido pelo EventChanges 075; a validação semântica de payloads remotos deve preceder a aplicação. O diário local ainda usa sequência local e não recebe eventos externos diretamente; um cursor de transporte não pode reutilizar a sequência de um dispositivo diferente. O pareamento inicial precisa definir uma base compartilhada e evitar duplicar eventos BASELINE independentes. O classificador carrega o diário e a caixa de entrada em memória; indexação/paginação da análise e retenção precisam ser tratadas antes de habilitar sincronização de grandes históricos.

## Testes

`SyncPlannerTest` cobre concorrência, entidades independentes, dependências fora de ordem, ancestralidade inválida, manutenção, exclusão, foco simultâneo e relógio de parede regressivo. `SyncInboxIntegrationTest` cobre migração v2->v3, deduplicação, rollback de lote, persistência da escolha e invalidação da escolha antiga. São programas `main`, não JUnit. Após baixar dependências no Maven:

```
mvn test-compile dependency:build-classpath -Dmdep.outputFile=target/test-classpath.txt
```

PowerShell:

```
$cp = "target/classes;target/test-classes;" + (Get-Content target/test-classpath.txt -Raw).Trim()
java -cp $cp io.github.dcckaue.focusflow.core.SyncPlannerTest
java -cp $cp io.github.dcckaue.focusflow.SyncInboxIntegrationTest
```

No ambiente de geração, os 12 programas não dependentes de JDBC passaram; os SQLs novos foram executados em SQLite via Python. Os três testes de integração JDBC (`LocalDataMigrationTest`, `EventJournalIntegrationTest`, `SyncInboxIntegrationTest`) foram compilados, mas não executados por falta do driver. JavaFX completo não compilado neste ambiente.
