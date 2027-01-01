<!-- =============================================================================
EH3D-ANDROID-CONTROL
Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
GPL-3.0-or-later - see LICENSE
============================================================================= -->

<p align="center">
  <img src="images/EH3D_BANNER.svg" alt="EH3D-ANDROID-CONTROL banner" width="100%">
</p>

# 🤖 EH3D-ANDROID-CONTROL

<p align="center"><a href="README.md">🇺🇸 English</a> | <a href="README_spa.md">🇪🇸 Español</a> | <a href="README_fra.md">🇫🇷 Français</a> | <a href="README_ita.md">🇮🇹 Italiano</a> | <a href="README_deu.md">🇩🇪 Deutsch</a> | <a href="README_zho.md">🇨🇳 中文</a> | <a href="README_jpn.md">🇯🇵 日本語</a> | 🇵🇹 <b>Português</b></p>

### A aplicação Android dos programas EH3D: segue em tempo real as máquinas Bungard da oficina através do EH3D-SERVER, para-as, mostra o trabalho em 2D e 3D e a câmara do cabeçote de furação

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-blue.svg" alt="GPL 3.0 or later">
  <img src="https://img.shields.io/badge/Stack-Kotlin%20%2B%20Jetpack%20Compose-7F52FF.svg" alt="Kotlin, Jetpack Compose">
  <img src="https://img.shields.io/badge/Languages-8-00E5FF.svg" alt="Languages">
  <img src="https://img.shields.io/badge/Version-0.3.7-0f6cbd.svg" alt="Version">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-FFB020.svg" alt="Maturity">
</p>

---

**Verificação de honestidade - o que funciona hoje:** as regras da aplicação (ler o que o EH3D-SERVER diz das máquinas, dos trabalhos e do cabeçote, a posição do cabeçote a partir dos passos feitos, a geometria 2D e isométrica, os idiomas, as verificações de endereço e a conservação da sessão) estão escritas e testadas num computador. Os ecrãs estão escritos para Android no tema Forge dos programas EH3D, mas **a aplicação nunca foi executada num telemóvel contra um servidor real**, a paragem de emergência nunca parou uma máquina real e a câmara nunca mostrou uma placa real.

---

> **Estado de segurança:** esta aplicação não é um sistema de segurança e não substitui a paragem de emergência da máquina. A sua paragem cancela o trabalho em curso através do servidor, que para a máquina e desliga os motores; precisa que a rede e o servidor funcionem. Qualquer utilizador com sessão iniciada pode parar uma máquina, mesmo quem só pode ver (a aplicação só dá uma paragem como confirmada quando o servidor o diz), e nenhum trabalho é iniciado a partir do telemóvel; a palavra-passe só é enviada para um endereço da rede local ou por https, e a sessão é guardada cifrada no telemóvel.


## 📋 Num relance

| | |
|---|---|
| Versão | `0.3.7` |
| Maturidade | Estrutura inicial |
| Testes | 750 testes unitários na JVM |
| Tecnologias | Kotlin, Jetpack Compose |
| Em hardware real | Ainda não: a aplicação não foi executada num telemóvel, contra um servidor real nem com uma máquina; o primeiro a experimentar é entrar no EH3D-SERVER da oficina. |

**Ir para:** [Visão geral](#-visão-geral) · [Arquitetura](#-arquitetura) · [Início rápido](#-início-rápido) · [Testes](#-testes) · [Estrutura](#-estrutura-do-repositório) · [Relacionados](#-projetos-relacionados)

## 🚦 Estado do projeto

Cada linha é uma parte deste repositório e a luz diz até onde chega hoje. É escrita com o que o repositório consegue demonstrar (testes, compilações, execuções), não com o que está previsto.

🟢 Feito e verificado · 🟡 Funciona, com limites conhecidos · 🟠 Feito a meio ou ainda por verificar · 🔴 Por fazer ou a não funcionar

| Área | Estado | O que significa aqui |
|---|---|---|
| Software | 🟠 | Os ecrãs e as regras da aplicação estão escritos para Android; as regras compilam-se e testam-se sem telemóvel. |
| Testes | 🟡 | testes unitários na JVM: o que o servidor diz da frota, dos trabalhos e do cabeçote, a posição do cabeçote, a geometria 2D e isométrica, os idiomas e as verificações de endereço e versão. |
| Monitorização | 🟠 | Cada máquina da oficina com o seu estado, trabalho, progresso, passos feitos e tempo que falta, lido do servidor a cada segundo e meio, ou de imediato quando um evento em direto do servidor diz que algo mudou (a cada três segundos enquanto os dois fluxos de eventos estiverem abertos); um aviso quando uma máquina espera pelo operador ou para. Escrito, não executado contra um servidor real. |
| Ligação | 🟠 | O início de sessão renova-se sozinho no último quarto da sua duração, as sessões abertas podem ser listadas e fechadas, as recusas do servidor são ditas em oito idiomas com a mesma tabela do Studio, e o tempo limite, as novas tentativas e uma pesquisa opcional do servidor na rede local (desligada por predefinição) são definições. Escrito e testado contra um servidor simulado; não executado contra um real nem num telemóvel. |
| Paragem de emergência | 🟠 | Um botão vermelho que pergunta duas vezes e cancela o trabalho em curso através do servidor (uma máquina ou todas). Qualquer utilizador com sessão iniciada, mesmo quem só pode ver. Nunca parou uma máquina real e não substitui a sua paragem física. |
| Preparar trabalhos | 🟠 | Escolher furação, fresagem, ambas ou um programa de G-code e o ficheiro do telemóvel; as ferramentas do ficheiro com a sua contagem (e o diâmetro, quando o ficheiro o declara), desligar ferramentas, começar por uma; pausar, cancelar e retomar um trabalho parado (de qualquer tipo) de onde parou, com o ficheiro guardado pelo servidor; ler o interruptor das linhas `$` do GRBL da máquina. O servidor não tem lista de ficheiros, por isso o ficheiro é enviado a partir do telemóvel. O trabalho é enviado retido: esta aplicação nunca o inicia, retoma ou confirma; isso faz-se no EH3D-STUDIO ou no painel da máquina. Escrito, nunca executado contra um servidor ou uma máquina reais. |
| Visor 2D e 3D | 🟠 | A placa, os furos (um anel até serem furados), os trajetos (ténues até serem cortados) e o cabeçote, em 2D e numa vista isométrica que roda com o dedo; a posição do cabeçote é uma estimativa a partir dos passos feitos. Testado como geometria, nunca visto num telemóvel. |
| Câmara do cabeçote | 🟠 | A câmara do cabeçote de furação (EH3D-NODE-BUNGARD-AUX) em MJPEG através do servidor, as suas rotações, temperatura e saída de proteção, e uma medição da mesa com o laser. Escrito, nunca executado com um nó real. |
| Atualizações | 🟠 | Consulta a última release deste projeto no GitHub, descarrega o APK, verifica o pacote, a versão e a assinatura e entrega-o ao instalador do Android; nunca instala sozinha. Escrito e testado; nunca executado contra o GitHub a partir de um telemóvel. |
| Máquinas dos plugins | 🟠 | A página inicial lista as máquinas de laser, pick-and-place, placas, CNC, Gerber, CAM, impressora 3D, visão e CAD do servidor com um distintivo APENAS SIMULADOR (nada é mostrado como provado em hardware), os seus bloqueios a vermelho, uma paragem de emergência com um toque e sem perguntas, a libertação de um bloqueio apenas para administradores (confirmada duas vezes), a fila de cada máquina (cada trabalho mostra um código curto do seu hash com um distintivo - não autorizado, autorizado ou caducado; um operador pode cancelá-lo, mas o telemóvel nunca o autoriza nem o inicia: isso faz-se no EH3D-STUDIO ou no painel da máquina), os limites de temperatura de uma impressora e, para um administrador, os interruptores do servidor desligados por predefinição. Escrito e testado contra um servidor simulado; nunca executado num telemóvel nem com uma máquina real. |
| Definições do servidor | 🟠 | Uma página em Mais desenha cada definição e interruptor do servidor a partir do seu contrato (185 chaves em 18 grupos; lidas do servidor e, quando não é possível, da cópia guardada na aplicação, só de leitura): etiqueta, ajuda e aviso em oito idiomas, o valor em vigor, o valor por omissão com um botão para o repor, se a alteração se aplica já ou precisa de reinício e o controlo do seu tipo. Qualquer outro utilizador (leitor, operador) lê a vista leve dos valores em vigor (`GET /settings/values`, com ETag para que uma página sem alterações custe poucos bytes) com as etiquetas da cópia, só de leitura, e é avisado quando a lista de definições do servidor não é a cópia da aplicação; uma chave que o servidor não mostra é marcada como tal. Um administrador altera as 46 chaves que o servidor altera em funcionamento (e `network_open`, que espera por um reinício) e é-lhe perguntado uma segunda vez nas de risco; as outras 138 são mostradas com a nota de que se definem em server.cfg; um segredo nunca é mostrado. Escrita e testada contra um servidor simulado; nunca executada contra um real. 11 das definidas em server.cfg (durante quanto tempo se guardam as listas, de quanto em quanto tempo se pergunta algo, as tarefas, os níveis de aviso de estado e as linhas de registo do pacote de suporte) podem ser escritas pelo servidor a partir desta página enquanto o seu `settings_write` estiver ligado: esperam por um reinício e a página diz quais estão à espera. Outros 34 limites (tamanhos, quantidades e tempos, como o corpo maior ou o máximo de tarefas) só se podem reduzir: a página aceita um valor desde o mínimo do intervalo até ao menor entre o valor em vigor e o que está à espera, diz que subi-lo se faz em `server.cfg` e não oferece o valor por omissão se for mais alto; a recusa `setting_not_stricter` (`422`) tem a sua frase em oito idiomas. |
| Nós pick-and-place | 🟠 | A página inicial lista, só de leitura, os nós de alimentadores e de cabeça das máquinas pick-and-place que o servidor guarda: tipo, endereço e máquina, pronto (verde) ou não (vermelho) como o servidor o conta, o estado que comunica, o último erro da sua consulta e os números que disse por último; o token nunca é lido nem mostrado, e os nós registam-se e alteram-se no EH3D-STUDIO. Numa cabeça que diz que os seus bicos não estão confirmados como estacionados, um operador pode confirmá-lo depois de a olhar e de escrever de novo a palavra-passe. Escrito e testado contra um servidor simulado; nunca executado com um alimentador, uma cabeça nem um servidor reais. |
| Impressoras 3D | 🟠 | A página inicial lista, só de leitura, as impressoras 3D que o servidor vigia: saúde, estado, temperaturas, progresso, tempo restante, camada e alertas; o que uma impressora não disse é mostrado como desconhecido, nunca como zero, nada é mostrado enquanto o servidor tiver a lista desligada e não se pode enviar nada a uma impressora (o código de acesso nunca é lido). Escrito e testado com respostas simuladas; nunca executado com uma impressora, um servidor ou um telemóvel reais. |
| Anexos de projetos | 🟠 | Em Mais escolhe-se um ficheiro `.eh3d` guardado no telemóvel e listam-se os seus anexos: os textos e as imagens vêem-se dentro da aplicação, do resto só se pode guardar uma cópia, e um programa, um script, uma página, um ficheiro comprimido ou um ficheiro desconhecido pergunta antes. O HTML e o SVG nunca são desenhados, nada é executado, uma ligação é apenas escrita, um conteúdo que não corresponde ao seu SHA-256 é recusado e o servidor não é usado. Limites: 60000 entradas, 1 MiB de texto mostrado, 32 MiB de imagem, 256 MiB de cópia. Escrito e testado sem telemóvel; nunca experimentado num. |
| Uso real | 🔴 | Ainda não: a aplicação não foi executada num telemóvel, contra um servidor real nem com uma máquina; o primeiro a experimentar é entrar no EH3D-SERVER da oficina. |
| Documentação | 🟡 | README em oito idiomas, a ajuda da aplicação em 8 idiomas e as notas da API do servidor que usa. |

## 🎯 Visão geral

* Cada máquina da oficina com o seu estado, trabalho, progresso, passos feitos e tempo que falta, lido do servidor a cada segundo e meio, ou de imediato quando um evento em direto do servidor diz que algo mudou (a cada três segundos enquanto os dois fluxos de eventos estiverem abertos); um aviso quando uma máquina espera pelo operador ou para. Escrito, não executado contra um servidor real.
* Um botão vermelho que pergunta duas vezes e cancela o trabalho em curso através do servidor (uma máquina ou todas). Qualquer utilizador com sessão iniciada, mesmo quem só pode ver. Nunca parou uma máquina real e não substitui a sua paragem física.
* Nenhum trabalho é iniciado a partir do telemóvel, nem da sua página, nem de Preparar, nem da fila de uma máquina (CNC, laser, impressora 3D e as outras): fica à espera de que uma pessoa o inicie no EH3D-STUDIO ou no painel da máquina. No fim decide o servidor; a paragem, a pausa e o cancelamento ficam no telemóvel.
* Antes de enviar um trabalho, um resumo mostra o que faz, quanto demora, até onde vai cada eixo (a simulação em seco do plano exato feito pelo servidor) e o que parece errado, com Enviar retido e Cancelar; uma definição desliga-o (ativado por defeito). Escrito, nunca executado com um servidor real.
* A ligação é indicada com honestidade: ligado, dados que envelhecem (com a idade), sem ligação após duas falhas seguidas, ou um endereço que responde a outro serviço, com um botão para tentar de novo; ao carregar em PARAR sem ligação, avisa que a ordem pode não chegar e que se deve usar a paragem física da máquina, e depois de uma paragem a app diz se a máquina a confirmou. Escrito, nunca executado com um servidor real.
* Escolher furação, fresagem, ambas ou um programa de G-code e o ficheiro do telemóvel; as ferramentas do ficheiro com a sua contagem (e o diâmetro, quando o ficheiro o declara), desligar ferramentas, começar por uma; pausar, cancelar e retomar um trabalho parado (de qualquer tipo) de onde parou, com o ficheiro guardado pelo servidor; ler o interruptor das linhas `$` do GRBL da máquina. O servidor não tem lista de ficheiros, por isso o ficheiro é enviado a partir do telemóvel. O trabalho é enviado retido: esta aplicação nunca o inicia, retoma ou confirma; isso faz-se no EH3D-STUDIO ou no painel da máquina. Escrito, nunca executado contra um servidor ou uma máquina reais. Um ficheiro de furação que não declara como estão escritos os números não é adivinhado: escolha o formato no seu cartão (guardado no telemóvel); a recusa diz o que escolher.
* **Pausar um trabalho de furação ou fresagem, e o raio da fresa:** a pausa também para um trabalho de furação ou fresagem, que vai até ao fim do furo ou percurso e espera com a cabeça afastada; Retomar, no EH3D-STUDIO ou no painel da máquina, deixa-o continuar e, com o fuso parado, pergunta duas vezes, nunca as duas com um toque. Um trabalho de fresagem diz quando os percursos estão deslocados pelo raio da fresa e avisa quando são usados tal como foram enviados. Testado apenas contra um servidor simulado; não experimentado numa máquina.
* A placa, os furos (um anel até serem furados), os trajetos (ténues até serem cortados) e o cabeçote, em 2D e numa vista isométrica que roda com o dedo; a posição do cabeçote é uma estimativa a partir dos passos feitos. Testado como geometria, nunca visto num telemóvel.
* A câmara do cabeçote de furação (EH3D-NODE-BUNGARD-AUX) em MJPEG através do servidor, as suas rotações, temperatura e saída de proteção, e uma medição da mesa com o laser. Escrito, nunca executado com um nó real.
* Consulta a última release deste projeto no GitHub, descarrega o APK, verifica o pacote, a versão e a assinatura e entrega-o ao instalador do Android; nunca instala sozinha. Escrito e testado; nunca executado contra o GitHub a partir de um telemóvel.
* Uma página em Mais desenha cada definição e interruptor do servidor a partir do seu contrato (185 chaves em 18 grupos; lidas do servidor e, quando não é possível, da cópia guardada na aplicação, só de leitura): etiqueta, ajuda e aviso em oito idiomas, o valor em vigor, o valor por omissão com um botão para o repor, se a alteração se aplica já ou precisa de reinício e o controlo do seu tipo. Um administrador altera as 46 chaves que o servidor altera em funcionamento (e `network_open`, que espera por um reinício) e é-lhe perguntado uma segunda vez nas de risco; as outras 138 são mostradas com a nota de que se definem em server.cfg; um segredo nunca é mostrado. Escrita e testada contra um servidor simulado; nunca executada contra um real. 11 das definidas em server.cfg (durante quanto tempo se guardam as listas, de quanto em quanto tempo se pergunta algo, as tarefas, os níveis de aviso de estado e as linhas de registo do pacote de suporte) podem ser escritas pelo servidor a partir desta página enquanto o seu `settings_write` estiver ligado: esperam por um reinício e a página diz quais estão à espera. Outros 34 limites (tamanhos, quantidades e tempos, como o corpo maior ou o máximo de tarefas) só se podem reduzir: a página aceita um valor desde o mínimo do intervalo até ao menor entre o valor em vigor e o que está à espera, diz que subi-lo se faz em `server.cfg` e não oferece o valor por omissão se for mais alto; a recusa `setting_not_stricter` (`422`) tem a sua frase em oito idiomas.
* Um ficheiro G-code escolhido no telemóvel pode ser enviado para uma impressora 3D do servidor: o servidor verifica-o e retém-no na fila até uma pessoa o iniciar no EH3D-STUDIO ou no painel da máquina. Não é oferecido numa máquina que arranca a fila sozinha. Escrito contra um servidor simulado.
* Um programa escolhido no telemóvel pode ser enviado para uma máquina CNC ou laser enquanto o servidor o oferecer (desligado de fábrica): fica retido e nenhum telemóvel o pode autorizar nem arrancar.
* Um trabalho laser em curso ou retido pode ser ajustado a partir do telemóvel, enquanto o servidor tiver o ajuste ligado (desligado por defeito, só em `server.cfg`), com os mesmos limites do EH3D-STUDIO: percentagens inteiras da potência e da velocidade planeadas, de 10 % a 200 % e dentro dos limites que o servidor dá (mais potência ou uma cabeça mais lenta são permitidas dentro deles). Escrito, nunca executado com um laser real.
* A página inicial lista, só de leitura, os nós de alimentadores e de cabeça das máquinas pick-and-place que o servidor guarda: tipo, endereço e máquina, pronto (verde) ou não (vermelho) como o servidor o conta, o estado que comunica, o último erro da sua consulta e os números que disse por último; o token nunca é lido nem mostrado, e os nós registam-se e alteram-se no EH3D-STUDIO. Numa cabeça que diz que os seus bicos não estão confirmados como estacionados, um operador pode confirmá-lo depois de a olhar e de escrever de novo a palavra-passe. Escrito e testado contra um servidor simulado; nunca executado com um alimentador, uma cabeça nem um servidor reais.
* Revisões de projetos (retirar e restaurar, para o proprietário do projeto ou um administrador, com confirmação; nenhum ficheiro é apagado), os processos pick-and-place e os testes de material do laser que o servidor guarda (só leitura), o doseador e os atuadores de um nó de cabeça (parar e desligar são imediatos; ligar uma saída, um impulso, a ferragem ou a verificação da cabeça pedem a palavra-passe de cada vez, e o servidor recusa-os ao telemóvel enquanto o interruptor `pnp_head_phone_outputs`, desligado de origem, não estiver ligado) e os ficheiros `.3mf` de uma impressora Bambu Lab lida pela rede (listar e guardar uma cópia; nada é enviado, apagado ou impresso). Testado apenas com respostas simuladas, nunca num telemóvel, servidor, cabeça ou impressora.
* A atualização do firmware dos nós de furação, para um administrador enquanto o servidor a tiver ativada: vê os nós registados, pergunta a um a versão, escolhe a imagem e a assinatura de uma versão publicada, o servidor verifica-as e confirma essa mesma imagem escrevendo de novo a palavra-passe (e o código de dois passos), com o bloqueio do telemóvel. O nó reinicia. De um nó alcançado por HTTPS compara-se e confirma-se primeiro a impressão digital do certificado, e se mostrar outro avisa-se e nunca se aceita. Os nós registam-se e revogam-se no EH3D-STUDIO. Precisa de um servidor que peça a palavra-passe nesta ação. Escrito e testado apenas contra respostas simuladas, nunca executado com um nó, um servidor ou um telemóvel reais.
* Os resultados dos lotes de produção, só de leitura: dos projetos guardados no servidor, cada lote com as suas unidades, as não aprovadas e as incidências. Requer um servidor com a API de fabrico; o telemóvel não importa nem altera nada.
* A página inicial lista, só de leitura, as impressoras 3D que o servidor vigia: saúde, estado, temperaturas, progresso, tempo restante, camada e alertas; o que uma impressora não disse é mostrado como desconhecido, nunca como zero, nada é mostrado enquanto o servidor tiver a lista desligada e não se pode enviar nada a uma impressora (o código de acesso nunca é lido). Escrito e testado com respostas simuladas; nunca executado com uma impressora, um servidor ou um telemóvel reais.
* Cada impressora da página inicial mostra também, só em leitura, o que diz em palavras simples (uma frase curta com a urgência e cada alerta explicado) e como correram as suas últimas impressões, no idioma da app. As palavras vêm do servidor, que apenas põe em palavras o que as impressoras disseram; o telemóvel lê-as em voz alta com a sua própria voz só quando a pessoa o pede, não toca nenhum som por si e não envia nada a uma impressora. Um servidor que ainda não as tem não mostra nada. Escrito, nunca executado com uma impressora real.
* Em Mais escolhe-se um ficheiro `.eh3d` guardado no telemóvel e listam-se os seus anexos: os textos e as imagens vêem-se dentro da aplicação, do resto só se pode guardar uma cópia, e um programa, um script, uma página, um ficheiro comprimido ou um ficheiro desconhecido pergunta antes. O HTML e o SVG nunca são desenhados, nada é executado, uma ligação é apenas escrita, um conteúdo que não corresponde ao seu SHA-256 é recusado e o servidor não é usado. Limites: 60000 entradas, 1 MiB de texto mostrado, 32 MiB de imagem, 256 MiB de cópia. Escrito e testado sem telemóvel; nunca experimentado num.
* Os trabalhos agendados para uma hora são listados, com o motivo se algum se perdeu, e um operador pode remover um (são criados no EH3D-STUDIO, e à hora marcada o servidor só o coloca na fila, retido). O estado de uma impressora Bambu Lab é lido quando se pede, apenas em leitura. Testado apenas contra respostas simuladas.

A página de uma máquina também tem o anel de LEDs da cabeça (desligado e três níveis) e um cartão Verificação de qualidade: pede ao servidor que olhe para a placa com a câmara da cabeça de furação, julga os furos e os canais fresados e mostra o veredicto grande como um cartaz (APROVADO, REPROVADO ou não avaliável) com o que se encontrou, o perfil (padrão, passo fino, protótipo) e a calibração da escala. Os primeiros ecrãs (o de arranque com a marca, a espera enquanto a sessão é restaurada e o de entrada com os seus ícones, o olho da palavra-passe e a nota sobre o que fica no telemóvel) seguem o aspeto das outras apps da suite.

A página de uma máquina também mostra o fuso da máquina (o original ou o que leva variador de frequência), com os seus limites e a velocidade máxima a que o nó deve ser regulado; um administrador escolhe-o e escolhe o que o servidor faz a um trabalho que pede mais (recusá-lo, ou deixá-lo passar reduzido ao máximo do fuso). Um trabalho lista os excessos com que foi deixado passar, as ferramentas desativadas para ele e os furos ou percursos já feitos que deixa de fora. A página de uma máquina livre tem também Preparar trabalho: escolhe-se o que se faz (furação, fresagem, ambas ou um programa de G-code livre) e o ficheiro do telemóvel; o servidor planeia-o, e a aplicação lista as ferramentas do ficheiro com a sua contagem, deixa desligar ferramentas ou começar por uma (as anteriores na ordem do trabalho ficam de fora) e envia o trabalho retido: é iniciado no EH3D-STUDIO ou no painel da máquina, nunca a partir do telemóvel. Com ambas criam-se dois trabalhos e ambos ficam retidos. Um programa de G-code pode ser pausado, cancelado e continuado a partir da linha onde parou; o fuso e o refrigerante só voltam a ligar-se se ativar essa opção (desativada por predefinição).

Quando um trabalho G-code continua depois de uma paragem, a app diz antes da confirmação que a máquina volta sozinha ao ponto onde parou e arranca o fuso se o programa o tinha ligado; o interruptor de Preparar é só para o refrigerante. Quando o servidor não continua por si só um trabalho parado, a página do trabalho guarda o motivo.

O cartão da cabeça de furação mostra também o que dizem os seus sensores: como correu a última leitura do laser (válida, sinal fraco, demasiada dispersão, fora do intervalo, falha do sensor) com a distância, há quanto tempo foi feita e o desvio com que o laser foi calibrado; se os impulsos do sensor de rotação estão limpos ou com ruído e quantos foram rejeitados como ruído; quantos sensores de temperatura o nó encontrou no fio (e um aviso quando apenas adivinha qual ler); e a versão do nó. Um nó que não o diz não mostra nada disto. As definições da imagem da câmara, a calibração do laser e a escolha do sensor de temperatura fazem-se no painel do nó: o servidor ainda não as transmite.

## 🧩 Papel no EH3D

EH3D-ANDROID-CONTROL é o ecrã de bolso da oficina EH3D: só fala com o EH3D-SERVER, que executa os trabalhos nas máquinas (através do EH3D-NODE-BUNGARD) e retransmite a câmara do cabeçote de furação (EH3D-NODE-BUNGARD-AUX). Os trabalhos preparam-se no EH3D-STUDIO, no BUNGARD-GUI ou nesta aplicação com Preparar trabalho; esta aplicação segue-os e para-os; nunca os inicia, retoma ou confirma.

## 🏛️ Arquitetura

<p align="center">
  <img src="images/architecture.svg" alt="Arquitetura de EH3D-ANDROID-CONTROL: quem o usa, o que contém e de que depende" width="100%">
</p>

Como as partes deste repositório se encaixam: quem o usa, o que contém e de que depende. A imagem é desenhada a partir de `docs/architecture.json` e verificada com o código.

## 🖼️ Capturas de ecrã

<p align="center">
  <img src="images/screenshots/app-home.png" alt="app-home" width="30%">
</p>

<p align="center"><em>As máquinas da oficina: livres, a trabalhar e à espera do operador, com a paragem de todas.</em></p>

<p align="center">
  <img src="images/screenshots/app-machine.png" alt="app-machine" width="30%">
</p>

<p align="center"><em>Uma máquina: a paragem, o trabalho em curso e a vista 2D em direto com a posição do cabeçote.</em></p>

<p align="center">
  <img src="images/screenshots/app-viewer3d.png" alt="app-viewer3d" width="30%">
</p>

<p align="center"><em>A vista isométrica do mesmo trabalho, rodada com o dedo, e as suas ferramentas.</em></p>

<p align="center">
  <img src="images/screenshots/app-head.png" alt="app-head" width="30%">
</p>

<p align="center"><em>O cabeçote de furação: a câmara através do servidor, as rotações, a temperatura, a saída de proteção e a medição da mesa.</em></p>

<p align="center">
  <img src="images/screenshots/app-jobs.png" alt="app-jobs" width="30%">
</p>

<p align="center"><em>Os trabalhos do servidor com os seus estados.</em></p>

<p align="center">
  <img src="images/screenshots/app-more.png" alt="app-more" width="30%">
</p>

<p align="center"><em>Mais: a sessão, a atualização a partir do GitHub, o idioma e a ajuda.</em></p>

<p align="center"><em>Um desenho dos ecrãs feito com as mesmas regras e um trabalho de exemplo, não uma captura de um telemóvel: a aplicação não foi executada em nenhum.</em></p>

## 🚀 Início rápido

Precisa do JDK 21 e do SDK do Android (o wrapper do Gradle faz o resto) e de um EH3D-SERVER na rede.

```bash
build.bat          # tests and debug APK (Windows)  -  ./build.sh on Linux
test.bat           # only the tests
python -I tools/ci_validate.py
```

Abra a aplicação, escreva o endereço do servidor (e a porta 18200), prima Ligar e inicie sessão. Um servidor sem utilizadores pede o código de registo que mostra na sua consola e cria o primeiro administrador.

No Android 17 ou posterior, conceda a permissão da rede local (aparece como *Dispositivos próximos*) quando a aplicação a pedir: sem ela não se chega a um servidor da sua rede Wi-Fi (ainda não experimentado num telemóvel).

## 🧪 Testes

`./gradlew test` executa os testes unitários na JVM: os leitores do JSON do servidor (frota, trabalhos, cabeçote, medição), a posição do cabeçote e a geometria das duas vistas, a verificação do endereço, a conservação cifrada da sessão, a versão e a porta da release da atualização, e os idiomas (cada frase do código nas sete tabelas, com os mesmos espaços). Também leem os exemplos de respostas que os testes do servidor produzem, de modo que uma resposta que muda sem que a app a acompanhe falha aqui. As duas apps de telemóvel percorrem também os mesmos ficheiros de casos (o resumo, a ligação, a paragem, os avisos, os endereços e os campos que leem), pelo que uma não pode diferir da outra sem que falhe um teste. `python -I tools/check_app_parity.py` verifica que os exemplos das respostas, o catálogo das recusas e as tabelas das 8 línguas são os mesmos nas duas aplicações móveis (só podem diferir as frases do que um sistema faz e o outro não pode fazer, cada uma com o seu motivo), e a CI imprime quanto do código que guarda regras estes testes cobrem. `python -I tools/sync_settings_contract.py --check` verifica que a cópia do contrato de definições do servidor (e a tabela das frases da sua página) é válida e, com o EH3D-SERVER ao lado deste repositório, que é o mesmo ficheiro que o do servidor; `check_app_parity.py` verifica ainda que as duas aplicações levam a mesma cópia e a mesma tabela. A mesma verificação escreve em `ContractHash.kt` o SHA-256 da cópia e verifica-o, e a aplicação compara-o com o `contract_hash` que o servidor dá, para poder avisar quando a lista de definições do servidor não é a sua cópia. Respostas simuladas e hostis da lista de impressoras 3D (`printer_cases.json`, partilhado pelas duas aplicações) verificam que o desconhecido continua desconhecido, que uma lista desligada não mostra nada e que a aplicação não tem nenhum pedido capaz de enviar algo a uma impressora. Testa também que uma ordem que move uma máquina é enviada uma só vez, que nada arranca a partir de dados antigos, que uma ordem sem resposta diz que pode ter chegado e que um plano que chega tarde é posto de lado. A CI executa-o com `--against-server`, que falha quando o servidor tem uma definição, um aviso ou um código de recusa que a aplicação não copiou. Ao ativar as cópias de segurança do servidor, a palavra-passe é pedida novamente e, com o início de sessão em dois passos, um código.

## 🏗️ Compilação e publicação

A versão vive em `eh3d.project.json` e em `app/build.gradle.kts` (a compilação pára se diferirem) e cada versão tem a sua entrada em [CHANGELOG.md](CHANGELOG.md). O APK da release é reduzido com o R8 e assinado depois com a chave própria do mantenedor, guardada fora do repositório; o ficheiro de uma release é `EH3D-ANDROID-CONTROL-release.apk`, o que a atualização a partir do GitHub procura.

## 📂 Estrutura do repositório

<p align="center">
  <img src="images/repository-structure.svg" alt="Estrutura do repositório EH3D-ANDROID-CONTROL" width="100%">
</p>

<details>
<summary>Versão em texto da árvore</summary>

```text
EH3D-ANDROID-CONTROL/
├── app/
│   ├── build.gradle.kts proguard-rules.pro      a compilação e as regras de redução
│   ├── src/main/AndroidManifest.xml             permissões e a única atividade
│   ├── src/main/assets/i18n/                    os textos em 8 idiomas
│   ├── src/main/assets/settings-contract.json   a cópia do contrato de definições
│   ├── src/main/java/es/electrohobby3d/eh3d/    o código da aplicação
│   └── src/test/java/es/electrohobby3d/eh3d/    os testes na JVM
├── tools/
│   ├── ci_validate.py                           manifesto, versões, paridade dos README
│   ├── sync_settings_contract.py                verifica a cópia do contrato
│   └── make_architecture.py make_structure.py   desenham as duas imagens do README
├── docs/                                        as fontes das duas imagens
├── gradle/                                      os ficheiros do wrapper do Gradle
├── gradlew                                      o wrapper do Gradle
├── gradlew.bat                                  o wrapper para Windows
├── build.gradle.kts                             os plugins da compilação
├── settings.gradle.kts                          o nome do projeto
├── gradle.properties                            a memória da compilação
├── images/                                      banner e imagens
├── .github/                                     fluxo de CI
├── build.bat build.sh                           compilar e executar os testes
├── eh3d.project.json                            versão, papel, maturidade
├── CHANGELOG.md                                 o que mudou em cada versão
├── SECURITY.md SUPPORT.md                       comunicar uma vulnerabilidade, perguntar
├── CONTRIBUTING.md                              como contribuir
├── CODE_OF_CONDUCT.md                           o código de conduta
├── LICENSE                                      a licença
└── LICENSE-EXCEPTION.md                         a permissão adicional para as bibliotecas da Google
```

</details>

## 🗺️ Roteiro e limites conhecidos

**Limites conhecidos hoje**

* A aplicação não foi executada num telemóvel, contra um servidor real nem com uma máquina.
* A posição do cabeçote é uma estimativa a partir dos passos feitos; o servidor não informa a posição real da máquina.
* A paragem de emergência passa pelo servidor e pela rede: não é uma paragem física.
* A câmara nunca mostrou uma imagem real e a medição da mesa nunca foi feita com um laser real.

**A seguir**

* Entrar no EH3D-SERVER da oficina e seguir um trabalho real.
* Mostrar a posição verdadeira do cabeçote quando o servidor a informar.
* Os avisos com a app fechada vêm de uma tarefa periódica (de 15 em 15 minutos no melhor caso, o mínimo que o Android permite), não em tempo real. Há duas formas mais rápidas, desligadas de origem: a escuta enquanto há um trabalho (um serviço da aplicação pergunta ao seu servidor de poucos em poucos segundos) e as notificações push do sistema (Firebase, só numa compilação com o projeto do próprio dono). Nenhuma foi experimentada num telemóvel contra um servidor real.
* Escolher o ficheiro entre os guardados no servidor em vez do telemóvel (o servidor ainda não tem lista de ficheiros).

## 🌍 Idiomas

O README existe em inglês, espanhol, francês, italiano, alemão, chinês, japonês e português europeu. A própria aplicação fala esses mesmos oito idiomas (os dos programas EH3D no computador); uma frase que um idioma não tem é mostrada em inglês.

| Código | Idioma | Código | Idioma | Código | Idioma | Código | Idioma |
|---|---|---|---|---|---|---|---|
| `en` | English | `es` | Español | `it` | Italiano | `de` | Deutsch |
| `fr` | Français | `pt` | Português | `zh` | 中文 | `ja` | 日本語 |

## 🔗 Projetos relacionados

* [EH3D-SERVER](https://github.com/JuanenRac/EH3D-SERVER): o centro da família EH3D: executa os trabalhos nas máquinas e dá a esta aplicação tudo o que mostra
* [EH3D-STUDIO](https://github.com/JuanenRac/EH3D-STUDIO): as páginas onde se juntam as máquinas e se preparam os trabalhos
* [EH3D-BUNGARD-GUI](https://github.com/JuanenRac/EH3D-BUNGARD-GUI): o programa do computador que prepara os trabalhos de furação e fresagem e os executa
* [EH3D-NODE-BUNGARD-AUX](https://github.com/JuanenRac/EH3D-NODE-BUNGARD-AUX): o nó do cabeçote de furação: a câmara, o laser e os sensores que esta aplicação mostra
* [EH3D-IOS-CONTROL](https://github.com/JuanenRac/EH3D-IOS-CONTROL): as aplicações Android e iPhone são gémeas: as mesmas regras e os mesmos ecrãs

## 📚 Documentação

* [A API do servidor](https://github.com/JuanenRac/EH3D-SERVER/blob/main/docs/API.md): o que esta aplicação lê e pede.
* [Diferenças entre as aplicações Android e iPhone](docs/PLATFORM_DIFFERENCES.md): o que o sistema obriga a ser diferente.
* [Registo de alterações](CHANGELOG.md)

## 🤝 Contribuir e comunidade

* Antes de um pull request execute `./gradlew test` e `python -I tools/ci_validate.py`: ambos têm de passar. Veja [CONTRIBUTING.md](CONTRIBUTING.md) e o [código de conduta](CODE_OF_CONDUCT.md).
* Cada texto que a aplicação mostra está nas tabelas de `app/src/main/assets/i18n` nos 8 idiomas; um teste mantém-nas completas.
* Comunique uma vulnerabilidade em privado: [SECURITY.md](SECURITY.md). Perguntas, ideias e relatórios: electrohobby3d@gmail.com ([SUPPORT.md](SUPPORT.md)).

## 👤 AUTOR

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📜 LICENÇA

Software: GPL-3.0-or-later. Ver [LICENSE](LICENSE). Os projetos de hardware da suite usam a CERN OHL-S.

A aplicação tem uma permissão adicional para as bibliotecas da Google dos avisos: ver [LICENSE-EXCEPTION.md](LICENSE-EXCEPTION.md).
