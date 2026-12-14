# Desktop 080 — descoberta IPv4 local

Pré-requisito: Desktop 079. Sem alteração de schema, dados pessoais, dependências ou Android Studio.

## Escopo e segurança

- `core/net/LanDiscovery`: descoberta dirigida pelo UUID do PC, conhecido previamente pelo futuro QR Code. A cada busca, enumera novamente as interfaces IPv4 ativas e seus endereços de broadcast; não depende de IP fixo. A variante com destinos explícitos permite procurar também no último endereço conhecido. Executar em worker, nunca na UI. Retorna até 16 candidatos, deduplicados, em uma janela de 100–10000 ms, com uma tentativa adicional no meio da janela. O consumidor deve tentar os candidatos e validar o pin TLS, UUID e autenticação com `SyncClient`, descartando candidatos inválidos. Não confiar no endereço por si só. O agendador de reconexão será integrado em etapa posterior.
- `DesktopSyncTransport.start(..., boolean advertise)` permite ativar o responder junto com o servidor TLS; a assinatura anterior mantém descoberta desativada. O responder fecha antes do servidor, e falha ao iniciar discovery encerra o servidor recém-criado. Nenhum listener começa automaticamente. Para acompanhar mudanças de IP, a futura integração deve iniciar TLS em bind IPv4 wildcard ou reiniciá-lo ao mudar a interface se o usuário selecionar bind específico. Se TLS falhar posteriormente, o cliente não considerará a resposta UDP prova de disponibilidade.
- UDP 43987, IPv4 local. Consultas somente para UUID exato, resposta unicast ao IP/porta de origem, taxa limitada a 32 respostas/s, somente sub-redes locais (ou loopback nos testes), sem token, certificado, nome pessoal ou dados do usuário. Não fornece anonimato: o UUID do PC e a porta do serviço são observáveis na LAN. O futuro pareamento deve entregar UUID e pin por QR Code; UDP não autentica a identidade. O pin TLS protege o segredo do dispositivo antes da transmissão. Não expor portas no roteador.
- Escolha desta versão: broadcast IPv4 em vez de mDNS/NSD para não adicionar dependências. O Android utilizará o mesmo protocolo em worker com permissões de rede aplicáveis. IPv6-only, redes de convidados, isolamento de clientes, VPNs, bloqueios de firewall e roteadores que filtram broadcast podem impedir a descoberta; futuro fallback por IP/QR. Não modifica o firewall Windows. Não faz busca pela internet ou por toda a faixa de endereços.

## Formato UDP v1

40 bytes exatos, big-endian: magic int `0x46464453` (FFDS), versão byte 1, tipo byte 1=QUERY/2=REPLY, UUID do PC (dois longs), nonce aleatório de 128 bits (dois longs), porta TLS unsigned short (0 em QUERY, 1–65535 em REPLY). Resposta ecoa UUID e nonce, sai da porta UDP de descoberta. O cliente usa IP de origem do datagrama, nunca IP arbitrário anunciado. Nonce protege contra respostas antigas, não contra adversário ativo na rede. TLS 079 é inalterado.

## Validação

Compilação independente Java 21 das classes de negócio e testes (sem JavaFX), Java 17 do core. Os 15 programas anteriores executáveis sem SQLite JDBC e LanDiscoveryTest passaram. O novo teste usa UDP real em loopback, broadcast dirigido real na interface do ambiente, candidato descoberto seguido por conexão TLS com pin, pin incorreto, UUID incorreto, pacote malformado, respostas repetidas, nonce inválido, encerramento e mudança simulada de IP/porta por loopback. Não é teste de DHCP real nem teste entre dois aparelhos físicos. `LanDiscoveryTest` recebe o mesmo certificado temporário e senha de `SyncTransportTest` (ver doc 079). Nenhum certificado de teste incluído no ZIP.

Ainda pendentes: SQLite JDBC integrado, JavaFX completo, Android, firewall Windows, QR Code, credenciais persistentes, reconexão em segundo plano, aplicação dos eventos à UI. Nenhuma mudança visual. Não há sincronização ativa nesta etapa.
