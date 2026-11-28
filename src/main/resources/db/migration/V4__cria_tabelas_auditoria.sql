-- Tabelas de auditoria do Hibernate Envers.
-- O ddl-auto=validate não cria essas tabelas; elas são versionadas aqui.
-- O id de revisão é integer porque DefaultRevisionEntity usa int.

-- DefaultRevisionEntity usa geração por sequence com allocationSize padrão de 50.
create sequence revisoes_seq start with 1 increment by 50;

create table revisoes (
    id        integer      not null primary key,
    timestamp bigint       not null,
    usuario   varchar(180) not null,
    tenant    varchar(40)  not null
);

create table clientes_aud (
    id            bigint       not null,
    rev           integer      not null references revisoes (id),
    revtype       smallint,
    tenant_id     varchar(40),
    nome          varchar(160),
    email         varchar(180),
    documento     varchar(20),
    ativo         boolean,
    criado_em     timestamptz,
    atualizado_em timestamptz,
    primary key (id, rev)
);

create table produtos_aud (
    id            bigint       not null,
    rev           integer      not null references revisoes (id),
    revtype       smallint,
    tenant_id     varchar(40),
    nome          varchar(160),
    descricao     varchar(500),
    preco         numeric(15, 2),
    sku           varchar(60),
    ativo         boolean,
    criado_em     timestamptz,
    atualizado_em timestamptz,
    primary key (id, rev)
);

create table pedidos_aud (
    id            bigint       not null,
    rev           integer      not null references revisoes (id),
    revtype       smallint,
    tenant_id     varchar(40),
    cliente_id    bigint,
    status        varchar(20),
    valor_total   numeric(15, 2),
    observacao    varchar(500),
    criado_em     timestamptz,
    atualizado_em timestamptz,
    primary key (id, rev)
);

create table pedido_itens_aud (
    id             bigint       not null,
    rev            integer      not null references revisoes (id),
    revtype        smallint,
    tenant_id      varchar(40),
    pedido_id      bigint,
    produto_id     bigint,
    quantidade     integer,
    preco_unitario numeric(15, 2),
    subtotal       numeric(15, 2),
    primary key (id, rev)
);

create index idx_clientes_aud_tenant on clientes_aud (tenant_id, id);
create index idx_produtos_aud_tenant on produtos_aud (tenant_id, id);
create index idx_pedidos_aud_tenant on pedidos_aud (tenant_id, id);
create index idx_pedido_itens_aud_tenant on pedido_itens_aud (tenant_id, id);
