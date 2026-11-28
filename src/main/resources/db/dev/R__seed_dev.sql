-- Seed de demonstração, executado apenas no perfil dev.
-- É idempotente para poder ser repetido sem duplicar dados.

insert into tenants (codigo, nome, ativo)
values ('tenant-alfa', 'Alfa Comércio Ltda', true),
       ('tenant-beta', 'Beta Serviços Ltda', true)
on conflict (codigo) do nothing;

insert into usuarios (tenant_id, nome, email, senha_hash, ativo)
values
    ('tenant-alfa', 'Administrador Alfa', 'admin@alfa.exemplo.com',
     '$2a$10$J.2UuIP6TUGzwUG6ghTnR.cqQ0wJ8q1KAc9ONZqvFsR67DfsWdZZi', true),
    ('tenant-alfa', 'Usuário Alfa', 'usuario@alfa.exemplo.com',
     '$2a$10$J.2UuIP6TUGzwUG6ghTnR.cqQ0wJ8q1KAc9ONZqvFsR67DfsWdZZi', true),
    ('tenant-beta', 'Administrador Beta', 'admin@beta.exemplo.com',
     '$2a$10$J.2UuIP6TUGzwUG6ghTnR.cqQ0wJ8q1KAc9ONZqvFsR67DfsWdZZi', true),
    ('tenant-beta', 'Usuário Beta', 'usuario@beta.exemplo.com',
     '$2a$10$J.2UuIP6TUGzwUG6ghTnR.cqQ0wJ8q1KAc9ONZqvFsR67DfsWdZZi', true)
on conflict (email) do nothing;

insert into usuario_perfis (usuario_id, perfil)
select u.id, 'ADMIN' from usuarios u
where u.email = 'admin@alfa.exemplo.com'
on conflict do nothing;

insert into usuario_perfis (usuario_id, perfil)
select u.id, 'USUARIO' from usuarios u
where u.email = 'usuario@alfa.exemplo.com'
on conflict do nothing;

insert into usuario_perfis (usuario_id, perfil)
select u.id, 'ADMIN' from usuarios u
where u.email = 'admin@beta.exemplo.com'
on conflict do nothing;

insert into usuario_perfis (usuario_id, perfil)
select u.id, 'USUARIO' from usuarios u
where u.email = 'usuario@beta.exemplo.com'
on conflict do nothing;

-- Dados fictícios de demonstração para os dois tenants.
insert into clientes (tenant_id, nome, email, documento, ativo)
values
    ('tenant-alfa', 'Comercial Aurora Ltda', 'contato@aurora.exemplo.com', '11.111.111/0001-11', true),
    ('tenant-alfa', 'Mercado Bela Vista Ltda', 'mercado@belavista.exemplo.com', '22.222.222/0001-22', true),
    ('tenant-beta', 'Serviços Horizonte Ltda', 'contato@horizonte.exemplo.com', '33.333.333/0001-33', true),
    ('tenant-beta', 'Transportes Vale Verde Ltda', 'transporte@valeverde.exemplo.com', '44.444.444/0001-44', true)
on conflict (tenant_id, email) do nothing;

insert into produtos (tenant_id, nome, descricao, preco, sku, ativo)
values
    ('tenant-alfa', 'Caneca de Cerâmica', 'Caneca branca de 300 ml', 29.90, 'CAN-001', true),
    ('tenant-alfa', 'Caderno Executivo', 'Caderno capa dura com 200 folhas', 49.90, 'CAD-001', true),
    ('tenant-alfa', 'Luminária de Mesa', 'Luminária articulável com luz LED', 129.90, 'LUM-001', true),
    ('tenant-beta', 'Plano de Consultoria', 'Pacote mensal de consultoria', 500.00, 'CONS-001', true),
    ('tenant-beta', 'Suporte Mensal', 'Suporte técnico mensal', 250.00, 'SUP-001', true),
    ('tenant-beta', 'Treinamento de Equipe', 'Treinamento de oito horas', 1500.00, 'TRE-001', true)
on conflict (tenant_id, sku) do nothing;
