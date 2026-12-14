# Desktop 074 — armazenamento local

Requer Desktop 073. Antes de aplicar, exporte um backup pelo FocusFlow atual e feche o aplicativo completamente. Após aplicar o ZIP, recarregue o Maven para obter `org.xerial:sqlite-jdbc` (3.46.1.0), e execute normalmente. Não é necessário instalar um servidor de banco de dados.

## Migração

Na primeira abertura, os seis arquivos UTF-8 existentes (tarefas, objetivos, sessões, modelos pessoais, configurações gerais e notificações) são copiados a uma área temporária, validados e importados em uma transação SQLite. O arquivo `focusflow.db` só é publicado após a transação e verificação de integridade. O ZIP `antes-migracao-074.zip` (ou um nome com UUID se já existir) guarda a cópia original. Os arquivos legados permanecem intactos como recuperação, mas não são mais lidos pelo aplicativo após a migração. Em caso de falha, o aplicativo interrompe a inicialização e mostra um erro; não começa com dados vazios. O marcador `focusflow-db-initialized` impede a reimportação de dados antigos caso o banco seja removido. Não apague o marcador. O lock evita dois processos do Desktop escrevendo no mesmo perfil.

Localização no Windows: `%LOCALAPPDATA%\FocusFlow`. Preferências específicas do PC (Java Preferences, animações, tema elemental, slime) permanecem onde já estavam. O novo banco contém `metadata` (UUID persistente do dispositivo) e `documents` (seis documentos com conteúdo, revisão local e data UTC). Esta é uma etapa de compatibilidade: ainda não há tabelas de entidades individualizadas, fila de eventos, relógio lógico, sincronização ou resolução de conflitos. As revisões de documentos não servem como versões de sincronização por entidade.

## Backup, restauração e limpeza

O formato ZIP v1 continua compatível. A exportação utiliza os registros atuais do banco; a restauração valida os arquivos e substitui todos os documentos numa única transação, preservando a identidade do dispositivo. A limpeza cria e verifica o dump antes de excluir os documentos ativos. O backup de migração e os arquivos antigos **continuam no disco** para recuperação, inclusive após a limpeza; a limpeza não é apagamento seguro de dados. Para retornar ao 073, exporte primeiro o backup atualizado pelo 074 e restaure-o no 073; não confie nos arquivos legados congelados. Se o banco estiver corrompido ou ausente, preserve o diretório inteiro e procure recuperar uma cópia atual, em vez de remover o marcador e reimportar automaticamente.

## Teste de integração

Após o Maven baixar as dependências, execute na raiz do projeto (PowerShell ou CMD):

```
mvn test-compile exec:java -Dexec.mainClass=io.github.dcckaue.focusflow.LocalDataMigrationTest -Dexec.classpathScope=test
```

O teste usa apenas pastas temporárias e verifica as seis coleções, rollback SQL injetado, backup/restauração, limpeza, reabertura e migração inválida. Os testes existentes são classes com `main`, não JUnit. Neste ambiente o driver SQLite e o Maven não estão instalados, e o acesso ao Maven Central não está disponível. O teste de integração é compilado mas não executado aqui. A compilação JavaFX completa também está pendente.
