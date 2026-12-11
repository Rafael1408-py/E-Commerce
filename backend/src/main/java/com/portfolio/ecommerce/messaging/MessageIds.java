package com.portfolio.ecommerce.messaging;

import java.util.UUID;

/** Identifica eventos de forma estável mesmo quando o broker não informa messageId. */
public final class MessageIds {

    private MessageIds() {
    }

    public static UUID from(String messageId, byte[] body) {
        if (messageId != null && !messageId.isBlank()) {
            try {
                return UUID.fromString(messageId);
            } catch (IllegalArgumentException ignored) {
                // Segue para o fallback determinístico abaixo.
            }
        }
        return UUID.nameUUIDFromBytes(body);
    }
}
