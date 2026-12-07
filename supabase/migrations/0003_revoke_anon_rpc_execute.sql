-- Siraj v3.1 — Harden SECURITY DEFINER RPC permissions (revoke PUBLIC/anon)

revoke all on function public.handle_new_auth_user() from public, anon, authenticated;
revoke all on function public.is_conversation_member(uuid) from public, anon;
revoke all on function public.find_or_create_direct_conversation(text) from public, anon;
revoke all on function public.start_direct_chat_with_handle(text) from public, anon;
revoke all on function public.list_my_conversations() from public, anon;
revoke all on function public.upsert_my_profile(text, text) from public, anon;

grant execute on function public.is_conversation_member(uuid) to authenticated;
grant execute on function public.find_or_create_direct_conversation(text) to authenticated;
grant execute on function public.start_direct_chat_with_handle(text) to authenticated;
grant execute on function public.list_my_conversations() to authenticated;
grant execute on function public.upsert_my_profile(text, text) to authenticated;
