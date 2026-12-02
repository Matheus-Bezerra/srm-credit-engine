/**
 * O campo de data do navegador emite uma data ISO válida a cada dígito do ano digitado ("0002-03-02", "0020-03-02",
 * "0202-03-02"…). Só com os quatro dígitos a data está completa: antes disso, ela não deve simular, filtrar nem
 * ser comparada com outra. A comparação é por texto (aaaa-mm-dd), sem `Date`, para não deslocar o fuso.
 */
export const hasFullYear = (isoDate: string): boolean => isoDate >= '1000-01-01';
