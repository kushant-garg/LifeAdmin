-- LifeAdmin PostgreSQL Schema for Neon
create extension if not exists "pgcrypto";

create table if not exists public.users (
    id uuid primary key default gen_random_uuid(),
    email text unique not null check (char_length(trim(email)) between 3 and 255),
    password_hash text not null,
    created_at timestamptz not null default now()
);

create index if not exists users_email_idx on public.users (lower(email));

create table if not exists public.chores (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.users (id) on delete cascade,
    title text not null check (char_length(trim(title)) between 1 and 255),
    due_date date not null,
    category text not null default 'Other',
    is_done boolean not null default false,
    recurrence text not null default 'none'
        check (recurrence in ('none', 'weekly', 'monthly', 'yearly')),
    reminder_days_before integer[] not null default array[30, 7, 1],
    recurrence_anchor_date date not null,
    service text,
    authority text,
    portal_url text,
    completed_at timestamptz,
    created_at timestamptz not null default now(),
    check (array_position(reminder_days_before, null) is null),
    check (0 <= all (reminder_days_before) and 365 >= all (reminder_days_before))
);

create index if not exists chores_user_due_date_idx
    on public.chores (user_id, due_date);

create table if not exists public.chore_subtasks (
    id uuid primary key default gen_random_uuid(),
    chore_id uuid not null references public.chores (id) on delete cascade,
    title text not null check (char_length(trim(title)) between 1 and 255),
    is_done boolean not null default false,
    created_at timestamptz not null default now()
);

create index if not exists chore_subtasks_chore_id_idx
    on public.chore_subtasks (chore_id);

create table if not exists public.reminder_log (
    chore_id uuid not null references public.chores (id) on delete cascade,
    user_id uuid not null references public.users (id) on delete cascade,
    days_before integer not null check (days_before between 0 and 365),
    due_date date not null,
    delivered_at timestamptz not null default now(),
    primary key (chore_id, days_before)
);

create or replace function public.complete_chore(p_chore_id uuid, p_user_id uuid)
returns jsonb
language plpgsql
as $$
declare
    current_chore public.chores%rowtype;
    completed_chore public.chores%rowtype;
    next_chore public.chores%rowtype;
    months_elapsed integer;
    target_month date;
    target_year date;
    next_due_date date;
begin
    select * into current_chore
    from public.chores
    where id = p_chore_id and user_id = p_user_id
    for update;

    if not found then
        raise exception 'Obligation not found';
    end if;

    if current_chore.is_done then
        return jsonb_build_object('completed', to_jsonb(current_chore), 'next', null);
    end if;

    update public.chores
    set is_done = true, completed_at = now()
    where id = p_chore_id
    returning * into completed_chore;

    if current_chore.recurrence = 'weekly' then
        next_due_date := current_chore.recurrence_anchor_date
            + ((current_chore.due_date - current_chore.recurrence_anchor_date) / 7 + 1) * 7;
    elsif current_chore.recurrence = 'monthly' then
        months_elapsed :=
            (extract(year from current_chore.due_date)::integer
                - extract(year from current_chore.recurrence_anchor_date)::integer) * 12
            + extract(month from current_chore.due_date)::integer
            - extract(month from current_chore.recurrence_anchor_date)::integer;
        target_month := (
            date_trunc('month', current_chore.recurrence_anchor_date)::date
            + make_interval(months => months_elapsed + 1)
        )::date;
        next_due_date := target_month
            + least(
                extract(day from current_chore.recurrence_anchor_date)::integer,
                extract(day from (target_month + interval '1 month - 1 day'))::integer
            ) - 1;
    elsif current_chore.recurrence = 'yearly' then
        target_year := make_date(
            extract(year from current_chore.recurrence_anchor_date)::integer
                + extract(year from current_chore.due_date)::integer
                - extract(year from current_chore.recurrence_anchor_date)::integer + 1,
            extract(month from current_chore.recurrence_anchor_date)::integer,
            1
        );
        next_due_date := target_year
            + least(
                extract(day from current_chore.recurrence_anchor_date)::integer,
                extract(day from (target_month + interval '1 month - 1 day'))::integer
            ) - 1;
    end if;

    if current_chore.recurrence <> 'none' then
        insert into public.chores (
            user_id, title, due_date, category, recurrence,
            reminder_days_before, recurrence_anchor_date
        ) values (
            current_chore.user_id, current_chore.title, next_due_date,
            current_chore.category, current_chore.recurrence,
            current_chore.reminder_days_before, current_chore.recurrence_anchor_date
        )
        returning * into next_chore;
    end if;

    return jsonb_build_object(
        'completed', to_jsonb(completed_chore),
        'next', case when next_chore.id is null then null else to_jsonb(next_chore) end
    );
end;
$$;

create or replace function public.claim_due_reminders(p_user_id uuid, p_today date)
returns table (chore_id uuid, title text, due_date date, days_before integer)
language sql
as $$
    with due as (
        select c.id as chore_id, c.user_id, c.title, c.due_date, reminder_offset.days_before
        from public.chores c
        cross join lateral unnest(c.reminder_days_before) as reminder_offset(days_before)
        where c.user_id = p_user_id
          and not c.is_done
          and p_today >= c.due_date - reminder_offset.days_before
    ),
    claimed as (
        insert into public.reminder_log (chore_id, user_id, days_before, due_date)
        select due.chore_id, due.user_id, due.days_before, due.due_date
        from due
        where true
        on conflict (chore_id, days_before) do nothing
        returning chore_id, days_before
    )
    select due.chore_id, due.title, due.due_date, due.days_before
    from due
    join claimed using (chore_id, days_before);
$$;
