package com.ledmatrix.application.validation;

/**
 * Exception levée par un cas d'utilisation qui échoue. Elle transporte une
 * {@link OperationError}, que l'interface (Tasse) transforme en message avec
 * {@link ErrorMessages}. Choix proposé, à valider avec Rolainn et Tasse.
 */
public class OperationException extends RuntimeException {

    private final OperationError error;

    public OperationException(OperationError error) {
        this(error, null);
    }

    public OperationException(OperationError error, Throwable cause) {
        super(error.code().name(), cause);
        this.error = error;
    }

    public OperationError error() {
        return error;
    }

    public ErrorCode code() {
        return error.code();
    }
}
