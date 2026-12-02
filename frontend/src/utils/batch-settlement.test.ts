import { describe, expect, it } from 'vitest';

import type { BatchSettlementItem } from '@/http/types/settlements/settle-batch';

import { batchKeyFor, mergeBatchResults, retryableItems } from './batch-settlement';

const item = (receivableId: string, status: number): BatchSettlementItem => ({ receivableId, status });

describe('batch-settlement', () => {
  // Reenviar um 409 ou 422 daria o mesmo erro; só a falha transitória (câmbio fora) tem chance de passar.
  it('reenvia só os itens com falha transitória', () => {
    const items = [
      item('a', 201),
      item('b', 503),
      item('c', 409),
      item('d', 422),
      item('e', 500),
      item('f', 200),
    ];

    expect(retryableItems(items)).toEqual(['b', 'e']);
  });

  it('substitui o resultado do item reenviado e mantém a ordem do primeiro envio', () => {
    const first = [item('a', 201), item('b', 503), item('c', 409)];

    const merged = mergeBatchResults(first, [item('b', 201)]);

    expect(merged.map((i) => [i.receivableId, i.status])).toEqual([
      ['a', 201],
      ['b', 201],
      ['c', 409],
    ]);
  });

  // A mesma chave com outra moeda a API recusa com 422; com a mesma moeda, a chave é o que impede pagar duas vezes.
  it('reaproveita a chave na mesma moeda e gera outra ao trocar de moeda', () => {
    let next = 0;
    const newKey = () => `key-${++next}`;

    const first = batchKeyFor(null, 'BRL', newKey);
    const retry = batchKeyFor(first, 'BRL', newKey);
    const otherCurrency = batchKeyFor(retry, 'USD', newKey);

    expect(retry.key).toBe(first.key);
    expect(otherCurrency).toEqual({ key: 'key-2', currency: 'USD' });
  });
});
