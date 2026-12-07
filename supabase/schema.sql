-- VERZU MUSIC shared community catalog
create extension if not exists pgcrypto;

create table if not exists public.community_tracks (
  id uuid primary key default gen_random_uuid(),
  title text not null,
  artist text not null default 'Неизвестный исполнитель',
  audio_path text not null unique,
  cover_url text,
  created_at timestamptz not null default now()
);

alter table public.community_tracks enable row level security;

drop policy if exists "Anyone can search community tracks" on public.community_tracks;
create policy "Anyone can search community tracks"
on public.community_tracks for select
to anon, authenticated
using (true);

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'verzu-tracks',
  'verzu-tracks',
  true,
  52428800,
  array['audio/mpeg','audio/mp3','audio/mp4','audio/aac','audio/ogg','audio/wav','audio/x-wav','audio/flac']
)
on conflict (id) do update set
  public = true,
  file_size_limit = 52428800,
  allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "Public can listen to community tracks" on storage.objects;
create policy "Public can listen to community tracks"
on storage.objects for select
to anon, authenticated
using (bucket_id = 'verzu-tracks');

-- No public INSERT/UPDATE/DELETE policies: uploads go through the protected Edge Function.
