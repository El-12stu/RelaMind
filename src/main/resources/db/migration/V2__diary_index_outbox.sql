create table relamind_diary_index_outbox (
    entry_id varchar(36) primary key,
    owner_id varchar(255) not null,
    operation varchar(16) not null,
    generation varchar(36) not null,
    attempts integer not null default 0,
    last_error varchar(1000),
    updated_at timestamp not null
);

create index idx_relamind_diary_outbox_owner_updated
    on relamind_diary_index_outbox(owner_id, updated_at, entry_id);
