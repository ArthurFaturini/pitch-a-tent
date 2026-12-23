# Pitch A Tent

[🇺🇸 English](README.md) | 🇧🇷 Português

[![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-62B47A?style=flat-square)](https://www.minecraft.net/)
[![Forge](https://img.shields.io/badge/Loader-Forge%2047.x-1F2D3D?style=flat-square)](https://files.minecraftforge.net/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE.txt)

Um **mod Vanilla+ de acampamento tátil** para Minecraft Forge 1.20.1 focado na montagem manual, passo a passo, de uma barraca tradicional A-Frame, com mecânicas realistas de abrigo e integração limpa com itens vanilla e de outros mods.

<!-- TODO: add gameplay GIF -->
<!-- ![Pitch A Tent Showcase](docs/media/showcase.gif) -->

<!-- TODO: add screenshots -->
<!--
| Estrutura Montada | 16 Cores Tingíveis | Interior Aconchegante |
| :---: | :---: | :---: |
| ![Estrutura](docs/media/frame.png) | ![Cores](docs/media/colors.png) | ![Interior](docs/media/interior.png) |
-->

---

## Recursos

- **Montagem Tátil Passo a Passo:** Caminhe fisicamente ao redor da área da barraca para posicionar e martelar 4 estacas nos cantos, erguer e fincar 2 mastros centrais, esticar manualmente 5 cordas em 3D (1 cumeeira + 4 tirantes), jogar a lona e tensionar os 4 cantos.
- **Interior 3×2 Totalmente Livre:** Sem camas ou baús forçados do mod — o interior permanece espaço livre (ar) para você colocar camas vanilla, sacos de dormir de mods como *Comforts*, baús, bancadas de trabalho ou fogueiras à vontade.
- **16 Cores Tingíveis + Lavagem no Caldeirão:** Crafte a `Lona de Barraca` já na cor da lã utilizada, retinga na bancada com qualquer corante (`#forge:dyes`) ou lave a tinta em um caldeirão com água para voltar ao verde-oliva natural. Todas as variantes usam NBT (sem poluir o inventário com dezenas de itens separados).
- **Portas Interativas na Frente e Atrás:** Clique com o botão direito na entrada frontal ou traseira de forma independente para alternar entre `ABERTA`, `MEIO-ABERTA` e `FECHADA` (com colisão dinâmica bloqueando jogadores e mobs quando fechada).
- **Suporte a Lanterna na Cumeeira:** Pendure `Lanterna` ou `Lanterna das Almas` vanilla diretamente sob a cumeeira interna; ao desmontar a barraca, a lanterna dropa normalmente sem ser destruída.
- **Colisão A-Frame Calibrada:** Agache (`Shift`) para entrar e sair suavemente sem a câmera atravessar o tecido inclinado, enquanto caminha livremente colado às laterais externas.
- **Desmontagem Limpa:** Use `Shift + Botão Direito` em qualquer parte da barraca com o Martelo de Acampamento (mesmo segurando escudo, tocha ou comida na outra mão) ou com a mão vazia para recolher todas as estacas, mastros, cordas exatas e a lona na cor original.
- **Compatibilidade com Cordas de Mods:** Aceita automaticamente a tag `#forge:ropes` (*Supplementaries*, *Farmer's Delight*, etc.), com fallback configurável para `minecraft:string` do jogo base.

---

## Como Craftar e Montar

### Itens
- **Martelo de Acampamento** (`PLP / _S_ / _S_` — tábuas, tronco e gravetos): Finca estacas e mastros no chão e desmonta barracas.
- **Estaca de Barraca** (`P / S` — tábua sobre graveto, rende 4): Demarca e ancora os 4 cantos da área `5×4×3`.
- **Vara de Barraca** (`S / S / S` — 3 gravetos, rende 2): Forma os mastros frontal e traseiro da estrutura A-Frame.
- **Lona de Barraca** (`WWW / SWS` — lã + linha): Cobre a estrutura de cordas. Use lãs da mesma cor para craftar a lona já tingida, ou lãs misturadas para o verde-oliva natural.

### Fluxo de Montagem
1. **Estacas (4):** Clique com o botão direito em terreno plano e livre usando uma `Estaca de Barraca` para travar o gabarito, coloque as outras 3 estacas nos marcadores dos cantos e finque todas com o `Martelo de Acampamento`.
2. **Mastros (2):** Posicione as 2 `Varas de Barraca` nos marcadores centrais da frente e de trás e martele ambas no chão.
3. **Cordas (5):** Segurando uma corda (`#forge:ropes` ou `minecraft:string`), clique com o botão direito em um ponto de ancoragem e caminhe até o destino para esticar a cumeeira (mastro frontal ↔ mastro traseiro) e os 4 tirantes dos cantos (mastro ↔ estaca).
4. **Lona e Tensionamento:** Clique na estrutura com a `Lona de Barraca` e depois clique com o botão direito em cada uma das 4 estacas dos cantos para prender e esticar o tecido.
5. **Uso e Desmontagem:** Clique com o botão direito nas abas frontal ou traseira para alternar `ABERTA` → `MEIO-ABERTA` → `FECHADA`. Use `Shift + Botão Direito` em qualquer bloco da barraca (com martelo ou mão vazia) para desmontar e recuperar todos os itens.

---

## Compatibilidade e Shaders

- **Minecraft / Forge:** `1.20.1` com Forge `[47,)` (compatível com toda a família Forge 47.x, tanto em Singleplayer quanto em Servidor Dedicado).
- **Descoberta de Receitas:** Suporte completo ao **Livro de Receitas** vanilla (com advancements de desbloqueio) e ao **JEI** para todos os itens e as 16 variantes coloridas de lona.
- **Mods de Corda:** Compatibilidade nativa via `#forge:ropes` (além da config sincronizada do servidor `pitchatent-server.toml` para `stringFallbackMode` e durabilidade do martelo).
- **Embeddium + Oculus (Shaders):** Totalmente compatível. Como a lona A-Frame contínua é renderizada via `BlockEntityRenderer`, ative **Block Entity Shadows** nas configurações do seu shaderpack caso queira que a barraca projete sombras em tempo real.

---

## Links do Projeto

- [Roadmap](ROADMAP.md) — Marcos concluídos e versões planejadas (`v1.2` a `v3.0`).
- [Changelog](CHANGELOG.md) — Notas de lançamento da `v1.1.0` e `v1.0.0`.
- [Como Contribuir](CONTRIBUTING.md) — Ambiente de desenvolvimento, padrão de branches e guia de PRs.
- [Licença](LICENSE.txt) — Distribuído sob a **Licença MIT**.
