# aPlot

Sistema completo de terrenos (**Plots**) para servidores **Paper 1.21+**, no estilo visual do **aCore** (Small Caps + degradês MiniMessage), com gerador próprio de mundo de terrenos, proteção completa, banco **SQLite (WAL)** assíncrono, menu GUI e suporte a **Multiverse-Core** e **PlaceholderAPI**.

---

## Funcionalidades

- **Gerador de mundo de terrenos (`PlotChunkGenerator`):**
  - Cria/carrega automaticamente o mundo `terrenos` (ou via Multiverse-Core: `/mv create terrenos normal -g aPlot`).
  - Tamanho do plot (`32x32`), largura da estrada (`7`), altura (`64`) e blocos totalmente configuráveis no `config.yml`.
- **Proteção completa:**
  - Bloqueia quebrar, colocar, interagir, baldes, explosões, fluxo de líquidos entre plots, pistões atravessando bordas e dano a entidades dentro de plots alheios.
  - Estradas e bordas são sempre protegidas (exceto `aplot.admin`).
  - Jogadores banidos (`deny`) são impedidos de entrar no terreno e expulsos na hora.
  - Action bar ao entrar em terrenos (`Terreno de <dono>` ou `Terreno Livre - Use /p claim`).
- **Gerenciamento de terrenos:**
  - `/p auto` (busca em espiral o primeiro terreno livre), `/p claim`, `/p home [num|jogador]`, `/p sethome`, `/p info`, `/p list`, `/p trust`, `/p untrust`, `/p deny`, `/p undeny`, `/p clear` (limpeza em fatias sem travar o TPS), `/p delete` e `/p menu`.
- **Limites por permissão:** `aplot.plots.2`, `aplot.plots.5`, ..., `aplot.plots.unlimited`.
- **SQLite assíncrono (`plots.db`)** com modo `WAL` e cache em memória para proteção em tempo real.
- **PlaceholderAPI:** `%aplot_count%`, `%aplot_limit%`, `%aplot_current_owner%`, `%aplot_current_id%`.

---

## Comandos e Permissões

| Comando | Aliases | Descrição | Permissão |
| :--- | :--- | :--- | :--- |
| `/p` / `/p menu` | `/plot`, `/terreno` | Abre o menu GUI de terrenos. | `aplot.use` |
| `/p auto` | — | Reivindica o terreno livre mais próximo e teleporta. | `aplot.use` |
| `/p claim` | — | Reivindica o terreno onde você está. | `aplot.use` |
| `/p home [num\|jogador]` | `/p h` | Teleporta para seu terreno ou o de outro jogador. | `aplot.use` |
| `/p sethome` | — | Define o spawn dentro do seu terreno. | `aplot.use` |
| `/p info` | `/p i` | Exibe dono, permitidos e banidos do terreno atual. | `aplot.use` |
| `/p list` | — | Lista todos os seus terrenos. | `aplot.use` |
| `/p trust <jogador>` | `/p add` | Permite um jogador construir no seu terreno. | `aplot.use` |
| `/p untrust <jogador>` | `/p remove` | Remove permissão de construção. | `aplot.use` |
| `/p deny <jogador>` | `/p ban` | Bane e expulsa um jogador do seu terreno. | `aplot.use` |
| `/p undeny <jogador>` | `/p unban` | Desbane um jogador do seu terreno. | `aplot.use` |
| `/p clear` | — | Reseta todos os blocos do seu terreno (sem lag). | `aplot.use` |
| `/p delete` | `/p dispose` | Limpa e libera o terreno. | `aplot.use` |
| `/p reload` | — | Recarrega `config.yml` e `messages.yml`. | `aplot.admin` |

---

## Como compilar

```bash
mvn clean package
```

O JAR gerado ficará em `target/aPlot.jar`.
