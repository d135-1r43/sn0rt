
    alter table users
        add column status varchar(16) not null default 'ACTIVE',
        add column createdAt timestamp(6) not null default now(),
        add column displayName varchar(255),
        add column email varchar(255),
        add column reason varchar(500),
        add column oidcSubject varchar(512) unique,
        add constraint users_username_key unique (username);

    update users set displayName = username;

    alter table short_url
        add column owner_id bigint references users (id);

    -- links created before multi-user support belong to the first admin
    update short_url set owner_id = (select min(id) from users where role = 'admin');

    create index short_url_owner_idx on short_url (owner_id);
