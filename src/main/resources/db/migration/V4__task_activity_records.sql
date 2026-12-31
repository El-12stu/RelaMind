create table relamind_task_activity_records (
    task_id varchar(36) not null references relamind_tasks(id) on delete cascade,
    record_number integer not null,
    activity_date date not null,
    day_start timestamp not null,
    day_until timestamp not null,
    activity varchar(100) not null,
    duration_minutes integer not null check (duration_minutes between 1 and 1440),
    primary key (task_id, record_number)
);

create index idx_relamind_task_activity_date on relamind_task_activity_records(task_id, activity_date);
