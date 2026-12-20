package br.edu.ifsp.pep.protocol;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

/**
 * Codec JSON tipado e fechado baseado em Jackson (sem default typing).
 * Impõe limite de {@link ProtocolConstants#MAX_PAYLOAD_BYTES}, rejeição de campos desconhecidos
 * e verificação de versão do protocolo.
 */
public final class MessageCodec {

    private final ObjectMapper mapper;

    public MessageCodec() {
        this.mapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true)
                .configure(DeserializationFeature.FAIL_ON_INVALID_SUBTYPE, true)
                .configure(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, true)
                .configure(DeserializationFeature.ACCEPT_FLOAT_AS_INT, false);
    }

    public String encode(NetEnvelope envelope) {
        if (envelope == null || envelope.payload() == null) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Envelope ou payload nulo.");
        }
        try {
            String json = mapper.writeValueAsString(envelope);
            int bytes = json.getBytes(StandardCharsets.UTF_8).length;
            if (bytes > ProtocolConstants.MAX_PAYLOAD_BYTES) {
                throw new ProtocolException(
                        ErrorCode.PAYLOAD_TOO_LARGE,
                        "Mensagem excede o limite de " + ProtocolConstants.MAX_PAYLOAD_BYTES + " bytes."
                );
            }
            return json;
        } catch (JsonProcessingException e) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Falha ao serializar mensagem JSON.", e);
        }
    }

    public NetEnvelope decode(String json) {
        if (json == null || json.isBlank()) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Mensagem JSON vazia.");
        }
        int bytes = json.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > ProtocolConstants.MAX_PAYLOAD_BYTES) {
            throw new ProtocolException(
                    ErrorCode.PAYLOAD_TOO_LARGE,
                    "Mensagem excede o limite de " + ProtocolConstants.MAX_PAYLOAD_BYTES + " bytes."
            );
        }
        try {
            NetEnvelope envelope = mapper.readValue(json, NetEnvelope.class);
            if (envelope == null || envelope.payload() == null) {
                throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Envelope ou payload ausente.");
            }
            if (envelope.v() != ProtocolConstants.PROTOCOL_VERSION) {
                throw new ProtocolException(
                        ErrorCode.VERSION_MISMATCH,
                        "Versão de protocolo incompatível: esperada " + ProtocolConstants.PROTOCOL_VERSION
                                + ", recebida " + envelope.v() + "."
                );
            }
            return envelope;
        } catch (ProtocolException e) {
            throw e;
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Mensagem JSON inválida: " + e.getMessage(), e);
        }
    }
}
