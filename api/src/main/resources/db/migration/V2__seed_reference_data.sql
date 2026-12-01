-- Dados de referência. Sem cotação de câmbio: uma cotação fixa ficaria velha (> 4 h, SPEC P7)
-- e travaria o pagamento em USD. A primeira cotação vem do provedor mock ou do endpoint manual.

-- Taxa base de 1,00% a.m. (SPEC P2), vigente desde antes de qualquer liquidação.
INSERT INTO base_rates (id, rate, valid_from)
VALUES ('6f1b2c3d-0000-4000-8000-000000000001', 0.01000000, '2020-01-01T00:00:00-03:00');

-- Cedentes fictícios, com dígitos verificadores de CNPJ válidos.
INSERT INTO assignors (id, cnpj, name) VALUES
    ('a5519000-0000-4000-8000-000000000001', '11222333000181', 'Alfa Distribuidora de Alimentos Ltda'),
    ('a5519000-0000-4000-8000-000000000002', '44555666000181', 'Beta Componentes Industriais S.A.'),
    ('a5519000-0000-4000-8000-000000000003', '77888999000181', 'Gama Comércio de Têxteis Ltda');
