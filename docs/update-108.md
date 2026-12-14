# Desktop 108 — DEV e produção

- Base Maven local alinhada com a release confirmada 1.0.6.
- Título e rodapé DEV para execução fora do app-image Windows oficial.
- BUILD 108 no título e nas configurações somente no modo DEV.
- Consultas automáticas, ofertas e instalação de releases desativadas em DEV; botão de consulta manual somente informativo.
- App-image oficial mantém a versão pública, verificação automática e atualização incremental.
- O GitHub Actions continua aplicando a versão da tag ao POM temporário de CI. A versão local não muda com a publicação: ao lançar nova versão, alinhar o POM local no próximo update de desenvolvimento. Atualizar build no arquivo focusflow-version.properties em futuros updates.
- Detecção pelo JAR e estrutura do app-image, não por nome de IDE nem variável de ambiente.
- BAT, workflow, dependências, dados e Android não alterados.
- Testar execução local, consulta manual e pacote oficial em Windows antes da próxima release.
