create table if not exists relamind_diary_entries (
    id varchar(36) primary key,
    owner_id varchar(255) not null,
    created_at timestamp not null,
    updated_at timestamp not null,
    content text not null,
    mood varchar(200)
);

create table if not exists relamind_diary_tags (
    entry_id varchar(36) not null,
    owner_id varchar(255) not null,
    tag_order integer not null,
    tag varchar(255) not null,
    primary key (entry_id, tag_order),
    foreign key (entry_id) references relamind_diary_entries(id) on delete cascade
);

create index if not exists idx_relamind_diary_owner_created
    on relamind_diary_entries(owner_id, created_at);
