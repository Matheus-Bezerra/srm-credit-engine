package dev.matheus.creditengine.application.service.settlement;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

import dev.matheus.creditengine.domain.Currency;

/**
 * @param idempotencyKey chave escolhida pelo cliente; o mesmo pedido repetido com ela devolve a liquidação original
 */
public record SettleCommand(UUID receivableId, Currency paymentCurrency, String idempotencyKey) {

    /**
     * SHA-256 do que define o pedido, em forma canônica. Não é o hash dos bytes do corpo: espaços ou a ordem dos
     * campos no JSON não mudam a intenção, e o mesmo pedido precisa dar o mesmo hash (SPEC P10).
     */
    public String requestHash() {
        String canonical = receivableId + "|" + paymentCurrency;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 é obrigatório em toda JVM", e);
        }
    }
}
