# Desktop 077 — complemento do motor de sincronização

Pré-requisito: Desktop 076. Exporte um backup, feche completamente o aplicativo e copie `focusflow.db` do diretório de dados (Windows: `%LOCALAPPDATA%\FocusFlow`). Instale o ZIP com o atualizador 2.0. O banco migra de v3 para v4 em transação; não utilize o banco migrado em versões anteriores. Nenhum arquivo Android ou interface JavaFX alterado.

- `sync_events` passa a aceitar ramos concorrentes preservando identidade original (`device_id`, `origin_sequence`) e cursor de leitura local (`sequence`). `LocalData.eventPage(cursor,limit)` retorna o próximo cursor e os eventos; não use a sequência de origem como cursor. A antiga API `eventsAfter` continua para compatibilidade de testes, mas não é apropriada para transporte multi-dispositivo. `sync_heads` é a fonte da versão materializada, não a maior versão encontrada no diário.
- `LocalData.applyReady()` aplica até 500 candidatos compatíveis em uma transação, validando o JSON canônico, a entidade e o documento com os leitores reais. Um erro cancela toda a chamada; nenhum candidato inválido é removido da caixa de entrada. O retorno conta aplicações (uma resolução remota pode arquivar mais de um evento).
- `LocalData.resolveSync(incoming,expectedHead,choice)` revalida a ponta do conflito, aplica a versão escolhida, arquiva o ramo descartado e gera um evento `RESOLUTION/RESOLVE` com dois pais. Para manter o formato existente, `parentEventId` representa o pai de maior versão e `batchId` o segundo pai exclusivamente quando `origin=RESOLUTION`. A versão nova supera ambas. A origem e os UUIDs dos eventos recebidos são preservados. A recepção posterior do mesmo evento é idempotente.
- A aplicação de resolução recebida espera os dois pais, exige que um deles seja o head ativo, valida a ancestralidade do outro e o conteúdo escolhido. O outro ramo é arquivado antes do merge. O head passa a ser o merge nos dois lados. Resoluções concorrentes de uma mesma divergência, ramos remotos sem head local e dependências de merges ainda não aplicados podem permanecer pendentes; não são sobrescritos silenciosamente.
- Tipos materializáveis nesta etapa: TASK, GOAL, TEMPLATES (conjunto pessoal), SETTING (focus e rest). Preferências locais, FOCUS e SESSION (tratamento conjunto do tempo/histórico), e lotes MAINTENANCE permanecem bloqueados. Goals antigos sem revisões explícitas podem exigir normalização antes de aplicação. A classificação READY é estrutural, não uma garantia de que o tipo ou payload pode ser aplicado. A API de decisão do 076 ainda guarda somente intenção; a nova API resolve a transação após escolha explícita.
- As APIs de aplicação não são chamadas pela interface ou rede. A futura integração deve suspender gravações da UI e recarregar os stores em memória após o commit. Não existe sincronização automática, autenticação ou QR Code neste update. Falhas de payload precisam de tratamento/isolamento no transporte; um candidato inválido pode bloquear uma chamada applyReady inteira. Não habilite a rede antes de tratar foco/histórico, autenticação e validação de integração.

## Testes
13 programas Java sem JDBC executados com sucesso, incluindo SyncMaterializerTest (Unicode, JSON inválido, atualização, exclusão isolada, objetivos, duração, modelos). Comandos de migração v3->v4, unicidade de origem, ramos concorrentes e rollback testados em SQLite Python. Quatro programas de integração JDBC compilados, mas não executados por falta do driver neste ambiente. JavaFX completo não compilado. O teste `SyncApplyIntegrationTest` cria dois perfis, migra v3, valida rollback de resolução, eco idempotente e convergência; execute no ambiente Maven com o driver:

```
mvn test-compile dependency:build-classpath -Dmdep.outputFile=target/test-classpath.txt
```

PowerShell:

```
$cp = "target/classes;target/test-classes;" + (Get-Content target/test-classpath.txt -Raw).Trim()
java -cp $cp io.github.dcckaue.focusflow.SyncApplyIntegrationTest
```
