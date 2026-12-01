package dev.matheus.creditengine.domain;

/** Tipos de recebível. Espelha o enum {@code receivable_type} do banco; cada um tem sua strategy de precificação. */
public enum ReceivableType {
    DUPLICATA_MERCANTIL,
    CHEQUE_PRE_DATADO
}
