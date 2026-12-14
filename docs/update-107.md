# Update 107 - diagnostico incremental

- Fixar Temurin 21.0.13.1+2 x64 no CI (atualizar conscientemente em releases de runtime).
- Comparar modulos como conjunto, nao como texto ordenado. Ignorar apenas .jpackage.xml (metadado do empacotador portable), manter hashes de todas as dependencias e validacao do launcher.
- Manifesto registra tambem versao de build, fornecedor e arquitetura quando disponiveis.
- Auditoria no CI compara o ZIP completo novo e a ultima release publicada, exibindo a causa de incompatibilidade. A release permanece rascunho.
- Atualizar o workflow ativo: Copy-Item docs/Release-Desktop.yml .github/workflows/release.yml -Force
- Versoes antigas 1.0.3/1.0.4 ainda executam o comparador anterior: usar o pacote completo 1.0.5 como ponte e testar 1.0.6 incremental.
- Dependencias realmente diferentes continuam exigindo pacote completo; nao ha substituicao seletiva de bibliotecas nesta versao.
