create table bpm_history_process
  ( process_instance_id       text not null
  , super_process_instance_id text
  , process_definition_id     text not null
  , process_definition_key    text not null
  , process_definition_name   text
  , business_key              text
  , start_time                timestamp not null
  , end_time                  timestamp
  , start_user_id             text
  , state                     text not null
  , excerpt_id                text
  , completion_result         text
  , constraint bpm_history_process__process_instance_id__pk primary key (process_instance_id)
  );

create index bpm_history_process__start_user_id__state__end_time__i on bpm_history_process
  using btree (start_user_id, state, end_time desc)
  where super_process_instance_id is null;
create index bpm_history_process__start_user_id__state__start_time__i on bpm_history_process
  using btree (start_user_id, state, start_time)
  where super_process_instance_id is null;


create table bpm_history_task
  ( activity_instance_id     text not null
  , task_definition_key      text not null
  , task_definition_name     text
  , process_instance_id      text not null
  , process_definition_id    text not null
  , process_definition_key   text not null
  , process_definition_name  text
  , root_process_instance_id text not null
  , start_time               timestamp not null
  , end_time                 timestamp
  , assignee                 text
  , constraint bpm_history_task__activity_instance_id__pk primary key (activity_instance_id)
  );

create index bpm_history_task__assignee__start_time__i on bpm_history_task using btree (assignee, start_time);

create index bpm_history_task__assignee__end_time__root_pi_id__i on bpm_history_task using btree (assignee, end_time desc, root_process_instance_id);

INSERT INTO bpm_history_process (
    process_instance_id,
    super_process_instance_id,
    process_definition_id,
    process_definition_key,
    process_definition_name,
    business_key,
    start_time,
    end_time,
    start_user_id,
    state,
    excerpt_id,
    completion_result)
VALUES (
 '18edbea7-9e8f-11ee-a788-0a580a830228',
 NULL,
 'feature-file-upload:1:1d00a3c8-9db0-11ee-ba30-0a580a810250',
 'feature-file-upload',
 '(pdf, png, jpeg)',
 NULL,
 '12/19/2023',
 NULL,
 'auto-user-officer',
 'ACTIVE',
 NULL,
 NULL);

INSERT INTO bpm_history_task (
    activity_instance_id,
    task_definition_key,
    task_definition_name,
    process_instance_id,
    process_definition_id,
    process_definition_key,
    process_definition_name,
    root_process_instance_id,
    start_time,
    end_time,
    assignee)
VALUES
(
    'Activity_00sxiyk:4ed9e9e4-9e8f-11ee-a788-0a580a830228', 'Activity_00sxiyk', 'Form with file review',
    '18edbea7-9e8f-11ee-a788-0a580a830228', 'feature-file-upload:1:1d00a3c8-9db0-11ee-ba30-0a580a810250', 'feature-file-upload',
    '(pdf, png, jpeg)', '18edbea7-9e8f-11ee-a788-0a580a830228', '12/19/2023', NULL, 'auto-user-officer'),
(
    'Activity_11zw36p:18f0cbee-9e8f-11ee-a788-0a580a830228', 'Activity_11zw36p', 'Form with file upload',
    '18edbea7-9e8f-11ee-a788-0a580a830228', 'feature-file-upload:1:1d00a3c8-9db0-11ee-ba30-0a580a810250',
    'feature-file-upload', '(pdf, png, jpeg)', '18edbea7-9e8f-11ee-a788-0a580a830228', '12/19/2023', '12/19/2023', 'auto-user-officer'
);
