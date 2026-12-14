# Desktop 079 — transporte TLS local

Pré-requisito: Desktop 078. Sem alterações no Android Studio. O banco permanece na versão 4; exporte backup e copie focusflow.db com o aplicativo encerrado.

## Escopo

- `core/net/SyncServer`, `SyncClient` e `SyncWire`: protocolo binário versionado 1, TCP sobre TLS 1.2/1.3, sem serialização Java e sem nova dependência. Escolheu-se requisição/resposta TLS em vez de WebSocket nesta etapa; cada operação abre nova conexão, o que permite retomar após interrupção sem sessão TCP permanente.
- `DesktopSyncTransport` conecta a implementação ao SQLite via `LocalData.transportPage` e `receiveEvents`. A instância pertence ao ciclo de vida do Main e é encerrada antes de fechar o banco. Nenhum listener é iniciado automaticamente: o futuro pareamento deve fornecer SSLContext com chave privada, endereço de bind e registro de credenciais autorizadas. Não há configuração, certificado de produção, porta fixa, firewall, descoberta, QR Code nem agendamento automático de reconexão nesta versão.
- O cliente exige UUID remoto esperado e SHA-256 do certificado obtido por canal confiável; valida validade e pin exato do certificado. Cada dispositivo apresenta UUID e segredo aleatório de 32 bytes (o registro deve guardar apenas SHA-256 do segredo no servidor; cliente deve guardar segredo em armazenamento seguro). Não se deve aceitar todos os certificados ou tokens. Não há credenciais padrão. O teste usa certificado temporário, não distribuído. O protocolo atualmente aceita PUSH somente do dispositivo autenticado; encaminhamento de eventos de terceiros exige desenho de autorização separado.
- PING devolve timestamps de recepção e envio; o cliente estima RTT e offset (relógio servidor menos relógio cliente), sem incluir handshake. É estimativa sob hipótese de latência simétrica; amostragem repetida, seleção de menor RTT, persistência e aplicação aos snapshots ficam para integração futura.
- PULL recebe cursor do diário do servidor e limite (1–100). Resposta retorna cursor e eventos. O consumidor deve persistir os eventos localmente antes de avançar seu cursor. O cursor não é a sequência de origem. Não há confirmação persistente de PULL nesta versão; o futuro coordenador é responsável por ela. PUSH recebe lote de 1–100 eventos e devolve quantidade recebida e inserida apenas após retorno bem-sucedido da transação de staging. Se conexão cair antes de ACK, o cliente poderá reenviar o mesmo lote; o banco deduplica por UUID e verifica sequência. Não confundir ACK com aplicação nos dados ativos.
- Máximo 8 MiB por frame, 4 conexões em processamento, timeout de leitura de 5 s e prazo de 20 s por operação (cliente também usa timeout de conexão de 4 s). A página SQLite limita o orçamento estimado a 7 MiB antes de ler payloads. Um evento maior que o orçamento impede avanço do cursor e retorna LIMIT; fragmentação de eventos grandes não foi implementada. Não transmitir ou registrar token em logs.
- Respostas: OK=0, AUTH=1, INVALID=2, RETRY=3, LIMIT=4. A codificação usa inteiros big-endian, UUID em dois longs, textos UTF-8 com comprimento int (-1 para null). O frame contém comprimento int, magic 0x46465359, versão byte 1, operação/status byte, UUID do emissor e, em requisição, token bruto de 32 bytes dentro de TLS. Formato completo em SyncWire, SyncClient e SyncServer. PING=1, PULL=2, PUSH=3.
- Rede nunca chama `applyReady` ou `resolveSync`; estado da interface e cronômetro não é modificado por uma thread de rede. A sincronização real será habilitada somente após pareamento, coordenação de UI e tratamento de offset/conflitos. Conflitos envolvendo conclusão de pomodoro continuam bloqueados conforme 078.

## Testes

Compilação Java 21 das classes independentes de JavaFX, todos os testes e Java 17 do core. Os 14 testes sem JDBC anteriores e `SyncTransportTest` passaram. Este último abre servidor e cliente TLS reais em loopback, testa pin, UUID, token, páginas, ACK duplicado, falha de staging simulada, limites e codificação. Para executar manualmente, gere certificado apenas de teste fora do projeto:

```
keytool -genkeypair -alias sync -keyalg RSA -keysize 2048 -validity 3 -dname "CN=FocusFlow test only" -storetype PKCS12 -keystore test.p12 -storepass testpass -keypass testpass -noprompt
java -cp <classes> io.github.dcckaue.focusflow.core.net.SyncTransportTest test.p12 testpass
```

Driver SQLite JDBC e JavaFX não estão disponíveis neste ambiente: compilação completa, integração TLS+SQLite, firewall Windows, execução Android e comunicação entre dispositivos físicos ainda não verificadas. Nenhuma alteração de schema ou dependência.
