# FocusFlow — 1.0.0

Local-first, open-source desktop productivity tracker built with Java 21 and JavaFX. Track tasks, recurring goals and focus sessions, with weekly, monthly and annual statistics. No account or server required.

## Windows — distribuição portátil

Extraia `FocusFlow-1.0.0-Windows.zip` por completo e abra `FocusFlow.exe`. Mantenha `app/` e `runtime/` ao lado do executável. O Java é incorporado; não é necessário instalar dependências. Os dados ficam em `%LOCALAPPDATA%/FocusFlow`.

## Desenvolvedores / Developers

Abra o projeto no IntelliJ com JDK 21 e execute `mvn javafx:run` usando Maven. Para gerar a distribuição no Windows, execute `docs/Gerar-FocusFlow.bat`. O script procura o JDK 21 e o Maven (inclusive o integrado ao IntelliJ). A primeira compilação precisa de internet para resolver dependências. Saída: `target/dist/FocusFlow-1.0.0-Windows.zip`. Não publique a distribuição antes de testá-la em Windows sem Java instalado. A versão não é assinada digitalmente. Use JDK/JavaFX com licenças redistribuíveis e mantenha os avisos de terceiros incluídos nas dependências e no runtime.

Open source under the MIT license (application source code); bundled third-party components retain their own licenses.

## Histórico de desenvolvimento

## Update 001 — Fundação

Interface escura, navegação, dashboard sem dados fictícios e cronômetro experimental de 50 minutos com pausa, retomada e reinício. Os contadores são temporários; não existe persistência nesta versão. As demais telas são espaços reservados. Sem servidor ou Android.

## Executar no IntelliJ

1. Abra o projeto e aguarde a importação Maven (JDK 21).
2. Abra a janela Maven (View > Tool Windows > Maven).
3. Em Plugins > javafx, execute javafx:run. Alternativamente, use Run Anything (Ctrl duas vezes), digite `mvn javafx:run` e confirme.

O Maven precisa de internet na primeira resolução de dependências. A distribuição autossuficiente é gerada pelo script descrito acima.

## Update 002
Objetivos semanais com cadastro, edição, busca, arquivamento e restauração. Dados em `%LOCALAPPDATA%/FocusFlow/goals.properties` (fora do Git). A meta usa sessões de 50 minutos; contabilização por objetivo ainda não implementada.

## Update 003
Tarefas com objetivo opcional, prazo, prioridade, conclusão e reabertura, edição, exclusão confirmada, busca e filtros. Dados em `%LOCALAPPDATA%/FocusFlow/tasks.properties` (ou `~/.focusflow` fora do Windows). Objetivos existentes preservados. Tarefas não contabilizam pomodoros nesta versão.

## Update 004 — Pomodoro
Sessões de foco de 1–180 minutos (padrão 50), descanso de 1–60 minutos (padrão 10), pausa, retomada, reinício confirmado e avanço manual entre fases. Escolha um objetivo ativo e, opcionalmente, uma tarefa pendente daquele objetivo (ou uma tarefa sem objetivo). Uma sessão de foco concluída conta como um pomodoro, independentemente da duração; o tempo real é exibido separadamente. Descansos e sessões descartadas não contam. A semana começa na segunda-feira; o registro pertence à data local de conclusão. As métricas consideram somente sessões concluídas durante a execução atual. O histórico persistente será implementado no Update 005. Objetivos e tarefas anteriores continuam salvos.

### Update 005 — Histórico persistente
Sessões concluídas são gravadas em `sessions.properties` na pasta de dados local do FocusFlow. O histórico permite filtrar por período, objetivo e texto. Nomes são preservados conforme o início da sessão. Sessões anteriores que existiam apenas em memória não podem ser recuperadas. Use uma única instância da aplicação. Início e fim incluem eventuais pausas; minutos de foco não incluem pausas ou descanso.

## Update 006 — Metas recorrentes

Metas diárias, semanais (segunda a domingo) e mensais. Alterações entram em vigor na data local da edição; alterações no mesmo dia substituem a revisão daquele dia. Consulte a meta vigente em uma data na tela Objetivos. Sessões são agrupadas pelo dia de conclusão, no fuso local, no período inteiro correspondente. Metas antigas são migradas como semanais a partir da segunda-feira da semana da migração; não há informação confiável sobre metas anteriores.

## Update 007 — Dashboard
Indicadores do dia, gráfico de minutos de foco dos últimos 7 ou 30 dias (incluindo dias sem sessões), total de pomodoros e dias ativos, objetivos ordenados pelo progresso e até cinco tarefas pendentes priorizadas por atraso, prioridade e prazo. É possível concluir tarefas diretamente no Dashboard. O gráfico usa a data local de conclusão. Os dados continuam nos mesmos arquivos locais. Nenhuma dependência nova.

### Update 008 — Estatísticas
Períodos de calendário semanais, mensais e anuais, navegação histórica, comparação de tempo, ranking de objetivos e mapa anual de consistência. O cumprimento de metas considera somente períodos encerrados, com revisão estável e objetivos atualmente ativos; datas antigas de arquivamento não estão disponíveis. Nenhuma mudança nos arquivos pessoais.

### Update 009 — Notificações

Configure os alertas em Configurações e use Testar notificação. O cronômetro continua ao minimizar; se a bandeja estiver disponível, abra novamente pelo ícone FocusFlow. Sair encerra a aplicação e pede confirmação quando há intervalo ativo. Os lembretes verificam tarefas com prazo hoje ou vencidas e metas que encerram hoje ou amanhã, uma vez por dia por tipo durante cada execução. O Windows pode suprimir balões e sons conforme suas configurações. Preferências ficam em `notifications.properties` junto aos dados locais. Nenhuma nova dependência.

### 0.10.0 — Configurações e dados
Tema claro/escuro, três cores de destaque, duração padrão, backup ZIP e restauração, exportação CSV e acesso à pasta local. A restauração substitui os cinco arquivos de dados conhecidos e encerra o aplicativo. Uma cópia anterior é gravada na pasta local antes da restauração. Use somente uma instância do FocusFlow. O CSV usa ponto e vírgula, UTF-8 e horários UTC.

### Update 013 — Dashboard unificado
O menu Estatísticas foi removido: o Dashboard reúne os indicadores de hoje, progresso das metas, gráfico único de foco com períodos de 7/30 dias, semana, mês e ano, comparação, ranking por objetivo, sequência produtiva, cumprimento de metas e calendário anual. A atividade recente foi retirada; as sessões individuais continuam na tela Histórico. Nenhuma alteração nos arquivos pessoais.

### Desktop 078 — cronômetro temporal
Snapshots portáteis, recuperação de intervalos, pareamento transacional de conclusão e histórico, e resolução interna de conflitos entre intervalos ainda não concluídos. A rede, o offset medido e a interface de conflitos ainda não estão habilitados. Veja [SINCRONIZACAO-078](docs/SINCRONIZACAO-078.md).

### Desktop 079 — transporte TLS local
Servidor e cliente TLS autenticados, paginação e confirmação de staging. A ativação automática ainda está desabilitada até o pareamento e a integração da interface. Veja [SINCRONIZACAO-079](docs/SINCRONIZACAO-079.md).

### Desktop 080 — descoberta automática IPv4
Descoberta direcionada ao UUID do computador, com broadcast local, candidatos deduplicados e autenticação posterior por TLS. Ativação continua desabilitada até o pareamento seguro. Veja [SINCRONIZACAO-080](docs/SINCRONIZACAO-080.md).
