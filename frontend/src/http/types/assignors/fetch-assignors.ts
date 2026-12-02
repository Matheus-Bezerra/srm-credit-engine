export type Assignor = {
  id: string;
  /** Só dígitos (ex.: "11222333000181"). */
  cnpj: string;
  name: string;
};

/** Lista completa, ordenada por nome. Cedentes vêm do seed; não há paginação. */
export type FetchAssignorsResponse = Assignor[];
