# Guia Rápido para Equipes de TI — Célula Secreta (Nova Arquitetura de Rede)

> **Status de implementação:** a migração para WebSocket (`wss://` :443) está **em implementação e validação local (`R1–R4`)**, com publicação de produção e deploy em nuvem previstos para **`R6`**. *(A versão LAN legada v4.2.0 ainda utiliza `TCP 54321` / `UDP 54322` até a conclusão de `R4`.)*

Este documento resume os requisitos de rede, segurança e privacidade do modo multiplayer do **Célula Secreta** após a conclusão da Fase 3 (`R1–R6`).

---

## 1. Visão Geral da Arquitetura

- **Conexões apenas de saída (*outbound-only*):** os computadores dos alunos iniciam uma conexão **WebSocket segura (`wss://`, porta TCP `443`)** para um único endereço de servidor relay.
- **Zero portas de entrada (*inbound*):** nenhuma regra de entrada no Firewall do Windows, `ufw`, roteador ou GPO é necessária nas estações dos alunos.
- **Zero broadcast UDP / descoberta local:** não há uso de broadcast UDP, multicast ou mDNS; funciona normalmente em redes Wi-Fi com *client isolation*, VLANs segmentadas e NAT.
- **Modo Solo 100% offline:** partidas individuais contra a IA não realizam nenhuma conexão de rede.

## 2. O Que Liberar no Firewall / Proxy

| Item | Requisito | Observação |
|---|---|---|
| **Protocolo / Porta de saída** | **`wss://` (HTTPS/WebSocket) — TCP `443` (*outbound*)** | Tráfego criptografado com TLS padrão. |
| **Destino** | **Domínio único do relay** *(definido na publicação `R6`)* | Configurável via variável de ambiente `CELULASECRETA_RELAY_URL` ou propriedade JVM `-Dcelulasecreta.relay.url`. |
| **Portas *inbound* nas estações** | **Nenhuma** | O aplicativo não abre servidor local. |
| **Broadcast UDP / mDNS** | **Não utilizado** | Compatível com Wi-Fi escolar isolado e redes distintas. |
| **Inspeção TLS / Proxy institucional** | **Truststore padrão da JVM** | Se a instituição usar proxy HTTPS com CA própria, basta importar a CA no truststore (`cacerts`) ou usar as propriedades padrão de proxy da JVM. A validação TLS **não é desabilitada** em produção. |

## 3. Laboratórios Sem Acesso à Internet (Relay Local Opcional)

Para laboratórios totalmente isolados da internet, a equipe de TI ou o professor pode executar o módulo **`celula-secreta-relay`** (Java 21, leve e sem banco de dados) em **um único computador acessível pela rede interna**:

- Liberar apenas a porta TCP escolhida (ex.: `8080`) **nesse único servidor interno** (preferencialmente atrás de proxy TLS local com `wss://`).
- Apontar os clientes para o endereço interno:
  - Variável de ambiente: `CELULASECRETA_RELAY_URL=ws://<ip-local>:8080/ws`
  - Propriedade JVM: `-Dcelulasecreta.relay.url=ws://<ip-local>:8080/ws`
- Caso o relay interno não utilize TLS (`ws://` em IP não-loopback), habilitar explicitamente `CELULASECRETA_ALLOW_INSECURE_WS=true` (ou `-Dcelulasecreta.relay.allowInsecureWs=true`).

> Para uso com internet (padrão recomendado), **não** é necessário habilitar `allowInsecureWs` nem subir servidor local.

## 4. Segurança e Privacidade (Resumo LGPD)

- **Sem dados pessoais (PII):** não solicita nome, e-mail, cadastro, login ou conta.
- **Sem banco de dados persistente:** salas, códigos de 6 caracteres (gerados com `SecureRandom`, sem `0/O/1/I`) e estado da partida existem **apenas em memória RAM** durante a sessão e expiram automaticamente por TTL.
- **Sem chat livre:** a comunicação entre pares é restrita a ações tipadas do jogo (perguntas pré-definidas, respostas *"Sim"*/*"Não"*, palpites e alternativas da Fase 2).
- **Validação segura:** mensagens usam JSON tipado fechado (limite de `64 KB` por frame), substituindo completamente a serialização Java legada (`ObjectInputStream`).
- **Logs mínimos:** o servidor não registra tokens de sessão/reconexão nem cartas secretas.

## 5. Checklist Rápido para a TI

1. Permitir saída **TCP `443` (`wss://`)** para o domínio do relay (ou configurar `CELULASECRETA_RELAY_URL` para um relay interno em laboratório offline).
2. Caso exista proxy com inspeção HTTPS/CA própria, assegurar a confiança da CA no truststore da JVM.
3. Confirmar que **nenhuma regra de entrada** foi aberta nas máquinas dos alunos.
4. *(Após `R6`)* Validar uma partida teste entre duas estações (ou duas VLANs) criando e entrando em uma sala pelo código de 6 caracteres.

*Referências: [Política de Privacidade](../PrivacyPolicy/privacy_policy.html) • [README](../README.md)*
