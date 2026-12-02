import type { SimulatePricingBody } from '@/http/types/pricing/simulate-pricing';
import { z } from '@/lib/zod';

/*
 * O valor é digitado e enviado como texto, nunca vira número. Aceita vírgula ou ponto como separador decimal
 * ("1500,50" ou "1500.50") e normaliza para ponto, que é o que a API espera. Sem separador de milhar: "1.500" seria
 * ambíguo (mil e quinhentos ou um e meio?).
 */
const faceValue = z
  .string()
  .trim()
  .regex(/^\d{1,17}([.,]\d{1,2})?$/, 'Use só números, com até 2 casas decimais (ex.: 1500,50)')
  .transform((value) => value.replace(',', '.'))
  // Sem conta: basta haver um dígito diferente de zero para o valor ser positivo.
  .refine((value) => /[1-9]/.test(value), 'O valor precisa ser maior que zero');

export const receivableFormSchema = z.object({
  assignorId: z.string().min(1, 'Escolha o cedente'),
  receivableType: z.enum(['DUPLICATA_MERCANTIL', 'CHEQUE_PRE_DATADO']),
  faceValue,
  // O input date já entrega yyyy-MM-dd. "Vencimento no futuro" é regra do backend (hoje em Brasília): a mensagem
  // dele aparece na tela, em vez de o navegador calcular "hoje" no fuso da máquina.
  dueDate: z.iso.date('Informe o vencimento'),
  paymentCurrency: z.enum(['BRL', 'USD']),
});

export type ReceivableFormInput = z.input<typeof receivableFormSchema>;
export type ReceivableFormOutput = z.output<typeof receivableFormSchema>;

export const receivableFormDefaults: ReceivableFormInput = {
  assignorId: '',
  receivableType: 'DUPLICATA_MERCANTIL',
  faceValue: '',
  dueDate: '',
  paymentCurrency: 'BRL',
};

const simulationSchema = receivableFormSchema.omit({ assignorId: true });

/**
 * A simulação não depende do cedente: só valor, vencimento, tipo e moeda. Devolve null enquanto esses campos não
 * forem válidos, o que mantém a simulação desligada.
 */
export function toSimulationBody(values: ReceivableFormInput): SimulatePricingBody | null {
  const parsed = simulationSchema.safeParse(values);
  return parsed.success ? parsed.data : null;
}
