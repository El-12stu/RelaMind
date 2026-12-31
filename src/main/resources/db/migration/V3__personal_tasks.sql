create table relamind_tasks (
    id varchar(36) primary key,
    owner_id varchar(255) not null,
    kind varchar(32) not null,
    status varchar(32) not null,
    input_json text,
    preview_json text,
    result_json text,
    approved boolean not null default false,
    submission_started boolean not null default false,
    lease_token varchar(36),
    lease_until timestamp,
    created_at timestamp not null,
    event_sequence bigint not null default 0
);

create index idx_relamind_tasks_queue on relamind_tasks (status, lease_until, created_at);
create index idx_relamind_tasks_owner on relamind_tasks (owner_id, created_at);

create table relamind_task_events (
    task_id varchar(36) not null references relamind_tasks(id) on delete cascade,
    sequence bigint not null,
    type varchar(40) not null,
    message varchar(255) not null,
    primary key (task_id, sequence)
);

create table relamind_task_video (
    task_id varchar(36) primary key references relamind_tasks(id) on delete cascade,
    content bytea not null
);
