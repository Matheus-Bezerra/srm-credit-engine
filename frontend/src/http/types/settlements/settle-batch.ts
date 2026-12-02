import type { ProblemDetail } from '../common';
import type { SettleReceivableBody } from './settle-receivable';
import type { Settlement } from './settlement';

/** De 1 a 100 itens, sem recebível repetido (a API recusa o lote inteiro com 400 se não for assim). */
export type SettleBatchBody = {
  settlements: SettleReceivableBody[];
};

export type SettleBatchVariables = {
  body: SettleBatchBody;
  /** UUID do lote, o mesmo em todo reenvio. A API deriva a chave de cada item: `<lote>/<recebível>`. */
  idempotencyKey: string;
};

/** Resultado de um item: a liquidação ou o problema, nunca os dois. */
export type BatchSettlementItem = {
  receivableId: string;
  /** O status que o item teria sozinho: 201 liquidado agora, 200 repetição, 404/409/422/503/500 recusado. */
  status: number;
  settlement?: Settlement;
  problem?: ProblemDetail;
};

/** Responde 200 se todos os itens deram certo e 207 se algum foi recusado. */
export type SettleBatchResponse = {
  succeeded: number;
  failed: number;
  results: BatchSettlementItem[];
};
