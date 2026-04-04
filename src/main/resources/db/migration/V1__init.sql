create table if not exists demo_notes (
                                         id bigserial primary key,
                                         message text not null,
                                         created_at timestamptz not null default now()
    );
