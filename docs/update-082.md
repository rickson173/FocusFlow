# Desktop 082 — Central de dispositivos e conflitos

Requisito: Desktop 081. Nenhuma alteração Android. Feche o programa e faça backup do banco antes de aplicar o ZIP. Não altera a versão 4 do banco nem acrescenta dependências.

Em Configurações > Dispositivos e sincronização:
- Gerar QR de pareamento real (`PairingTicket.toUri()`); corrigido o método ausente do 081. A tela remove o QR após expiração/uso.
- Listar UUIDs autorizados; revogar um dispositivo interrompe a rede primeiro. A versão 081 não registra nomes amigáveis.
- Ativar a rede explicitamente em IPv4 privado, somente após parear. Habilita TLS autenticado e descoberta UDP 43987. A rede fica desligada a cada nova abertura. O firewall/rede local pode exigir configuração; após mudança de endereço do próprio PC, desative/ative a rede.
- Atualizar a lista mostra última atividade autenticada nesta abertura, não conexão contínua. Não há atualização automática da interface nesta versão.
- Eventos recebidos são somente armazenados na caixa de entrada. A central exibe conflitos paginados, ambas as versões, ação, origem e horário local, e grava a escolha. Uma escolha anterior fica inválida quando o conflito muda.
- Aplicação manual de alterações compatíveis e resolução individual de conflitos não temporais suportados. O programa desliga a rede e encerra depois de aplicar para não gravar modelos desatualizados em memória. Abra novamente. Se nada for aplicado, o programa permanece aberto. O banco mantém os ramos descartados.
- Cronômetro e histórico: escolhas de conflitos são registradas, mas a aplicação temporal está bloqueada nesta interface até integração de relógios e conciliação do histórico. Conflitos sem versão local, operações de manutenção e tipos não suportados continuam pendentes.

Validação: compilação Java 21 das classes independentes do JavaFX com Bouncy Castle local, 17 programas de teste (inclui TLS e broadcast reais), parse sintático de todos os fontes. Testes de integração JDBC foram compilados mas não executados por falta do driver SQLite neste ambiente. JavaFX, ZXing e Windows não foram testados integralmente. A versão Android ainda não existe para pareamento real; testar antes com dados não críticos. O protocolo continua compatível com os ZIPs 079–081 entregues, usando PairingTicket, não a variante de desenvolvimento PairingCode.
