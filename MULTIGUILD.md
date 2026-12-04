# DiscordSRV multi-servidor (fork) — o que muda e como testar

Fork do DiscordSRV 1.30.5 para Paper 1.21.4. Com a config padrão o comportamento é o mesmo do DiscordSRV original.

## Como compilar (Windows 10)

1. Instale o **JDK 21** (Temurin, por exemplo) e confirme com `java -version`.
2. **Extraia o ZIP** para uma pasta (ex.: `C:\DiscordSRV`). Não rode nada de dentro do ZIP.
3. Dê duplo clique em **`compilar.bat`**. A janela fica aberta, mostra o andamento e, no fim, mostra onde está o plugin: `build\libs\DiscordSRV-1.30.5.jar`. Na primeira vez demora, porque baixa as dependências.
4. O registro completo fica em `compilar-log.txt`. Se der erro, me envie esse arquivo.

Não dê duplo clique no `gradlew.bat`: sem comando nenhum ele fecha na hora. Se preferir o terminal, abra o CMD dentro da pasta e rode `gradlew.bat shadowJar`.

Para testar sem servidor instalado: `gradlew.bat runServer` (baixa um Paper 1.21.4 de teste).

## Idioma: português (pt-BR)

O fork gera os arquivos em **português** por padrão: `config.yml`, `messages.yml`, `synchronization.yml`, `linking.yml`, `alerts.yml` e `voice.yml` (comentários e textos). Os **comandos não foram traduzidos** (`/discord link`, `/discord unlink`...), nem os nomes das chaves.

- Se você já rodou o plugin antes, os arquivos antigos continuam em inglês: apague a pasta `plugins/DiscordSRV` (ou só esses `.yml`) para gerar de novo em português.
- Para voltar ao inglês na hora de gerar os arquivos, inicie o servidor com `-Ddiscordsrv.language=en`.
- Os logs que o plugin escreve no console continuam em inglês (estão dentro do código).
- Se você mudar os textos de `DiscordChatChannelListCommandFormat...` no `messages.yml`, ajuste também o `DiscordChatChannelDiscordFilters` no `config.yml` (já vem ajustado no português).

## Configuração nova

**`synchronization.yml`**

```yaml
# um grupo do Minecraft pode apontar para vários cargos, em servidores diferentes
GroupRoleSynchronizationGroupsAndRolesToSync: {
  "vip": ["ID_CARGO_NO_DISCORD_A", "ID_CARGO_NO_DISCORD_B"]
}

# servidores usados por nick, ban e contextos do LuckPerms ([] = só o servidor principal)
SynchronizationDiscordServers: ["ID_SERVIDOR_A", "ID_SERVIDOR_B"]
```

**`config.yml`**

```yaml
# cargo dado ao vincular a conta, um por servidor (nome ou ID; use ID se o nome se repetir)
MinecraftDiscordAccountLinkedRoleNameToAddUserTo: ["ID_CARGO_VINCULADO_A", "ID_CARGO_VINCULADO_B"]

# recomendado no fork: evita o aviso de "nova versão" do DiscordSRV original
UpdateCheckDisabled: true

# para acompanhar os testes no console
Debug: [group, nickname, ban, lpcontexts, linkedaccounts]
```

Regras: Minecraft → Discord, todos os cargos listados seguem o grupo. Discord → Minecraft, o jogador fica no grupo se tiver **qualquer um** dos cargos.

## Preparação do teste

1. Crie **2 servidores de Discord** de teste (A e B) e uma conta do Discord de teste que esteja nos dois.
2. No Developer Portal, no mesmo bot: ative **Server Members Intent** e **Message Content Intent**, e convide o bot para A e B.
3. Em cada servidor, o cargo do bot precisa ficar **acima** dos cargos que ele vai gerenciar.
4. Crie em cada servidor: um cargo `VIP-A` / `VIP-B` e um cargo `Vinculado-A` / `Vinculado-B`. Ative o modo desenvolvedor do Discord para copiar os IDs.
5. Instale o jar num Paper 1.21.4 de teste com **Vault + LuckPerms**, preencha as configs acima e dê `/discord reload` (ou reinicie).
6. Rode `/discord debug` e confira que a linha "synchronization guilds" lista A e B.

## Roteiro de teste

| # | O que fazer | Resultado esperado |
|---|-------------|--------------------|
| 1 | `/discord link` no jogo e mande o código ao bot por mensagem privada | Conta vinculada; cargos `Vinculado-A` e `Vinculado-B` aparecem na sua conta de teste |
| 2 | `/lp user <você> parent add vip` | Cargos `VIP-A` e `VIP-B` aparecem, nos dois servidores |
| 3 | `/lp user <você> parent remove vip` | Os dois cargos somem |
| 4 | Dê `VIP-B` manualmente no Discord B (grupo sem o jogador) | Em instantes o jogador entra no grupo `vip` |
| 5 | Com `VIP-A` e `VIP-B`, tire só o `VIP-A` | O jogador **continua** no grupo (regra "qualquer um") |
| 6 | Tire também o `VIP-B` | O jogador sai do grupo |
| 7 | Saia do servidor B e rode `/discord resync` | Nada quebra; o servidor A continua sincronizando (veja o debug) |
| 8 | Volte ao servidor B | Você recebe o `Vinculado-B` |
| 9 | Ative `NicknameSynchronizationEnabled` e entre no jogo | O apelido é aplicado em A e B (o bot só consegue mudar quem está abaixo dele) |
| 10 | Dê um contexto no LuckPerms (`discordsrv:role_id`) com o ID do `VIP-B` | A permissão vale quando você tem o cargo no servidor B |
| 11 | Ative `BanSynchronizationMinecraftToDiscord`, e dê `/ban` no jogo | Conta de teste banida em A e B |
| 12 | Ative `BanSynchronizationDiscordToMinecraft`. Bana a conta em A e em B, depois desbana só em A | Continua banido no Minecraft |
| 13 | Desbana também em B | O ban do Minecraft é removido |
| 14 | `/discord unlink` | Os cargos `Vinculado-A` e `Vinculado-B` são removidos |

Se algo falhar, mande o trecho do console com os `Debug` ligados e o número do teste.
