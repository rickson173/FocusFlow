# Desktop 103 — atualização pública pelo GitHub Releases

Versão pública: **1.0.1** (a versão de desenvolvimento continua sendo 103).

- Consulta `https://api.github.com/repos/rickson173/FocusFlow/releases/latest` sem token, em uma thread separada, com timeout e limite de resposta.
- Verifica ao abrir e aproximadamente a cada 30 minutos enquanto a janela está em uso. Adia avisos automáticos durante um intervalo de foco, quando a janela não está visível/em foco ou quando há uma confirmação de saída. A opção **Configurações > Atualizações > Verificar atualizações** consulta imediatamente, se nenhuma outra consulta estiver em andamento.
- Compara versões numericamente, aceita tags estáveis `v1.0.2` ou `1.0.2` e ignora releases preliminares/rascunhos. Avisa apenas se a versão for superior e o ZIP oficial estiver presente. Links fora do caminho exato do repositório no GitHub são rejeitados.
- Mostra as duas versões, novidades, opção de baixar pelo navegador ou lembrar mais tarde. O programa não instala nem executa arquivos automaticamente. Se o usuário estiver offline, o aplicativo continua utilizável; a consulta manual informa falhas.
- A versão instalada vem do `pom.xml` via `focusflow-version.properties` filtrado pelo Maven. Adicionada dependência Gson 2.11.0 para leitura JSON. O script de empacotamento `docs/Gerar-FocusFlow.ps1` passou a usar a versão do POM nos nomes dos arquivos e no jpackage. O BAT de atualização de desenvolvimento não foi alterado.

## Publicar uma nova versão

1. Atualize a versão do projeto no `pom.xml` de `1.0.1` para `1.0.2` (ou superior), compile e teste.
2. Execute `docs/Gerar-FocusFlow.bat` no Windows. O ZIP público será `target/dist/FocusFlow-1.0.2-Windows.zip`.
3. Em https://github.com/rickson173/FocusFlow/releases, crie uma release com tag `v1.0.2`, notas e o ZIP de mesmo número, testado. Publique como release estável e marque como latest. Não use ZIP de desenvolvimento `FocusFlow-update-*.zip` como distribuição pública.
4. Em uma instalação anterior (1.0.1), consulte Configurações > Atualizações. Deve aparecer 1.0.2 com as notas. O botão abre a URL oficial do ZIP. Salve sessões, feche o aplicativo inclusive na bandeja e extraia o ZIP em outra pasta. Os dados ficam fora da pasta do executável; mantenha backup antes de atualizar.
5. Abra 1.0.2 e verifique novamente: não deve oferecer a própria versão.

## Testes

`ReleaseSupportSelfTest.java`: 22 assertions sobre comparação, formato, pré-release, rascunho, ausência de asset, seleção da plataforma, limite de notas e rejeição de URLs não oficiais. Executar com `java -ea` após compilar o teste e `ReleaseSupport.java`.

Validados neste pacote: lógica pura em Java 21, sintaxe dos Java alterados e integridade do ZIP. Necessário validar ainda: resolução das dependências, build completo, interface, empacotamento Windows e uma release real acessível pelo GitHub. Não foi publicada nenhuma release externa.
