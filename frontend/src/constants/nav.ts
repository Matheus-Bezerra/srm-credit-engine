import { Calculator01Icon, DollarCircleIcon, FileClockIcon, Invoice01Icon } from '@hugeicons/core-free-icons';

export const NAV_ITEMS = [
  {
    title: 'Painel',
    description: 'Simulação e liquidação de recebíveis',
    href: '/',
    icon: Calculator01Icon,
  },
  {
    title: 'Pendentes',
    description: 'Recebíveis cadastrados e ainda não liquidados',
    href: '/receivables',
    icon: FileClockIcon,
  },
  {
    title: 'Extrato',
    description: 'Liquidações realizadas',
    href: '/statement',
    icon: Invoice01Icon,
  },
  {
    title: 'Câmbio',
    description: 'Cotação vigente e cotação manual',
    href: '/fx-rates',
    icon: DollarCircleIcon,
  },
] as const;
