# Protocolo JSON — Célula Secreta (`celula-secreta-protocol` + `celula-secreta-relay`)

> **Versão do protocolo (`PROTOCOL_VERSION`):** `1`  
> **Versão do conteúdo (`CONTENT_VERSION`):** `"4.2.0"`  
> **Transporte:** WebSocket de texto UTF-8 (`ws://` em desenvolvimento local / `wss://` :443 em produção `R6`), caminho padrão `/ws`.  
> **Serialização:** Jackson (`jackson-databind`) com polimorfismo **estritamente fechado** (`@JsonTypeInfo` + `@JsonSubTypes`, discriminador `"kind"`, `FAIL_ON_UNKNOWN_PROPERTIES`, `FAIL_ON_INVALID_SUBTYPE`; **nunca** `enableDefaultTyping()`).  
> **Tamanho máximo por mensagem:** **`65.536` bytes (`64 KB` UTF-8)** (`MAX_PAYLOAD_BYTES`). Frames binários são rejeitados.

---

## 1. Envelope (`NetEnvelope`)

Todas as mensagens trocadas entre cliente e relay são encapsuladas em `NetEnvelope`:

```json
{
  "v": 1,
  "contentVersion": "4.2.0",
  "roomCode": "AB3X7K",
  "seq": 1,
  "lastAckSeq": 0,
  "resumeToken": "...",
  "payload": {
    "kind": "ASK_QUESTION",
    "perguntaId": 37,
    "perguntaTexto": "Possui Ribossomo representado na carta?"
  }
}
```

| Campo | Tipo | Descrição |
|---|---|---|
| `v` | `int` | Versão do protocolo (`1`). Divergência gera `VERSION_MISMATCH`. |
| `contentVersion` | `String` | Versão do banco de cartas/perguntas/desafios (`"4.2.0"`). |
| `roomCode` | `String` | Código de sala de 6 caracteres (quando aplicável; pode ser `null` em `CREATE_ROOM`/`PING`). |
| `seq` | `long` | `0` para mensagens de **controle** (`NetEnvelope.control`); `>= 1` incremental **por peer** para eventos de **jogo** (`NetEnvelope.game`). |
| `lastAckSeq` | `long` | Último `seq` de jogo recebido e confirmado do remetente oposto (`>= 0`). |
| `resumeToken` | `String` | Token secreto (`SecureRandom`, 32 bytes base64url) emitido por assento ao criar/entrar na sala. **Nunca registrar em logs.** |
| `payload` | `NetPayload` | Objeto tipado com discriminador `"kind"` fechado. |

---

## 2. Payloads de Controle (15 tipos)

| `"kind"` | Record | Campos | Direção / Uso |
|---|---|---|---|
| `CREATE_ROOM` | `CreateRoom` | *(vazio)* | Cliente → Relay: cria sala e assume papel `HOST`. |
| `ROOM_CREATED` | `RoomCreated` | `roomCode`, `resumeToken`, `contentVersion`, `ttlSeconds` | Relay → `HOST`: confirma criação com token do assento. |
| `JOIN_ROOM` | `JoinRoom` | `roomCode` | Cliente → Relay: solicita entrada como `GUEST`. |
| `PEER_JOINED` | `PeerJoined` | `role`, `roomCode`, `resumeToken` | Relay → `GUEST`: confirma entrada com papel e token. |
| `ROOM_READY` | `RoomReady` | `startingRole`, `roomCode` | Relay → ambos: inicia Fase 1 (`startingRole` sorteado com `SecureRandom`). |
| `RESUME_ROOM` | `ResumeRoom` | `roomCode`, `resumeToken`, `lastReceivedSeq` | Cliente → Relay: retoma sessão após queda dentro de `graceWindow`. |
| `SESSION_RESUMED` | `SessionResumed` | `roomCode`, `role`, `lastServerAckSeq`, `replayedEvents` | Relay → cliente: confirma retomada e reenvia envelopes pendentes. |
| `PEER_RECONNECTING` | `PeerReconnecting` | `role`, `graceSeconds` | Relay → outro par: notifica queda abrupta dentro do período de graça. |
| `PEER_RECONNECTED` | `PeerReconnected` | `role` | Relay → outro par: notifica retorno do par. |
| `PEER_DISCONNECTED` | `PeerDisconnected` | `role`, `reason` | Relay → outro par: expiração de `graceWindow` ou saída; sala é encerrada. |
| `LEAVE_ROOM` | `LeaveRoom` | `reason` | Cliente → Relay: saída voluntária limpa (fecha a sala). |
| `PING` | `Ping` | `timestampMs` | Heartbeat em nível de aplicação. |
| `PONG` | `Pong` | `timestampMs` | Resposta imediata ao `PING`. |
| `STATE_RESYNC_REQUIRED` | `StateResyncRequired` | `reason` | Relay → cliente: ring buffer estourou ou replay excedeu `64 KB`. |
| `ERROR` | `ErrorPayload` | `code` (`ErrorCode`), `message` | Relay → cliente: erro tipado sem fechar necessariamente a sessão (conforme gravidade). |

---

## 3. Payloads de Jogo (12 tipos raiz + 2 sub-DTOs aninhados)

Total de mensagens raiz em `NetPayload`: **27** (`15` controle + `12` jogo). `ChallengeQuestion` e `ChallengeReviewItem` são `record`s top-level em `br.edu.ifsp.pep.protocol` usados **somente de forma aninhada** dentro de `CHALLENGE_SETUP` e `CHALLENGE_OVER` (não pertencem a `permits NetPayload` e são rejeitados se enviados soltos na raiz).

| `"kind"` | Record | Campos | Observações |
|---|---|---|---|
| `ASK_QUESTION` | `AskQuestion` | `perguntaId` (`>0`), `perguntaTexto` | Usa ID fixo de `PerguntaService` (`1..39`). |
| `ANSWER_QUESTION` | `AnswerQuestion` | `perguntaId` (`>0`), `resposta` (`boolean`) | Resposta `"Sim"` / `"Não"`. |
| `GUESS_CARD` | `GuessCard` | `guessedCartaId` (`>0`), `guesserSecretCartaId` (`>0`) | Palpite de carta da Fase 1; inclui a carta secreta de quem palpita para que o defensor veja a carta do atacante na derrota (evitando fallback no 4º campo de `GuessResult`). |
| `GUESS_RESULT` | `GuessResult` | `acertou`, `guessedCartaId`, `defenderSecretCartaId`, `guesserSecretCartaId` | Encerra a Fase 1 (`PHASE1_FINISHED`). |
| `CHALLENGE_REQUEST` | `ChallengeRequest` | `cronometrado` | Solicita início da Fase 2. |
| `CHALLENGE_ACCEPT` | `ChallengeAccept` | `cronometrado` | Aceita convite da Fase 2. |
| `CHALLENGE_DECLINE` | `ChallengeDecline` | *(vazio)* | Recusa convite da Fase 2. |
| `CHALLENGE_CANCEL` | `ChallengeCancel` | `motivo` | Cancela pedido/espera em `CHALLENGE_PENDING` ou `CHALLENGE_ACTIVE` **sem** encerrar a sala. |
| `CHALLENGE_SETUP` | `ChallengeSetup` | `questoes` (`List<ChallengeQuestion>`, não vazia), `cronometrado` | Relay → ambos: 10 questões geradas por `ChallengeValidator` sem gabarito. |
| `CHALLENGE_SUBMIT` | `ChallengeSubmit` | `questionIds`, `respostasEscolhidas` (aceita `null` por slot), `cronometrado`, `tempoTotalSegundos` | Submissão de respostas do jogador. |
| `CHALLENGE_OVER` | `ChallengeOver` | `vencedorRole`, `meuAcertos`, `oponenteAcertos`, `meuTempoSegundos`, `oponenteTempoSegundos`, `cronometrado`, `mensagemResultado`, `revisao` (`List<ChallengeReviewItem>`) | Enviado **somente após ambos submeterem**; `vencedorRole` pode ser `"HOST"`, `"GUEST"` ou `"EMPATE"`. |
| `GAME_ABORTED` | `GameAborted` | `motivo` | Saída voluntária/aborto da partida; encerra a sala e notifica o outro par. |

### Sub-DTOs aninhados (fora de `NetPayload`)
| Record (`br.edu.ifsp.pep.protocol`) | Campos | Onde aparece |
|---|---|---|
| `ChallengeQuestion` | `id`, `pergunta`, `opcoes` (4 distintas), `topico`, `dificuldade` (`1–3`) | Aninhado em `ChallengeSetup.questoes` (**sem** `respostaCorreta` nem `explicacao`). |
| `ChallengeReviewItem` | `questionId`, `pergunta`, `alternativaMarcada`, `respostaCorreta`, `acertou`, `explicacao` | Aninhado em `ChallengeOver.revisao` (emitido apenas após término da Fase 2). |

---

## 4. Códigos de Erro (`ErrorCode`)

| Código | Causa típica |
|---|---|
| `ROOM_NOT_FOUND` | Código de sala inexistente ou expirado. |
| `ROOM_FULL` | Sala já possui `HOST` e `GUEST` (ou atingiu `RELAY_MAX_ROOMS` ao criar). |
| `INVALID_TOKEN` | `resumeToken` ausente ou inválido na comparação *constant-time* (`MessageDigest.isEqual`). |
| `VERSION_MISMATCH` | `v != 1` ou `contentVersion` incompatível com `"4.2.0"`. |
| `INVALID_STATE` | Mensagem incompatível com a fase atual da sala (`Phase`). |
| `INVALID_PAYLOAD` | JSON malformado, campo extra, `"kind"` desconhecido, frame binário ou invariante violada. |
| `PAYLOAD_TOO_LARGE` | Payload UTF-8 excede `65.536` bytes (`64 KB`). |
| `RATE_LIMITED` | Taxa excedida (`RELAY_MAX_MESSAGES_PER_SECOND` ou `RELAY_MAX_CREATES_PER_MINUTE_PER_IP`). |
| `INTERNAL_ERROR` | Erro inesperado interno do relay. |

---

## 5. Regras de Sessão, Reconexão e Autoridade

- **Código de sala (`RoomCodeGenerator`):** 6 caracteres gerados via `SecureRandom` sobre o alfabeto `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (sem `0/O/1/I`), com unicidade garantida em `RoomRegistry`.
- **Sequenciamento e replay:** contadores `seq` e `lastAckSeq` são independentes **por peer**. Cada assento mantém um ring buffer limitado (`128` envelopes por padrão), descarta entradas `<= peerAckedOutboundSeq` e deduplica mensagens recebidas com `seq <= lastInboundSeq` (idempotência em palpites, pedidos e submissões). Em overflow ou replay acima de `64 KB`, o relay emite `STATE_RESYNC_REQUIRED`.
- **Retomada (`RESUME_ROOM`):** em queda abrupta, o relay emite `PEER_RECONNECTING` e preserva a sala durante `graceWindow` (`45s` padrão). A retomada exige `roomCode` + `resumeToken` válidos (comparados via `MessageDigest.isEqual`). Se a janela expirar, emite `PEER_DISCONNECTED` e remove a sala.
- **Heartbeat:** troca periódica de `PING`/`PONG` em nível de aplicação para detectar conexões *half-open*.
- **Tie-break da Fase 2:** em `CHALLENGE_REQUEST` simultâneo, **`HOST` prevalece** de forma determinística (se `GUEST` chegou antes, `challengeRequester` passa a ser `HOST` e o pedido do `HOST` é encaminhado ao `GUEST`; se `HOST` chegou antes, o pedido concorrente do `GUEST` é ignorado avançando seu `seq`).
- **`CHALLENGE_CANCEL` vs `GAME_ABORTED`:** `CHALLENGE_CANCEL` cancela apenas a preparação/andamento do Desafio (Fase 2) sem fechar a sala; `GAME_ABORTED` e `LEAVE_ROOM` encerram a partida e fecham a sala.
- **Validação autoritativa (`ChallengeValidator`):**
  - `ChallengeSetup` envia apenas `ChallengeQuestion` (**sem** `respostaCorreta` nem `explicacao`), com 10 questões e alternativas embaralhadas.
  - O relay mede o tempo decorrido (`System.nanoTime()`) e, quando `cronometrado = true`, **o tempo do servidor prevalece** sobre o valor enviado pelo cliente.
  - `CHALLENGE_OVER` (incluindo `revisao` com gabarito e explicações) é emitido **somente depois que ambos os jogadores concluem `CHALLENGE_SUBMIT`**. No modo sem cronômetro, o desempate ignora tempo.
- **Privacidade em logs:** `resumeToken` e carta secreta **nunca** são registrados em logs.
- **Fases da sala (`RoomSession.Phase`):** `WAITING_FOR_GUEST` → `PHASE1_ACTIVE` → `PHASE1_FINISHED` → `CHALLENGE_PENDING` → `CHALLENGE_ACTIVE` → `CHALLENGE_FINISHED` → `CLOSED`.

---

## 6. Configuração e Healthcheck

### Servidor (`celula-secreta-relay` — `RelayConfig`)
| Variável de ambiente | Padrão | Descrição |
|---|---|---|
| `RELAY_HOST` | `127.0.0.1` | Interface de bind (`0.0.0.0` atrás de proxy/container). |
| `RELAY_PORT` | `8080` | Porta WebSocket (`0` permite porta efêmera em testes). |
| `RELAY_HEALTH_PORT` | `0` | Porta HTTP opcional para `GET /healthz` (`0` = desabilitado). |
| `RELAY_WS_PATH` | `/ws` | Caminho aceito no handshake (outros caminhos são rejeitados com código `1008`). |
| `RELAY_MAX_ROOMS` | `500` | Limite simultâneo de salas em memória. |
| `RELAY_WAITING_TTL_SECONDS` | `600` | TTL de salas aguardando `GUEST` (10 min). |
| `RELAY_IDLE_TTL_SECONDS` | `1800` | TTL de inatividade de salas (30 min). |
| `RELAY_GRACE_WINDOW_SECONDS` | `45` | Janela de reconexão após queda abrupta. |
| `RELAY_MAX_PAYLOAD_BYTES` | `65536` | Teto de tamanho UTF-8 por mensagem (máx. `64 KB`). |
| `RELAY_MAX_MESSAGES_PER_SECOND` | `20` | Rate limit por conexão (janela deslizante). |
| `RELAY_MAX_CREATES_PER_MINUTE_PER_IP` | `10` | Rate limit de criação de salas por IP. |
| `RELAY_RING_BUFFER_SIZE` | `128` | Capacidade do buffer de replay por assento. |

Quando `RELAY_HEALTH_PORT > 0`, o relay expõe `GET /healthz` retornando `200 OK` com `{"status":"ok","rooms":N}`.

### Cliente (`CelulaSecretaV2` — `NetConfig`)
| Variável de ambiente | Propriedade JVM | Padrão | Descrição |
|---|---|---|---|
| `CELULASECRETA_RELAY_URL` | `celulasecreta.relay.url` | `ws://127.0.0.1:8080/ws` | URL do relay (`ws://` permitido sem flag apenas para loopback). |
| `CELULASECRETA_ALLOW_INSECURE_WS` | `celulasecreta.relay.allowInsecureWs` | `false` | Permite `ws://` para host não-loopback (uso restrito a relay local em laboratório sem internet). |

Parâmetros padrão de `NetConfig`: `connectTimeout = 8s`, `pingInterval = 15s`, `pongTimeout = 40s`, `reconnectGraceWindow = 45s`, `maxFrameBytes = 65536`, `healthTimeout = 5s`.
