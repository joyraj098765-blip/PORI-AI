-- Keep the automatic RLS event trigger available to the database owner,
-- but do not expose its SECURITY DEFINER function to API roles.
REVOKE EXECUTE ON FUNCTION public.rls_auto_enable() FROM PUBLIC, anon, authenticated;
