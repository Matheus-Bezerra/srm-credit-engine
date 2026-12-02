import { useDebouncedValue } from '@/hooks/use-debounced-value';
import { useSimulatePricing } from '@/http/hooks/pricing/use-simulate-pricing';
import type { SimulatePricingBody } from '@/http/types/pricing/simulate-pricing';
import { type ReceivableFormInput, toSimulationBody } from '@/schemas/receivable-form-schema';

/** SPEC §4: a simulação atualiza ~300 ms depois de o operador parar de digitar. */
const DEBOUNCE_MS = 300;

/**
 * Liga o formulário à simulação: só simula entrada válida, e só depois de uma pausa na digitação.
 *
 * O debounce é feito sobre o JSON da entrada, não sobre o objeto: cada render cria um objeto novo, e o timer
 * reiniciaria sem a entrada ter mudado.
 */
export function useLiveSimulation(values: ReceivableFormInput) {
  const body = toSimulationBody(values);
  const key = body ? JSON.stringify(body) : null;
  const debouncedKey = useDebouncedValue(key, DEBOUNCE_MS);
  const debouncedBody = debouncedKey ? (JSON.parse(debouncedKey) as SimulatePricingBody) : null;

  const query = useSimulatePricing(debouncedBody);

  return {
    ...query,
    /** Formulário incompleto: nada a simular. */
    idle: body === null,
    /** O que está na tela não corresponde ao que está digitado (debounce correndo ou chamada em andamento). */
    outdated: key !== debouncedKey || query.isFetching,
    /** Só com uma simulação atual, do que está digitado e sem erro, o operador pode pagar o que viu. */
    ready:
      body !== null &&
      key === debouncedKey &&
      !query.isFetching &&
      !query.isError &&
      query.data !== undefined,
  };
}
