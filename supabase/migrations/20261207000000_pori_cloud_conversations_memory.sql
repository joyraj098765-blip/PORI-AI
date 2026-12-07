-- PORI AI cloud conversation and memory schema.
-- Every row is owned by a Supabase Auth user; RLS is mandatory.

create table if not exists public.pori_conversations (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  title text not null default 'নতুন কথোপকথন',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  last_message_at timestamptz
);

create table if not exists public.pori_messages (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.pori_conversations(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  client_message_id uuid not null,
  role text not null check (role in ('user', 'assistant', 'system')),
  content text not null,
  created_at timestamptz not null default now(),
  unique (user_id, client_message_id)
);

create table if not exists public.pori_memories (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  content text not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (user_id, content)
);

create index if not exists pori_conversations_user_updated_idx
  on public.pori_conversations (user_id, updated_at desc);
create index if not exists pori_messages_conversation_created_idx
  on public.pori_messages (conversation_id, created_at);
create index if not exists pori_messages_user_created_idx
  on public.pori_messages (user_id, created_at);
create index if not exists pori_memories_user_created_idx
  on public.pori_memories (user_id, created_at desc);

alter table public.pori_conversations enable row level security;
alter table public.pori_messages enable row level security;
alter table public.pori_memories enable row level security;

drop policy if exists "Users manage their PORI conversations" on public.pori_conversations;
create policy "Users manage their PORI conversations"
on public.pori_conversations for all to authenticated
using ((select auth.uid()) = user_id)
with check ((select auth.uid()) = user_id);

drop policy if exists "Users manage their PORI messages" on public.pori_messages;
create policy "Users manage their PORI messages"
on public.pori_messages for all to authenticated
using (
  (select auth.uid()) = user_id
  and exists (
    select 1 from public.pori_conversations c
    where c.id = conversation_id and c.user_id = (select auth.uid())
  )
)
with check (
  (select auth.uid()) = user_id
  and exists (
    select 1 from public.pori_conversations c
    where c.id = conversation_id and c.user_id = (select auth.uid())
  )
);

drop policy if exists "Users manage their PORI memories" on public.pori_memories;
create policy "Users manage their PORI memories"
on public.pori_memories for all to authenticated
using ((select auth.uid()) = user_id)
with check ((select auth.uid()) = user_id);

grant select, insert, update, delete on public.pori_conversations to authenticated;
grant select, insert, update, delete on public.pori_messages to authenticated;
grant select, insert, update, delete on public.pori_memories to authenticated;
