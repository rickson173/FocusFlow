# BUILD 129 — Barra de título nativa

Base: BUILD 128. Reaplica a aparência nativa após eventos de restauração, maximização, foco, visibilidade e tela cheia. Dois disparos únicos (60/320 ms), cancelados quando a janela fica oculta/minimizada. Sem temporizador periódico adicional. A cor é lida do tema atual em cada disparo. Windows 11 recebe também os atributos DWM de cor da barra e texto; Windows 10 mantém o modo imersivo com fallback 20/19. Tema claro restaura as cores padrão. Sem alterações em sincronização, dados ou releases públicas.

Validação: sintaxe Java e integridade ZIP; comportamento nativo requer teste no Windows.
