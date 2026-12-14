# Desktop 086 — sincronização mais responsiva
Pré-requisito: Desktop 085. Use junto ao Mobile 014. Encerre intervalos antigos e faça backup antes da atualização.
O transporte sinaliza eventos novos após o commit. A interface verifica o sinal a cada 500 ms, com nova tentativa periódica a cada 4 s, preservando os bloqueios durante diálogos, depuração e conflitos. A aplicação continua no thread JavaFX; alterações já pendentes e lotes grandes podem exigir mais ciclos.
Início e retomada locais restauram o contador monotônico a partir do snapshot UTC gravado, para não acrescentar o tempo gasto ao persistir.
Sem alterações no banco, dependências ou portas. Testes isolados não substituem o teste integrado no Windows.
