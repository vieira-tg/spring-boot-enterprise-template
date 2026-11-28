-- Seed mínimo para testes de integração. Mantido fora de src/main para não vazar do perfil dev.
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
select u.id, 'ADMIN' from usuarios u where u.email = 'admin@alfa.exemplo.com'
on conflict do nothing;

insert into usuario_perfis (usuario_id, perfil)
select u.id, 'USUARIO' from usuarios u where u.email = 'usuario@alfa.exemplo.com'
on conflict do nothing;

insert into usuario_perfis (usuario_id, perfil)
select u.id, 'ADMIN' from usuarios u where u.email = 'admin@beta.exemplo.com'
on conflict do nothing;

insert into usuario_perfis (usuario_id, perfil)
select u.id, 'USUARIO' from usuarios u where u.email = 'usuario@beta.exemplo.com'
on conflict do nothing;
