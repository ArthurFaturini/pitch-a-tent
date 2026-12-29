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

- **Montagem Tátil Passo a Passo e Martelamento Progressivo:** Caminhe ao redor da área da barraca para posicionar e martelar 4 estacas nos cantos e 2 mastros centrais (1–3 golpes em solo macio, 2–4 golpes em pedra dura, com afundamento progressivo, anéis de solo tingidos conforme o terreno e sons/partículas correspondentes ao bloco), esticar manualmente 5 cordas em 3D, jogar a lona e tensionar os 4 cantos.
- **5 Níveis de Martelo de Acampamento:** Evolua de **Madeira** → **Pedra** → **Ferro** → **Ouro** → **Diamante**, escalando durabilidade, encantamentos na bigorna (`Inquebrável`/`Remendo`) e chance de fincar em um único golpe (até 100% no Diamante).
- **Lona de Piso Opcional em 16 Cores (Groundsheet):** Coloque uma lona de piso tingível dentro de qualquer barraca montada sem ocupar blocos físicos — camas, baús e lanternas ficam apoiados perfeitamente por cima. Use `Shift + Botão Direito` com a mão vazia em um mastro ou lateral para remover apenas a lona de piso.
- **Guia In-Game (Zero Dependências):** Inclui uma aba guiada de Progresso (`Pitch A Tent`) e um **Manual de Acampamento** independente de 9 páginas (`livro + graveto + linha`, entrega opcional no primeiro login via config) com troca ao vivo de idioma (`en_us` / `pt_br`).
- **Interior Livre e Suporte a Lanterna na Cumeeira:** Posicione camas vanilla, sacos de dormir do *Comforts*, baús ou pendure uma `Lanterna` / `Lanterna das Almas` livremente sob a cumeeira central.
- **16 Cores Tingíveis + Lavagem no Caldeirão:** Crafte a `Lona de Barraca` e a `Lona de Piso` diretamente com lã da cor desejada, retinga com `#forge:dyes` ou lave a tinta em um caldeirão com água.
- **Portas Interativas na Frente e Atrás:** Clique com o botão direito na entrada frontal ou traseira de forma independente para alternar `ABERTA` → `MEIO-ABERTA` → `FECHADA` (com colisão dinâmica bloqueando jogadores e mobs quando fechada).
- **Colisão Calibrada e Desmontagem Configurável:** Agache (`Shift`) para entrar suavemente sem a câmera atravessar o teto. Use `Shift + Botão Direito` em qualquer parte da barraca com qualquer **Martelo de Acampamento** (ou mão vazia, se configurado) para desmontar instantaneamente (`INSTANT`) ou passo a passo na ordem inversa (`REVERSE`), recuperando cada estaca, mastro, corda exata, lona tingida, lona de piso e lanterna.
- **Compatibilidade com Cordas de Mods:** Aceita automaticamente `#forge:ropes` (*Supplementaries*, *Farmer's Delight*, etc.), com fallback configurável para `minecraft:string` do jogo base.
- **Sacos de Dormir Básico e Térmico (16 Cores + Caldeirão):** Crafte `Sacos de Dormir` portáteis ou faça upgrade para `Sacos de Dormir Térmicos` em verde-oliva natural + 16 cores tingíveis. Suporta colocação `TACTILE` enrolado (`1×1`) → desenrolado (`2×1`) ou `INSTANT`, **Respawn Temporário com Fallback** (restaurando sua cama principal ao guardar) e sinergia térmica via tag `#pitchatent:sleeping_bags` para mods como *Comforts*.
- **Modo Descanso na Barraca e Proteção Melee:** Deite-se dentro de uma barraca completa para entrar no Modo Descanso com pensamentos contextuais, coração-timer sutil de regeneração suave de vida, acesso ao chat/HUD e escolha entre dormir até o amanhecer ou levantar. As paredes completas e portas fechadas também bloqueiam ataques corpo a corpo externos.
- **Microclima Térmico e Compatibilidade com Mods de Sobrevivência (Opcional):** Motor térmico interno sem nenhuma dependência obrigatória para **Cold Sweat**, **Tough As Nails** e **Legendary Survival Overhaul** — fechar as portas + instalar a Lona de Piso + descansar em um Saco de Dormir Térmico isola contra o frio extremo, abrir as portas ventila e dá sombra no deserto, e lanternas (penduradas ou no piso) além de fogueiras próximas (com portas abertas/meio-abertas) aquecem ou resfriam o interior.

---

## Como Craftar e Montar

### Itens
- **Martelos de Acampamento (5 Níveis)** (`MLM / _S_ / _S_` — Madeira, Pedra, Ferro, Ouro ou Diamante + tronco + gravetos): Finca estacas/mastros progressivamente e desmonta barracas.
- **Estaca de Barraca** (`P / S` — tábua sobre graveto, rende 4): Ancora os 4 cantos da área `5×4×3`.
- **Vara de Barraca** (`S / S / S` — 3 gravetos, rende 2): Forma os mastros frontal e traseiro da cumeeira A-Frame.
- **Lona de Barraca** (`WWW / SWS` — lã + linha): Cobre a estrutura de cordas em verde-oliva natural ou em qualquer uma das 16 cores.
- **Lona de Piso da Barraca** (`WSW` — 2 lãs + 1 linha): Lona interna opcional de piso em 16 cores.
- **Saco de Dormir** (`_S_ / WWW / _S_` — 3 lãs + 2 linhas): Saco de dormir portátil em 16 cores com desenrolar tátil, modo descanso na barraca e respawn temporário com fallback.
- **Saco de Dormir Térmico** (`FLF / LBL / FLF` — 4 penas + 4 couros + Saco de Dormir): Upgrade térmico que preserva a cor e adiciona isolamento contra o frio.
- **Manual de Acampamento** (`livro + graveto + linha`, sem formato fixo): Guia de campo ilustrado independente.

### Fluxo de Montagem
1. **Estacas (4):** Clique com o botão direito em terreno plano e livre usando uma `Estaca de Barraca` para travar o gabarito, coloque as outras 3 estacas nos marcadores dos cantos e finque todas com o `Martelo de Acampamento`.
2. **Mastros (2):** Posicione as 2 `Varas de Barraca` nos marcadores centrais da frente e de trás e martele ambas no chão.
3. **Cordas (5):** Segurando uma corda (`#forge:ropes` ou `minecraft:string`), clique com o botão direito em um ponto de ancoragem e caminhe até o destino para esticar a cumeeira (mastro frontal ↔ mastro traseiro) e os 4 tirantes dos cantos (mastro ↔ estaca).
4. **Lona e Tensionamento:** Clique na estrutura com a `Lona de Barraca` e depois clique com o botão direito em cada uma das 4 estacas dos cantos para esticar o tecido.
5. **Uso e Desmontagem:** Clique com o botão direito nas abas frontal ou traseira para alternar `ABERTA` → `MEIO-ABERTA` → `FECHADA`. Use `Shift + Botão Direito` em qualquer bloco da barraca com um **Martelo de Acampamento** para desmontar (suporta desmontagem `INSTANT` ou passo a passo `REVERSE` via config do servidor).

---

## Compatibilidade e Shaders

- **Minecraft / Forge:** `1.20.1` com Forge `[47.1.0,)` (compatível com builds Forge 47.1.0+, tanto em Singleplayer quanto em Servidor Dedicado).
- **Descoberta de Receitas:** Suporte completo ao **Livro de Receitas** vanilla (com advancements de desbloqueio) e ao **JEI** para todos os itens e as 16 variantes coloridas de lona.
- **Mods de Corda e Config do Servidor:** Compatibilidade nativa via `#forge:ropes` e `#pitchatent:sleeping_bags` além da config sincronizada `pitchatent-server.toml` (`stringFallbackMode`, `[hammers]`, `[hammering]`, `[tent]`, `[ropes]`, `[thermal]` e `[sleeping_bags]`).
- **Mods Térmicos de Sobrevivência (100% Opcionais):** Integrações soft-dependency para **Cold Sweat**, **Tough As Nails** e **Legendary Survival Overhaul** com custo zero no jogo base.
- **Embeddium + Oculus (Shaders):** Totalmente compatível. Como a lona A-Frame contínua é renderizada via `BlockEntityRenderer`, ative **Block Entity Shadows** nas configurações do seu shaderpack caso queira que a barraca projete sombras em tempo real.

---

## Links do Projeto

- [Roadmap](ROADMAP.md) — Marcos concluídos e versões planejadas (`v1.4.2` a `v2.0`).
- [Changelog](CHANGELOG.md) — Notas de lançamento da `v1.4.1`, `v1.4.0`, `v1.3.0`, `v1.2.0`, `v1.1.0` e `v1.0.0`.
- [Como Contribuir](CONTRIBUTING.md) — Ambiente de desenvolvimento, padrão de branches e guia de PRs.
- [Licença](LICENSE.txt) — Distribuído sob a **Licença MIT**.
