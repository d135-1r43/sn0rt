
    -- everyone logs in through Keycloak; the first Keycloak admin takes over the old admin's row
    alter table users
        drop column username,
        drop column password;
