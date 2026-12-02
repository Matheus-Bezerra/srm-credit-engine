import type { Currency, IsoDate, PageResponse } from '../common';
import type { Settlement } from './settlement';

/** Todos os filtros são opcionais; o período é de datas de Brasília, inclusivas nas duas pontas. */
export type FetchStatementParams = {
  from?: IsoDate;
  to?: IsoDate;
  assignorId?: string;
  currency?: Currency;
  page: number;
  size: number;
};

export type FetchStatementResponse = PageResponse<Settlement>;
