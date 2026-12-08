-- Do not allow anonymous-auth sessions to access a PORI cloud account.
drop policy if exists "Users manage their PORI conversations" on public.pori_conversations;
create policy "Users manage their PORI conversations"
on public.pori_conversations for all to authenticated
using (
  (select auth.uid()) = user_id
  and coalesce(((select auth.jwt()) ->> 'is_anonymous')::boolean, false) = false
)
with check (
  (select auth.uid()) = user_id
  and coalesce(((select auth.jwt()) ->> 'is_anonymous')::boolean, false) = false
);

drop policy if exists "Users manage their PORI messages" on public.pori_messages;
create policy "Users manage their PORI messages"
on public.pori_messages for all to authenticated
using (
  (select auth.uid()) = user_id
  and coalesce(((select auth.jwt()) ->> 'is_anonymous')::boolean, false) = false
  and exists (
    select 1 from public.pori_conversations c
    where c.id = conversation_id and c.user_id = (select auth.uid())
  )
)
with check (
  (select auth.uid()) = user_id
  and coalesce(((select auth.jwt()) ->> 'is_anonymous')::boolean, false) = false
  and exists (
    select 1 from public.pori_conversations c
    where c.id = conversation_id and c.user_id = (select auth.uid())
  )
);

drop policy if exists "Users manage their PORI memories" on public.pori_memories;
create policy "Users manage their PORI memories"
on public.pori_memories for all to authenticated
using (
  (select auth.uid()) = user_id
  and coalesce(((select auth.jwt()) ->> 'is_anonymous')::boolean, false) = false
)
with check (
  (select auth.uid()) = user_id
  and coalesce(((select auth.jwt()) ->> 'is_anonymous')::boolean, false) = false
);
