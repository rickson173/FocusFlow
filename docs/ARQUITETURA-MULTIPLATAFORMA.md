# FocusFlow — arquitetura multiplataforma (073)

## Primeira extração, sem migração de dados

Base: updates acumulados até 072 (053 e 024 original ignorados). O pacote `io.github.dcckaue.focusflow.core` fica temporariamente em `src/main/java` do Desktop. Ele não depende de JavaFX, Swing, JNA, preferências, arquivos ou rede. O Maven atual continua compilando tudo sem alterações no pom. O módulo separado FocusFlow-Core será criado em etapa posterior; não é necessário criar a pasta agora.

| Core portátil | Adaptador Desktop |
|---|---|
| Countdown: estado, pausa, retomada, conclusão única, tempo restante | FocusTimer; Main e DebugClock mantidos |
| DateRange: períodos de calendário, limites exclusivos | StatisticsMetrics.Range e GoalStore.Period |
| CompletedSession: contrato mínimo de leitura | SessionStore.FocusSession |
| Productivity: dias, totais, sequência e seleção de período | DashboardMetrics e StatisticsMetrics |

Os tipos de tarefas e metas ainda estão nos stores Desktop; ranking por objetivo, cumprimento de metas, prioridades e persistência continuam nesses componentes. Os formatos de dados existentes não mudam. Sem alterações no Main, CSS, backup, ícones, bandeja, temas, mascote e animações. Nenhuma dependência nova.

## Contratos para as etapas seguintes

- UUIDs existentes são preservados; sessões usam Instant e os cálculos diários recebem ZoneId explicitamente.
- O cronômetro recebe uma fonte monotônica injetada. Valores de nanoTime não devem ser transmitidos entre dispositivos; para sincronizar, serão necessários estado persistido, horários UTC, duração, revisões e eventos de sessão.
- O registro de evento e a gravação do dado devem ser atômicos antes de habilitar sincronização. Não sobrescrever arquivos inteiros por timestamp.
- Detectar concorrência por causalidade/revisões, não pela igualdade de segundos; preservar versões conflitantes e registrar a decisão de resolução como evento.
- Alterações offline e exclusões deverão ser propagadas de forma idempotente. Backup/restauração e limpeza geral precisam de protocolo explícito.
- Android usará um adaptador nativo de armazenamento e ciclo de vida; ainda não há integração de Gradle nem teste em dispositivo.

## Validação local

O teste `PortableCoreTest` pode ser executado com assertions habilitadas e JDK 17+; os testes Desktop atuais usam JDK 21. A compilação do core por si só não valida o aplicativo JavaFX ou Android.
