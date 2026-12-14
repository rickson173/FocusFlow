# Desktop 105 - GitHub Actions para releases Windows

O BAT de desenvolvimento continua inalterado. A versao local segue em 1.0.1 para testar o aviso da futura 1.0.2. O workflow aplica a versao solicitada somente na copia temporaria de CI, sem alterar o repositorio.

## Ativacao unica no projeto

A lista de caminhos do BAT nao permite `.github/`, por isso o modelo foi entregue em `docs/Release-Desktop.yml`. No PowerShell, dentro de `C:\Dev\Projetos\FocusFlow`:

```powershell
New-Item -ItemType Directory -Force .github\workflows | Out-Null; Copy-Item docs\Release-Desktop.yml .github\workflows\release.yml -Force
```

Revise o workflow, adicione `docs/Release-Desktop.yml`, `docs/update-105.md` e `.github/workflows/release.yml` ao Git, faca commit e push na branch main.

## Primeiro teste (nao publica nada)

Abra https://github.com/rickson173/FocusFlow/actions. Selecione **FocusFlow Desktop - Release Windows**, clique Run workflow, use main e versao 1.0.1. O workflow usa JDK 21, Maven, o empacotador Windows existente (`docs/Gerar-FocusFlow.ps1`), testes Maven, teste Java de 22 assertions e conferencia dos arquivos no ZIP. Baixe o artefato `focusflow-windows-1.0.1` e teste o executavel. Inclui SHA256SUMS.txt. O ZIP distribuivel tem um runtime Java incluido, nao um instalador MSI. Nao ha assinatura Authenticode configurada.

## Release publica, depois de testar

Crie uma tag `v1.0.2` no commit aprovado e envie essa tag ao GitHub. O workflow aplica 1.0.2 no POM da copia de CI, gera `FocusFlow-1.0.2-Windows.zip`, verifica o pacote e cria uma release em rascunho com o arquivo e SHA256. Revise as notas e o pacote antes de clicar em Publish release (estavel e latest). Rascunhos e execucoes manuais nao avisam usuarios. A release so fica disponivel apos a publicacao explicita. Nao reutilize tags de releases ja publicadas.

A versao local permanece 1.0.1; para testar o aviso, execute a instalacao anterior apos publicar. Para testar a instalacao publica, feche a versao antiga, extraia a nova em outra pasta e abra o executavel. Preserve os dados e faca backup antes do teste.

## Validacao

Workflow entregue para teste inicial no GitHub. Empacotamento Windows e execucao real dependem dos runners e ainda nao foram executados nesta entrega.
